import pandas as pd
import ast

## Loading dataset
data = pd.read_csv(r"D:\Projects\PrepWise_Data_Collection\gate_pyq.csv")


## Removing explanation and source page features
data.drop(columns=['explanation', 'source_page'], inplace=True)
print(data.columns)


# Convert string representations back to Python objects
data["topics"] = data["topics"].apply(ast.literal_eval)
data["options"] = data["options"].apply(ast.literal_eval)


## Removing null values
print(data.isnull().sum()) ## 467
print()
data.dropna(how="any", inplace=True)
print(data.isnull().sum())


## Seperating topics column into subject and topic
data["subject"] = data["topics"].apply(lambda x: x[0] if len(x) > 0 else None)
data["topic"] = data["topics"].apply(lambda x: x[1] if len(x) > 1 else None)

data.drop(columns='topics', inplace=True)
print(data.columns)

# Clean marks column
data["marks"] = (data["marks"].str.extract(r"(\d+)").astype(int))


## Creating unique id
data.insert(0, "question_id", range(1, len(data)+1))

print(data.head())
print(f"Shape: {data.shape}")

data.to_csv(
    r"D:\Projects\PrepWise_Data_Collection\gate_pyq_cleaned.csv",
    index=False
)