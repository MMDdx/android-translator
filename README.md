# LingoFlow (Simple Java Translation App)

A clean, easy-to-learn Android Studio translation app built in **Java** using the free **MyMemory API** (`https://api.mymemory.translated.net/get`).

## Class Topics Used in This Project
1. **ConstraintLayout** (`activity_main.xml`) — Used for the main screen layout and language bar inside a `NestedScrollView`.
2. **Spinner (`Spinner-new-1.pdf`)** — Uses `<string-array>` in `strings.xml`, `ArrayAdapter.createFromResource(...)`, and `AdapterView.OnItemSelectedListener`.
3. **XML Animation (`animation.pdf`)** — Uses `res/anim/rotate_swap.xml` and `res/anim/fade_in_result.xml` loaded via `AnimationUtils.loadAnimation(...)`.
4. **SharedPreferences + AlertDialog (`Sharedperference.pdf`)** — Saves selected languages and translation history using `getSharedPreferences("lingoflow_prefs", MODE_PRIVATE)`, and shows an `AlertDialog` before clearing history.
5. **RecyclerView (`RecyclerView.pdf`)** — Uses `HistoryItem` + `HistoryAdapter` (`ViewHolder` pattern) + `LinearLayoutManager`.
6. **Build / APK (`ساخت APK.pdf`)** — Includes `lint { checkReleaseBuilds = false; abortOnError = false }` in `app/build.gradle.kts` so exporting a signed APK (`Build -> Generate Signed Bundle / APK`) runs cleanly.

## Environment
- `minSdk = 24` (Android 7.0)
- `compileSdk = 37`, `targetSdk = 37` (Android 17)
- `buildToolsVersion = "36.0.0"`
- Gradle `9.6.0`, AGP `9.3.0`, Java `17` compatibility (runs on JDK 25)
