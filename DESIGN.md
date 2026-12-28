# Seeq design direction

Seeq is an offline Android photo search and camera-roll review app. The redesign uses original light-blue surfaces, photographic layouts and responsive illustrated onboarding, inspired by translucent photo controls and friendly interactive onboarding.

## Foundations

- Ink #10213B, canvas #F5F8FF, tint #DFEBFF, action #2058B6.
- Use native sans-serif typography for offline availability.
- Use translucent, softly edged controls where they clarify navigation or actions. Use opaque photo tiles and a dark photo viewer to preserve photographic color.
- Preserve at least 48 dp touch targets, legible foreground colors and Android accessibility semantics.
- Animate discrete state changes and press feedback using the existing motion-enabled checks and springs. Avoid adding shader or blur dependencies that compete with indexing on low-memory devices.

## Visual direction — four references

- mymind: a quiet, natural-language search entry and up to four session-local recent queries. No query data is transmitted or written to storage.
- Cosmos: more generous, photo-led masonry with real loaded-thumbnail proportions; the existing carousel remains available as an optional focus view.
- Apple Photos: soft, restrained translucent controls, reduced elevation, neutral photographic canvases and the immersive dark viewer.
- Duolingo: responsive buttons, haptics, animated sample prompts and a concise interactive onboarding flow; respect reduced motion.
- Original Seeq mark: the approved blue optical-glass eye. Native layered vectors mirror the artwork; the adaptive launcher and monochrome icon use the eye silhouette.

## Initial migration

- Four onboarding stages: welcome with original eye artwork; interactive search examples with responsive pupil; choose Search or Clean up with offline/privacy explanation; request photo permission (or confirm existing access). Back and four-step progress stay visible.
- Search: prominent invitation, glass field, compact two-destination navigation and live indexing feedback.
- Browse/results: photo-led two-column layout on typical phones, optional best-match carousel, original photo preview action and evidence.
- Viewer: dark full-screen canvas, elevated date and close controls, existing full-resolution decoding, zoom and external gallery handoff.
- Permission, model setup, and cleanup continue using the shared visual foundations and existing data flow.

## Eye motion

- Welcome: a brief blink and spring arrival; interactive examples move the pupil to follow the chosen prompt.
- Searching and photo loading: the pupil scans left/right only while active. Model setup and indexing pulse the pupil until work stops. Cleanup completion has a short acknowledgment bounce.
- Idle chrome and launcher remain still. All eye motion is gated by existing system animation settings. The original art is bundled; no new dependencies or remote requests.

## Preservation and review

Do not change search ranking, OCR, model loading, permissions, indexing, media access or cleanup ledger as part of visual work. Verify the welcome route and Android 14+ selected-photo permissions, search and clear actions, result evidence, gallery opening, cleanup gestures, large fonts and disabled animation settings.

The branch is an initial redesign pass. Native compilation, device screenshots and performance tests remain required before release.

## Device recording regression pass

- 00:04–00:08: keep an explicit photo-library loading state instead of flashing the empty introduction before initial index load.
- 00:16–00:24: debounce typed queries, do not automatically start embedding a one-character draft; explicit search remains available. No ranking changes.
- 00:48 and 01:52: session-only 12 MiB decoded-thumbnail cache keyed by photo ID and modification time; clear on pause and deletion. Avoid per-tile arrival replays; make missing previews explicit.
- 00:28–00:44: next/previous and item position in the existing immersive viewer; opening the Android gallery remains available.
- 01:08–01:48: stable review header, progress, action buttons and Undo/Recycle Bin footer; flexible photo height. Commit accepted release before animation, allow deliberate directional flicks, keep a distance/velocity guard, show an accurate release label, and protect against double choices using the existing ledger. No automatic permanent deletion.
- Added unit tests for flick eligibility and one-character drafts, plus a Compose review regression test covering advancement and undo. Native build and physical-device replay remain required.
