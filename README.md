# GH Dual File Manager (v3)
- **Left & Right Dual Panels:** Two independent repository/branch/folder file browsers side-by-side. Can upload files/folders to **two different repositories at the same time**.
- **Code Editor & New File:** Tap the edit icon on any file to edit code/text in a monospace editor (with word-wrap toggle) and commit directly to GitHub, or create a new file in the current directory.
- **Reliable Background Sync (`GhSyncService`):** Runs as a `dataSync` Foreground Service with a partial `WakeLock`, separate worker threads for Left and Right panels, and automatic `409`/`422` ref-update retries so background transfers continue smoothly even when the app is minimized or the screen locks.
