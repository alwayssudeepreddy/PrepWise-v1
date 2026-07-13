import requests
import json
import time
from bs4 import BeautifulSoup


BASE_URL = "https://practicepaper.in/wp-json/wp/v2/pages"


def get_all_pages():
    """
    Fetch all pages from WordPress API
    """

    pages = []
    page_num = 1

    while True:

        print(f"Fetching page {page_num}...")

        response = requests.get(
            BASE_URL,
            params={
                "per_page": 100,
                "page": page_num
            }
        )

        if response.status_code != 200:
            break

        data = response.json()

        if not data:
            break

        pages.extend(data)

        page_num += 1

    return pages


def filter_gate_cs_pages(pages):
    """
    Keep only GATE CS pages
    """

    cs_pages = []

    for page in pages:

        title = page["title"]["rendered"].lower()
        slug = page["slug"].lower()

        if "gate-cs" in slug or "gate-cs" in title:
            cs_pages.append(page)

    return cs_pages


def extract_topic(question):

    links = question.select(
        ".year_sub_chap_link a"
    )

    topics = []

    for link in links:
        topics.append(
            link.get_text(strip=True)
        )

    return topics


def extract_options(question):

    options = {}

    rows = question.select(
        "table.answer_table tr"
    )

    for row in rows:

        option = row.select_one(
            ".option_index_number"
        )

        value = row.select_one(
            ".option_data"
        )

        if option and value:

            key = option.get_text(
                strip=True
            )

            val = value.get_text(
                " ",
                strip=True
            )

            options[key] = val

    return options


def extract_answer(question):

    rows = question.select(
        "table.answer_table tr"
    )

    for row in rows:

        marker = row.select_one(
            ".mtq_correct_marker"
        )

        if marker:

            option = row.select_one(
                ".option_index_number"
            )

            if option:
                return option.get_text(
                    strip=True
                )

    return None


def extract_question_type(question):

    labels = question.select(
        ".question_type_labal"
    )

    if not labels:
        return None, None

    q_type = None
    marks = None

    for label in labels:

        text = label.get_text(
            strip=True
        )

        if "MCQ" in text:
            q_type = "MCQ"

        elif "MSQ" in text:
            q_type = "MSQ"

        elif "NAT" in text:
            q_type = "NAT"

        if "Mark" in text:
            marks = text

    return q_type, marks


def extract_explanation(question):

    explanation = question.select_one(
        ".mtq_explanation-text"
    )

    if explanation:

        return explanation.get_text(
            " ",
            strip=True
        )

    return ""


def parse_question(question, question_number):

    question_text = question.select_one(
        ".question_text"
    )

    if not question_text:
        return None

    q_text = question_text.get_text(
        " ",
        strip=True
    )

    q_type, marks = extract_question_type(
        question
    )

    data = {
        "question_number": question_number,
        "question": q_text,
        "question_type": q_type,
        "marks": marks,
        "options": extract_options(
            question
        ),
        "answer": extract_answer(
            question
        ),
        "topics": extract_topic(
            question
        ),
        "explanation": extract_explanation(
            question
        )
    }

    return data


def parse_page(page):

    html = page["content"]["rendered"]

    soup = BeautifulSoup(
        html,
        "html.parser"
    )

    questions = soup.select(
        "div.question"
    )

    results = []

    for idx, question in enumerate(
        questions,
        start=1
    ):

        parsed = parse_question(
            question,
            idx
        )

        if parsed:
            results.append(parsed)

    return results


def save_json(filename, data):

    with open(
        filename,
        "w",
        encoding="utf-8"
    ) as f:

        json.dump(
            data,
            f,
            indent=4,
            ensure_ascii=False
        )


def get_total_pages(url):
    response = requests.get(url, timeout=30)
    soup = BeautifulSoup(response.text, "html.parser")

    pagination = soup.select("ul.pagination a")

    pages = []

    for a in pagination:
        text = a.get_text(strip=True)

        if text.isdigit():
            pages.append(int(text))

    return max(pages) if pages else 1


def fetch_html_soup(url):

    response = requests.get(url, timeout=30)
    response.raise_for_status()

    return BeautifulSoup(
        response.text,
        "html.parser"
    )


def scrape_all_pages(url):

    total_pages = get_total_pages(url)

    print(f"  Total pages: {total_pages}")

    all_questions = []
    question_number = 1

    for page_no in range(1, total_pages + 1):

        page_url = f"{url}?page_no={page_no}"

        print(f"  Fetching page {page_no}/{total_pages}")

        soup = fetch_html_soup(page_url)

        questions = soup.select(
            "div.question"
        )

        for question in questions:

            parsed = parse_question(
                question,
                question_number
            )

            if parsed:
                all_questions.append(parsed)
                question_number += 1

    return all_questions


def main():

    print("=" * 50)
    print("Fetching WordPress Pages")
    print("=" * 50)

    pages = get_all_pages()

    print(
        f"Total pages found: {len(pages)}"
    )

    cs_pages = filter_gate_cs_pages(
        pages
    )

    print(
        f"GATE CS Pages: {len(cs_pages)}"
    )

    all_questions = []

    for idx, page in enumerate(cs_pages):

        title = page["title"]["rendered"]
        url = page["link"]

        print(
            f"\n[{idx + 1}/{len(cs_pages)}] Processing: {title}"
        )

        print(f"URL: {url}")

        questions = scrape_all_pages(
            url
        )

        print(
            f"Questions extracted: {len(questions)}"
        )

        for q in questions:

            q["source_page"] = title

        all_questions.extend(
            questions
        )

        save_json(
            "gate_cs_questions.json",
            all_questions
        )

        print(
            f"Saved progress: {len(all_questions)} questions so far"
        )

    print(
        f"\nFinal: Saved {len(all_questions)} questions"
    )


if __name__ == "__main__":
    main()