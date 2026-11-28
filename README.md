# Book — Android PDF Reader starter

Android Studio project for the **Book** PDF reader.

## Current starter features
- Import PDF files with Android's document picker
- Offline PDF page rendering using Android `PdfRenderer`
- Previous / next page navigation
- Dark, warm-toned reader interface
- 2D / 3D mode selector UI
- Initial annotation overlay scaffold and reading tool controls

## Honest implementation status
This is a starter build, not a finished production reader. The 3D mode selector is currently a placeholder; a realistic interactive page-curl renderer still needs implementation and device testing. Highlighting text accurately, persistent pen annotations, bookmarks, search, and zooming the rendered page also need completion. Do not treat the current source as a fully working feature-complete reader.

## Build an APK
### Android Studio
1. Open this folder in Android Studio.
2. Install Android SDK Platform 35 if prompted.
3. Sync Gradle.
4. Select **Build > Build Bundle(s) / APK(s) > Build APK(s)**.
5. The debug APK will be under `app/build/outputs/apk/debug/`.

### GitHub Actions (cloud build)
1. Create a GitHub repository and upload this project.
2. Push the files to the `main` branch.
3. Open the repository's **Actions** tab.
4. Run **Build Book APK** (or let the workflow run after push).
5. Download the `Book-debug-apk` artifact from the completed workflow run.

The APK produced by this workflow is a debug APK for testing, not a Play Store release.

Package: `com.genetic.book`
Minimum Android: 8.0 (API 26)
