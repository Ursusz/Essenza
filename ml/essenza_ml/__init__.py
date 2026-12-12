"""Image code shared by scan-processor and ingest (design report, 3.2).

Both sides must turn an image into an embedding with exactly the same code and model,
otherwise the cosine similarities between a scan and the catalog mean nothing.
"""
