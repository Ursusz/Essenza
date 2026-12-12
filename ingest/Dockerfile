# Build context: the repository root (docker-compose.yml), so the shared ml/ package is reachable.
FROM python:3.12-slim
WORKDIR /app

ENV ESSENZA_DEVICE=cpu \
    ESSENZA_MODEL_CACHE=/opt/model-cache \
    DATASET_DIR=/dataset

RUN pip install --no-cache-dir torch torchvision --index-url https://download.pytorch.org/whl/cpu
COPY ingest/requirements.txt .
RUN pip install --no-cache-dir -r requirements.txt
COPY ml /tmp/ml
RUN pip install --no-cache-dir /tmp/ml && rm -rf /tmp/ml

COPY ingest/ingest ./ingest
ENTRYPOINT ["python", "-m", "ingest"]
