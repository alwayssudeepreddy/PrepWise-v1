import json
import pandas as pd

data = pd.read_json(r"D:\Projects\PrepWise_Data_Collection\web_scraping\gate_cs_questions.json")

topic_counts = data["topics"].str[1].explode().value_counts().reset_index()
chapters_counts = data["topics"].str[0].explode().value_counts().reset_index()

data.to_csv(
    r"D:\Projects\PrepWise_Data_Collection\gate_pyq.csv",
    index=False,
    encoding="utf-8"
)

chapters_counts.columns = ["Chapter", "Count"]
chapters_counts.to_csv(
    r"D:\Projects\PrepWise_Data_Collection\chapters_count.csv",
    index=False,
)

topic_counts.columns = ["Topic", "Count"]
topic_counts.to_csv(
    r"D:\Projects\PrepWise_Data_Collection\topics_count.csv",
    index=False,
)

print(topic_counts.describe())