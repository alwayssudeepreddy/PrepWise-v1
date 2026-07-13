import pandas as pd
import numpy as np

from sklearn.cluster import KMeans

data = pd.read_csv(r"D:\Projects\PrepWise_Data_Collection\cleaning\gate_pyq_cleaned.csv")
embeddings = np.load(r"D:\Projects\PrepWise_Data_Collection\embeddings\question_embeddings.npy")

## extracting only 1 topic
topic_name = "Numerical Ability"
topic_df = data[data["topic"] == topic_name].copy()
print(len(topic_df))


indices = topic_df.index.to_list()
topic_embeddings = embeddings[indices]
print(topic_embeddings.shape)


## Model
kmeans = KMeans(n_clusters=7, random_state=42)

labels = kmeans.fit_predict(topic_embeddings)
topic_df['cluster'] = labels

print(topic_df['cluster'].value_counts())

## testing with sample questions of each cluster

for cluster_id in sorted(topic_df["cluster"].unique()):

    print("\n" + "=" * 10)
    print(f"CLUSTER {cluster_id}")
    print("=" * 10)

    sample_questions = topic_df[
        topic_df["cluster"] == cluster_id
    ].head(5)

    for i, row in sample_questions.iterrows():

        print(f"\nQuestion ID: {row['question_id']}")
        print(row["question"][:600])