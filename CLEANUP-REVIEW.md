# Seeq: Clean up review desk

Use **Clean up** next to **Search** after photo permission is granted. Search, its model and the existing onboarding behave as before. The new desk needs no search model and scans only the image metadata Android has already granted. It does not request video access.

- **Screenshots** uses folder and filename hints and shows the newest first. A screenshot with neither hint may not appear.
- **Large photos** uses known file sizes from MediaStore and sorts items of at least 8 MB (8,000,000 bytes) largest first.
- In either deck, swipe right to **Keep** or left to **Queue**, or use the labeled buttons. **Skip** passes on the photo. Small swipes spring back and make no choice. The queued list is shared across decks, supports Undo and removing an individual photo, and lasts for the current screen session.
- The total is the listed file size, not storage reclaimed. No action in this pass trashes, deletes, moves, edits or uploads a photo. Access changes are rechecked and inaccessible rows drop from the desk.
- Swipe tilt and transitions snap or stay still when Android's animator duration scale is zero. The deck also works without a gesture by using the actions on the card.

Motion reference: [Android's Compose gesture animation guide](https://developer.android.com/develop/ui/compose/animation/advanced). Deck affordances are inspired by the reviewed Unshed clip but use Seeq’s own grid, ink, and stacked paper cards.

Videos, duplicate/near-duplicate grouping, model-generated collections, and Android's system-confirmed trash flow are intentionally separate next steps. Don't test trash or removal against a real customer's media.

## Verification

Run: ./gradlew :app:testDebugUnitTest :app:assembleDebug

Device acceptance steps using a test gallery: open Clean up with all photos, then with selected photos only; verify empty/error states; swipe shallow and across threshold; queue, skip, undo, return to Search and then back; verify no photo changed. Repeat with animation duration set to zero and TalkBack/click controls.

## Motion rework

- The tab indicator tracks the selected workspace; only the incoming workspace is composed during the short pane transition. Search stays in the ViewModel, and switching to Clean up hides the search keyboard.
- A drag tracks the finger and lifts the next sheet; a short swipe springs back, while Keep/Queue makes a fast exit. The next photo enters separately. The footer doesn’t accept Undo/queue navigation while a choice is settling. A polite text update confirms Keep, Queue, Skip, Undo and queue removal. Queue rows reflow without keeping outgoing actions clickable.
- Search shows a true pending state from the moment the query changes. Edits drop previous results and errors; a stale completion cannot be displayed even if the user retypes the same query. The grid arrives as one surface; individual photo thumbnails don’t animate.
- With the animator duration scale off, onboarding and pane transitions and the tab marker snap, the review deck doesn’t tilt, tap-to-select in the results carousel snaps, and pending work is signalled with text instead of a repeating progress animation. Direct scrolling and swiping remain available.
- On Android 14+, selected-photo access is explicitly identified. Clean up rechecks Android’s selection on resume and drops inaccessible queue entries. In-app reselection is deferred until Search’s existing persistent index can safely invalidate stale access, including a successful empty selection.

References: [Compose animation](https://developer.android.com/develop/ui/compose/animation/quick-guide), [Android selected-photo access](https://developer.android.com/about/versions/14/changes/partial-photo-video-access).
