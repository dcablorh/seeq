# Seeq notebook design

Warm paper is the workspace, white is a content surface, and blue is the primary action. Peach, yellow and sky are for hints, illustration and distinct review states, not additional primary actions. Content cards use 12dp corners, utility buttons use 8dp, and dividers replace decorative shadows. Native type stays available offline, with one editorial serif moment at welcome.

The original finder illustration uses flat shapes. Search focus gets a quiet blue outline; tabs transition between selected and resting colors; workspace and search-result entry keep one active surface. Acknowledgment motion never changes the underlying review result. Core motion respects the platform’s disabled animator setting. Pinch zoom and the existing Android permission/deletion confirmations remain intact.

This branch is based on the public app code. It does not include the separate hybrid OCR review or change the public APK. The debug package has a distinct install ID. Before merging: check portrait, narrow widths, font scaling, reduced motion, photo search and preview, cleanup Keep/Move/Undo, and Recycle Bin Restore/confirm on Android.
