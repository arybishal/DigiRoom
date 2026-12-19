import asyncio

from sqlalchemy import select

from app.models import ProviderCredential
from tests.conftest import make_model_and_product, png_bytes, register


def test_register_login_refresh_me(client):
    headers, data = register(client)
    assert client.get("/v1/me", headers=headers).json()["email"] == "a@example.com"
    login = client.post("/v1/auth/login", json={"email": "a@example.com", "password": "password123"})
    assert login.status_code == 200
    bad = client.post("/v1/auth/login", json={"email": "a@example.com", "password": "wrong-password"})
    assert bad.status_code == 401
    assert bad.json()["error"]["code"] == "invalid_credentials"
    refreshed = client.post("/v1/auth/refresh", json={"refresh_token": data["refresh_token"]})
    assert refreshed.status_code == 200
    # Rotation: the old refresh token cannot be reused.
    reuse = client.post("/v1/auth/refresh", json={"refresh_token": data["refresh_token"]})
    assert reuse.status_code == 401
    assert client.get("/v1/me").status_code == 401


def test_user_isolation(client, auth):
    model, product = make_model_and_product(client, auth)
    other_headers, _ = register(client, "b@example.com")
    assert client.get(f"/v1/models/{model['id']}", headers=other_headers).status_code == 404
    assert client.get(f"/v1/products/{product['id']}", headers=other_headers).status_code == 404
    assert client.get("/v1/models", headers=other_headers).json() == []
    assert client.delete(f"/v1/models/{model['id']}", headers=other_headers).status_code == 404


def test_upload_validation_and_media_token(client, auth):
    model = client.post("/v1/models", headers=auth, json={
        "name": "M", "consent_confirmed": True}).json()
    bad = client.post(f"/v1/models/{model['id']}/images", headers=auth,
                      files={"file": ("x.png", b"not an image", "image/png")},
                      data={"kind": "full_body"})
    assert bad.status_code == 422
    assert bad.json()["error"]["code"] == "invalid_image"
    ok = client.post(f"/v1/models/{model['id']}/images", headers=auth,
                     files={"file": ("m.png", png_bytes(), "image/png")},
                     data={"kind": "full_body"})
    assert ok.status_code == 201
    url = ok.json()["image_url"]
    fetched = client.get(url)
    assert fetched.status_code == 200
    assert fetched.headers["content-type"] == "image/png"
    tampered = url.split("?")[0] + "?token=9999999999.deadbeef"
    assert client.get(tampered).status_code == 403


def test_credential_encryption_and_provider_flow(client, auth, app):
    # FASHN: no verified probe -> saved unverified, never returned.
    resp = client.post("/v1/providers/fashn/credentials", headers=auth,
                       json={"api_key": "fashn-secret-key-1234"})
    assert resp.status_code == 200, resp.text
    body = resp.json()
    assert body["connected"] is True and body["status"] == "unverified"
    assert body["key_last4"] == "1234"
    assert "fashn-secret-key-1234" not in resp.text
    with app.state.session_factory() as db:
        cred = db.scalar(select(ProviderCredential).where(
            ProviderCredential.provider_slug == "fashn"))
        assert "fashn-secret-key-1234" not in cred.ciphertext
        assert cred.fingerprint and cred.key_last4 == "1234"
    # Gemini/OpenAI: bad key rejected, good key verified.
    bad = client.post("/v1/providers/gemini/credentials", headers=auth,
                      json={"api_key": "bad-key-999"})
    assert bad.status_code == 422
    good = client.post("/v1/providers/openai/credentials", headers=auth,
                       json={"api_key": "sk-good-key-5678"})
    assert good.json()["status"] == "verified"
    providers = client.get("/v1/providers", headers=auth).json()
    assert {p["slug"] for p in providers} == {"fashn", "gemini", "openai", "replicate"}
    replicate = next(p for p in providers if p["slug"] == "replicate")
    assert replicate["models"][0]["lifecycle"] == "licence_unverified"
    assert replicate["models"][0]["enabled"] is False


def test_job_requires_credential(client, auth):
    model, product = make_model_and_product(client, auth)
    resp = client.post("/v1/generation-jobs", headers=auth, json={
        "task_type": "garment_try_on", "human_model_id": model["id"],
        "product_id": product["id"], "provider_slug": "fashn", "model_id": "tryon-max"})
    assert resp.status_code == 422
    assert resp.json()["error"]["code"] == "provider_not_connected"


def test_fashn_job_lifecycle(client, auth, app):
    model, product = make_model_and_product(client, auth)
    client.post("/v1/providers/fashn/credentials", headers=auth,
                json={"api_key": "fashn-secret-key-1234"})
    resp = client.post("/v1/generation-jobs", headers=auth, json={
        "task_type": "garment_try_on", "human_model_id": model["id"],
        "product_id": product["id"], "provider_slug": "fashn", "model_id": "tryon-max",
        "instruction": "tuck in shirt", "quality": "high", "aspect_ratio": "3:4"})
    assert resp.status_code == 201, resp.text
    job = resp.json()
    assert job["status"] == "queued" and job["estimated_cost_usd"] == 0.15
    asyncio.run(app.state.worker.process_job(job["id"]))
    done = client.get(f"/v1/generation-jobs/{job['id']}", headers=auth).json()
    assert done["status"] == "succeeded", done
    assert done["result_image_url"]
    assert client.get(done["result_image_url"]).status_code == 200
    gallery = client.get("/v1/gallery", headers=auth).json()
    assert [g["id"] for g in gallery] == [job["id"]]
    usage = client.get("/v1/usage", headers=auth).json()
    assert usage["totals"]["fashn"]["succeeded"] == 1
    home = client.get("/v1/home", headers=auth).json()
    assert home["stats"] == {"generations": 1, "models": 1, "products": 1}


def test_gemini_sync_job_and_replicate_disabled(client, auth, app):
    model, product = make_model_and_product(client, auth)
    client.post("/v1/providers/gemini/credentials", headers=auth,
                json={"api_key": "gemini-good-key"})
    resp = client.post("/v1/generation-jobs", headers=auth, json={
        "task_type": "background_editing", "human_model_id": model["id"],
        "provider_slug": "gemini", "model_id": "gemini-nano-banana-2.1",
        "instruction": "plain studio backdrop"})
    assert resp.status_code == 201, resp.text
    asyncio.run(app.state.worker.process_job(resp.json()["id"]))
    done = client.get(f"/v1/generation-jobs/{resp.json()['id']}", headers=auth).json()
    assert done["status"] == "succeeded", done

    client.post("/v1/providers/replicate/credentials", headers=auth,
                json={"api_key": "r8_good_token"})
    blocked = client.post("/v1/generation-jobs", headers=auth, json={
        "task_type": "garment_try_on", "human_model_id": model["id"],
        "product_id": product["id"], "provider_slug": "replicate",
        "model_id": "prunaai/p-image-try-on"})
    assert blocked.status_code == 422
    assert blocked.json()["error"]["code"] == "model_disabled"


def test_cancel_queued_and_preferences_and_delete_me(client, auth):
    model, product = make_model_and_product(client, auth)
    client.post("/v1/providers/fashn/credentials", headers=auth,
                json={"api_key": "fashn-secret-key-1234"})
    job = client.post("/v1/generation-jobs", headers=auth, json={
        "task_type": "garment_try_on", "human_model_id": model["id"],
        "product_id": product["id"], "provider_slug": "fashn",
        "model_id": "tryon-v1.6"}).json()
    cancelled = client.post(f"/v1/generation-jobs/{job['id']}/cancel", headers=auth)
    assert cancelled.json()["status"] == "cancelled"
    prefs = client.patch("/v1/settings/preferences", headers=auth, json={
        "default_provider_slug": "fashn", "default_quality": "high",
        "default_aspect_ratio": "4:5"})
    assert prefs.json()["default_quality"] == "high"
    assert client.delete("/v1/me", headers=auth).status_code == 200
    assert client.get("/v1/me", headers=auth).status_code == 401
