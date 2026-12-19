# Change #17 — Documents, PDF extras, Nepal & Gulf tools

Curated from docsample.com-style catalogue, non-duplicates only. All on-device,
white/black minimal. Registry tiles are searchable, long-press pinnable and
heart-favouritable like every other tool (one `pinnedTools` list).

## Document generators (Business)
Receipt, Estimate, Credit Note, Purchase Order, Sales Order, Proforma Invoice,
Work Order, Account Statement, Packing Slip, Timesheet, Attendance,
Certificate, Business Card Maker, Letterhead Maker, Job/Site Visit Report.
Item documents reuse the invoice engine (`invoiceTotals` + styled
`writeInvoicePdf`, business profile, clients' currency/tax/discount/shipping/
paid). Certificate (landscape), business card (A4 sheet of 8) and letterhead
have dedicated PDF layouts. Saved documents persist in
`AppData.businessDocs` (backup schema 9, defaulted decode — old backups load).
Quotation already existed in Invoices; the new Quotation tile extends it
(list quotations, convert to invoice, PDF) instead of duplicating the engine.

## PDF extras (PDF Tools)
- **eSign PDF** — draw (touch canvas) or type a signature, place on a chosen
  page/position with name + date. Visual signature image only, **not** a
  cryptographic digital signature (labelled in-app).
- **PDF to Word** — text extraction to `.docx` (minimal OOXML written on-device)
  or `.txt`. Layout/tables/images not preserved; scanned PDFs need OCR
  (not included) — both labelled in-app.
- **Word to PDF** — `.docx` (document.xml paragraphs) / `.txt` text laid out
  as a clean PDF. Original formatting/images not preserved (labelled).
- **Merge Files to PDF** — PDFs (pages kept), images (page each), `.txt`/`.docx`
  (text pages), in picked order; unsupported files skipped and reported.

## Nepal
- **Preeti ↔ Unicode** — standard Preeti keyboard mapping with i-matra and
  reph reordering, conjuncts (क्ष/त्र/ज्ञ/श्र/क्र), half-forms, Nepali digits.
  Cross-checked Dec 2026 against published Preeti charts/examples
  (g]kfn=नेपाल, gd:t]=नमस्ते, sfo{=कार्य, lzIff=शिक्षा, cfkm\gf]=आफ्नो).
  Rare alt-code glyphs not on a normal keyboard are left unchanged.
- **Nepal Postal Code** — small embedded set (19 places: major cities +
  district HQs) with new local-level code and legacy post-office code,
  cross-checked Dec 2026 (Kathmandu 30608/44600, Pokhara 40504/33700,
  Lalitpur 30802/44700, Bhaktapur 30702/44800, Bharatpur 31304/44200, …).
  **Not** the full 753-palika directory; UI says so and points to gpo.gov.np.
- **Nepali Templates** — निवेदन, सिफारिस, बिदा निवेदन, सम्झौता (Unicode)
  inside the Template Library (Nepal country).

## UAE / Gulf calculators (Calculators)
Researched Dec 2026; every result carries the formula + disclaimer.
- **Gratuity**: UAE Decree-Law 33/2021 Art. 51 (21d/yr first 5, 30d after,
  basic/30, cap 24 months, min 1 yr); Saudi Art. 84/85 (½ month first 5,
  1 month after, resignation 0/⅓/⅔/full); Kuwait Law 6/2010 Art. 51/53
  (15d/yr first 5 at wage/26, 1 month after, cap 18 months, resignation
  0/½/⅔/full); Qatar Law 14/2004 Art. 54 (≥21d basic/yr, min 1 yr);
  Oman RD 53/2023 Art. 61 (1 month basic/yr from 31 Jul 2023, old-law years
  entered separately); Bahrain Law 36/2012 Art. 116 (½ month first 3,
  1 month after; SIO since Mar 2024 noted).
- **UAE VAT** add/remove (default 5%), **Hijri converter** (tabular calendar,
  ±1 day vs sighting/Umm al-Qura — labelled), **Leave salary** (divisor
  30/26/30.42), **Gold** (gram/tola/ounce, karat, making %), **Zakat**
  (2.5% above nisab with hawl).

## Other
- **Passport Photo Maker** — sizes 35×45 / 2×2in / 33×48 / 40×60 / 45×45 mm,
  zoom + offset crop, A4 sheet of copies PDF + single JPG. Crops/sizes only;
  background and country rules are the user's to check (labelled).
- **Barcode Generator** — ZXing Code 128 / EAN-13 / UPC-A (check digit added) /
  Code 39 / ITF / QR / PDF417 / Data Matrix / Aztec, PNG export with label.
- **Label Maker** — title + lines + optional Code 128, A4 sheet PDF.
- **Expiry Reminder** — persisted `AppData.expiryItems`; WorkManager one-time
  notification at 9 AM `remindDaysBefore` the expiry date (re-armed on open,
  cancelled on delete; Android may delay for battery).
- **Template Library** — 7 countries (Nepal/UAE/USA/UK/Australia/Canada/
  International) × 5 categories (Business/HR/Legal/Letters/Education) = 35
  samples with country currency/date/address/sign-off conventions, plus 4
  Nepali samples. Fill `{{placeholders}}`, edit, export PDF/share/save.

## Tests
`Change17Test` covers registry/categories/heart mapping, gratuity formulas
(all six countries incl. resignation tiers and caps), VAT/leave/gold/zakat,
Hijri known date + round-trips, Preeti both directions, postal lookup,
document text/totals, backup round-trip + old-backup decode, template
coverage, barcode check digits, expiry labels, docx paragraph parsing.
Existing count assertions updated (calculators 55→61, PDF tools 15→19,
categories +Nepal).
