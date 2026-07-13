import numpy as np
import pandas as pd
from sklearn.metrics.pairwise import cosine_similarity

embeddings = np.load(r"D:\Projects\PrepWise_Data_Collection\embeddings\question_embeddings.npy")
data = pd.read_csv(r"D:\Projects\PrepWise_Data_Collection\cleaning\gate_pyq_cleaned.csv")

query = embeddings[0]
scores = cosine_similarity([query], embeddings)[0]

top_indices = scores.argsort()[-6:][::-1]

for idx in top_indices:
    print()
    print(scores[idx])
    print(data.iloc[idx]["topic"])
    print(data.iloc[idx]["question"][:200])