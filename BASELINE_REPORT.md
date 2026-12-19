# Baseline Report — Start of Steps 2–5

**Date:** 2026-12-19
**Project:** AI Virtual Try-On Studio (`D:\Webapp\Design` on user PC; working copy in Muse workspace)

## Existing project structure (before implementation)

```
STEP_1_COMPLETION_REPORT.md
docs/            27 Step 1 documents (7,663 lines)
mockup/index.html  Visual mockup v2 (10 screens, modern minimalist monochrome, Inter)
research/        Provider research notes (official sources)
```

## Existing source code / tests / dependencies

- None. Step 1 was documentation-only by design. No application code, no tests, no dependency manifests existed.
- Git: no repository existed; one was initialised in the working copy at the start of Steps 2–5 so phase commits can be made. Nothing pre-existing was overwritten.

## Development environments available

| Tool | Status |
|---|---|
| Python | 3.12.3 (FastAPI etc. to be installed in backend venv) |
| Node / npm | 24.22.1 / 10.9.4 |
| Java / Android SDK | Not preinstalled — JDK 17 + Android cmdline tools to be downloaded into a toolchains folder |
| Docker / PostgreSQL / Redis | Not available on this machine — backend defaults to SQLite + in-process worker + local object storage for dev; PostgreSQL/Redis/S3 supported via environment configuration, docker-compose provided for the user's machine |
| Git | Available |

## Outstanding Step 1 risks carried into implementation

1. FASHN lifecycle: stable model legacy, Try-On Max Preview, Agent API Experimental.
2. Gemini/OpenAI are general image editing, not dedicated try-on — UI must label honestly.
3. Replicate model licences: IDM-VTON non-commercial (excluded), p-image-try-on licence unverified (disabled by default).
4. No provider API keys available during development — real integration code + connection-test workflow implemented; live generation can only be verified once the user adds their own key (BYOK). Provider calls are tested with mocked HTTP transport in automated tests, never faked in the app.
5. Hosting/auth/monetisation decisions were Proposed in Step 1; implementation follows the documented proposals (backend-owned accounts, JWT + rotating refresh) and records deviations in step reports.
