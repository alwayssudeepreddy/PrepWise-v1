from dotenv import load_dotenv
import pandas as pd
from langchain_groq import ChatGroq
import traceback

data = pd.read_csv(r"D:\Projects\PrepWise_Data_Collection\clustering\gate_pyq_clustered.csv")

if "explanation" not in data.columns:
    data["explanation"] = ""
    
data.to_csv(
        r"D:\Projects\PrepWise_Data_Collection\clustering\gate_pyq_clustered.csv",
        index=False
    )

data["explanation"] = data["explanation"].fillna("").astype(str)

print(data["explanation"].dtype)

load_dotenv()
llm = ChatGroq(
    model="llama-3.3-70b-versatile",
    temperature=0
    )

def get_explanation(data, question_id):
    rows = data[data["question_id"] == question_id]

    if rows.empty:
        return "Question not found"
    
    row_index = rows.index[0]
    row = rows.iloc[0]

    explanation = row["explanation"]

    if (pd.notna(explanation) and str(explanation).strip()):
        return explanation
    
    question = row["question"]
    answer = row["answer"]

    options = ""

    if "options" in data.columns:
        options = row["options"]

    prompt = f"""
Question:
{question}

Options:
{options}

Correct Answer:
{answer}

You are a GATE exam mentor.

Explain the solution step-by-step.

Rules:

1. Explain why the correct answer is correct.
2. Show the actual reasoning process.
3. Use simple English.
4. Do not greet the user.
5. Do not add unnecessary introductions.
6. If calculations are required, show them clearly.
7. If it is a conceptual question, explain the concept first and then solve it.
8. Keep the explanation concise but complete.
"""
    try:
        response = llm.invoke(prompt)
        gen_response = response.content
        
        print(type(gen_response))
        print(type(data.at[row_index, "explanation"]))
        
        data.loc[row_index, "explanation"] = str(gen_response)

        data.to_csv(r"D:\Projects\PrepWise_Data_Collection\clustering\gate_pyq_clustered.csv", index=False)

        return gen_response

    except Exception as e:
        traceback.print_exc()
    