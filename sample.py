import pandas as pd

data = pd.read_csv(r"D:\Projects\PrepWise_Data_Collection\clustering\gate_pyq_clustered.csv")

print((data["cluster_id"] == -1).sum())