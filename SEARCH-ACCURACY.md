# Seeq search accuracy gate

Exact text and visual similarity answer different questions. Literal screenshot
queries should use local OCR. Visual concepts and synonyms should use the
image/text encoder. Neither path should claim matches from unindexed or
revoked photos.

Run the same labeled library on the same handset with airplane mode on after
installing any required bundled model. Keep originals local. Label several known
matching images per query before testing, and include near-miss distractors.
Use at least ten queries in each group:

| Group | Example queries or distractors | Expected |
| --- | --- | --- |
| Exact text | an invoice number, a phrase inside a chat screenshot, accented Latin words, an exact receipt date; include adjacent invoice digits | Right visible text ranks first, and substrings of unrelated words do not count as exact matches. |
| Related language | couch ↔ sofa, puppy ↔ dog, airport ↔ boarding gate; image has no matching printed words | Related images appear without treating guesses as literal text matches. |
| Visual detail | red backpack among different bags, motorcycle among bicycles, night skyline among daytime images | Match the scene or object, not just a word in another image. |
| No match | unlikely invoice ID, unfamiliar phrase and unrelated photos | No fabricated exact result; label uncertainty if showing similar images. |

For each build, record top-1, recall@5, first-result latency (median and p95),
cold indexing time and storage used. Repeat with permission limited to chosen
photos, with permission revoked, after deleting an indexed screenshot and
after disabling printed-text search. Those are correctness gates, not optional
speed optimizations. Publish no scores from manually mocked rankings.

Baseline: previous CLIP + alternating OCR/visual ranks for ordinary queries; for compound queries use the same mandatory-phrase/current-visual candidate set and pure visual ranking. Candidate A: current equal-weight reciprocal rank fusion (RRF). Vary capture timestamps while keeping text, image vectors, and relevance labels fixed to measure OCR-recency sensitivity. Compare nDCG@5 as well as top-1 and recall/precision, and record candidate-set ranking latency and memory. Deterministic JVM fixtures establish behavior only, not improved handset accuracy. Candidate B: only if visual misses remain, A/B a compatible quantized MobileCLIP2 or SigLIP 2 candidate. Treat author benchmarks as screening evidence only; accept a model
only if it wins on the actual device/library without an unacceptable storage
or indexing penalty. An embedding upgrade requires its own model-versioned
index; don't mix old vectors with new ones.

Primary sources: [Android ML Kit text recognition](https://developers.google.com/ml-kit/vision/text-recognition/v2/android),
[Apple MobileCLIP2 research](https://machinelearning.apple.com/research/mobileclip2),
[SigLIP 2 paper](https://arxiv.org/abs/2502.14786).
