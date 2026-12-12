# Photo search quality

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
