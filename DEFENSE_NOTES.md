# Defense Notes

Short, plain-English notes on how PlateWise is built. Update the step log at the
bottom of this file at the end of every step.

## 1. Navigation

- Files: `ui/nav/PlateWiseNavHost.kt`, `ui/nav/Routes.kt`
- Uses Navigation Compose. Routes: `welcome`, `planner`, `loading`,
  `result/{planId}`, `recipe/{planId}/{day}/{meal}`, `favorite/{dish}`, `grocery`,
  `saved`.
- Welcome is always the start destination for this school build; there is no
  "already seen it" flag. Get Started pushes the planner, and Back returns to
  Welcome.
- The floating bottom bar (Plan | Grocery | Saved) appears only on `result`,
  `grocery` and `saved`. Those screens reserve 128dp of bottom padding so the
  bar and the system navigation bar never cover content.
- Every meal card opens the recipe route as a full screen. Back returns to the
  result the user came from.
- Back from `loading` returns to the planner. The real Gemini call will live in
  the ViewModel scope, so leaving the screen cancels it (Step 5).

## 2. State with ViewModel and StateFlow

- File: `ui/planner/PlateWiseViewModel.kt` (one shared ViewModel for the whole app),
  created once in `MainActivity` with `by viewModels { ... }`, so it survives
  rotation.
- The ViewModel holds UI state in `MutableStateFlow` and exposes read-only
  `StateFlow`. Step 4 has `planner: StateFlow<PlannerUiState>`; later steps add
  plan, grocery and saved state to the same class.
- Screens read state with `collectAsStateWithLifecycle()` and call ViewModel
  functions for actions (`onBudgetChanged`, `selectPreset`, `adjustPeople`,
  `selectDays`, and later `generatePlan`, `swapOption`, `toggleGroceryItem`).
- Planner values are saved through the `SettingsStore` interface
  (`data/local/UserPreferences.kt` wraps DataStore). The interface keeps the
  ViewModel testable on the JVM without Android or DataStore.
- Why: one copy of the plan for Result, Grocery and Saved, and Compose screens
  stay free of business logic.

## 3. Gemini call flow

- Files: `data/remote/GeminiApi.kt` (Retrofit interface + endpoint + model
  constants), `data/remote/GeminiClient.kt` (request building, retries, error
  mapping), `data/remote/GeminiPrompts.kt` (the one system instruction + prompt
  prefixes), `data/remote/GeminiModels.kt` (`@Serializable` request/response
  classes), `data/remote/GeminiJsonParser.kt` (nullable JSON parsing),
  `data/remote/GeminiResult.kt` (error types).
- Model ID is one constant: `gemini-4-hydrogen` (fallback: `gemini-3.5-flash`).
- Call 1 (PLAN): system instruction + `MODE: PLAN...` prompt, asks for
  `application/json`, `maxOutputTokens = 16384`.
- Call 2 (STEPS): `MODE: STEPS...` prompt with the chosen dish and ingredients,
  `maxOutputTokens = 4096`.
- The key is sent in the `x-goog-api-key` header, read from
  `BuildConfig.GEMINI_API_KEY`.
- Timeout is 60 seconds. HTTP 429/503 waits 1.2 seconds and retries once; if the
  main model is still busy or times out, the fallback model is tried once.
- Fallback model: the fallback is `gemini-3.5-flash`. It is the same endpoint and
  the same request; only the model ID changes. It triggers only after the primary
  model (`gemini-4-hydrogen`) returns 429/503 twice (first try + one 1.2s retry)
  or times out. It is tried once, not looped.
- `GeminiResult.Success` has `usedFallback: Boolean`. `GeminiClient` sets it to
  true only when the retry actually ran on the fallback model, so a normal primary
  success is never mislabeled. `ui/components/BackupModelNote.kt` renders the
  "Used backup model" note; Result passes the flag in Step 6, after the real
  result state exists.
- Responses are parsed with kotlinx.serialization. Empty or invalid JSON is an
  error, `MAX_TOKENS` is treated as truncated, and a warning with no days/steps is
  a warning-only error. All of them show Retry.
- 14 and 30 days are generated week by week. The 30-day budget is split by days
  (7/7/8/8), and the loading screen shows "Week X of N".

## 4. Budget and grocery logic (pure Kotlin)

- Files: `domain/BudgetMath.kt`, `domain/PlanChunker.kt`,
  `domain/OverBudgetPolicy.kt`, `domain/GroceryList.kt`, `domain/Format.kt`.
- Total cost = sum of the selected option cost for every meal
  (`Meal.selectedIndex`).
- Per day = weekly budget / number of days; per person per day = per day / people.
- Over budget = total > weekly budget. The meter and the red warning use this check.
- If one week is over budget, that week is retried once with a stricter cost
  reminder. If it is still over, the plan is kept and a warning is shown.
- Grocery list is built only from selected options: duplicate items are merged and
  rows are grouped by the category returned by Gemini. Swaps rebuild the list with
  the old checked item names, so unchanged items stay ticked.
- `domain/Format.kt` has `formatPeso()` with thousands separators.

## 5. Room (local storage)

- Files: `data/local/AppDatabase.kt`, `data/local/Daos.kt`,
  `data/local/Entities.kt`, `data/PlanRepository.kt`.
- `saved_plans`: plan JSON as text plus title, budget, days, people and createdAt.
  Generated plans are saved automatically; swaps update the same row, so Result and
  Saved always show the same record.
- `favorite_recipes`: recipes saved with the heart button, including their steps.
- `recipe_cache`: STEPS results per dish, so reopening a recipe does not call Gemini
  again.
- `data/local/UserPreferences.kt` (DataStore) remembers the last budget, days,
  people and foods to avoid. It stores settings only, not the plan. The ViewModel
  depends on the `SettingsStore` interface, not directly on DataStore.

## 6. API key security

- The key is stored in `local.properties`, which is gitignored, and read at build
  time in `app/build.gradle.kts` into `BuildConfig.GEMINI_API_KEY`.
- No key is written in Kotlin code or XML resources. `.gitignore` blocks
  `local.properties`, `.env*`, `google-services.json`, keystores and key files.
- Leak scan: the working tree has no `AIza`/`AQ.` keys and no key files. This folder
  has no `.git` directory, so there is no git history to scan.
- Honest limitation for the defense: any key shipped inside an APK can be extracted.
  For production the call should go through a small server that holds the key; for
  this school project the key is kept out of the repository and in local config.

## Step log

### Step 1 - Firebase removal and new project base

- Removed all Firebase code/config, old `com.example` code and the hardcoded
  model/prompt. New package `com.platewise.app`, Gradle deps, `local.properties`
  key wiring, `AI_LOG.md`. `assembleDebug` passes.

### Step 2 - Theme, shared components and launcher icon

- Poppins (headings) and Inter (body) bundled as local fonts.
- PlateWise colours, 24dp card shapes, pill buttons.
- Shared components: primary/secondary button, choice chip, glass card, meal card,
  labelled input, floating bottom tab bar. Each has a Compose `@Preview`.
- Launcher icon is a white plate with an orange peso coin (adaptive + monochrome).
- `assembleDebug` passes. Temporary design-kit screen in `MainActivity` shows the
  components on device; it is replaced by real navigation in Step 4.

### Step 3 - Models, storage, Gemini client and domain logic

- `@Serializable` plan models in `domain/model/Plan.kt`; every field the model may
  leave out is nullable, and the selected dish is `Meal.selectedIndex`.
- Gemini client uses Retrofit/OkHttp with the key header, 60s timeout, one busy
  retry, fallback model, and clear error kinds. The exact system instruction and
  prompt prefixes are one place in `GeminiPrompts.kt`.
- JSON parser handles warning-only, invalid and truncated responses.
- Room: saved plans, favorite recipes, cached recipe steps. DataStore: last budget,
  days, people, avoid text.
- Pure Kotlin budget/chunk/grocery/swap logic, with `formatPeso()` moved out of
  `MealCard.kt`.
- 38 unit tests pass. `assembleDebug` passes. `sample_plan.json` is in assets.
- Thinking budget is not sent yet because no API key is configured on this machine.

### Step 4 - Navigation shell, Welcome and Planner

- Prompt check: `PLATEWISE_SYSTEM_INSTRUCTION` in `GeminiPrompts.kt` was compared
  against the system instruction recovered from the AI Studio test session. Both
  are 2002 characters and identical apart from trailing whitespace; the PLAN and
  STEPS prefixes were re-checked word for word, so nothing had to change.
- Fallback: `GeminiResult.Success.usedFallback` is set by `GeminiClient` when the
  request succeeded on `gemini-3.5-flash` after the primary was busy twice or timed
  out. `BackupModelNote` is the ready-made "Used backup model" banner; Step 6 only
  has to pass the flag from the result state.
- Navigation shell with seven routes and the floating bottom bar on Result,
  Grocery and Saved only. Recipe is full screen. Back works from Loading, Recipe
  and the planner.
- Welcome screen: local photo, dark gradient, plate+coin logo, "Eat well. Spend
  wise.", orange Get Started. It always shows; no skip flag.
- Planner: large peso field with `PesoVisualTransformation` (state stores digits
  only, commas are display-only), clear button, 500/1,000/2,000 chips that deselect
  on custom typing, -/+100 steppers with a 0 floor, 7/14/30 day chips, people
  counter 1-10, optional foods to avoid, live "≈ ₱X per day for N days" helper,
  orange note under ₱20 per person per day, and Generate disabled only when the
  budget is empty or zero. Values above `Int.MAX_VALUE` are ignored rather than
  allowed to overflow into a silent zero.
- DataStore now sits behind `SettingsStore`. The ViewModel loads the last budget,
  days, people and avoid text, debounces writes by 250ms, and keeps values typed
  before the first read. `MainActivity` creates the ViewModel with a factory, so
  rotation keeps the form state.
- Every interactive control used here is at least 48dp tall; screens use
  `WindowInsets.safeDrawing`; text uses wrapping instead of fixed heights.
- Demo rule: `sample_plan.json` is read only by `ui/demo/DemoPlan.kt`. The only
  caller is the temporary Result placeholder, which shows a "DEMO" badge, and the
  Loading placeholder labels its link "Demo: preview sample result". Real screens
  must not read the asset.
- Tests: 54 unit tests pass (13 new planner/state tests, 2 fallback-client tests,
  1 new formatting test). No test calls the real API. `assembleDebug` passes
  (APK 35,878,291 bytes).
- Placeholders: Loading, Result, Grocery, Saved and Recipe are clearly marked
  temporary. Real generation, swaps, recipes and grocery behaviour arrive in Steps
  5-7.
- Known follow-ups: the demo result always uses plan id 0 (real ids arrive with
  Room saving); the fallback flag is not persisted with a plan yet, so a banner
  after reopening from Saved will be decided in Step 6; a device was not attached,
  so manual UI checks still need to be run on an emulator/phone.

### Step 5a - Chunked generation, Room v2 and the real Loading screen

- `PlanGenerator` is the fakeable boundary. `GeminiClient` implements it and stays
  the only class that touches the network. Tests use `FakePlanGenerator`.
- The ViewModel runs the PLAN calls one week at a time:
  - 7 days = `Week 1 of 1`;
  - 14 days = `7 + 7` with start days 1 and 8;
  - 30 days = `7 + 7 + 8 + 8` with start days 1/8/15/23.
  Day numbers are renumbered after each chunk so the saved plan always has
  1..N, even if Gemini restarts at day 1.
- Chunk retry: a network error, warning-only answer or wrong number of days puts
  only that week into `WAITING_RETRY`. Days already finished stay in memory, so
  Retry never regenerates older weeks. Cancel/Back cancels the active call or the
  retry gate and saves nothing.
- Over-budget policy: the first over-budget week is retried once with the stricter
  prompt. If it is still over, the week is kept and the plan gets a warning. The
  meter and banner read the final selected totals, so the user can swap a meal.
- `usedFallback` is OR-ed across all chunks and stored on the plan. Room is now
  version 2 with `MIGRATION_1_2` adding `saved_plans.used_fallback INTEGER NOT NULL
  DEFAULT 0`, so installed v1 data survives.
- Loading screen: chunk label, completed days, typed error title/message, Retry,
  Cancel and a labelled Demo entry. When Room returns the saved row,
  `planReadyId` sends navigation to `result/{realId}`; the Plan tab also uses that
  id instead of the demo id.
- 30-day budget split: for each non-last week the code uses
  `budget * weekDays / totalDays` (integer division); the last week gets
  `budget - alreadyAllocated`. For ₱50,000 that is
  `11,666 + 11,666 + 13,333 + 13,335 = 50,000` exactly.
- Build history worth remembering: partial edits first broke compilation (default
  argument on an override, wrong `swapOption` import, unsafe smart cast), and one
  test had the wrong expected 30-day split. The code fix stayed limited to those
  mistakes; the test was corrected to the real proportional values.
- Tests: 64 unit tests pass, 0 skipped. `assembleDebug` passes. Live call and
  on-device UI checks are still pending (no API key, no attached device).

### Step 5b - Real Result screen and swap sheet

- Result is a stateless screen fed by `PlanUiState`. It derives `BudgetSummary` from
  the plan with domain code, so a swap changes the meter on the same frame.
- Header shows the plan length, budget and people; the DEMO badge and sample note
  appear only for the asset-loaded demo (id 0).
- Budget meter: "₱X of ₱Y used" plus `₱Z left` / `Over by ₱Z`, a capped progress
  track, and per-day/per-person text. Green normally, red as soon as
  `BudgetSummary.isOverBudget` is true.
- Status banner: one red message when the plan is over budget, plus any Gemini
  warning lines (duplicate "over budget" lines are dropped).
- `BackupModelNote` appears when the saved `usedFallback` flag is true.
- Day chips are single-select `ChoiceChip`s in a horizontal list. Meal cards show
  breakfast, lunch and dinner in that order for the selected day, and tapping a
  card opens the Recipe stub with that day and meal.
- Swap sheet: the current meal's three Gemini options, the chosen one marked, and
  "Keep current meal". Selecting an option closes the sheet, updates
  `Meal.selectedIndex` through `Plan.swapOption`, recomputes totals in domain code
  and upserts the same Room row. Demo plans never get swap actions because they are
  not stored.
- The deprecated `rememberModalBottomSheetState` was replaced with the current
  `rememberBottomSheetState(initialValue = SheetValue.Hidden)` API in Material 3
  1.5.0.
- Touch targets: chips and sheet rows are at least 48dp; the meal-card Swap pill was
  raised to 48dp; screens use `WindowInsets.safeDrawing`; the result list reserves
  128dp for the floating tab bar; long dish names wrap or ellipsize instead of
  clipping.
- Tests: 8 new Compose/Robolectric tests in `ResultScreenTest` cover the meter text,
  the red/green threshold, backup note on/off, warning banner, day-chip selection,
  and demo badge on/off. A new chunker test locks the ₱50,000 30-day split to
  `11,666 + 11,666 + 13,333 + 13,335 = 50,000`. Total 73 tests pass, 0 skipped.
  `assembleDebug` passes.
- Manual checks still pending: no API key and no attached device. Figma MCP hit its
  Starter-plan call limit, so the screen was finished from the design kit and the
  already-fetched design data.

### Step 6 - Recipe Detail, Grocery and Saved

- Recipe Detail (`ui/recipe/RecipeScreen.kt`) is a stateless screen driven by
  `RecipeUiState`. It shows the hero photo, back button, dish name, cost/time/serving
  chips, an ingredient checklist with quantity and price, and numbered step cards.
  The dish, cost, servings and ingredients come from the plan's selected option, so
  it never re-asks Gemini for data the plan already has.
- Steps are lazily loaded by `PlateWiseViewModel.loadSteps`:
  - `planStore.cachedRecipe(dish)` first; a hit means zero Gemini calls;
  - on a miss, exactly one `generateSteps` call with the required
    `MODE: STEPS. Dish: ... Servings: ... Ingredients: ...` prompt, then the result
    is written to `recipe_cache`;
  - a failure is stored as a typed `GeminiError` on the state, and the Retry button
    reuses the same recipe state (and checks the cache again first).
- Tapping a step toggles `doneSteps` in the ViewModel only: a green check, line
  through and 50% fade. It is deliberately not persisted, so a later visit starts
  fresh.
- Save Recipe is a sticky bottom pill with a heart. The heart fills from the Room
  `isFavorite(dish)` check, and tapping it inserts/deletes the full recipe row
  (`favorite_recipes`), which the Saved screen observes.
- Grocery (`ui/grocery/GroceryScreen.kt`) is a projection of state, not a copy:
  `GroceryUiState.list` calls `buildGroceryList(plan, checkedKeys)` on read.
  Ingredients are merged by normalised name and grouped in the domain category
  order. Checking an item only adds its key to a ViewModel set, so a swap rebuilds
  the list and keeps ticks whose keys survive. The header counter, progress bar and
  sticky peso total are computed from that rebuilt list.
- Empty Grocery state appears when there is no plan; a plan with no ingredients gets
  its own short message and the same "Plan a week" action.
- Saved (`ui/saved/SavedScreen.kt`) lists Room plan summaries with title, budget,
  days, people and date, and opens `result/{realId}`. Favourites are listed below
  and open the cached recipe through `favorite/{dish}` (or the plan's matching dish
  when the source plan still exists). Both sections have their own empty state.
- Delete is built into the card: the trash button turns the card into
  "Delete this plan?" with Keep/Delete buttons. No `AlertDialog` or system dialog is
  used. Deleting the currently open plan clears `PlanUiState`, the grocery ticks and
  any recipe that pointed at it.
- `PlanStore` now also covers recipe cache, favourites and plan deletion. This keeps
  the ViewModel tests on the JVM (fake generator + fake store) while the production
  implementation stays Room-backed.
- Demo: the demo recipe route is rendered from the bundled sample plan with the DEMO
  badge; it never calls Gemini, never caches and never saves a favourite. The demo
  has no steps, and the screen says so instead of calling the API.
- Tests: 19 new tests, 92 total, 0 failures, 0 skipped. They cover cache hit vs miss,
  one STEPS call, typed error + Retry, favourite persistence/removal, grocery counter
  and ticks across a swap, Saved deletion (including the in-UI confirm), recipe step
  toggling, and both Saved/Grocery empty states.
- `assembleDebug` passes. Manual on-device checks and the live STEPS call are still
  pending (no emulator/device, no `GEMINI_API_KEY`); the key was never printed.



### Step 7 - Cold start, back handling, cleanup and release prep

- Cold start verified (no rewrite): on launch the ViewModel reads Room plan summaries
  and makes the newest saved plan current, so Plan/Grocery show real data without
  opening Saved. If there are no saved plans, the active id stays null and the app
  uses the clearly labelled Demo only as fallback.
- FakePlanStore summaries are sorted by createdAt descending, matching
  PlanDao.observeAll() (ORDER BY created_at DESC).
- Back handling verified: bottom tabs are flat above the planner
  (popUpTo(PLANNER) + launchSingleTop), current-tab re-tap does nothing, Saved
  opens a plan by replacing the tab route, Back from Result returns to Planner,
  Loading cancel pops back, and process-death restore of Loading (IDLE) pops back
  to Planner instead of showing a dead spinner.
- Edge cases verified: delete-open-plan clears plan/grocery/recipe state; double
  Generate is ignored while a generation job is active; long dish names wrap/ellipsize
  in Compose; rotation keeps state in the Activity-scoped ViewModel; process death
  keeps planner inputs (DataStore) and latest saved plan (Room).
- Cleanup: removed placeholder comment text in meal_placeholder.xml; no TODO/FIXME
  placeholders remain in pp/src/main; no unused Firebase/login/manual-grocery code.
- Security: no real API key values in tracked/source files, no key files, .gitignore
  covers local secrets; local.properties keeps sdk.dir and GEMINI_API_KEY
  locally (key never printed).
- Docs: added README.md with generic setup/build instructions (JDK 17+, local
  local.properties with sdk.dir and GEMINI_API_KEY) and no personal machine
  paths.
- Verification: unit tests pass and debug APK builds. The only test-code change was
  migrating deprecated Compose createComposeRule to junit4.v2 after confirming
  tests still pass.

## Demo (offline, local assets)

- Demo data lives in `app/src/main/assets/sample_plan.json` (plan) and
  `app/src/main/assets/sample_recipes.json` (local cooking steps/times).
- `ui/demo/DemoPlan.kt` loads the plan from assets and applies one demo constant set:
  `DEMO_BUDGET_PHP = 700`, `DEMO_DAYS = 7`, `DEMO_PEOPLE = 1`. It never calls Gemini.
- Result/Grocery totals are computed by the same domain math as real plans
  (`selectedTotal` / `buildGroceryList` / budget summary). No separate hardcoded totals.
- Demo Recipe opens local steps from the recipes asset (no Gemini call, no Room cache
  write, no favorite save). Grocery shows the demo list when no real plan exists.
- The Demo badge is shown on demo Result/Recipe/Grocery screens. The demo is never
  saved to Room.
