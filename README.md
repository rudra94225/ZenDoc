# ZenDoc — Offline Indian Form & Document Studio

> **Form ki photo aur signature, bina internet ke, 1 tap mein form-ready.**

Stop uploading your passport photos, signatures, and personal documents to random ad-filled websites. **ZenDoc** is a 100% offline, zero-permission Android app built in Kotlin + Jetpack Compose with pure AMOLED black aesthetics.

## Highlights

- **Exact-KB Photo Resizer:** Binary-search JPEG compression that hits strict exam portal limits (e.g. `20–50 KB`, `10–20 KB`) with live KB meter feedback.
- **JFIF DPI Injection:** Automatically writes `200 DPI` / `300 DPI` into the JPEG APP0 header (fixing Android's default missing DPI).
- **Shadow-Removing Signature Cleaner:** Pure Kotlin `O(N)` integral-image adaptive thresholding strips uneven phone shadows and outputs crisp black ink on pure `#FFFFFF` white paper — **zero OpenCV bloat**.
- **Safe Min-KB Padding:** Handles the classic Indian banking/SSC signature trap (`140×60 px` compressing under `10 KB` even at Q=100) cleanly without breaking pixel dimensions.
- **Name + Date of Photo (DOP) Strip:** Optional 1-tap crisp white bottom strip for SSC, NEET, and Railways forms.
- **Automatic EXIF & GPS Removal:** Applies EXIF rotation first (so photos never flip sideways), then strips all camera/location metadata on encode.
- **Verifiable Privacy Proof:** Requests **0 permissions** — no `INTERNET`, no `STORAGE`. Includes a live in-app `PackageManager` audit screen with a 1-tap button to verify directly in Android System Settings.
- **Built-in + Custom Presets:** Ready-made templates for UPSC, SSC, NTA (JEE/NEET), IBPS/SBI, PAN, and Passport (`presets.json` with `lastVerified` dates) + local custom preset creator.

## Build via GitHub Actions (No PC Required)

1. Create a new public repository on GitHub (e.g. `ZenDoc`) and upload all files from this folder.
2. Go to the **Actions** tab → click **Build & Release ZenDoc APK** → **Run workflow**.
3. GitHub Actions automatically runs all JVM engine unit tests (`gradle testDebugUnitTest`) and compiles `ZenDoc-v1.0.0.apk`.
4. Download the APK from the workflow's **Artifacts** section (or enter a tag like `v1.0.0` to auto-publish a GitHub Release).

### Optional: Persistent Release Signing
To sign APKs with your own persistent key across updates:
1. Run the **Generate Persistent Release Keystore** workflow once and download the private artifact.
2. Add these 4 repository secrets under **Settings → Secrets and variables → Actions**:
   - `KEYSTORE_BASE64` (contents of `keystore_base64.txt`)
   - `KEYSTORE_PASSWORD`
   - `KEY_ALIAS`
   - `KEY_PASSWORD`
3. Delete the temporary keystore workflow run artifact.

## Project Structure

```text
ZenDoc/
├── .github/workflows/
│   ├── build-apk.yml              # Runs unit tests + builds APK + optional Release
│   └── generate-keystore.yml      # Optional persistent .jks generator
├── app/src/main/
│   ├── assets/presets.json        # Exam presets with lastVerified & sourceNote
│   ├── AndroidManifest.xml        # Zero <uses-permission> tags
│   └── java/com/zendoc/studio/
│       ├── engine/                # Pure Kotlin (ResizeEngine, JfifDpiPatcher, SignatureCleanerCore)
│       ├── platform/              # Memory-safe decoder, EXIF rotation, MediaStore saver, Auditor
│       └── ui/                    # Compose screens, Before/After slider, AMOLED Material 3 theme
└── app/src/test/java/com/zendoc/studio/engine/
    ├── ResizeEngineTest.kt
    ├── SignatureCleanerCoreTest.kt
    └── PresetParserTest.kt
```

## License

MIT License © 2026 Rudra Pratap (`rudra94225`)
