"""Upload validation and derivative generation (Pillow).

Validates that bytes really are an image, enforces format allowlist
(JPEG/PNG/WebP), strips EXIF by re-encoding, and produces a thumbnail.
Originals are preserved as uploaded (post-validation bytes are stored
unchanged; the EXIF-stripped re-encode is what providers/clients receive
only if EXIF was present — see process_upload return values).
"""
from __future__ import annotations

import io

from PIL import Image, ImageOps

ALLOWED_FORMATS = {"JPEG": "image/jpeg", "PNG": "image/png", "WEBP": "image/webp"}
EXTENSIONS = {"image/jpeg": "jpg", "image/png": "png", "image/webp": "webp"}
THUMBNAIL_MAX = 512


class ImageValidationError(ValueError):
    pass


def process_upload(data: bytes, max_bytes: int) -> dict:
    """Returns dict(data, content_type, width, height, thumbnail_bytes)."""
    if not data:
        raise ImageValidationError("empty file")
    if len(data) > max_bytes:
        raise ImageValidationError(f"image exceeds {max_bytes // (1024 * 1024)}MB limit")
    try:
        with Image.open(io.BytesIO(data)) as img:
            fmt = img.format
            if fmt not in ALLOWED_FORMATS:
                raise ImageValidationError(f"unsupported image format: {fmt or 'unknown'} (use JPEG, PNG or WebP)")
            img.load()
            oriented = ImageOps.exif_transpose(img)
            width, height = oriented.size
            has_exif = bool(img.getexif())
            # Re-encode without EXIF/metadata; keep PNG/WebP alpha.
            clean = oriented.copy()
            if clean.mode in ("RGBA", "LA", "P") and fmt == "JPEG":
                clean = clean.convert("RGB")
            out = io.BytesIO()
            save_kwargs = {"quality": 92} if fmt in ("JPEG", "WEBP") else {}
            clean.save(out, format=fmt, **save_kwargs)
            stored = out.getvalue() if has_exif else data
            thumb = oriented.copy()
            thumb.thumbnail((THUMBNAIL_MAX, THUMBNAIL_MAX))
            if thumb.mode in ("RGBA", "LA", "P"):
                thumb = thumb.convert("RGB")
            tout = io.BytesIO()
            thumb.save(tout, format="JPEG", quality=82)
            return {
                "data": stored,
                "content_type": ALLOWED_FORMATS[fmt],
                "width": width,
                "height": height,
                "thumbnail_bytes": tout.getvalue(),
            }
    except ImageValidationError:
        raise
    except Exception as exc:
        raise ImageValidationError("file is not a valid image") from exc


def validate_result_image(data: bytes) -> tuple[str, int | None, int | None]:
    """Validate provider output before storing; returns (content_type, w, h)."""
    try:
        with Image.open(io.BytesIO(data)) as img:
            fmt = img.format
            if fmt not in ALLOWED_FORMATS:
                raise ImageValidationError(f"provider returned unsupported format {fmt}")
            return ALLOWED_FORMATS[fmt], img.size[0], img.size[1]
    except ImageValidationError:
        raise
    except Exception as exc:
        raise ImageValidationError("provider returned invalid image data") from exc
