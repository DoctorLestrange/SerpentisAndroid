# Pre-Built APK Downloads

This directory holds local pre-built APK outputs (`dist/serpentis-v0.1.2.apk` / `dist/serpentis.apk`).

> **Note for GitHub Users**: Binary `.apk` and `.aab` files are not committed directly to Git history. Instead, **GitHub Actions** automatically builds, tests, signs, and publishes versioned releases:
> 1. **GitHub Releases** — Open the **Releases** tab on the repository page and download `serpentis-v0.1.2.apk` (or `.aab` for Google Play) from the **`v0.1.2`** release.
> 2. **GitHub Actions Artifacts** — Open the **Actions** tab → latest **Serpentis Android CI** or **Release Serpentis APK** run → download the artifact.
> 3. **Build Locally** — Run `gradle :app:assembleDebug` (requires **JDK 21+**) and copy `app/build/outputs/apk/debug/app-debug.apk` here.