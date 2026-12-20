# Saathi App Images Folder (`app_images/`)

All images used across the Saathi Android app live in this dedicated folder (`../../app_images` from `android/app/build.gradle.kts`) and are bundled automatically into the APK when you run `./build-apk.sh` or Gradle.

To replace any placeholder later, drop your own image (`.png`, `.jpg`, `.jpeg`, or `.webp`) here using the **same base name**:

| File | Where It Appears | Recommended Aspect / Notes |
|---|---|---|
| `01_saathi_logo.png` | Persistent top navigation bar & Loading screen header | 1:1 square (`512x512`), transparent or glass-friendly icon |
| `02_loading_screen_placeholder.png` | Main hero illustration on the initial **Loading Screen** | 4:3 or vertical card art (`960x720` or `1080x1080`) |
| `03_onboarding_banner_placeholder.png` | Banner card at the top of the **Onboarding / Setup Screen** | Wide banner (`960x420`) |
| `04_user_profile_avatar_placeholder.png` | Top-right **User Icon** in the persistent top nav bar & User Profile screen | 1:1 square (`384x384`) |

> Tip: You can swap `.png` for `.jpg` / `.jpeg` / `.webp` (just keep the numbered prefix such as `02_loading_screen_placeholder.jpg` and remove the old `.png` so there is only one file per prefix).
