# Marketing Automation Architecture — DigitalRoom

**Product:** DigitalRoom — AI Digital Marketing Operating System (Product Blueprint V2)
**Date:** 2026-12-19 · **Status:** Step 1 V2, documentation only
**Related:** [Publishing & Scheduling](PUBLISHING_AND_SCHEDULING.md) · [AI Engine](AI_ENGINE_ARCHITECTURE.md) · [Content Engine](CONTENT_ENGINE_ARCHITECTURE.md) · [Integration Architecture](INTEGRATION_ARCHITECTURE.md) · [Database Design](DATABASE_DESIGN.md) · [Security & Privacy](SECURITY_AND_PRIVACY.md)

> **CONFIRMED** = user-approved decision · **PROPOSED** = recommendation awaiting approval. Automation ships in Step 5 (Web, Automation and Production); its data model and permission policy are fixed now so earlier steps do not paint it into a corner.

---

## 1. Purpose and non-negotiable rule

Automation Studio (Module 14) lets users chain DigitalRoom capabilities into workflows — generate, review, publish, measure — triggered manually, on schedule, or by events.

**CONFIRMED, non-negotiable:** automation never performs a publishing action without valid user authorization **and** a configured workflow policy that explicitly permits it for that destination. The default for every workflow is approval-required; automatic publishing is opt-in per workflow + per destination, revocable at any time, and every automatic publish is audit-logged with the policy version that authorised it.

## 2. Workflow model

A workflow is a versioned directed graph of steps:

- **Triggers:** manual run; scheduled (cron-like, IANA timezone stored, UTC execution); event (new product created, new asset uploaded, campaign start, content approved, external metric threshold — **PROPOSED** catalogue); webhook-in (**PROPOSED**, signed, Step 5+).
- **Conditions:** brand/campaign match, content type, asset present, approval state, time window, quota/cost budget remaining, previous-step outcome.
- **Actions:** generate content (Content Engine), generate/edit image or try-on (AI Engine), create caption variants, create calendar entries, request approval, publish/schedule to WordPress/social (via Publishing Engine only — automation never calls platform APIs directly), send notification, create UTM tracking link, record analytics snapshot, wait/delay.
- **Delays:** fixed duration or until a date/time; delays are durable (survive restarts), stored as scheduled wake-ups, not sleeping threads.
- **Approval steps:** pause execution, notify approvers, resume on approve / branch or stop on reject; approval records who/when/which content version.
- **Error handling per step:** retry with backoff (transient only), skip, branch to fallback, or halt + notify — configured per step, default halt + notify for publishing steps.

### Example (CONFIRMED illustrative workflow)

```
New Product created
  → Generate Description        (Content Engine + Writing Rules)
  → Generate Product Image      (Image Studio / Fashion Studio)
  → Create Captions             (per connected platform)
  → Request Approval            (human gate)
  → Publish / Schedule          (Publishing Engine, policy-checked)
  → Record Results              (analytics snapshot + execution log)
```

## 3. Execution engine

**PROPOSED** design, reusing platform primitives rather than a separate system:

- Workflows compile to versioned definitions; executions pin the workflow version they started with (editing a workflow never mutates a running execution).
- Each step execution is a durable job (same job infrastructure as AI/publishing jobs): state `pending → running → succeeded | failed | skipped | waiting_approval | waiting_delay | cancelled`, with inputs/outputs recorded (references, not copies, for assets/documents).
- Idempotency: step executions carry idempotency keys; re-delivered triggers (double event, retry after crash) cannot double-generate or double-publish. Publishing steps inherit Publishing Engine dedupe (see [Publishing & Scheduling](PUBLISHING_AND_SCHEDULING.md)).
- Concurrency limits per workspace and per workflow; cost guardrails: a workflow run has a configurable AI-cost ceiling (BYOK spend protection) — exceeding it pauses for approval rather than continuing to spend the user's provider credits.
- Execution logs: full timeline per run (trigger, each step, durations, errors with taxonomy codes, approvals, published post IDs), retained per workspace retention policy, exportable.

## 4. Permission policy

- Creating/editing workflows: workspace role permission; enabling **automatic publishing** additionally requires workspace-admin (or brand-admin for brand-scoped workflows) (**PROPOSED** role split).
- A workflow can only act on brands/destinations its creator could access at run time — permissions are re-checked at execution, so revoking a user's brand access or disconnecting an account stops future runs from using it (run fails safe with a clear log entry, never falls back to another account).
- Approval steps cannot be bypassed by editing the workflow mid-run (version pinning) or by API callers without approval permission.
- All automation actions are attributed: audit log shows `actor = workflow:{id} v{version}` plus the human who authorised the policy.

## 5. Templates

**PROPOSED** starter templates (editable copies, approval-required by default): New Product Launch (example above), Weekly Blog Pipeline (research → outline → draft → approval → WordPress schedule → social captions), Campaign Content Pack, Evergreen Repost (with duplicate-content guardrails per platform policy). Templates never ship with automatic publishing pre-enabled.

## 6. Failure and recovery

- Step failure notifications with deep link to the execution log and the failed step's inputs.
- Resume-from-step after fixing the cause (e.g. reconnecting an expired social token); completed steps are not re-run, publishing steps re-check dedupe before any re-attempt.
- Dead-letter handling: executions that cannot progress (missing asset, revoked permission, deleted brand) terminate as `failed` with reason — never silently dropped, never looping.

## 7. Open questions

- Visual builder depth on Android vs Web-first builder with Android monitoring/approval — **PROPOSED** Web builder, Android run/approve/monitor.
- External webhook triggers and third-party actions (Zapier-style) — out of V2 initial scope; internal actions only.
- Metric-threshold triggers depend on analytics freshness per platform (see [Social Media Integrations](SOCIAL_MEDIA_INTEGRATIONS.md)); scope after Step 4 analytics lands.
