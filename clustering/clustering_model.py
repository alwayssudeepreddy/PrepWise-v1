import pandas as pd
import numpy as np

from sklearn.cluster import KMeans

data = pd.read_csv(r"D:\Projects\PrepWise_Data_Collection\cleaning\gate_pyq_cleaned.csv")
embeddings = np.load(r"D:\Projects\PrepWise_Data_Collection\embeddings\question_embeddings.npy")

data["cluster_id"] = -1
data["priority"] = -1

topic_counts = data["topic"].value_counts()
for topic, count in topic_counts.items():
    if count < 30:
        continue

    print(f"\nProcessing: {topic} ({count} questions)")

    topic_df = data[data["topic"] == topic]
    indices = topic_df.index.tolist()
    topic_embeddings = embeddings[indices]


    ## cluster count
    n_clusters = min(7, max(2, count//2))

    print(f"Clusters: {n_clusters}")

    kmeans = KMeans(n_clusters=n_clusters, random_state=42, n_init=10)
    labels = kmeans.fit_predict(topic_embeddings)

    ## saving cluster ids
    data.loc[indices, "cluster_id"] = labels

    cluster_sizes = (pd.Series(labels).value_counts().sort_values(ascending=False))

    priority_map = {}

    for priority, cluster_id in enumerate(
        cluster_sizes.index,
        start=1
    ):
        priority_map[cluster_id] = priority
    
    priorities = [priority_map[label] for label in labels]

    data.loc[indices, "priority"] = priorities


data.to_csv(r"D:\Projects\PrepWise_Data_Collection\clustering\gate_pyq_clustered.csv", index=False)

print()
print("Healthy")