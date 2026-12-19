# Writing Rules Engine — DigitalRoom

**Product:** DigitalRoom — AI Digital Marketing Operating System (Product Blueprint V2)
**Date:** 2026-12-19 · **Status:** Step 1 V2, documentation only
**Related:** [Content Engine](CONTENT_ENGINE_ARCHITECTURE.md) · [AI Engine](AI_ENGINE_ARCHITECTURE.md) · [Database Design](DATABASE_DESIGN.md) · [Security & Privacy](SECURITY_AND_PRIVACY.md) · [Module Specifications](MODULE_SPECIFICATIONS.md)

> **CONFIRMED** = user-approved decision · **PROPOSED** = recommendation awaiting approval. This engine is a **critical shared platform capability** (Module 03): every text generation in DigitalRoom passes through it.

---

## 1. Purpose

Users define how AI should write for them — tone, structure, formatting, SEO behaviour, banned phrases, language conventions — once, at the right scope, and every generation (article, caption, product description, ad copy) inherits the correct combination automatically. The engine's job is to compile many scoped rules into one coherent instruction context, **surfacing contradictions instead of silently applying them**.

## 2. Rule categories and scopes (CONFIRMED)

| Category | Scope examples |
|---|---|
| Global Rules | DigitalRoom-wide defaults shipped with the product (safety, honesty, no fabricated citations) — not user-editable |
| Workspace Rules | Whole workspace defaults (default language, spelling variant) |
| Brand Rules | Per-brand voice, terminology, banned words, audience |
| Article Rules | Long-form structure, heading style, intro/outro patterns |
| Product Description Rules | Length, benefit-led structure, spec formatting |
| SEO Rules | Keyword placement, meta length, internal-linking behaviour |
| Social Media Rules | Caption style, emoji/hashtag policy |
| Platform-Specific Rules | Per destination (Instagram vs LinkedIn vs WordPress…) |
| Language Rules | Per-language conventions, formality, transliteration |
| Campaign Rules | Per-campaign messaging, offer terms, CTA wording |

A rule has: name, category, scope target (workspace/brand/content-type/platform/language/campaign), instruction text (user-authored), structured constraints where machine-checkable (**PROPOSED**: max length, required/forbidden terms, heading count, hashtag range), priority, active flag, version history, author, timestamps.

## 3. Priority, inheritance, and conflict resolution

**Inheritance (PROPOSED order, most specific wins for the same dimension):**

```
Global (system, non-overridable)
  < Workspace < Brand < Content-type (Article/Product/SEO/Social)
  < Platform < Language < Campaign < Per-generation user instruction
```

- Rules from different dimensions **combine** (brand voice + SEO structure + platform hashtag policy all apply).
- Rules on the **same dimension** resolve by scope specificity, then by explicit priority value, then by most-recently-updated — in that order, deterministically.
- **Conflict detection:** when two active rules at the same effective level contradict on a machine-checkable dimension (e.g. "max 100 words" vs "min 300 words"; a term both required and forbidden; emoji required vs banned), compilation **stops and surfaces the conflict** in the UI with both rules named; generation proceeds only after the user picks precedence or edits a rule. Contradictions are never silently applied (**CONFIRMED** requirement).
- Free-text contradictions that cannot be machine-checked are mitigated by the preview (§5): the compiled rule summary is shown in plain language before generation, so the user sees the effective instruction set.
- Global safety/honesty rules cannot be overridden by any user scope; attempts are ignored at compile time and the attempt is audit-logged.

## 4. Compilation into instruction context

```
Applicable rules (by scope match)
  → conflict check (structured dimensions)
  → ordered merge (specificity → priority → recency)
  → compiled instruction context (server-side only)
  → AI Engine job (text.generate / text.transform)
```

- Compilation happens **server-side**; the compiled context, internal system instructions, and provider-specific prompt scaffolding are never sent to clients, shown in UI, exported, or written to user-visible logs (**CONFIRMED**).
- What the user *can* see: the list of their own rules that applied, in their own words, and a plain-language effective summary. What they cannot see: system prompt text, other workspaces' rules, provider secrets.
- Compilation is deterministic and versioned: each generation job records the exact rule-version set used, so any output can be explained ("generated with Brand Voice v4 + SEO Rules v2 + Instagram Rules v1") and reproduced.
- Token budget: compiled context is size-capped per provider/model; if rules exceed budget, compilation warns and asks the user to trim — it never silently truncates rules.

## 5. Rule management UX requirements

- Create/edit/activate/deactivate, priority ordering (drag or numeric), grouping into rule sets, assignment to brands/content types/platforms/languages/campaigns.
- **Test/preview before generation (CONFIRMED):** "Preview effective rules" for a given brand + content type + platform shows the merged plain-language summary and any conflicts; "Test" runs a short sample generation (user's BYOK key, cost estimate shown) without creating a document.
- Version history per rule with restore (restore = new version); changes do not retroactively alter past generations.
- Starter templates (**PROPOSED**): blog article, product description, Instagram caption, LinkedIn post, SEO meta — clearly editable examples, not hidden defaults.
- Import/export of rule sets as JSON (**PROPOSED**) for agencies moving between workspaces; imported rules land inactive until reviewed.

## 6. Enforcement after generation

**PROPOSED** post-generation checks for machine-checkable constraints: length, forbidden/required terms, heading structure, hashtag count, meta length. Violations are shown as warnings on the proposed version (see [Content Engine](CONTENT_ENGINE_ARCHITECTURE.md)); the user may accept, edit, or regenerate. Checks never auto-rewrite approved content.

## 7. Permissions and isolation

- Rule editing requires workspace role permission; brand rules additionally require brand access. Brand contexts remain isolated — Brand A's rules can never compile into Brand B's generation (**CONFIRMED** brand isolation).
- Audit log: rule create/edit/activate/conflict-resolution events with actor and version.

## 8. Open questions

- How much structured-constraint UI ships in Step 3 vs free-text-first with preview — **PROPOSED** free-text + length/term constraints first.
- Rule marketplace/sharing between workspaces — out of V2 scope unless prioritised.
- Per-provider instruction formatting differences are adapter-internal; whether users may add provider-specific rule notes is **PROPOSED** no (keeps rules portable across BYOK providers).
