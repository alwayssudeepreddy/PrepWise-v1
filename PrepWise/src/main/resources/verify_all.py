import requests
import json
import psycopg2

BASE_URL = "http://localhost:8084"
DB_PARAMS = {
    "dbname": "prepwise",
    "user": "postgres",
    "password": "2108",
    "host": "localhost",
    "port": "5432"
}

def setup_user_and_progress():
    print("Setting up database state for E2E testing...")
    conn = psycopg2.connect(**DB_PARAMS)
    cursor = conn.cursor()
    
    # 1. Get or create studenttest user ID
    cursor.execute("SELECT user_id FROM users WHERE username = 'studenttest';")
    row = cursor.fetchone()
    if not row:
        # We will let the API register the user first, or insert them directly
        # Let's register via API first, but let's clear their old data if they exist
        print("User studenttest does not exist yet. We will register them first.")
        user_id = None
    else:
        user_id = row[0]
        print(f"Found studenttest user_id: {user_id}")
        # Clean up existing recommendations, tests, topic progress to start fresh
        cursor.execute("DELETE FROM recommendations WHERE user_id = %s;", (user_id,))
        
        # Delete test questions, answers, solutions, and tests
        cursor.execute("""
            DELETE FROM test_questions 
            WHERE test_id IN (SELECT test_id FROM tests WHERE user_id = %s);
        """, (user_id,))
        cursor.execute("""
            DELETE FROM test_answers 
            WHERE test_id IN (SELECT test_id FROM tests WHERE user_id = %s);
        """, (user_id,))
        cursor.execute("""
            DELETE FROM solutions 
            WHERE test_id IN (SELECT test_id FROM tests WHERE user_id = %s);
        """, (user_id,))
        cursor.execute("DELETE FROM tests WHERE user_id = %s;", (user_id,))
        
        # Delete topic progress and question status
        cursor.execute("""
            DELETE FROM user_question_status 
            WHERE progress_id IN (SELECT progress_id FROM topic_progress WHERE user_id = %s);
        """, (user_id,))
        cursor.execute("DELETE FROM topic_progress WHERE user_id = %s;", (user_id,))
        conn.commit()
        print("Cleaned up existing user progress, recommendations, and tests.")

    # 2. Get two different topic IDs
    cursor.execute("""
        SELECT t.topic_id, t.topic_name, count(q.question_id) 
        FROM topic t 
        JOIN questions q ON t.topic_id = q.topic_id 
        GROUP BY t.topic_id, t.topic_name 
        HAVING count(q.question_id) >= 15
        LIMIT 2;
    """)
    topics = cursor.fetchall()
    if len(topics) < 2:
        print("Error: Need at least 2 topics with >= 15 questions in the DB for review testing.")
        cursor.close()
        conn.close()
        return None, None, None
        
    topic_a = topics[0]  # Topic we will test on
    topic_b = topics[1]  # Topic we will pre-solve to act as review topic
    
    cursor.close()
    conn.close()
    return user_id, topic_a, topic_b

def populate_review_progress(user_id, topic_b):
    print(f"\nPre-populating solved progress for Topic B: {topic_b[1]} (ID: {topic_b[0]})...")
    conn = psycopg2.connect(**DB_PARAMS)
    cursor = conn.cursor()
    
    # Insert topic_progress record
    cursor.execute("""
        INSERT INTO topic_progress (user_id, topic_id) 
        VALUES (%s, %s) RETURNING progress_id;
    """, (user_id, topic_b[0]))
    progress_id = cursor.fetchone()[0]
    
    # Get questions for topic_b
    cursor.execute("SELECT question_id FROM questions WHERE topic_id = %s LIMIT 10;", (topic_b[0],))
    questions = cursor.fetchall()
    
    # Mark them all as correct (solved = True) so they are eligible for review selection
    for q in questions:
        cursor.execute("""
            INSERT INTO user_question_status (progress_id, question_id, is_correct) 
            VALUES (%s, %s, %s);
        """, (progress_id, q[0], True))
        
    conn.commit()
    cursor.close()
    conn.close()
    print(f"Pre-populated {len(questions)} solved questions for Topic B in progress ID {progress_id}.")

def run_e2e():
    user_id, topic_a, topic_b = setup_user_and_progress()
    if not topic_a or not topic_b:
        print("Setup failed.")
        return

    # Login / Register
    print("\n[Step 1] Logging in or registering studenttest@prepwise.com...")
    login_url = f"{BASE_URL}/api/auth/login"
    login_payload = {
        "email": "studenttest@prepwise.com",
        "Email": "studenttest@prepwise.com",
        "password": "student123",
        "Password": "student123"
    }
    token = None
    r = requests.post(login_url, json=login_payload)
    if r.status_code == 200:
        token = r.json().get("token")
        print("Login successful! Token acquired.")
    else:
        # Try register
        reg_url = f"{BASE_URL}/api/auth/register"
        reg_payload = {
            "username": "studenttest",
            "Username": "studenttest",
            "fullName": "Student Test",
            "FullName": "Student Test",
            "email": "studenttest@prepwise.com",
            "Email": "studenttest@prepwise.com",
            "password": "student123",
            "Password": "student123"
        }
        r = requests.post(reg_url, json=reg_payload)
        if r.status_code == 200:
            token = r.json().get("token")
            print("Registration successful! Token acquired.")
            
    if not token:
        print("Could not log in or register.")
        return

    headers = {
        "Authorization": f"Bearer {token}",
        "Content-Type": "application/json"
    }

    # Fetch User ID if it was None
    if not user_id:
        conn = psycopg2.connect(**DB_PARAMS)
        cursor = conn.cursor()
        cursor.execute("SELECT user_id FROM users WHERE username = 'studenttest';")
        user_id = cursor.fetchone()[0]
        cursor.close()
        conn.close()
        print(f"Acquired user_id after registration: {user_id}")

    # Now populate Topic B solved progress
    populate_review_progress(user_id, topic_b)

    # 1. Fetch initial dashboard stats
    print("\n[Step 2] Fetching initial dashboard statistics...")
    r = requests.get(f"{BASE_URL}/api/dashboard/stats", headers=headers)
    if r.status_code != 200:
        print(f"Failed to fetch initial stats: {r.text}")
        return
    initial_stats = r.json()
    print("Initial Dashboard Stats:")
    print(json.dumps(initial_stats, indent=2))

    # 2. Generate a test for Topic A (should contain 15 questions of Topic A, and 5 review questions from Topic B)
    print(f"\n[Step 3] Generating test for Topic A: '{topic_a[1]}' (ID: {topic_a[0]})...")
    r = requests.post(f"{BASE_URL}/api/tests/generate", json={"topicId": topic_a[0]}, headers=headers)
    if r.status_code != 200:
        print(f"Failed to generate test: {r.text}")
        return
    test_data = r.json()
    test_id = test_data.get("testId")
    questions = test_data.get("questions", [])
    print(f"Generated Test ID: {test_id}. Questions count: {len(questions)}")
    
    # Print topics of generated questions to confirm we have review questions
    topics_in_test = {}
    for idx, q in enumerate(questions):
        t_id = q.get("topicId")
        t_name = q.get("topicName")
        topics_in_test[t_id] = t_name
        
    print(f"Topics in generated test: {topics_in_test}")

    # 3. Submit answers to the test
    # We want accuracy on review questions (Topic B) to be < 70%.
    # Review questions are questions where topicId == topic_b[0].
    # Let's answer all Topic B questions incorrectly (e.g. submit 'X' or wrong choice) or skip them.
    # Actually, we can submit incorrect answers. Let's answer 'X' (which is always wrong) for all questions to guarantee low score, or answer 'A' to Topic A and 'X' to Topic B.
    answers = {}
    for q in questions:
        q_id = q["questionId"]
        q_topic_id = q["topicId"]
        if q_topic_id == topic_b[0]:
            answers[str(q_id)] = "X" # Wrong answer
        else:
            answers[str(q_id)] = "A" # Answer A
            
    print(f"\n[Step 4] Submitting answers for Test ID {test_id}...")
    submit_payload = {"answers": answers}
    r = requests.post(f"{BASE_URL}/api/tests/{test_id}/submit", json=submit_payload, headers=headers)
    if r.status_code != 200:
        print(f"Failed to submit test: {r.text}")
        return
    submit_data = r.json()
    print(f"Test submission result: Score = {submit_data.get('score')} / {len(questions)}, Completed = {submit_data.get('completed')}")

    # 4. Fetch dashboard stats again to verify update
    print("\n[Step 5] Fetching updated dashboard statistics...")
    r = requests.get(f"{BASE_URL}/api/dashboard/stats", headers=headers)
    if r.status_code == 200:
        print("Updated Dashboard Stats:")
        print(json.dumps(r.json(), indent=2))
    else:
        print(f"Failed to fetch updated stats: {r.text}")

    # 5. Fetch recommendations
    print("\n[Step 6] Retrieving study recommendations...")
    r = requests.get(f"{BASE_URL}/api/recommendations", headers=headers)
    if r.status_code == 200:
        recs = r.json()
        print(f"Found {len(recs)} recommendation(s):")
        print(json.dumps(recs, indent=2))
    else:
        print(f"Failed to retrieve recommendations: {r.text}")

    # 6. Retrieve report / solution
    print(f"\n[Step 7] Retrieving report / solution for Test ID {test_id}...")
    r = requests.get(f"{BASE_URL}/api/tests/{test_id}/report", headers=headers)
    if r.status_code == 200:
        report_data = r.json()
        print(f"Report retrieved successfully! Score: {report_data.get('score')}/{report_data.get('totalQuestions')}")
        
        # Check first 500 chars of report
        preview = report_data.get("report", "")
        print("\n--- REPORT PREVIEW ---")
        print(preview[:800] + "\n...")
        print("----------------------")
    else:
        print(f"Failed to retrieve report: {r.text}")

if __name__ == "__main__":
    run_e2e()
