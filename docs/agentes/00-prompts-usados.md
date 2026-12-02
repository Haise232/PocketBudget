# Prompts exactos enviados a cada subagente

Estos son los textos, sin editar, que el agente principal (Claude Code) pasó a cada subagente en la herramienta `Agent`.
Para replicar el proceso, basta con lanzar cada agente con el mismo `subagent_type` y el mismo prompt.

---

## 1. `code-reviewer`

| Parámetro de la invocación | Valor |
|---|---|
| `subagent_type` | `code-reviewer` |
| `description` | `Code review PocketBudget` |
| `model` | no se indicó: se usa el de la definición (`inherit`, el mismo modelo que la sesión principal) |
| `isolation` | no se indicó: trabaja sobre la misma carpeta |
| Ejecución | en segundo plano; el resultado vuelve como informe al agente principal |

```text
Review the Android project at C:\Users\Joaqu\Documents\2DAM\PGL\PocketBudget (Kotlin, Jetpack Compose Material 3, MVVM, Room 2.8.5, Navigation Compose 2.10.2). It is a student MVP ("PocketBudget": track expenses vs a monthly budget). Source is in app/src/main/java/com/example/pocketbudget/ (data/, ui/viewmodel, ui/navigation, ui/screens, ui/util, ui/theme) and app/src/main/res/values/strings.xml.

IMPORTANT: This is a READ-ONLY review. Do NOT edit, write or create any file, and do NOT run git commands that change state. You may run `./gradlew assembleDebug` or `lintDebug` from the project root via Bash if useful (it is a Windows machine with Git Bash; JAVA_HOME is set).

The assignment has hard requirements that MUST be kept by any suggestion: at least 1 @Entity; @Dao with full CRUD returning Flow for reads; RoomDatabase; ViewModel instantiated via a ViewModelProvider.Factory; the UI must never access the DAO; typed routes with a sealed class; global navigation with a BottomBar; parameter passing between at least two screens; UI uses LazyColumn, Card, OutlinedTextField, Checkbox and Text; all user-visible texts in strings.xml; app must never crash. Do not suggest adding new libraries (no Hilt, no kotlinx.serialization, etc.).

Focus on: correctness bugs and crash risks (e.g. navigation edge cases, swipe-to-dismiss state with LazyColumn keys, deleting while on detail screen, number parsing, budget dialog, Room threading), lifecycle/state issues (collectAsState vs collectAsStateWithLifecycle, rememberSaveable), MVVM layering violations, hardcoded strings left in UI, accessibility, and clear code smells. Skip pure style nitpicks.

Output format (in Spanish): a numbered list of findings, most severe first. For each: severidad (alta/media/baja), archivo:línea, problema, escenario concreto en el que falla, y corrección propuesta (concise, with a short code snippet if helpful). End with a 2-3 line overall verdict and a list of things that are already done well. Keep the whole report under ~900 words.
```

---

## 2. `kotlin-specialist`

| Parámetro de la invocación | Valor |
|---|---|
| `subagent_type` | `kotlin-specialist` |
| `description` | `Apply review fixes in Kotlin` |
| `model` | no se indicó: se usa el de la definición (`sonnet`) |
| `isolation` | no se indicó: edita directamente la carpeta del proyecto |
| Ejecución | en segundo plano, **después** de que terminara `code-reviewer` (en serie, para no editar los mismos archivos a la vez) |
| Entrada | el informe de `code-reviewer`, guardado antes en `docs/agentes/01-code-reviewer-informe.md` |

```text
You are working on the Android project at C:\Users\Joaqu\Documents\2DAM\PGL\PocketBudget (Windows, use Git Bash; JAVA_HOME set; build with `./gradlew assembleDebug lintDebug --console=plain -q` from the project root). Kotlin 2.2.10, Compose BOM 2026.02.01 (Material 3), Room 2.8.5, Navigation Compose 2.10.2, Lifecycle 2.11.0. Source: app/src/main/java/com/example/pocketbudget/ (data/, ui/viewmodel/, ui/navigation/PocketBudgetNav.kt, ui/screens/{HomeScreen,ExpenseDetailScreen,ExpenseFormScreen,StatsScreen}.kt, ui/util/Formatters.kt) and app/src/main/res/values/strings.xml. Read the files before editing.

A code-reviewer agent produced a report; its findings are in docs/agentes/01-code-reviewer-informe.md (read it). Implement these fixes:

1+2. Double-tap / navigation during transitions: use `androidx.lifecycle.compose.dropUnlessResumed { ... }` for navigation callbacks in PocketBudgetNav.kt (detail back, form back, edit navigation, add navigation, expense click). In the form, also add a `saving` flag (rememberSaveable) that disables the save button after the first tap.
3. Edit-mode race: the save button must be disabled while `isEditing && existing == null`.
4. Monthly budget: totalSpent, remainingBudget and categoryBreakdown in BudgetViewModel must only count expenses of the CURRENT calendar month (use java.util.Calendar or java.time — minSdk is 33 so java.time is fine). The Home list keeps showing all expenses. Do NOT change the DAO signatures. Keep the code simple and explainable by a student.
5. Add `fun parseAmount(input: String): Double?` in ui/util/Formatters.kt: trims, accepts comma or dot, rejects non-finite, requires > 0 and <= 1_000_000, rounds to 2 decimals. Use it in the form and in the budget dialog (budget may be 0 → write a small variant or parameter allowing zero).
6. Replace all `collectAsState()` with `collectAsStateWithLifecycle()`. Add an explicit dependency `androidx-lifecycle-runtime-compose = { group = "androidx.lifecycle", name = "lifecycle-runtime-compose", version.ref = "lifecycleRuntimeKtx" }` to gradle/libs.versions.toml and `implementation(libs.androidx.lifecycle.runtime.compose)` in app/build.gradle.kts (it is already a transitive dep at the same version; this just declares it).
7. Swipe-to-delete on Home: show a Snackbar "Gasto eliminado" with action "Deshacer" (strings in strings.xml). Undo re-inserts the same entity (same id) via a new ViewModel function `restoreExpense(expense)` → repository.insert (insert already uses REPLACE). The Snackbar host goes in HomeScreen's Scaffold.
8. Store the budget as Long raw bits (`putLong(KEY_BUDGET_BITS, value.toRawBits())`, read with `Double.fromBits`), falling back to reading the old Float key if the new key is missing.
9. Budget dialog: prefill with formatAmountForInput(monthlyBudget); show isError + supportingText (string resource) when the input is invalid.
10. StatsScreen: replace `"${category.emoji}  ${label}"` with a strings.xml format resource. Form: when description is blank, mark the description field isError too.
11. Accessibility: category chips use `Modifier.selectable(selected, role = Role.RadioButton)` inside a `Modifier.selectableGroup()` row container (instead of Surface onClick); decorative emoji Texts get `Modifier.clearAndSetSemantics {}`.
13. Formatters: avoid creating NumberFormat/SimpleDateFormat on every call (cache in private vals; they are only used on the main thread — add a comment saying so).

Hard constraints (school assignment requirements, MUST remain true): ≥1 @Entity; @Dao full CRUD with Flow reads; RoomDatabase; ViewModel created through BudgetViewModelFactory (ViewModelProvider.Factory) in MainActivity; UI never imports/uses the DAO or AppDatabase; typed routes via `sealed class Screen`; BottomBar; `expenseId` passed to Detail and Form; screens still use LazyColumn, Card, OutlinedTextField, Checkbox, Text; ALL user-visible text in strings.xml (Spanish); no new third-party libraries; do not change the Room entity schema (no DB version bump needed). Keep existing comments style (Spanish KDoc/comments) and add short Spanish comments explaining each fix so the student can defend it orally. Do NOT run any git commands. Do NOT touch README.md or docs/.

When done, the project MUST compile: run `./gradlew assembleDebug lintDebug --console=plain -q` and fix any errors until it passes. 

Final report (in Spanish, under ~700 words): for each numbered fix, list the files/functions changed and a one-line explanation of how it works; then the build/lint result; then anything you decided NOT to do and why.
```
