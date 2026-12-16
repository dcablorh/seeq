# Offline compound search (developer candidate)

## Supported examples

- a lecture slide with "algorithm" and a flowchart
- "algorithm" and "complexity"
- a lecture slide with "algorithm" from July 2026 (the photo capture date)
- MoMo receipts above 500 cedis from last November (the transaction date printed on the receipt)
- mobile money receipts exactly GHS 1,234.56 from August 2025

Quotes mean mandatory OCR text; multiple quoted phrases must occur on the same image. For mixed visual/quoted requests, CLIP scores only images with the required printed text. The existing date parser filters capture metadata outside quotes. Visual rankings remain approximate, and non-embedded images won't qualify for a mixed visual search. The user must finish setting up visual search for that mode.

## Structured receipts

The initial English grammar recognizes Ghana MoMo / mobile money receipts or transactions, one amount comparison (above/over/more than, at least, below/under/less than, at most, exactly), explicit Ghana cedi currency, and optional transaction month/date. A named “last” month is the most recent previous occurrence of that name. The amount is compared as integer pesewas, not floating-point text or CLIP similarity.

Evidence must be explicitly labeled (e.g. Amount sent, Transaction Amount; Transaction Date). The receipt must contain a MoMo marker and transaction/receipt wording. The extractor rejects conflicting values, unsupported dates or currency, balances and reference numbers. Unknown dates are not eligible for date-constrained queries. Dates with slashes use Ghanaian day/month/year convention. OCR can still misread digits, and templates without clear labels can be false negatives. More templates, real-world receipt precision and contextual negation are intentionally deferred.

Receipt fields store only numeric amount and date in the existing app-private OCR database. A one-time bounded rescan fills the fields for previously recognized images. Text-search opt-out deletes the same database, including receipt fields. Missing, changed or revoked images never qualify as evidence from stale revisions. No network service, new ML model or API key is used.

## Verification and pending work

- JVM fixtures cover parsing, precise threshold logic and conservative receipt extraction.
- Device fixture covers OCR intersection, visual-only false positives, permission-scoped selection, and printed transaction date vs capture date.
- Verify on real screenshots and Android devices (including 3–4 GB RAM); compare Precision@5, Recall@10, latency and memory against existing round-robin hybrid search. Record results without presenting unmeasured targets as achieved.
- Candidate only; needs the full Gradle build, device verification, UI evidence labels and a broader query grammar before release.
