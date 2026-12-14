# AI Prompt & Verification Log — PlateWise

## (a) Key prompts used (Antigravity / Google AI Studio / coding agent)

1. **Project setup / migration prompt**
   - "Build PlateWise as a native Android app (Kotlin, Jetpack Compose, Material 3, MVVM + StateFlow, Navigation Compose, Room, DataStore, Retrofit + kotlinx.serialization). Remove old Firebase code, use package `com.platewise.app`, keep local fonts/drawables only, and store `GEMINI_API_KEY` in `local.properties` (never commit/print it)."
2. **Gemini integration prompt**
   - "Implement Gemini REST `generateContent` with model constant `gemini-4-hydrogen` (fallback `gemini-3.5-flash`), PLAN maxOutputTokens 16384, STEPS 4096, 60s timeout, JSON response, 429/503 retry, and parse nullable JSON safely. Keep the exact system instruction and MODE: PLAN / MODE: STEPS prefixes in `GeminiPrompts.kt`."
3. **Chunked generation + UI state prompt**
   - "Generate 7 days as 1 chunk, 14 as 2x7, 30 as 7/7/8/8 with proportional budget split (remainder in last chunk). Show Loading progress, retry only the failed chunk, keep finished days, handle over-budget retry once, then save the final plan to Room."
4. **Result/Grocery/Recipe prompt**
   - "Build Result with budget meter, day chips, meal cards, and swap sheet (swap uses existing options only, no extra Gemini call). Grocery is derived from selected meals (merge/group/checklist). Recipe Detail loads STEPS once, caches in Room, and supports favorite save/delete."
5. **Demo consistency bug-fix prompt**
   - "Fix Demo inconsistency: compute totals with a script, make `sample_plan.json` internally consistent for ₱700/7 days/1 person (first-option total <= ₱700, each option cost = sum of ingredient prices), add local offline demo recipe steps, add tests that fail if demo becomes inconsistent, and keep Demo badge/offline/no-Room/no-Gemini behavior."

## (b) Bugs / layout issues / AI hallucinations caught and fixed

1. **Demo data was inconsistent (AI/content bug)**
   - **Symptom:** Demo Result showed `₱1,445 of ₱700 used`.
   - **Cause (script-verified):** `sample_plan.json` selected first-option total was ₱1,445 (₱206.43/day) and 47 option costs did not match ingredient-price sums. Domain math was correct; the asset data was wrong.
   - **Fix:** Regenerated `sample_plan.json` by script to a consistent ₱700/7-day/1-person demo (first-option total ₱695, ~₱99.29/day, every option cost = ingredient sum). Added local `sample_recipes.json` so demo recipe steps work fully offline. Added `DemoPlanAssetTest` to prevent regression.

2. **Step 5 build/test issues caught during implementation**
   - **Symptom:** `testDebugUnitTest` failed to compile after partial Step 5 edits.
   - **Cause:** (1) Kotlin override had a default parameter (`stricterBudget`) which is not allowed on override; (2) wrong import (`swapOption` from `domain` instead of `domain.model`); (3) unsafe smart cast after repeated `GeminiResult.Success` access.
   - **Fix:** removed default on override, fixed import, used explicit cast/variable. Also corrected a wrong 30-day budget-split test expectation to the real proportional split (`11,666 + 11,666 + 13,333 + 13,335 = 50,000`).

3. **Demo recipe/offline gap found during bug fix**
   - **Symptom/risk:** Demo recipe screen showed “steps not included” and would not satisfy an offline demo recipe check.
   - **Fix:** Added local `sample_recipes.json` and loaded demo steps from assets (no Gemini call, no Room cache write, no favorite save). Kept Demo badge visible.

## (c) What was tested before submission

**Verified in this environment (automated/build):**
- `.\gradlew.bat testDebugUnitTest --console=plain` — PASS (includes budget/chunk/grocery/parser/prompt/ViewModel/Compose screen tests and Demo asset consistency test).
- `.\gradlew.bat assembleDebug --console=plain` — PASS; debug APK built.
- Security checks: no `AIza`/`AQ.` key values in source/resources/docs, no key files committed, `.gitignore` covers `local.properties`/`.env*`/keystores/google-services key files. API key was never printed.

**Manual device/emulator checks to run before final submission (student):**
- Install APK on real Android phone or emulator and launch app.
- Airplane mode/offline-safe: open Demo (Result/Grocery/Recipe) and confirm it works without network.
- Real flow (with valid local API key): generate 7-day plan, retry/cancel behavior, swap meal, grocery checklist updates, recipe steps load/cache, save/delete plan/favorite.
- UI checks: rotation, long dish names, back navigation, tab switching (no duplicate stacks), process death/cold start shows latest saved plan.
- Confirm no API key is shown in screenshots/video/repo.
