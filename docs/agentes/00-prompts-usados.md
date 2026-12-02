# Prompts de invocación enviados a cada subagente

Un agente se forma con **dos prompts distintos**:

1. **El prompt de definición** (*system prompt*): es fijo y está en el archivo `.md` del agente, debajo del frontmatter. Define su papel, sus listas de comprobación y su forma de trabajar. Las traducciones completas están en [`definiciones/`](definiciones/).
2. **El prompt de invocación**: es el encargo concreto que el agente principal le da en cada uso, mediante la herramienta `Agent`. Es lo que recoge **este documento**.

> Los prompts de invocación se enviaron **en inglés**. Aquí aparece primero su **traducción al español** y, en un bloque desplegable, el **texto original enviado**, para poder replicarlo exactamente.

---

## 1. `code-reviewer`

| Parámetro de la invocación | Valor |
|---|---|
| `subagent_type` | `code-reviewer` |
| `description` | `Code review PocketBudget` |
| `model` | no se indicó; se usa el de la definición (`inherit`, el mismo modelo que la sesión principal) |
| `isolation` | no se indicó; trabaja sobre la misma carpeta |
| Ejecución | en segundo plano; el resultado vuelve como informe al agente principal |

**Traducción al español:**

```text
Revisa el proyecto Android de C:\Users\Joaqu\Documents\2DAM\PGL\PocketBudget (Kotlin, Jetpack Compose Material 3, MVVM, Room 2.8.5, Navigation Compose 2.10.2). Es el MVP de un estudiante ("PocketBudget": controlar gastos frente a un presupuesto mensual). El código está en app/src/main/java/com/example/pocketbudget/ (data/, ui/viewmodel, ui/navigation, ui/screens, ui/util, ui/theme) y en app/src/main/res/values/strings.xml.

IMPORTANTE: es una revisión DE SOLO LECTURA. NO edites, escribas ni crees ningún archivo, y NO ejecutes comandos de git que cambien el estado. Si te resulta útil, puedes ejecutar `./gradlew assembleDebug` o `lintDebug` desde la raíz del proyecto con Bash (es un equipo Windows con Git Bash; JAVA_HOME está configurado).

La práctica tiene requisitos obligatorios que TODA sugerencia debe respetar: al menos 1 @Entity; @Dao con CRUD completo y lecturas que devuelvan Flow; RoomDatabase; ViewModel creado mediante un ViewModelProvider.Factory; la UI nunca debe acceder al DAO; rutas tipadas con una sealed class; navegación global con BottomBar; paso de parámetros entre al menos dos pantallas; la UI usa LazyColumn, Card, OutlinedTextField, Checkbox y Text; todos los textos visibles en strings.xml; la app nunca debe cerrarse inesperadamente. No sugieras añadir librerías nuevas (ni Hilt, ni kotlinx.serialization, etc.).

Céntrate en: errores de corrección y riesgos de crash (por ejemplo, casos límite de navegación, estado del deslizar-para-borrar con las keys de LazyColumn, borrar estando en la pantalla de detalle, conversión de números, diálogo del presupuesto, hilos de Room), problemas de ciclo de vida y estado (collectAsState frente a collectAsStateWithLifecycle, rememberSaveable), incumplimientos de las capas de MVVM, textos que sigan escritos en la UI, accesibilidad y code smells claros. Omite los detalles de estilo puros.

Formato de salida (en español): una lista numerada de hallazgos, del más grave al menos grave. Para cada uno: severidad (alta/media/baja), archivo:línea, problema, escenario concreto en el que falla y corrección propuesta (concisa, con un fragmento de código breve si ayuda). Termina con un veredicto general de 2-3 líneas y una lista de lo que ya está bien hecho. El informe completo debe tener menos de ~900 palabras.
```

<details>
<summary>Texto original enviado (inglés)</summary>

```text
Review the Android project at C:\Users\Joaqu\Documents\2DAM\PGL\PocketBudget (Kotlin, Jetpack Compose Material 3, MVVM, Room 2.8.5, Navigation Compose 2.10.2). It is a student MVP ("PocketBudget": track expenses vs a monthly budget). Source is in app/src/main/java/com/example/pocketbudget/ (data/, ui/viewmodel, ui/navigation, ui/screens, ui/util, ui/theme) and app/src/main/res/values/strings.xml.

IMPORTANT: This is a READ-ONLY review. Do NOT edit, write or create any file, and do NOT run git commands that change state. You may run `./gradlew assembleDebug` or `lintDebug` from the project root via Bash if useful (it is a Windows machine with Git Bash; JAVA_HOME is set).

The assignment has hard requirements that MUST be kept by any suggestion: at least 1 @Entity; @Dao with full CRUD returning Flow for reads; RoomDatabase; ViewModel instantiated via a ViewModelProvider.Factory; the UI must never access the DAO; typed routes with a sealed class; global navigation with a BottomBar; parameter passing between at least two screens; UI uses LazyColumn, Card, OutlinedTextField, Checkbox and Text; all user-visible texts in strings.xml; app must never crash. Do not suggest adding new libraries (no Hilt, no kotlinx.serialization, etc.).

Focus on: correctness bugs and crash risks (e.g. navigation edge cases, swipe-to-dismiss state with LazyColumn keys, deleting while on detail screen, number parsing, budget dialog, Room threading), lifecycle/state issues (collectAsState vs collectAsStateWithLifecycle, rememberSaveable), MVVM layering violations, hardcoded strings left in UI, accessibility, and clear code smells. Skip pure style nitpicks.

Output format (in Spanish): a numbered list of findings, most severe first. For each: severidad (alta/media/baja), archivo:línea, problema, escenario concreto en el que falla, y corrección propuesta (concise, with a short code snippet if helpful). End with a 2-3 line overall verdict and a list of things that are already done well. Keep the whole report under ~900 words.
```

</details>

---

## 2. `kotlin-specialist`

| Parámetro de la invocación | Valor |
|---|---|
| `subagent_type` | `kotlin-specialist` |
| `description` | `Apply review fixes in Kotlin` |
| `model` | no se indicó; se usa el de la definición (`sonnet`) |
| `isolation` | no se indicó; edita directamente la carpeta del proyecto |
| Ejecución | en segundo plano, **después** de que terminara `code-reviewer` (en serie, para no editar los mismos archivos a la vez) |
| Entrada | el informe de `code-reviewer`, guardado antes en `docs/agentes/01-code-reviewer-informe.md` |

**Traducción al español:**

```text
Trabajas en el proyecto Android de C:\Users\Joaqu\Documents\2DAM\PGL\PocketBudget (Windows, usa Git Bash; JAVA_HOME configurado; compila con `./gradlew assembleDebug lintDebug --console=plain -q` desde la raíz del proyecto). Kotlin 2.2.10, Compose BOM 2026.02.01 (Material 3), Room 2.8.5, Navigation Compose 2.10.2, Lifecycle 2.11.0. Código: app/src/main/java/com/example/pocketbudget/ (data/, ui/viewmodel/, ui/navigation/PocketBudgetNav.kt, ui/screens/{HomeScreen,ExpenseDetailScreen,ExpenseFormScreen,StatsScreen}.kt, ui/util/Formatters.kt) y app/src/main/res/values/strings.xml. Lee los archivos antes de editarlos.

Un agente code-reviewer ha hecho un informe; sus hallazgos están en docs/agentes/01-code-reviewer-informe.md (léelo). Aplica estas correcciones:

1+2. Doble toque / navegar durante las transiciones: usa `androidx.lifecycle.compose.dropUnlessResumed { ... }` en los callbacks de navegación de PocketBudgetNav.kt (volver desde el detalle, volver desde el formulario, ir a editar, ir a añadir, pulsar un gasto). En el formulario, añade también un flag `saving` (rememberSaveable) que desactive el botón de guardar tras el primer toque.
3. Carrera en modo edición: el botón de guardar debe estar desactivado mientras `isEditing && existing == null`.
4. Presupuesto mensual: totalSpent, remainingBudget y categoryBreakdown de BudgetViewModel deben contar solo los gastos del mes natural ACTUAL (usa java.util.Calendar o java.time; minSdk es 33, así que java.time sirve). La lista de Inicio sigue mostrando todos los gastos. NO cambies las firmas del DAO. Mantén el código sencillo y que un estudiante pueda explicarlo.
5. Añade `fun parseAmount(input: String): Double?` en ui/util/Formatters.kt: quita espacios, acepta coma o punto, rechaza valores no finitos, exige > 0 y <= 1_000_000, y redondea a 2 decimales. Úsala en el formulario y en el diálogo del presupuesto (el presupuesto puede ser 0: escribe una variante o un parámetro que permita el cero).
6. Sustituye todos los `collectAsState()` por `collectAsStateWithLifecycle()`. Añade la dependencia explícita `androidx-lifecycle-runtime-compose = { group = "androidx.lifecycle", name = "lifecycle-runtime-compose", version.ref = "lifecycleRuntimeKtx" }` a gradle/libs.versions.toml e `implementation(libs.androidx.lifecycle.runtime.compose)` en app/build.gradle.kts (ya es una dependencia transitiva con la misma versión; así solo se declara).
7. Deslizar para borrar en Inicio: muestra un Snackbar "Gasto eliminado" con la acción "Deshacer" (textos en strings.xml). Deshacer vuelve a insertar la misma entidad (mismo id) con una nueva función del ViewModel `restoreExpense(expense)` → repository.insert (insert ya usa REPLACE). El SnackbarHost va en el Scaffold de HomeScreen.
8. Guarda el presupuesto como los bits del Long (`putLong(KEY_BUDGET_BITS, value.toRawBits())`, leído con `Double.fromBits`), y si no existe la clave nueva lee la antigua de tipo Float.
9. Diálogo del presupuesto: rellénalo con formatAmountForInput(monthlyBudget); muestra isError + supportingText (recurso de texto) cuando la entrada no sea válida.
10. StatsScreen: sustituye `"${category.emoji}  ${label}"` por un recurso con formato de strings.xml. Formulario: cuando la descripción esté vacía, marca también el campo de descripción con isError.
11. Accesibilidad: los botones de categoría usan `Modifier.selectable(selected, role = Role.RadioButton)` dentro de un contenedor de fila con `Modifier.selectableGroup()` (en lugar de Surface onClick); los Text de emojis decorativos llevan `Modifier.clearAndSetSemantics {}`.
13. Formatters: no crees NumberFormat/SimpleDateFormat en cada llamada (guárdalos en val privados; solo se usan en el hilo principal: añade un comentario que lo diga).

Restricciones obligatorias (requisitos de la práctica, DEBEN seguir cumpliéndose): ≥1 @Entity; @Dao con CRUD completo y lecturas con Flow; RoomDatabase; ViewModel creado mediante BudgetViewModelFactory (ViewModelProvider.Factory) en MainActivity; la UI nunca importa ni usa el DAO ni AppDatabase; rutas tipadas mediante `sealed class Screen`; BottomBar; `expenseId` pasado al Detalle y al Formulario; las pantallas siguen usando LazyColumn, Card, OutlinedTextField, Checkbox y Text; TODO el texto visible en strings.xml (en español); ninguna librería de terceros nueva; no cambies el esquema de la entidad de Room (no hace falta subir la versión de la BD). Mantén el estilo de comentarios existente (KDoc y comentarios en español) y añade comentarios breves en español que expliquen cada corrección para que el estudiante pueda defenderla oralmente. NO ejecutes ningún comando de git. NO toques README.md ni docs/.

Al terminar, el proyecto DEBE compilar: ejecuta `./gradlew assembleDebug lintDebug --console=plain -q` y corrige los errores hasta que pase.

Informe final (en español, menos de ~700 palabras): para cada corrección numerada, indica los archivos/funciones cambiados y una línea que explique cómo funciona; después, el resultado de la compilación y de lint; después, lo que hayas decidido NO hacer y por qué.
```

<details>
<summary>Texto original enviado (inglés)</summary>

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

</details>

---

## 3. `readme-generator`

| Parámetro de la invocación | Valor |
|---|---|
| `subagent_type` | `readme-generator` |
| `description` | `Regenerate README with agents` |
| `model` | no se indicó; se usa el de la definición (`sonnet`) |
| `isolation` | no se indicó |
| Ejecución | en segundo plano, después de verificar y hacer commit del trabajo de `kotlin-specialist` |

**Traducción al español:**

```text
Reescribe C:\Users\Joaqu\Documents\2DAM\PGL\PocketBudget\README.md (en español) para una práctica Android de un estudiante (PocketBudget: Kotlin + Jetpack Compose + MVVM + Room + Navigation). Basa todo estrictamente en el contenido real del repositorio: lee el README.md actual, el código de app/src/main/java/com/example/pocketbudget/, app/src/main/res/values/strings.xml, gradle/libs.versions.toml, app/build.gradle.kts, `git log`, docs/screenshots/ (lista los archivos) y TODOS los archivos de docs/agentes/ (00-prompts-usados.md, 01-code-reviewer-informe.md, 02-kotlin-specialist-cambios.md). Lee también los archivos de definición de los dos agentes C:\Users\Joaqu\.claude\agents\code-reviewer.md y C:\Users\Joaqu\.claude\agents\kotlin-specialist.md (frontmatter y encabezados de sección), y tu propia definición C:\Users\Joaqu\.claude\agents\readme-generator.md. No inventes comandos, versiones, funcionalidades ni resultados que no estén en esas fuentes.

CONSERVA todo lo valioso del README actual: cómo ejecutarlo, tabla de versiones, estructura del proyecto, explicación de la arquitectura MVVM/Room (Flow → StateFlow → collectAsStateWithLifecycle; actualiza cualquier mención a collectAsState según el código actual), navegación (sealed class, rutas, paso del parámetro expenseId, BottomBar), checklist de requisitos, alcance frente a los mockups de la UT1 (mantén la nota de pendiente: el estudiante debe añadir mockup_home.png / mockup_add.png / mockup_stats.png en docs/screenshots/), las tablas de capturas comparativas de los 2 AVD (Pixel 9a y Medium Phone; mantén las rutas <img> existentes), la tabla de pruebas, el historial de git, cómo subir a GitHub y la guía de preguntas para la defensa oral. Actualiza lo que cambió tras las correcciones de los agentes: el presupuesto ahora se calcula solo con los gastos del mes actual; la validación con parseAmount; deslizar para borrar tiene Snackbar "Deshacer"; la validación del diálogo del presupuesto; el presupuesto guardado como bits de un Long; dropUnlessResumed; añade las capturas nuevas docs/screenshots/pixel9a_undo_snackbar.png y pixel9a_budget_error.png; añade a la sección de pruebas las pruebas de regresión de 02-kotlin-specialist-cambios.md; añade 2-3 preguntas de defensa sobre dropUnlessResumed, collectAsStateWithLifecycle y el filtro del mes actual.

SUSTITUYE la sección "Uso de IA" por una sección completa y detallada que permita a cualquiera replicar el proceso. Debe contener:
1. Herramientas: Claude Code CLI (agente principal, modelo Claude Opus 5.5) y los subagentes.
2. Un diagrama/flujo ordenado: agente principal → code-reviewer (informe de solo lectura) → el agente principal guarda el informe en docs/agentes/01 → kotlin-specialist aplica las correcciones → el agente principal verifica (compilación + lint + pruebas en emulador) y hace commit → readme-generator escribe este README. Indica que los agentes se ejecutaron en serie (no en paralelo) para no editar los mismos archivos, y que el agente principal hizo los commits (a los subagentes se les dijo que no ejecutaran git).
3. Para CADA uno de los 3 agentes (code-reviewer, kotlin-specialist, readme-generator), una subsección con:
   a) "Definición del agente": la ubicación `~/.claude/agents/<nombre>.md`, una tabla con sus parámetros del frontmatter tal y como están en el archivo (name, description, tools, model) y una breve explicación de qué significa cada parámetro (name = identificador usado como subagent_type; description = cuándo debe usarlo el agente principal; tools = herramientas que puede usar; model = modelo con el que se ejecuta: inherit = el mismo que la sesión principal, sonnet = Claude Sonnet), más la lista de encabezados de sección de su system prompt (por ejemplo, checklist, "Communication Protocol", "Development Workflow"...).
   b) "Parámetros de la invocación": tabla con subagent_type, description, cambio de modelo (ninguno), aislamiento (ninguno), modo de ejecución (segundo plano) y entrada proporcionada. Para code-reviewer y kotlin-specialist tómalos de docs/agentes/00-prompts-usados.md y enlaza a ese archivo para el prompt exacto (no vuelvas a pegar los prompts completos). Para readme-generator: subagent_type `readme-generator`, description `Regenerate README with agents`, sin cambio de modelo, sin aislamiento, en segundo plano; entrada = esta petición (resúmela brevemente).
   c) "Qué hizo": resumen conciso: para code-reviewer, los 13 hallazgos en una tabla compacta (#, severidad, problema) + veredicto, con enlace a docs/agentes/01-code-reviewer-informe.md; para kotlin-specialist, la tabla de correcciones aplicadas + lo que decidió no hacer + los resultados de la verificación, con enlace a docs/agentes/02-kotlin-specialist-cambios.md; para readme-generator, lo que hizo en este README.
4. "Cómo replicarlo": paso a paso (instalar Claude Code; copiar los archivos .md de los agentes en ~/.claude/agents/ o en .claude/agents/ del proyecto; abrir la carpeta del proyecto; pedir al agente principal que lance cada agente con el prompt de 00-prompts-usados.md; verificar con ./gradlew assembleDebug lintDebug y en el emulador).
5. Mantén la declaración honesta de que todo el código generado se ha revisado y que el estudiante debe poder explicarlo en la defensa oral, y de que el agente principal verificó el trabajo de cada agente en lugar de fiarse de su informe.

Formato: Markdown claro con índice, tablas y bloques de código; sin abusar de los emojis; que no quede inflado: un documento completo pero legible. Modifica solo README.md; NO modifiques ningún otro archivo y NO ejecutes comandos de git (ni add, ni commit, ni push). Al terminar, responde con un resumen breve (en español) de las secciones del README y de lo que no hayas podido verificar.
```

<details>
<summary>Texto original enviado (inglés)</summary>

```text
Rewrite C:\Users\Joaqu\Documents\2DAM\PGL\PocketBudget\README.md (in Spanish) for a student Android assignment (PocketBudget: Kotlin + Jetpack Compose + MVVM + Room + Navigation). Base everything strictly on the repository's real content: read the current README.md, the source in app/src/main/java/com/example/pocketbudget/, app/src/main/res/values/strings.xml, gradle/libs.versions.toml, app/build.gradle.kts, `git log`, docs/screenshots/ (list the files), and ALL files in docs/agentes/ (00-prompts-usados.md, 01-code-reviewer-informe.md, 02-kotlin-specialist-cambios.md). Also read the two agent definition files C:\Users\Joaqu\.claude\agents\code-reviewer.md and C:\Users\Joaqu\.claude\agents\kotlin-specialist.md (frontmatter + section headings), and your own definition C:\Users\Joaqu\.claude\agents\readme-generator.md. Do not invent commands, versions, features or results that are not in these sources.

KEEP everything valuable from the current README: how to run, tech versions table, project structure, MVVM/Room architecture explanation (Flow → StateFlow → collectAsStateWithLifecycle — update any mention of collectAsState to the current code), navigation (sealed class, routes, expenseId parameter passing, BottomBar), requirements checklist, scope vs UT1 mockups (keep the pending note: mockup_home.png / mockup_add.png / mockup_stats.png must be added by the student to docs/screenshots/), the comparison screenshot tables for the 2 AVDs (Pixel 9a and Medium Phone — keep the existing <img> paths), the tests table, git history, how to push to GitHub, and the oral-defense Q&A guide. Update content that changed after the agents' fixes: budget is now computed with expenses of the current month only; parseAmount validation; swipe delete has Snackbar "Deshacer"; budget dialog validation; budget stored as Long bits; dropUnlessResumed; add new screenshots docs/screenshots/pixel9a_undo_snackbar.png and pixel9a_budget_error.png; add the regression tests from 02-kotlin-specialist-cambios.md to the tests section; add 2-3 defense questions about dropUnlessResumed, collectAsStateWithLifecycle and the current-month filter.

REPLACE the "Uso de IA" section with a complete, detailed section that lets anyone replicate the process. It must contain:
1. Tools: Claude Code CLI (main agent, model Claude Opus 5.5) and the subagents.
2. A diagram/ordered workflow: main agent → code-reviewer (read-only report) → main agent saves report to docs/agentes/01 → kotlin-specialist applies fixes → main agent verifies (build + lint + emulator tests) and commits → readme-generator writes this README. State that agents ran sequentially (not in parallel) to avoid editing the same files, and that the main agent did the git commits (subagents were told not to run git).
3. For EACH of the 3 agents (code-reviewer, kotlin-specialist, readme-generator), a subsection with:
   a) "Definición del agente" — the location `~/.claude/agents/<name>.md`, a table with its frontmatter parameters exactly as in the file (name, description, tools, model) and a short explanation of what each parameter means (name = identifier used as subagent_type; description = when the main agent should use it; tools = tools it is allowed to use; model = model it runs on: inherit = same as main session, sonnet = Claude Sonnet), plus the list of section headings of its system prompt (e.g. checklist, "Communication Protocol", "Development Workflow"...).
   b) "Parámetros de la invocación" — table: subagent_type, description, model override (none), isolation (none), run mode (background), input given. For code-reviewer and kotlin-specialist take these from docs/agentes/00-prompts-usados.md and link to that file for the exact prompt (do not paste the full prompts again). For readme-generator: subagent_type `readme-generator`, description `Regenerate README with agents`, no model override, no isolation, background; input = this request (summarize it briefly).
   c) "Qué hizo" — concise summary: for code-reviewer the 13 findings in a compact table (#, severity, problem) + verdict, linking to docs/agentes/01-code-reviewer-informe.md; for kotlin-specialist the table of applied fixes + what it decided not to do + the verification results, linking to docs/agentes/02-kotlin-specialist-cambios.md; for readme-generator, what it did to this README.
4. "Cómo replicarlo": step-by-step (install Claude Code; copy the agent .md files into ~/.claude/agents/ or .claude/agents/ of the project; open the project folder; ask the main agent to launch each agent with the prompt from 00-prompts-usados.md; verify with ./gradlew assembleDebug lintDebug and on the emulator).
5. Keep the honest statement that all generated code was reviewed and must be explainable by the student in the oral defense, and that the main agent verified each agent's work instead of trusting its report.

Formatting: clear Markdown with a table of contents, tables, code blocks; no emojis overload; don't make it bloated — aim for a thorough but readable document. Only modify README.md — do NOT modify any other file, and do NOT run git commands (no add/commit/push). When finished, reply with a short summary (in Spanish) of the README sections and anything you could not verify.
```

</details>
