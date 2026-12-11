# Forma Studio — Automatic Versioned Backups

This folder is managed automatically by GitHub Actions:

- Every push/commit automatically saves a versioned source backup zip here (`forma-studio-v1_...zip`, `v2`, `v3`, ...).
- If you upload a `.zip` file to the repository root, GitHub Actions will first archive that zip inside `backup/`, safely extract and update the repository files, and then automatically build the optimized native Kotlin APK.
