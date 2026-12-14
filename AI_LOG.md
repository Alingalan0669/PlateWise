# AI_LOG

Running notes for the Gemini integration. Update this file whenever a decision or
workaround affects the AI calls.

## Model

| Setting | Value |
|---|---|
| Model ID | `gemini-4-hydrogen` (confirmed via ListModels, supports generateContent) |
| Fallback candidate | `gemini-3.5-flash` |
| PLAN `maxOutputTokens` | 16384 |
| STEPS `maxOutputTokens` | 4096 |
| Response MIME type | `application/json` |
| Thinking budget | Not sent. No Gemini API key is configured on this machine, so it could not be tested against the live API. Per plan it was skipped instead of guessing. When a key is added, try a low thinking budget once; if the API rejects `thinkingConfig`, remove it and record the exact error here. |

The model ID lives in one constant in `data/remote/GeminiApi.kt` so it can be swapped
in a single place.

## API key

- Read from `local.properties` (`GEMINI_API_KEY=...`) at build time into
  `BuildConfig.GEMINI_API_KEY`.
- `local.properties` is gitignored. No key is ever committed.
- The build succeeds without the key; the app shows a configuration error instead of
  calling the API when the key is empty.

## Step 1 cleanup (2026-12-13)

- Removed all Firebase code and config: Firebase AI, Auth, Firestore, App Check,
  `google-services` plugin, `firebase_applet_config.xml`, `firebase.json`,
  `firebase-blueprint.json`, `firestore.rules`, `firestore.test.js`, `metadata.json`,
  `.env.example`.
- Removed the old `com.example` package, hardcoded model IDs, and the old prompt.
- New package `com.platewise.app` with a placeholder `MainActivity` and the old theme
  files kept temporarily; they are replaced in Step 2.
- `assembleDebug` passes and produces `app/build/outputs/apk/debug/app-debug.apk`.

## Local build environment

- JDK 17+ (project build), Gradle 9.6.1, AGP 9.3.1, Kotlin 2.3.21, KSP 2.3.15,
  Compose BOM 2026.12.00, Room 2.8.5.
- compileSdk 37.1, minSdk 26, targetSdk 36.
- Android SDK path is set locally in `local.properties` (`sdk.dir=...`), which is gitignored.
- If a machine has low disk space, set `GRADLE_USER_HOME` to a drive with enough free space before running builds.

## Step 2 (2026-12-13)

- No Gemini calls added yet; the model settings above are unchanged.
- Fonts are bundled locally: Poppins Bold/SemiBold (headings) and Inter
  Regular/Medium/SemiBold/Bold (body), from the Google Fonts repo and the official
  Inter 4.1 release. No runtime font download.
- All images are local drawables (vector placeholder meal photo, plate+coin
  launcher icon). No remote image loading.
- Theme, shapes and shared components added under `ui/theme` and `ui/components`.
- `assembleDebug` passes.
- Thinking budget test still pending (Step 3, first real API call).

## Step 3 (2026-12-13)

- The exact system instruction was recovered from the original project message and
  stored once in `data/remote/GeminiPrompts.kt`. The PLAN and STEPS prefixes are
  built in the same file and match the required text word for word.
- REST client: Retrofit + OkHttp + kotlinx.serialization in `data/remote/`.
  - Endpoint: `v1beta/models/{model}:generateContent`.
  - Model IDs are constants: `gemini-4-hydrogen`, fallback `gemini-3.5-flash`.
  - `maxOutputTokens` is 16384 for PLAN and 4096 for STEPS.
  - `responseMimeType = "application/json"`, no response schema.
  - Timeout 60 seconds (connect 20s, read/call 60s, write 30s).
  - No HTTP logging interceptor, because headers carry the API key.
  - 429/503 waits 1.2 seconds and retries once. If the primary model is still busy
    or timed out, the fallback model is tried once.
  - Errors mapped to missing key, offline, timeout, busy, invalid JSON, truncated,
    warning-only, blocked and unknown.
- Parsing: `GeminiJsonParser.kt` accepts nullable `warning`, `days`,
  `cook_time_minutes` and `steps`. Empty days/steps plus a warning become
  `WARNING_ONLY`. `finishReason = MAX_TOKENS` becomes `TRUNCATED`. Markdown fences
  are stripped defensively, but invalid JSON is still an error.
- Domain models are `@Serializable` so Room can store the plan as JSON text.
  Selected option per meal is `Meal.selectedIndex`.
- Room 2.8.5 tables: `saved_plans` (plan JSON, title, budget, days, people,
  created_at), `favorite_recipes`, `recipe_cache`. `PlanRepository` saves, reloads,
  updates on swap, and caches STEPS.
- DataStore stores the last budget, days, people and foods to avoid.
- Pure Kotlin domain: budget summary/meter, per-day and per-person-per-day math,
  chunking (7; 14 = 7+7; 30 = 7+7+8+8 with proportional budget split), over-budget
  retry decision, grocery merging/grouping, swap that keeps checked keys, and
  `formatPeso`.
- Tests: 38 unit tests pass (`testDebugUnitTest`). They cover budget math, chunking,
  over-budget retry, grocery merge/grouping, swap checks, formatting, JSON parsing
  (including a warning-only sample and truncated JSON), and the exact prompt
  prefixes. No test calls the real API.
- `app/src/main/assets/sample_plan.json` added: 7 days, 3 meals, 3 options each.
- `assembleDebug` passes.
- Thinking budget is still not sent, because there is no API key on this machine.

## Step 4 (2026-12-13)

- Prompt verification: the system instruction in `GeminiPrompts.kt` was diffed
  against the instruction from the AI Studio test session (recovered copy). Both
  are 2002 characters and identical apart from trailing whitespace, so the file
  was left unchanged. The PLAN and STEPS prompt prefixes were checked again.
- Fallback model: `gemini-3.5-flash` is used once when `gemini-4-hydrogen` returns
  429/503 twice or times out. `GeminiResult.Success.usedFallback` records whether
  the fallback actually served the request, and `BackupModelNote` is the UI banner
  for "Used backup model". Real screens wire the flag in Step 6.
- Added a fake-API test: primary 503 twice -> fallback success -> `usedFallback`
  true; a primary success stays false. No network call is made.
- Demo rule: `assets/sample_plan.json` is read only by `ui/demo/DemoPlan.kt` and
  only shown behind a "DEMO" badge in the temporary Result screen. It is never
  used for a real generation.
- Navigation and planner screens added. Planner state is tested on the JVM with a
  fake `SettingsStore`; DataStore writes are debounced by 250ms.
- Tests: 54 unit tests pass. `assembleDebug` passes.
- Thinking budget is still not sent; the first live call has to be checked once a
  key exists.

## Step 5a (2026-12-14)

- Split the AI path behind `data/remote/PlanGenerator.kt` so the ViewModel can be
  tested with a fake. `GeminiClient` implements the interface; no test makes a real
  network call.
- `Plan.usedFallback` now comes back from every chunk and is OR-ed into the saved
  plan. The Room row stores it in `saved_plans.used_fallback`; the database is
  version 2 with `MIGRATION_1_2` (`ALTER TABLE ... ADD COLUMN ... DEFAULT 0`).
- Generation orchestration in `PlateWiseViewModel`:
  - 7 days = 1 chunk, 14 = 2x7, 30 = 7/7/8/8 with start days 1/8/15/23;
  - sequential calls, per-chunk progress and typed error state;
  - a failed/malformed chunk gets a chunk-only retry gate; finished days stay;
  - an over-budget week retries once with `stricterBudget = true`; if it is still
    over, the week is kept and an "over budget" warning is saved;
  - warnings and `usedFallback` are aggregated across chunks;
  - Cancel/Back cancels the in-flight job, releases the retry gate and saves nothing;
  - the finished plan is saved once to Room with its real id; Loading exposes that
    id through `LoadingUiState.planReadyId`.
- Loading screen is real now: chunk label ("Week X of N"), progress, typed error
  card, Retry, Cancel, and a clearly labelled Demo entry. Navigation goes
  Loading -> real `result/{planId}`; the Plan tab uses the current real id.
- Build mishap: the first `testDebugUnitTest` after the partial Step 5 edits failed
  to compile. Three code mistakes, all fixed:
  1. `GeminiClient.generatePlan` overrode the interface but kept a default value on
     `stricterBudget`, which Kotlin forbids on an override.
  2. `PlateWiseViewModel` imported `swapOption` from `domain` instead of
     `domain.model`.
  3. Smart casts on `GeminiResult.Success` did not survive two calls, so the code
     was changed to explicit `as` / `as?` casts.
- Test mistake: the first 30-day test expected equal `12,500` shares. The code
  correctly gives `11,666 / 11,666 / 13,333 / 13,335` for a ₱50,000 budget. The
  code was left alone; the test expectation was corrected.
- Tests: 64 unit tests pass (10 suites, 0 failures, 0 skipped).
  `assembleDebug` passes (APK 35,878,291 bytes).
- Not run: live Gemini smoke test because `local.properties` has no
  `GEMINI_API_KEY` in this workspace. The key was never printed. No device/emulator
  was attached, so Loading, Retry, Cancel and the Result UI still need a manual pass.
- Result screen and swap sheet are Step 5b, not this step.

## Step 5b (2026-12-14)

- The Result screen never calls Gemini. It renders the saved plan, including
  `warning` and `usedFallback` from Room, and derives the budget meter with the
  same domain math used during generation. A swap is local and free.
- `usedFallback` is now visible after reopening a saved plan: `BackupModelNote`
  shows "Used backup model" whenever the stored flag is true.
- Warning banner: a red line is built from the over-budget amount, and any Gemini
  warning lines saved on the plan are listed beneath it. Duplicate "over budget"
  lines are removed so the user does not read the same sentence twice.
- Swap sheet uses the three options Gemini already returned; selecting an option
  updates `Meal.selectedIndex` and upserts the same Room row. No extra PLAN call,
  no second save row, no change to prompts, tokens or the model constants.
- Tests: 73 unit tests pass (10 existing suites plus 8 Robolectric/Compose Result
  screen tests, with one added 30-day remainder test), 0 failures, 0 skipped.
  `assembleDebug` passes.
- Still not run: live Gemini smoke test (no `GEMINI_API_KEY`) and on-device visual
  checks (no emulator/device attached). The key was never printed.
- Figma MCP reached its Starter-plan call limit halfway through this step, so the
  final result screen uses the design-kit components, the previously fetched
  screenshot and the swap-sheet metadata. No new colours or fonts were invented.

## Step 6 (2026-12-14)

- No prompt, model or token setting changed in this step. Recipe steps are the same
  STEPS call already defined in Step 3; nothing was added to the system instruction.
- Recipe Detail loads steps lazily:
  - `PlanStore.cachedRecipe(dish)` is checked first; a cache hit makes no network
    call at all;
  - a miss makes one `generateSteps(dish, servings, ingredients)` call through the
    `PlanGenerator` boundary, then writes the result to `recipe_cache` so the next
    visit is free;
  - a typed `GeminiError` leaves the recipe on screen with a Retry action, and Retry
    checks the cache again before calling Gemini.
- `PlanGenerator` now covers both calls (`generatePlan` and `generateSteps`).
  `GeminiClient` implements both; `FakePlanGenerator` records PLAN and STEPS
  requests separately, so tests still never touch the network.
- Favourites store the full recipe (dish, cooking time, steps, source plan id) in
  `favorite_recipes` and are observed as a Flow, so the heart and the Saved screen
  update from the same row. `FavoriteRecipeEntity` is mapped back to `RecipeSteps`
  plus an optional `planId`.
- `PlanStore` gained `deletePlan`, `observeFavorites`, `favoriteRecipe`,
  `cachedRecipe`, `cacheRecipe`, `setFavorite` and `isFavorite`, so the ViewModel
  tests stay Room-free. `RecipeDao.favorite(dish)` was added for the lookup.
- Grocery is derived, never copied: `GroceryUiState` combines the current plan with
  a ViewModel-only `checkedKeys` set, and `buildGroceryList` rebuilds the rows. A
  swap therefore keeps ticks whose keys are still in the plan, and the counter/total
  update on the same frame.
- Saved reads auto-saved Room summaries (title, budget, days, people, date) and
  opens `result/{realId}`. Delete is a two-step in-UI confirmation on the card
  itself; no system dialog is used. Deleting the open plan also clears the Result,
  Grocery and Recipe state that pointed at it.
- Test totals: 92 unit tests pass, 0 failures, 0 skipped (19 new in Step 6:
  6 ViewModel, 5 Recipe Compose, 3 Grocery Compose, 5 Saved Compose).
- Still not run: live Gemini STEPS smoke test (no `GEMINI_API_KEY`) and on-device
  visual checks (no emulator/device attached). The key was never printed.
- Figma MCP is still rate-limited on the Starter plan, so Recipe Detail was built
  from the design kit and the captured design metadata rather than a fresh read.





## Step 7 (2026-12-14)

- Cold start was verified, not rewritten: the newest saved Room plan becomes the
  active plan on launch, and with no saved plans the app falls back to the labelled
  Demo (null active id). ColdStartViewModelTest covers both cases and the
  "delete the open plan" case.
- Back/tab behaviour was verified in code: tabs switch with popUpTo(PLANNER) and
  launchSingleTop (no duplicate stacks), re-tapping the current tab is ignored,
  Saved opens a plan by replacing the tab route, Loading pops back on cancel and on
  process-death restore (GenerationPhase.IDLE), and Result is reached by replacing
  Loading (popUpTo(LOADING) { inclusive = true }).
- Edge cases verified: deleting the currently open plan clears plan/grocery/recipe
  state and falls back to the next saved plan id; double Generate is ignored while a
  generation job is active (new ViewModel test added); long dish names already use
  wrapping/ellipsized Compose text; rotation keeps state in the Activity-scoped
  ViewModel; process death restores planner inputs from DataStore and cold-starts the
  latest saved plan from Room.
- Cleanup: removed the old placeholder comment in es/drawable/meal_placeholder.xml;
  no TODO/FIXME/placeholder text remains in pp/src/main; no unused Firebase/manual
  grocery/login code was found.
- Test cleanup: migrated the four Compose UI tests from deprecated
  ndroidx.compose.ui.test.junit4.createComposeRule to the ...junit4.v2 rule.
  All tests still pass.
- Security scan: no AIza/AQ. key values found in source/resources/docs (only the
  scan-pattern text in DEFENSE_NOTES.md), no key files found, and .gitignore
  covers local.properties, .env*, google-services.json, keystores and key files.
  local.properties exists locally with sdk.dir and a GEMINI_API_KEY line; the
  key was never printed.
- Docs: added README.md (generic setup/build/limitations) and finalized defense
  notes. No git commit/push was made.
- Verification (final): .\gradlew.bat testDebugUnitTest --console=plain -> BUILD
  SUCCESSFUL. .\gradlew.bat assembleDebug --console=plain -> BUILD SUCCESSFUL.
  APK: pp/build/outputs/apk/debug/app-debug.apk.

## Demo consistency bug fix (2026-12-14)

- Symptom: Result demo meter showed `₱1,445 of ₱700 used` (over budget by ₱745).
- Root cause (verified by script): `sample_plan.json` data was inconsistent with the demo budget and with itself. First-option total was ₱1,445 (₱206.43/day average), and 47 option costs did not equal the sum of their ingredient prices (examples: Tapsilog cost 65 vs ingredient sum 62; Monggo with Rice 55 vs 40). The math code was correct; it summed selected options. `DemoPlan.kt` hardcoded the intended demo budget (₱700) but the asset data did not match.
- Fix: regenerated `sample_plan.json` with a script as realistic, internally consistent demo data for ₱700 / 7 days / 1 person. New totals: first-option (selected) total = ₱695, per-day average = ₱99.29, all 63 option costs equal their ingredient-price sums, 7 days x 3 meals x 3 options, max 5 ingredients per dish. Added `sample_recipes.json` with local offline cooking steps and cooking time for every demo dish. Demo recipe route now loads local steps (no Gemini, no cache write, no favorite save). Grocery route shows the demo list with domain math when no real plan exists, with a Demo badge. Demo budget is one constant (`DEMO_BUDGET_PHP = 700`) in `DemoPlan.kt`.
- Tests added: `ui/demo/DemoPlanAssetTest.kt` reads both assets and fails if structure/cost sums/selected total/local steps become inconsistent; also asserts the demo path uses no generator calls (FakePlanGenerator stays at zero).
