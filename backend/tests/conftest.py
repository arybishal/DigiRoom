import base64
import io
import os
import sys
from pathlib import Path

import httpx
import pytest
from cryptography.fernet import Fernet
from fastapi.testclient import TestClient
from PIL import Image

sys.path.insert(0, str(Path(__file__).resolve().parent.parent))

from app.config import Settings  # noqa: E402
from app.main import create_app  # noqa: E402


def png_bytes(color=(200, 30, 30), size=(64, 96)) -> bytes:
    buf = io.BytesIO()
    Image.new("RGB", size, color).save(buf, format="PNG")
    return buf.getvalue()


RESULT_PNG = png_bytes((30, 160, 60))


def provider_handler(request: httpx.Request) -> httpx.Response:
    host, path = request.url.host, request.url.path
    auth = request.headers.get("authorization", "") + request.headers.get("x-goog-api-key", "")
    if "bad-key" in auth:
        return httpx.Response(401, json={"error": {"message": "invalid key"}})
    if host == "api.fashn.ai":
        if path == "/v1/run":
            body = request.read()
            assert b"model_name" in body
            return httpx.Response(200, json={"id": "pred-1"})
        if path == "/v1/status/pred-1":
            return httpx.Response(200, json={"status": "completed",
                                             "output": ["https://cdn.example/result.png"]})
    if host == "cdn.example":
        return httpx.Response(200, content=RESULT_PNG, headers={"content-type": "image/png"})
    if host == "generativelanguage.googleapis.com":
        if request.method == "GET":
            return httpx.Response(200, json={"models": []})
        return httpx.Response(200, json={"candidates": [{"content": {"parts": [
            {"inlineData": {"mimeType": "image/png",
                            "data": base64.b64encode(RESULT_PNG).decode()}}]}}],
            "usageMetadata": {"totalTokenCount": 100}})
    if host == "api.openai.com":
        if path == "/v1/models":
            return httpx.Response(200, json={"data": []})
        if path == "/v1/images/edits":
            return httpx.Response(200, json={"data": [
                {"b64_json": base64.b64encode(RESULT_PNG).decode()}],
                "usage": {"total_tokens": 500}})
    if host == "api.replicate.com":
        if path == "/v1/account":
            return httpx.Response(200, json={"username": "tester"})
        if path.endswith("/predictions"):
            return httpx.Response(201, json={"id": "rep-1", "status": "starting"})
        if path == "/v1/predictions/rep-1":
            return httpx.Response(200, json={"status": "succeeded",
                                             "output": "https://cdn.example/result.png"})
    return httpx.Response(404, json={"error": {"message": f"unmocked {host}{path}"}})


@pytest.fixture()
def app(tmp_path):
    settings = Settings(
        database_url=f"sqlite:///{tmp_path}/test.db",
        jwt_secret="test-secret",
        credential_master_key=Fernet.generate_key().decode(),
        storage_dir=tmp_path / "storage",
        s3_bucket=None, s3_endpoint_url=None, s3_region=None,
        worker_enabled=False, worker_poll_seconds=0.05,
        job_timeout_seconds=30, provider_poll_seconds=0.01,
        media_token_ttl_seconds=3600, max_upload_bytes=30 * 1024 * 1024,
        rate_limit_per_minute=100000, replicate_tryon_enabled=False,
        public_base_url="",
    )
    return create_app(settings, provider_transport=httpx.MockTransport(provider_handler))


@pytest.fixture()
def client(app):
    with TestClient(app) as c:
        yield c


def register(client, email="a@example.com"):
    resp = client.post("/v1/auth/register", json={
        "email": email, "password": "password123", "display_name": "Tester"})
    assert resp.status_code == 201, resp.text
    data = resp.json()
    return {"Authorization": f"Bearer {data['access_token']}"}, data


@pytest.fixture()
def auth(client):
    headers, _ = register(client)
    return headers


def make_model_and_product(client, headers):
    model = client.post("/v1/models", headers=headers, json={
        "name": "Aarushi", "description": "", "gender": "female",
        "consent_confirmed": True}).json()
    resp = client.post(f"/v1/models/{model['id']}/images", headers=headers,
                       files={"file": ("model.png", png_bytes(), "image/png")},
                       data={"kind": "full_body"})
    assert resp.status_code == 201, resp.text
    product = client.post("/v1/products", headers=headers, json={
        "name": "Linen shirt", "description": "", "category": "shirt", "color": "white"}).json()
    resp = client.post(f"/v1/products/{product['id']}/images", headers=headers,
                       files={"file": ("shirt.png", png_bytes((20, 20, 200)), "image/png")},
                       data={"kind": "front"})
    assert resp.status_code == 201, resp.text
    return model, product
