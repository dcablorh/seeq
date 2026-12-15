# Seeq Clean up

Open **Clean up** from the bottom tabs after sharing photos with Seeq. The review includes screenshots detected
from folders or filenames and photos at least 8 MB. It works without setting up Search.

- Swipe right or tap **Keep** to retain a photo. Swipe left or tap **Clear** to put it in Seeq's **Recycle Bin**.
- The bin survives app restarts. The original photos stay in your library while they are in the bin.
- **Restore** returns a photo to review. **Delete permanently** removes the chosen photos from device storage after
  confirmation. Android 11 and newer support batch deletion. Android 10 deletes one photo at a time.
- If a photo changes before deletion, Seeq asks you to review it again. Seeq only acts on photos it can access.

A swipe follows your finger and gives haptic feedback at the decision threshold. A short swipe springs back.
With Android animations disabled, controls and swipes still work with reduced motion.

## Verification

Run `./gradlew :app:testDebugUnitTest :app:assembleDebug`. In a test gallery, exercise Keep, Clear, undo, bin
persistence, Restore, and canceling or confirming deletion. Check full and selected-photo access on Android 14+
and the single-photo flow on Android 10. Use disposable test photos for deletion checks.
