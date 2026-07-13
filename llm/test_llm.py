from explanation_generator import get_explanation
import pandas as pd

data = pd.read_csv(
    r"D:\Projects\PrepWise_Data_Collection\clustering\gate_pyq_clustered.csv"
)

question_id = 39

response = get_explanation(
    data,
    question_id
)

print("\n" + "=" * 80)
print(f"QUESTION ID: {question_id}")
print("=" * 80)
print(response)