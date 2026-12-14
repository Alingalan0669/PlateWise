# PlateWise

PlateWise is a native Android app that helps Filipino households plan a week of meals around a budget. It generates a meal plan with Gemini, shows estimated meal costs, lets the user swap a meal for another option, builds a grocery list from the selected meals, and saves plans/recipes locally.

## What it does

- Plans 7, 14, or 30 days of meals for a budget and household size.
- Shows a budget meter (used, left/over) and per-day/per-person values.
- Lets the user swap a meal using options already returned by Gemini (no extra AI call).
- Builds a grocery list from the selected meals and keeps checked items when a swap keeps the same ingredient.
- Saves plans, favorites, and recipe-step cache locally on device.
- Includes a clearly labeled Demo/sample plan for offline preview.

## Setup

1. Install **JDK 17+** and the Android SDK (Android Studio is the easiest way).
2. Create `local.properties` in the project root (this file is gitignored):

   ```properties
   sdk.dir=/path/to/Android/Sdk
   GEMINI_API_KEY=your_gemini_api_key_here
   ```

   - Use your local Android SDK path for `sdk.dir`.
   - Add your own Gemini API key for `GEMINI_API_KEY`.
   - Do not commit `local.properties` or share the key.

3. Make sure `JAVA_HOME` points to a JDK 17+ installation.

## Build

Run unit tests:

```bash
./gradlew.bat testDebugUnitTest --console=plain
```

Build the debug APK:

```bash
./gradlew.bat assembleDebug --console=plain
```

On macOS/Linux use `./gradlew` instead of `gradlew.bat`.

## Tech stack

- Kotlin, Jetpack Compose, Material 3
- MVVM with `ViewModel` + `StateFlow`
- Navigation Compose
- Room (saved plans, favorites, recipe-step cache)
- DataStore (last planner inputs)
- Retrofit + kotlinx.serialization (Gemini REST API)
- minSdk 26

## Limitations

- A Gemini API key is required for real plan/recipe generation; without it the app can still show the labeled Demo plan.
- The Gemini key is stored in local build config for this school project. An APK can be reverse engineered, so a production app should call Gemini through a backend that holds the key.
- Meal costs are estimates from the generated plan, not live store prices.
- Grocery quantities/prices are based on generated plan data and simple local merging (not a full inventory system).
- No login, cloud sync, Firebase, or manual grocery entry.
- Recipe step completion is in-memory UI state (not persisted).

## Notes

- The app uses local drawables/fonts only.
- Gemini model/prompt settings are kept in code constants (see `AI_LOG.md` and `DEFENSE_NOTES.md`).
