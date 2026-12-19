# Calculators & Utility Tools — Plan (Change #11)

Source reviewed 2026-12-19: https://primefreetools.com/ — homepage states
"380+ Calculators & Converters" / "389 tools organized into 10 practical
hubs", all client-side. This plan lists what was found there, what DigiRoom
implements on-device, and what is deliberately skipped. **No duplicates:**
every tool exists once; existing DigiRoom tools (UTM + QR, Invoices, SEO
Toolkit, Keywords, Hashtags, Caption Gen, PDF Tools, CV/Cover, BG Remover)
are not re-created.

## Site categories found

From the homepage hubs, featured tools and FAQ:

- **Pregnancy & Family Health** — due date (Naegele), conception date,
  ovulation/fertile window, period/cycle-length tracker, pregnancy-test timing
- **Tax, Pay & Invoice** — UK take-home pay (HMRC bands + National
  Insurance), US overtime/tip-income tax, DC paycheck, invoice tax breakdown,
  GST add/reverse (10%)
- **Developer Utilities** — JSON format/validate, JSON↔CSV, Base64, cron
  parser, regex tester, UUID generator
- **Finance / everyday calculators** — percentage, compound interest,
  loan/mortgage-style calculators, GPA (4.0 + weighted), pizza ordering,
  dog-age (UC San Diego formula), TV size/distance (THX/SMPTE)
- **SEO tools** — keyword density + n-grams, LSI/related keywords, canonical
  tag generator, meta title pixel width, headline analyser, robots/AI-bot
  crawl directives, llms.txt / llms-full.txt generator
- **Text tools** — word/character counter, title-case converter, slug generator
- **Media / social downloaders** — YouTube thumbnail downloader, TikTok
  no-watermark downloader, TikTok audio/photo downloaders, LinkedIn article
  to PDF, YouTube chapters, keyword autocomplete scrapers (YouTube/TikTok),
  Instagram bio scorer
- **Niche everyday** — bra/dress sizing (AU/JIS), quilting/sewing yardage,
  curtain fabric, seating chart, bingo cards, chocolate toxicity (pets),
  ping/latency tester, .ics viewer, AI token-cost comparison, QR generator

## Implement list (55 tools, 5 new categories)

All run 100% on-device, no account, no network (except none at all),
shared input/result/copy UI, searchable/pinnable/favourite-heart tiles.

### Calculators (22)
Percentage, Compound Interest, Simple Interest, Loan EMI, Mortgage,
SIP / Investment, Profit Margin, Discount, GST / VAT, Tip, Salary ↔ Hourly,
Overtime Pay, BMI, BMR & TDEE, Body Fat (US Navy), Ideal Weight,
Age Calculator, Date Difference, Pregnancy Due Date & Ovulation
(with medical disclaimer), GPA, Pizza / Party Food, Dog Age.

### Converters (11)
Length, Weight, Temperature, Area, Volume, Speed, Data Storage,
Currency (manual rate — no fake live rates), Number Base, Roman Numerals,
Time Zone.

### Developer Tools (11)
JSON Formatter / Validator, JSON ↔ CSV, Base64 Encode/Decode,
URL Encode/Decode, UUID Generator, Password Generator, Hash Generator
(SHA-256/512/1, MD5), Regex Tester, Cron Explainer, Color Converter
(HEX/RGB/HSL), Slug Generator.

### Text Tools (7)
Word & Character Counter, Case Converter, Lorem Ipsum Generator,
Remove Duplicate Lines, Sort Lines, Find & Replace, Text Diff.

### SEO Tools (4, only non-duplicates of the SEO Toolkit)
Keyword Density, Meta Title Pixel Width, Robots.txt Generator,
LLMS.txt Generator.

## Skip list (with reasons)

| Skipped | Reason |
|---|---|
| UK take-home / US overtime-tax / DC paycheck / country tax tables | Country-specific, rates change yearly; wrong/stale tax advice is worse than none. Generic Salary/Overtime/GST-VAT calculators cover the math with user-entered rates. |
| TikTok/YouTube/LinkedIn downloaders, keyword autocomplete scrapers | Platform ToS / scraping; also needs network + breaks often. |
| Instagram bio scorer, headline analyser | Overlaps Caption Gen / SEO Toolkit (duplicate). |
| QR generator | Already exists inside UTM + QR (duplicate). |
| Invoice tax breakdown | Already in Invoices (tax/discount/shipping) (duplicate). |
| LSI/related keywords, canonical tag | Keywords planner + SEO Toolkit cover intent; LSI needs a data source we don't have honestly. |
| Bra/dress sizing, quilting/curtain yardage, seating chart, bingo | Very niche, low value for DigiRoom's marketing/business users; can add later on request. |
| Chocolate toxicity, period tracker, pregnancy-test timing | Medical-adjacent niche; due-date/ovulation kept with disclaimer, the rest skipped to avoid unsafe guidance. |
| Ping/latency, .ics viewer, AI token-cost compare | Network-dependent or already covered (AI Cost Tracker exists). |
| TV size/distance | Niche; skip for now. |
| Live currency rates | No rate API key; manual-rate converter labelled honestly instead of fake rates. |

## Framework

One generic engine (`Calculators.kt`): each tool declares fields
(number/text/date/multiline/choice), a pure compute function
`Map<String,String> -> String`, and result text with Copy. Pure math/parser
helpers are unit-tested (`CalculatorsTest`). Registry tiles are generated
from the same definitions, so a tool can never be registered twice with
different ids; ids are prefixed per category (`calc-`, `conv-`, `dev-`,
`text-`, `seo-`).
