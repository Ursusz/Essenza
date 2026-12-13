import io
from types import SimpleNamespace

import numpy as np
import pytest
import requests
from PIL import UnidentifiedImageError

from app import handler


class FakeS3:

    def __init__(self, data=b"jpeg"):
        self.data = data
        self.keys = []

    def get_object(self, Bucket, Key):
        self.keys.append(Key)
        return {"Body": io.BytesIO(self.data)}


class FakeAnalyzer:

    def __init__(self, body=None, error=None):
        self.body = body or {"qualityIssues": [], "qualityScore": 300.0,
                             "embedding": [0.1] * 1024, "modelVersion": "test-v0"}
        self.error = error

    def analyze(self, data):
        if self.error:
            raise self.error
        return SimpleNamespace(callback_body=lambda: self.body,
                               quality=SimpleNamespace(issues=self.body["qualityIssues"]), box=None)


def s3_event(key):
    return {"Records": [{"s3": {"bucket": {"name": "essenza-images"}, "object": {"key": key}}}]}


@pytest.fixture
def calls(monkeypatch):
    sent = []
    monkeypatch.setattr(handler, "_s3", FakeS3())
    monkeypatch.setattr(handler, "_analyzer", FakeAnalyzer())
    monkeypatch.setattr(handler, "INTERNAL_SECRET", "secret")
    monkeypatch.setattr(handler.time, "sleep", lambda seconds: None)
    responses = []

    def post(url, json, headers, timeout):
        sent.append((url, json, headers))
        status = responses.pop(0) if responses else 204
        if isinstance(status, Exception):
            raise status
        return SimpleNamespace(status_code=status, text="")

    monkeypatch.setattr(handler.requests, "post", post)
    return SimpleNamespace(sent=sent, responses=responses)


def test_upload_is_analysed_and_sent_to_the_internal_callback(calls):
    result = handler.handler(s3_event("uploads/3f2b8c4e-0000-4000-8000-000000000001"), None)

    url, body, headers = calls.sent[0]
    assert url == "http://api:8080/internal/scans/3f2b8c4e-0000-4000-8000-000000000001/analysis"
    assert headers == {"X-Internal-Secret": "secret"}
    assert body["modelVersion"] == "test-v0" and len(body["embedding"]) == 1024
    assert result["processed"][0]["qualityIssues"] == []


def test_keys_outside_uploads_are_ignored(calls):
    handler.handler(s3_event("catalog/611.webp"), None)
    assert calls.sent == []


def test_url_encoded_key_is_decoded(calls):
    handler.handler(s3_event("uploads/abc%2Bdef"), None)
    assert calls.sent[0][0].endswith("/internal/scans/abc+def/analysis")


def test_server_errors_and_network_errors_are_retried(calls):
    calls.responses.extend([503, requests.ConnectionError("down"), 204])
    handler.handler(s3_event("uploads/id-1"), None)
    assert len(calls.sent) == 3


def test_client_errors_are_not_retried(calls):
    calls.responses.append(400)
    handler.handler(s3_event("uploads/id-1"), None)
    assert len(calls.sent) == 1


def test_gives_up_after_three_attempts(calls):
    calls.responses.extend([500, 500, 500])
    with pytest.raises(RuntimeError):
        handler.handler(s3_event("uploads/id-1"), None)


def test_unreadable_image_sends_nothing(calls, monkeypatch):
    monkeypatch.setattr(handler, "_analyzer", FakeAnalyzer(error=UnidentifiedImageError("not an image")))
    result = handler.handler(s3_event("uploads/id-1"), None)
    assert calls.sent == []
    assert result["processed"][0]["status"] == "UNREADABLE"


def test_warmup_loads_the_models_without_a_scan(calls):
    assert handler.handler({"warmup": True}, None) == {"warm": True}
    assert calls.sent == []


def test_callback_body_of_a_real_analysis_matches_the_api_contract():
    from essenza_ml.analysis import ScanAnalysis
    from essenza_ml.quality import QualityVerdict

    good = ScanAnalysis(QualityVerdict([], 312.456, 120), None, None, np.zeros(1024, np.float32), "v0")
    assert good.callback_body() == {"qualityIssues": [], "qualityScore": 312.46,
                                    "embedding": [0.0] * 1024, "modelVersion": "v0"}
    rejected = ScanAnalysis(QualityVerdict(["BLURRY"], 42.7, 120), None, None, None, "v0")
    assert rejected.callback_body() == {"qualityIssues": ["BLURRY"], "qualityScore": 42.7}
