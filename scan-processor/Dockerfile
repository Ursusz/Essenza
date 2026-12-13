# Build context: the repository root (docker-compose.yml), so the shared ml/ package is reachable.
FROM public.ecr.aws/lambda/python:3.12

ENV ESSENZA_DEVICE=cpu \
    ESSENZA_MODEL_CACHE=/opt/model-cache

RUN pip install --no-cache-dir torch torchvision --index-url https://download.pytorch.org/whl/cpu
COPY scan-processor/requirements.txt ${LAMBDA_TASK_ROOT}/
RUN pip install --no-cache-dir -r ${LAMBDA_TASK_ROOT}/requirements.txt
COPY ml /tmp/ml
RUN pip install --no-cache-dir /tmp/ml && rm -rf /tmp/ml

# The weights are baked into the image: Floci starts the function's container itself,
# without the compose volumes, and the function must not download anything at scan time.
RUN python -c "from essenza_ml.analysis import ScanAnalyzer; ScanAnalyzer('cpu')"
ENV HF_HUB_OFFLINE=1

COPY scan-processor/app ${LAMBDA_TASK_ROOT}/app

CMD ["app.handler.handler"]
