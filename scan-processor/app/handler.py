"""Lambda function scan-processor (design report, 3.2 step 2, and 8.1).

Triggered by the S3 ObjectCreated event on uploads/{scanId}: checks the photo's quality,
finds the bottle, computes its embedding and sends the result to the API's internal callback.
The decision (thresholds, candidates, scan status) stays in the API.
"""

from __future__ import annotations

import logging
import os
import time
import urllib.parse

import boto3
import requests
from PIL import UnidentifiedImageError

log = logging.getLogger()
log.setLevel(logging.INFO)

UPLOAD_PREFIX = "uploads/"
API_URL = os.environ.get("API_URL", "http://api:8080").rstrip("/")
INTERNAL_SECRET = os.environ.get("INTERNAL_API_SECRET", "")
SECRET_HEADER = "X-Internal-Secret"  # ApiPaths.INTERNAL_SECRET_HEADER
CALLBACK_ATTEMPTS = 3
CALLBACK_TIMEOUT_SECONDS = 10

_s3 = None
_analyzer = None


def handler(event, context):
    if event.get("warmup"):
        # Called at startup (design report, 8.1) so the first real scan does not pay for loading the model.
        analyzer()
        return {"warm": True}

    results = []
    for record in event.get("Records", []):
        bucket = record["s3"]["bucket"]["name"]
        key = urllib.parse.unquote_plus(record["s3"]["object"]["key"])
        if not key.startswith(UPLOAD_PREFIX):
            log.info("Ignoring %s: not a scan upload", key)
            continue
        results.append(process_upload(bucket, key))
    return {"processed": results}


def process_upload(bucket: str, key: str) -> dict:
    scan_id = key[len(UPLOAD_PREFIX):]
    started = time.monotonic()
    data = s3().get_object(Bucket=bucket, Key=key)["Body"].read()
    try:
        analysis = analyzer().analyze(data)
    except (UnidentifiedImageError, OSError) as error:
        # The API has no quality issue for an unreadable file; its 30 s timeout marks the scan ERROR.
        log.error("Scan %s: cannot read the image: %s", scan_id, error)
        return {"scanId": scan_id, "status": "UNREADABLE"}

    send_result(scan_id, analysis.callback_body())
    log.info("Scan %s: quality %s, bottle %s, %.2f s", scan_id, analysis.quality.issues or "OK",
             analysis.box, time.monotonic() - started)
    return {"scanId": scan_id, "qualityIssues": analysis.quality.issues}


def send_result(scan_id: str, body: dict) -> None:
    """POST /internal/scans/{id}/analysis. The API answers 204 even for a duplicate, so retrying
    after a network error or a 5xx is safe; a 4xx is a bug on our side and is not retried."""
    url = f"{API_URL}/internal/scans/{scan_id}/analysis"
    for attempt in range(1, CALLBACK_ATTEMPTS + 1):
        try:
            response = requests.post(url, json=body, headers={SECRET_HEADER: INTERNAL_SECRET},
                                     timeout=CALLBACK_TIMEOUT_SECONDS)
            if response.status_code < 500:
                if response.status_code >= 400:
                    log.error("Scan %s: callback refused (%d): %s", scan_id, response.status_code, response.text)
                return
            log.warning("Scan %s: callback attempt %d got %d", scan_id, attempt, response.status_code)
        except requests.RequestException as error:
            log.warning("Scan %s: callback attempt %d failed: %s", scan_id, attempt, error)
        if attempt < CALLBACK_ATTEMPTS:
            time.sleep(0.5 * 2 ** (attempt - 1))
    raise RuntimeError(f"Scan {scan_id}: the API did not accept the analysis")


def s3():
    global _s3
    if _s3 is None:
        # Floci injects AWS_ENDPOINT_URL into the function's container. Real Lambda always sets
        # credentials and region; the fallbacks only matter for the emulator, which accepts any value.
        options = {"region_name": os.environ.get("AWS_REGION", "eu-central-1")}
        if "AWS_ACCESS_KEY_ID" not in os.environ:
            options.update(aws_access_key_id="test", aws_secret_access_key="test")
        _s3 = boto3.client("s3", endpoint_url=os.environ.get("AWS_ENDPOINT_URL"), **options)
    return _s3


def analyzer():
    """Loaded on first use rather than at import: Floci gives a new runtime only a few seconds to start."""
    global _analyzer
    if _analyzer is None:
        from essenza_ml.analysis import ScanAnalyzer

        started = time.monotonic()
        _analyzer = ScanAnalyzer("cpu")
        log.info("Models loaded in %.1f s", time.monotonic() - started)
    return _analyzer
