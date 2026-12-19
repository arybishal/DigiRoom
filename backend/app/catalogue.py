"""Provider/model catalogue, built from docs/AI_PROVIDER_RESEARCH.md
(official sources, accessed 2026-12-19). Lifecycle labels are honest:
FASHN tryon-max is Preview, tryon-v1.6 Stable-but-legacy; Gemini/OpenAI are
general image editing (try-on via editing is experimental, no preservation
guarantee); Replicate p-image-try-on licence is unverified and the model is
disabled until an operator confirms commercial terms
(REPLICATE_TRYON_ENABLED=true). IDM-VTON is excluded entirely
(non-commercial CC BY-NC-SA licence).
"""
from __future__ import annotations

TASK_TYPES = [
    "garment_try_on",
    "product_to_model",
    "model_editing",
    "object_editing",
    "image_enhancement",
    "background_editing",
]

PRODUCT_CATEGORIES = [
    "tshirt", "shirt", "jacket", "sweater", "hoodie", "trousers", "jeans",
    "shorts", "skirt", "dress", "suit", "shoes", "bag", "accessory",
    "jewelry", "other",
]

# FASHN tryon-v1.6 category mapping (tops|bottoms|one-pieces|auto).
FASHN_V16_CATEGORY = {
    "tshirt": "tops", "shirt": "tops", "jacket": "tops", "sweater": "tops",
    "hoodie": "tops", "trousers": "bottoms", "jeans": "bottoms",
    "shorts": "bottoms", "skirt": "bottoms", "dress": "one-pieces",
    "suit": "one-pieces",
}
# Categories tryon-v1.6 cannot do (wearables need tryon-max).
FASHN_V16_UNSUPPORTED = {"shoes", "bag", "accessory", "jewelry", "other"}

_EDITING_TASKS = ["model_editing", "object_editing", "image_enhancement", "background_editing", "garment_try_on", "product_to_model"]

PROVIDERS: dict[str, dict] = {
    "fashn": {
        "name": "FASHN AI",
        "description": "Dedicated virtual try-on. tryon-max (Preview) covers clothing plus shoes/hats/jewelry/bags; tryon-v1.6 (Stable, legacy) covers tops/bottoms/one-pieces at 864x1296.",
        "models": [
            {"model_id": "tryon-max", "display_name": "Try-On Max (Preview)",
             "task_types": ["garment_try_on", "product_to_model", "object_editing"],
             "lifecycle": "preview", "enabled": True},
            {"model_id": "tryon-v1.6", "display_name": "Virtual Try-On v1.6 (Stable, legacy)",
             "task_types": ["garment_try_on"],
             "lifecycle": "stable_legacy", "enabled": True},
        ],
    },
    "gemini": {
        "name": "Google Gemini",
        "description": "General multi-reference image editing (Nano Banana). Not a dedicated try-on API: identity/garment preservation is not guaranteed. Paid-tier project required for current image models; unpaid-tier content may be used to improve Google products.",
        "models": [
            {"model_id": "gemini-nano-banana-2.1", "display_name": "Nano Banana 2.1",
             "task_types": _EDITING_TASKS, "lifecycle": "current", "enabled": True},
            {"model_id": "gemini-nano-banana-3", "display_name": "Nano Banana 3",
             "task_types": _EDITING_TASKS, "lifecycle": "current", "enabled": True},
            {"model_id": "gemini-3-pro-image", "display_name": "Gemini 3 Pro Image",
             "task_types": _EDITING_TASKS, "lifecycle": "current", "enabled": True},
            {"model_id": "gemini-3.1-flash-image", "display_name": "Gemini 3.1 Flash Image",
             "task_types": _EDITING_TASKS, "lifecycle": "current", "enabled": True},
            {"model_id": "gemini-2.5-flash-image", "display_name": "Gemini 2.5 Flash Image (deprecated, shutdown 2027-03-15)",
             "task_types": _EDITING_TASKS, "lifecycle": "deprecated", "enabled": True},
        ],
    },
    "openai": {
        "name": "OpenAI",
        "description": "GPT Image reference editing. Not a dedicated try-on API: details can change and recurring character/brand consistency may struggle. Token-priced; cost is estimated, exact cost from response usage.",
        "models": [
            {"model_id": "gpt-image-2.6-sunburst", "display_name": "GPT Image 2.6 Sunburst",
             "task_types": _EDITING_TASKS, "lifecycle": "current", "enabled": True},
            {"model_id": "gpt-image-2.6-flare", "display_name": "GPT Image 2.6 Flare",
             "task_types": _EDITING_TASKS, "lifecycle": "current", "enabled": True},
            {"model_id": "gpt-image-2.5-sunburst", "display_name": "GPT Image 2.5 Sunburst",
             "task_types": _EDITING_TASKS, "lifecycle": "supported", "enabled": True},
            {"model_id": "gpt-image-2.5-flare", "display_name": "GPT Image 2.5 Flare",
             "task_types": _EDITING_TASKS, "lifecycle": "supported", "enabled": True},
        ],
    },
    "replicate": {
        "name": "Replicate",
        "description": "Third-party hosted models, vetted per model. prunaai/p-image-try-on licence is unverified, so it is disabled by default. IDM-VTON is excluded (non-commercial licence). API outputs are removed after ~1 hour; results are downloaded immediately.",
        "models": [
            {"model_id": "prunaai/p-image-try-on", "display_name": "P-Image Try-On (licence unverified)",
             "task_types": ["garment_try_on"],
             "lifecycle": "licence_unverified", "enabled": False},
        ],
    },
}

DEFAULT_MODEL = {
    "fashn": "tryon-max",
    "gemini": "gemini-nano-banana-2.1",
    "openai": "gpt-image-2.6-sunburst",
    "replicate": "prunaai/p-image-try-on",
}


def get_model(slug: str, model_id: str) -> dict | None:
    for model in PROVIDERS.get(slug, {}).get("models", []):
        if model["model_id"] == model_id:
            return model
    return None


def model_enabled(slug: str, model: dict, settings) -> bool:
    if slug == "replicate" and model["model_id"] == "prunaai/p-image-try-on":
        return bool(settings.replicate_tryon_enabled)
    return bool(model.get("enabled", True))


def estimate_cost_usd(slug: str, model_id: str, quality: str) -> float | None:
    """Pre-generation estimate from researched pricing. Always labelled an
    estimate (cost_is_estimate=true); FASHN credit pricing is the closest
    to exact, Gemini/OpenAI are token-priced approximations."""
    q = (quality or "standard").lower()
    if slug == "fashn":
        if model_id == "tryon-v1.6":
            return 0.075  # 1 credit
        # tryon-max credits by mode x resolution; quality maps mode+resolution
        credits = {"fast": 1, "standard": 1, "balanced": 1, "high": 2, "quality": 3, "ultra": 3}.get(q, 1)
        return round(credits * 0.075, 4)
    if slug == "gemini":
        table = {
            "gemini-nano-banana-3": 0.0504, "gemini-nano-banana-2.1": 0.0504,
            "gemini-3.1-flash-image": 0.067, "gemini-3-pro-image": 0.134,
            "gemini-2.5-flash-image": 0.039,
        }
        return table.get(model_id, 0.05)
    if slug == "openai":
        return 0.04  # range-only estimate; exact from usage tokens
    if slug == "replicate":
        return 0.015  # first garment; +$0.008 per additional
    return None
