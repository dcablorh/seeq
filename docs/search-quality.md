# Offline text and visual search

Builds from this checkout package the two CLIP weights with the app. Gradle fetches
and verifies the pinned files on the first build and reuses them from
`app/build/generated/clipAssets` until the build directory is cleaned. On a fresh
install, Seeq extracts the local weights during setup. No phone connection is
required. The current public v1.4 APK still uses its original download flow.

Both indexing workers reduce batch size on low-memory devices, in battery saver,
and when the device gets warm. Visual indexing also reduces decode prefetch.
Both workers yield and retry under low-memory or severe thermal conditions.

## Combine printed words with a visual clue

Try `lecture slide containing “algorithm” and a flowchart`. Seeq requires the
quoted phrase in the photo's OCR text and fuses visual similarity ranks for
the remaining description with exact OCR ranks. Quoting multiple phrases
requires each phrase, and only photos with current visual embeddings can return. This
mode requires both Text in photos and visual model setup. A query consisting
solely of one quoted phrase still works with OCR alone.

## Filter mobile money receipts

- `mobile money receipts above GHS 500 from November` compares the printed amount and transaction month.
- `receipts between GHS 50 and 100 captured in November` uses the photo's capture month.
- `receipts transaction date in November 2025` filters by the printed date without an amount threshold.

Amount ranges include both endpoints. Seeq reads labeled GHS amounts and labeled printed dates in supported layouts. It skips ambiguous or unreadable values when a query requires that field. Matching results display the extracted amount or printed date when available. Existing photos gain receipt fields as the background OCR scan revisits them.

Text search is enabled by default. It uses bundled on-device OCR to find words printed on photos. Visual search uses the bundled CLIP ViT-B/32 after local model setup.

- After you grant photo access, the text worker reads currently available photos, processes at most 250 / checks a two-minute deadline between photos (one active decode, max 1536px long edge), resumes after progress, and doesn't rebuild the CLIP index. Blank OCR is recorded as a processed revision; unreadable photos are not treated as blank.
- Search text: invoice 104 or use quotes around the whole fact for literal matching. The unquoted text: prefix treats its contents as literal, including date words. To filter by capture date, use a quoted phrase followed by "from August 5", without the text: prefix. This route does not accept visual similarity as text evidence. Ordinary searches combine both candidate rankings using RRF, with deduplication. Receipt filters retain their existing exact field eligibility and fallback order. Exact means whole normalized tokens in order, not byte-for-byte punctuation; the recognized text itself can be wrong.
- Bundled ML Kit Latin OCR adds about 4 MB per architecture per Google. Text stays in an app-private SQLite FTS database under noBackupFilesDir. IDs are checked against a fresh MediaStore list and per-image modification time before showing results. Turn off to stop jobs, invalidate outstanding writes and remove the OCR DB and associated files. No OCR corpus or queries are uploaded or logged.

[Google ML Kit Text Recognition for Android](https://developers.google.com/ml-kit/vision/text-recognition/v2/android)

## Reciprocal rank fusion and controlled comparison

For ordinary queries, obtain up to the requested result limit from each
channel (with the existing visual cutoff). Merge by photo ID, score each
candidate by the sum of `1 / (60 + one-based rank)` over its available
channels, then truncate to the requested result limit. The visual-only and
OCR-only paths preserve their single-channel order. If both channels admit
the same candidate, their agreement can promote it above either channel's
individual leader. Equal fused scores use visual rank, then OCR rank, then
ascending media ID. OCR ranks order exact phrase matches by descending capture
time and descending media ID; they are not text relevance scores.

For explicit compound queries, first intersect every quoted OCR phrase and
current MediaStore access, apply any metadata date filter and require a current
matching visual revision. Fuse the full eligible visual and OCR rankings;
only members present in both channels may return. OCR-only matches during
partial visual indexing do not become compound results, although their
positions in the OCR order can affect the fused scores. Structured receipt
amount/date filtering retains its earlier visual-preferred, eligible-OCR
fallback; no literal constraint is weakened.

**Deterministic fixtures, not a phone benchmark:** with visual ranks
`[A, B, C]` and exact OCR ranks `[D, C, E]`, the former alternating
strategy yields `[A, D, B, C, E]`, while RRF yields
`[C, A, D, B, E]`. For a compound fixture with all mandatory phrases
matched, the previous same-gated visual ranking returns its strongest visual
result first; RRF can prefer a newer result. For instance A at visual #1 and
OCR #3 scores approximately 0.03227; B at visual #2 and OCR #1 scores
approximately 0.03252. B wins despite weaker visual similarity. The automated
fixture also swaps capture times with image vectors and text unchanged and
checks that the top result changes.

To assess real relevance, compare previous ordinary interleaving vs RRF on
the **identical candidate lists**; for compound queries compare against the
**same-gated visual-only baseline** on identical mandatory text, permission,
revision and visual-availability eligibility. Human-label the complete
query's relevance, freeze images/text/similarities/labels, and shuffle or swap
capture timestamps while keeping distinct visual scores. Record top-1 changes,
Precision@5, Recall@5 and nDCG@5. Report recency sensitivity separately; the
fixtures prove behavior, not real-world quality improvement. Monitor the
larger eligible-set sorting cost and peak RAM on constrained handsets.

Current source verification: 39 standalone JVM tests passed across the
actual search/index Kotlin and Java normalization source, with fixture
substitutes for Android Bitmap, model inference and the OCR service boundary.
These tests cover consensus, deterministic ties, topK and duplicate handling,
explicit exact-text/compound requirements, partial-index and model fallback,
revoked/stale photos, and receipt/capture-date preservation. Full Android
Gradle build was blocked during bootstrap by network connectivity in the
test environment, which also has no Android SDK; device SQLite/MediaStore,
real ML models, APK build and handset tests are not verified for this change.

## Before APK or default changes

The first ML Kit recognition call may run past the between-photo deadline. It holds the bitmap until completion; opt-out still invalidates pending writes immediately. Text-only Search is available without CLIP; normal queries can return literal matches when CLIP is unavailable. 

Use a synthetic or consented gallery on the same representative phone and test baseline CLIP vs this branch before considering a model change. For each query use human-tagged ground truth and record Recall@5, Precision@5, no-match false positives, cold/warm p50 and p95, initial and incremental scan time, peak RAM, and storage (APK, models, indexes). Test at least these separately:

1. Quoted receipt/invoice IDs including adjacent numbers, leading zeros, strings at screenshot edges, dates and mixed-case/full-width text.
2. Visual synonyms (puppy/dog, wristwatch/watch), same-color distractors, and concepts never put in an OCR index.
3. Unsupported scripts, accented Latin, low-light tiny text, and handwriting; report per-group limitations rather than averaging them away.
4. No-match query, date-only query, permission subset change, image edit/delete, process interruption and opt-out/erasure. Airplane-mode release gate for a new APK: enable airplane mode before the first launch; verify text-only OCR, then set up bundled CLIP, index a small consented fixture, restart offline, add a new local screenshot and verify visual, literal and compound results. Assert no network setup or provider dependency for bundled OCR. Record exact APK checksum and device/OS.

Measure the release APK separately. No mobile latency, OCR quality, language parity, fused-ranking uplift, Android API compilation or release verification is claimed here. A SigLIP 2 candidate needs separate compatible text/image preprocessing, pinned weights, a model-versioned index and device benchmark before any default migration.

## Existing visual scorer

Search uses the same on-device CLIP ViT-B/32 model and gallery index. Short, eligible
scene queries now compare the original wording with a visual prompt (for example,
`watch` and `a photo of a watch.`). Their normalized average is queried once against
the gallery. Long or quoted queries use the original wording. A date outside
quotes continues to filter the date the photo was taken.

The app no longer fills every visual query to 60 results. A relative score
difference removes obvious weak matches, and a flat ranking of many candidates
is capped at eight. Scores are not confidence percentages; a previously unseen
subject can still get false positives, and very similar true results can be
omitted by the flat-list limit. Exact copy in a screenshot or on a receipt needs
a separate OCR index; CLIP is not evidence that a particular word is present.

The [original CLIP paper](https://cdn.openai.com/papers/Learning_Transferable_Visual_Models_From_Natural_Language_Supervision.pdf#page=44)
reported retrieval gains using photo context on two public datasets. Seeq's
raw/prompt weighting and cutoff defaults are not measured on a real phone
gallery yet.

Suggested on-device check: use a consented or synthetic library with at least
two wristwatch photos and a mix of non-watch rooms and screenshots. Search
`watch`, `red watch on a desk`, `dog`, and an unavailable subject. Check the
first page for obvious distractors, check related date queries, and compare
first-result latency and top-5 precision with the prior build. Separately test
an all-watch gallery to evaluate whether tightening the ranking hides good
matches. Do not use private photos in shared evidence.
