import pandas as pd
import numpy as np
from sentence_transformers import SentenceTransformer

data = pd.read_csv(r"D:\Projects\PrepWise_Data_Collection\cleaning\gate_pyq_cleaned.csv")

model = SentenceTransformer("all-miniLM-L6-v2")
embeddings = model.encode(data["question"].tolist(), show_progress_bar=True)

print(embeddings.shape)

np.save(r"D:\Projects\PrepWise_Data_Collection\embeddings\question_embeddings.npy", embeddings)