# Seeq design direction

Seeq is an offline Android photo search and camera-roll review app. The redesign uses original light-blue surfaces, photographic layouts and responsive illustrated onboarding, inspired by translucent photo controls and friendly interactive onboarding.

## Foundations

- Ink #10213B, canvas #F5F8FF, tint #DFEBFF, action #2058B6.
- Use native sans-serif typography for offline availability.
- Use translucent, softly edged controls where they clarify navigation or actions. Use opaque photo tiles and a dark photo viewer to preserve photographic color.
- Preserve at least 48 dp touch targets, legible foreground colors and Android accessibility semantics.
- Animate discrete state changes and press feedback using the existing motion-enabled checks and springs. Avoid adding shader or blur dependencies that compete with indexing on low-memory devices.

## Initial migration

- Welcome screen: existing artwork, concise introduction, selectable sample search prompts, search and cleanup destinations.
- Search: prominent invitation, glass field, compact two-destination navigation and live indexing feedback.
- Browse/results: compact three-column layout on typical phones, existing best-match carousel, original photo preview action and evidence.
- Viewer: dark full-screen canvas, elevated date and close controls, existing full-resolution decoding, zoom and external gallery handoff.
- Permission, model setup, and cleanup continue using the shared visual foundations and existing data flow.

## Preservation and review

Do not change search ranking, OCR, model loading, permissions, indexing, media access or cleanup ledger as part of visual work. Verify the welcome route and Android 14+ selected-photo permissions, search and clear actions, result evidence, gallery opening, cleanup gestures, large fonts and disabled animation settings.

The branch is an initial redesign pass. Native compilation, device screenshots and performance tests remain required before release.
