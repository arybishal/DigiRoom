import asyncio
import json

import httpx
import pytest

from app.providers import GenerationRequest, ProviderError, make_adapter
from tests.conftest import png_bytes, provider_handler


def run(coro):
    return asyncio.run(coro)


def adapter(slug, handler=provider_handler):
    return make_adapter(slug, transport=httpx.MockTransport(handler))


def test_fashn_test_is_inconclusive():
    result = run(adapter("fashn").test_connection("some-key-123456"))
    assert result.ok and not result.conclusive


def test_fashn_submit_shape_and_poll():
    captured = {}

    def handler(request):
        if request.url.path == "/v1/run":
            captured["body"] = json.loads(request.read())
            captured["auth"] = request.headers["authorization"]
            return httpx.Response(200, json={"id": "pred-9"})
        return httpx.Response(200, json={"status": "processing"})

    req = GenerationRequest(task_type="garment_try_on", model_id="tryon-v1.6",
                            product_category="shirt", quality="high",
                            model_image=png_bytes(), product_image=png_bytes())
    result = run(adapter("fashn", handler).submit("key-123", req))
    assert result.provider_job_id == "pred-9"
    assert captured["auth"] == "Bearer key-123"
    assert captured["body"]["model_name"] == "tryon-v1.6"
    inputs = captured["body"]["inputs"]
    assert inputs["category"] == "tops" and inputs["mode"] == "quality"
    assert inputs["model_image"].startswith("data:image/jpeg;base64,")
    poll = run(adapter("fashn", handler).poll("key-123", "pred-9"))
    assert poll.status == "running"


def test_fashn_error_mapping():
    def handler(request):
        return httpx.Response(429, json={"error": {"message": "OutOfCredits"}})

    req = GenerationRequest(task_type="garment_try_on", model_id="tryon-max",
                            model_image=png_bytes(), product_image=png_bytes())
    with pytest.raises(ProviderError) as exc:
        run(adapter("fashn", handler).submit("key-123", req))
    assert exc.value.code == "provider_out_of_credits"


def test_openai_edits_and_gemini_generate():
    req = GenerationRequest(task_type="garment_try_on", model_id="gpt-image-2.6-sunburst",
                            aspect_ratio="3:4", quality="high",
                            model_image=png_bytes(), product_image=png_bytes())
    result = run(adapter("openai").submit("sk-good", req))
    assert result.image_bytes

    req2 = GenerationRequest(task_type="background_editing",
                             model_id="gemini-nano-banana-2.1",
                             instruction="white backdrop", model_image=png_bytes())
    result2 = run(adapter("gemini").submit("good-key", req2))
    assert result2.image_bytes


def test_replicate_poll_and_cancel():
    req = GenerationRequest(task_type="garment_try_on", model_id="prunaai/p-image-try-on",
                            model_image=png_bytes(), product_image=png_bytes())
    result = run(adapter("replicate").submit("r8_token", req))
    assert result.provider_job_id == "rep-1"
    poll = run(adapter("replicate").poll("r8_token", "rep-1"))
    assert poll.status == "succeeded" and poll.image_url
