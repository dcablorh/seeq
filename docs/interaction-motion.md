# Seeq interaction motion

Seeq uses a paper-and-aperture motif, a small original mark drawn by Compose.
Motion reflects a real action or app state rather than running while the app
is idle:

- **Navigate:** first-run, workspace tabs and cleanup pages move in one
  direction with a short, restrained arrival. Only the current surface is
  composed; exiting surfaces can't capture taps or accessibility focus.
- **Focus:** a button press, search feedback and photo preview get distinct
  attention without moving the whole workspace. Search or the keyboard's
  Search action starts immediately; normal typing retains its debounce.
- **Receipt:** completed search and review receive a brief settling accent.
  No result or no photo access instead gets a plain next step, never a
  completion cue. Swipe thresholds give haptic feedback. Cleared photos stay in the library until deletion is confirmed.
- **Preview:** a full-screen image loads locally. Pinch to zoom, drag while zoomed, or double-tap to zoom or reset. Android Back
  or Close returns to the same grid. Opening the gallery is separate and
  grants one image URI only. Thumbnail loads never animate while scrolling.
- **Accessibility:** zero system animator scale settles immediately;
  indeterminate motion is replaced by text where needed. Explicit buttons
  remain available. Tap feedback uses Android's default haptic settings.

Manual device checks: fresh install with full, selected and denied photo
access; orientation and larger text; a real keyboard Search and a rapid edit
while searching; empty/retry and actual results; grid → preview → gallery →
Back; both workspace tabs; cleanup swipe and controls, Undo, final receipt,
and the same flows with animations and vibration off. These checks require a
device and a consented or synthetic photo library.
