# PocketBudget

MVP de una app Android para **controlar los gastos personales frente a un presupuesto mensual**.

Hecha con **Kotlin + Jetpack Compose (Material 3)**, arquitectura **MVVM**, **Navigation Compose** con rutas tipadas y persistencia local con **Room**.

<p align="center">
  <img src="docs/screenshots/pixel9a_home.png" width="230"/>
  <img src="docs/screenshots/pixel9a_detail.png" width="230"/>
  <img src="docs/screenshots/pixel9a_stats.png" width="230"/>
</p>

## Índice

1. [Cómo ejecutarlo](#1-cómo-ejecutarlo)
2. [Tecnologías y versiones](#2-tecnologías-y-versiones)
3. [Estructura del proyecto](#3-estructura-del-proyecto)
4. [Arquitectura MVVM + Room](#4-arquitectura-mvvm--room)
5. [Navegación](#5-navegación)
6. [Checklist de requisitos técnicos](#6-checklist-de-requisitos-técnicos)
7. [Alcance implementado respecto a los mockups de la UT1](#7-alcance-implementado-respecto-a-los-mockups-de-la-ut1)
8. [Capturas comparativas en 2 emuladores](#8-capturas-comparativas-mockup-ut1-vs-app-real)
9. [Pruebas realizadas](#9-pruebas-realizadas)
10. [Uso de IA: agentes y cómo replicarlo](#10-uso-de-ia)
11. [Historial de Git](#11-historial-de-git)
12. [Guía rápida para la defensa oral](#12-guía-rápida-para-la-defensa-oral)

---

## 1. Cómo ejecutarlo

**Desde Android Studio**

1. `File > Open…` y elegir la carpeta `PocketBudget`.
2. Esperar a que termine *Gradle Sync*.
3. Elegir un emulador con **Android 13 (API 33) o superior** (`minSdk = 33`).
4. Pulsar **Run 'app'**.

**Desde la terminal**

```bash
./gradlew assembleDebug                 # genera app/build/outputs/apk/debug/app-debug.apk
adb install -r app/build/outputs/apk/debug/app-debug.apk
adb shell am start -n com.example.pocketbudget/.MainActivity
```

Para compilar y pasar lint a la vez: `./gradlew assembleDebug lintDebug`.

> La primera vez la app arranca vacía, con un presupuesto por defecto de **500 €**. Pulsa el lápiz de la tarjeta verde para cambiarlo (se valida: de 0 a 1.000.000 €) y **"Añadir gasto"** para crear el primer gasto.

---

## 2. Tecnologías y versiones

Las versiones están en `gradle/libs.versions.toml`.

| Componente | Versión |
|---|---|
| Android Gradle Plugin | 9.5.1 |
| Gradle (wrapper) | 9.6.0 |
| Kotlin / Compose Compiler | 2.2.10 |
| KSP (para el compilador de Room) | 2.2.10-2.0.2 |
| Compose BOM (Material 3) | 2026.02.01 |
| Room (`runtime`, `ktx`, `compiler`) | 2.8.5 |
| Navigation Compose | 2.10.2 |
| Lifecycle (ViewModel y `lifecycle-runtime-compose`) | 2.11.0 |
| JDK usado para compilar | 21 |
| `minSdk` / `targetSdk` / `compileSdk` | 33 / 37 / 37 |

---

## 3. Estructura del proyecto

```
app/src/main/java/com/example/pocketbudget/
├── MainActivity.kt                    ← crea el ViewModel con la Factory y lanza la UI
├── data/                              ← CAPA DE DATOS
│   ├── ExpenseEntity.kt               ← @Entity  (tabla "expenses")
│   ├── ExpenseDao.kt                  ← @Dao     (CRUD completo con Flow)
│   ├── AppDatabase.kt                 ← RoomDatabase (Singleton)
│   ├── ExpenseRepository.kt           ← intermediario DAO ↔ ViewModel
│   └── ExpenseCategory.kt             ← enum de categorías (texto en strings.xml)
└── ui/
    ├── viewmodel/
    │   ├── BudgetViewModel.kt         ← estado (StateFlow) y lógica
    │   └── BudgetViewModelFactory.kt  ← ViewModelProvider.Factory
    ├── navigation/
    │   └── PocketBudgetNav.kt         ← sealed class Screen + NavHost + BottomBar
    ├── screens/
    │   ├── HomeScreen.kt              ← Inicio: resumen + LazyColumn de gastos
    │   ├── ExpenseDetailScreen.kt     ← Detalle (recibe expenseId)
    │   ├── ExpenseFormScreen.kt       ← Alta / edición (recibe expenseId opcional)
    │   └── StatsScreen.kt             ← Estadísticas por categoría
    ├── theme/                         ← colores verde menta, tema claro/oscuro
    └── util/Formatters.kt             ← formato de moneda/fecha (es-ES) y parseAmount()

app/src/main/res/values/strings.xml    ← TODOS los textos de la interfaz
docs/screenshots/                      ← capturas usadas en este README
docs/agentes/                          ← prompts, informe y cambios de los subagentes de IA
scripts/ui.sh                          ← script adb para automatizar las capturas
```

---

## 4. Arquitectura MVVM + Room

### 4.1 Flujo de datos

```
┌──────────────┐   eventos (onClick…)   ┌──────────────────┐  suspend / Flow  ┌───────────────────┐        ┌───────────┐       ┌────────────┐
│  UI Compose  │ ─────────────────────▶ │ BudgetViewModel  │ ───────────────▶ │ ExpenseRepository │ ─────▶ │ ExpenseDao│ ────▶ │ Room/SQLite│
│  (screens/)  │ ◀───────────────────── │  (StateFlow)     │ ◀─────────────── │                   │ ◀───── │  (Flow)   │ ◀──── │            │
└──────────────┘ collectAsStateWith-    └──────────────────┘                  └───────────────────┘        └───────────┘       └────────────┘
                 Lifecycle()
```

1. **Lectura:** el DAO devuelve `Flow<List<ExpenseEntity>>`. El ViewModel lo convierte en `StateFlow` con `stateIn(viewModelScope, WhileSubscribed(5000), …)`. La pantalla lo lee con `collectAsStateWithLifecycle()`, que deja de recoger el `Flow` cuando la app pasa a segundo plano (así `WhileSubscribed(5000)` puede parar de verdad la consulta a Room). Cuando Room cambia, el `Flow` emite y Compose recompone solo.
2. **Escritura:** la pantalla llama a una función del ViewModel (`saveExpense`, `deleteExpense`, `restoreExpense`, `setRecurring`…). El ViewModel lanza una corrutina en `viewModelScope` y llama al repositorio, que llama al DAO (`suspend`). No hace falta "refrescar" la lista: el `Flow` de lectura emite el nuevo estado.
3. **Datos derivados:** `totalSpent`, `remainingBudget` y `categoryBreakdown` se calculan en el ViewModel con `map` y `combine` sobre los `Flow`, no en la UI. **Solo cuentan los gastos del mes natural actual**: el flujo privado `currentMonthExpenses` filtra `date >= startOfCurrentMonthMillis()` (con `java.time.LocalDate` y `ZoneId`). La lista de Inicio sigue mostrando todos los gastos y el DAO no cambia.
4. **Deshacer borrado:** al deslizar para borrar, `HomeScreen` muestra un `Snackbar` "Gasto eliminado" con la acción "Deshacer", que llama a `viewModel.restoreExpense(expense)`: vuelve a insertar la misma entidad (mismo `id`; `insert` usa `REPLACE`).

### 4.2 Piezas de Room

**`ExpenseEntity`** (tabla `expenses`)

| Campo | Tipo | Notas |
|---|---|---|
| `id` | `Long` | `@PrimaryKey(autoGenerate = true)` |
| `title` | `String` | descripción del gasto |
| `amount` | `Double` | importe en € |
| `category` | `String` | clave del enum `ExpenseCategory` (`"FOOD"`, `"TRANSPORT"`…). Se guarda la clave y no el texto, para que no dependa del idioma |
| `isRecurring` | `Boolean` | "Gasto fijo mensual". Se marca con un `Checkbox` |
| `date` | `Long` | `System.currentTimeMillis()` al crearlo |

**`ExpenseDao`** (CRUD completo)

| Operación | Método | Tipo |
|---|---|---|
| **C**reate | `insertExpense(expense)` | `suspend`, `@Insert(onConflict = REPLACE)` |
| **R**ead (todos) | `getAllExpenses()` | `Flow<List<ExpenseEntity>>`, ordenados por fecha descendente |
| **R**ead (uno) | `getExpenseById(id)` | `Flow<ExpenseEntity?>` |
| **U**pdate | `updateExpense(expense)` | `suspend`, `@Update` |
| **D**elete | `deleteExpense(expense)` / `deleteExpenseById(id)` | `suspend`, `@Delete` / `@Query` |

**`AppDatabase`**
- `@Database(entities = [ExpenseEntity::class], version = 2)`.
- Singleton con `@Volatile` + `synchronized`, para que solo haya una conexión.
- `fallbackToDestructiveMigration(dropAllTables = true)`: si cambia el esquema, se recrea la base de datos en lugar de cerrar la app (decisión de MVP; en producción se escribiría una `Migration`).

### 4.3 ViewModel y Factory

`BudgetViewModel` **recibe sus dependencias por constructor**: `ExpenseRepository` y `SharedPreferences`, donde se guarda el presupuesto. Como Android no sabe crear un ViewModel con parámetros, se usa una **`ViewModelProvider.Factory`**:

```kotlin
// MainActivity.kt
val viewModel = ViewModelProvider(
    this,
    BudgetViewModelFactory(application)
)[BudgetViewModel::class.java]
```

```kotlin
// BudgetViewModelFactory.kt (resumen)
override fun <T : ViewModel> create(modelClass: Class<T>): T {
    val dao = AppDatabase.getDatabase(application).expenseDao()
    val prefs = application.getSharedPreferences(...)
    return BudgetViewModel(ExpenseRepository(dao), prefs) as T
}
```

- El ViewModel queda guardado en el `ViewModelStore` de la Activity, así que **sobrevive a la rotación**.
- **La UI nunca ve el DAO.** Las pantallas solo reciben `BudgetViewModel`, el ViewModel solo conoce `ExpenseRepository`, y la Factory es el único sitio que crea la base de datos.
- **Presupuesto:** se guarda en `SharedPreferences` como `Long` con `toRawBits()` (clave `monthly_budget_bits`) y se lee con `Double.fromBits`, sin la pérdida de precisión de `Float`. Si la clave nueva no existe, se lee la antigua `monthly_budget` (`Float`) para conservar el valor ya guardado.

### 4.4 Estado de la UI

- Patrón *state hoisting*: cada pantalla tiene un composable "con ViewModel" (`HomeScreen`) y otro "sin estado" que recibe datos y lambdas (`HomeScreenContent`). El segundo es el que se usa en los `@Preview`.
- El formulario usa `rememberSaveable`, así que no se pierde lo escrito al girar la pantalla (comprobado; ver sección 9).
- **Validación de importes:** `parseAmount(input, allowZero = false)` en `ui/util/Formatters.kt` hace `trim`, acepta coma o punto, rechaza `NaN` e infinito (que `toDoubleOrNull()` sí acepta), exige `0 < importe <= 1.000.000` (o `>= 0` con `allowZero = true`, para el presupuesto) y redondea a 2 decimales. La usan el formulario y el diálogo de presupuesto.
- **Diálogo de presupuesto:** se rellena con `formatAmountForInput()` y, si el valor no es válido, muestra `isError` + `supportingText` ("Introduce un importe válido (0 o más, máximo 1.000.000)").
- **Formulario:** el botón de guardar se desactiva tras el primer toque (flag `saving`, `rememberSaveable`) y mientras se edita un gasto que aún no ha cargado (`isEditing && existing == null`). Si la descripción está vacía, su campo también se marca con `isError`.
- **Accesibilidad:** las categorías usan `selectableGroup()` + `Modifier.selectable(role = Role.RadioButton)`, y los emojis decorativos `clearAndSetSemantics {}`.
- `Formatters.kt` crea `NumberFormat` y `SimpleDateFormat` una sola vez (`val` privados), porque solo se usan desde el hilo principal.

---

## 5. Navegación

### 5.1 Rutas tipadas con `sealed class`

```kotlin
sealed class Screen(val route: String) {
    data object Home  : Screen("home")
    data object Stats : Screen("stats")
    data object ExpenseDetail : Screen("expense_detail/{expenseId}") {           // parámetro obligatorio
        fun createRoute(expenseId: Long) = "expense_detail/$expenseId"
    }
    data object ExpenseForm : Screen("expense_form?expenseId={expenseId}") {     // parámetro opcional
        fun createRoute(expenseId: Long = NEW_EXPENSE_ID) = "expense_form?expenseId=$expenseId"
    }
}
```

Las rutas no se escriben a mano en el código: siempre se usa `Screen.X.route` o `Screen.X.createRoute(id)`.

### 5.2 Mapa de pantallas

```
          BottomBar (navegación global)
        ┌──────────────┬──────────────┐
        │   Inicio     │ Estadísticas │
        └──────┬───────┴──────────────┘
               │
   ┌───────────┼──────────────────────────┐
   │ FAB "Añadir gasto"                   │ pulsar un gasto
   ▼                                      ▼
ExpenseForm(expenseId = -1)        ExpenseDetail(expenseId)
   (alta)                                 │ botón "Editar"
                                          ▼
                                   ExpenseForm(expenseId)
                                      (edición)
```

### 5.3 Paso de parámetros (≥ 2 pantallas)

| Origen → destino | Parámetro | Cómo se lee |
|---|---|---|
| Inicio → **Detalle** | `expenseId: Long` (obligatorio) | `navArgument("expenseId") { type = NavType.LongType }` → `backStackEntry.arguments?.getLong(...)` |
| Detalle → **Formulario (edición)** | `expenseId: Long` (opcional, `defaultValue = -1`) | Igual. `-1` significa "gasto nuevo" |

Con el id, cada pantalla pide el gasto al ViewModel (`viewModel.getExpense(id)`, que devuelve un `Flow`).

### 5.4 Evitar navegar dos veces (`dropUnlessResumed`)

Un doble toque durante la animación de transición podía lanzar la navegación dos veces (dos `popBackStack()` dejaban la pantalla en blanco). Ahora los callbacks de navegación sin parámetros (`onNavigateToAdd`, `onNavigateBack` del detalle y del formulario…) van envueltos en `dropUnlessResumed { … }` (`androidx.lifecycle.compose`), que **ignora el toque si la pantalla no está en estado `RESUMED`**. Los callbacks que reciben un id (`onExpenseClick(id)`, `onEdit(id)`) no pueden usarlo, así que comprueban a mano `backStackEntry.lifecycle.currentState == Lifecycle.State.RESUMED`.

### 5.5 BottomBar

- `NavigationBar` con **Inicio** y **Estadísticas**. Solo se muestra en esas dos pantallas.
- Al cambiar de pestaña se usa `popUpTo(startDestination) { saveState = true }`, `launchSingleTop` y `restoreState`, para no acumular pantallas en la pila y conservar el scroll de cada pestaña.

---

## 6. Checklist de requisitos técnicos

| Requisito del enunciado | OK | Dónde está |
|---|:---:|---|
| Al menos 1 `@Entity` | ✅ | `data/ExpenseEntity.kt` |
| 1 `@Dao` con CRUD completo y `Flow` | ✅ | `data/ExpenseDao.kt` (ver tabla 4.2) |
| `RoomDatabase` | ✅ | `data/AppDatabase.kt` |
| ViewModel creado con `ViewModelProvider.Factory` | ✅ | `ui/viewmodel/BudgetViewModelFactory.kt` + `MainActivity.kt` |
| Prohibido acceder al DAO desde la UI | ✅ | Repositorio intermedio; `ui/screens/*` no importa nada de `ExpenseDao` ni `AppDatabase` (comprobado con `grep`, sección 9.1) |
| Rutas tipadas con `sealed class` | ✅ | `Screen` en `ui/navigation/PocketBudgetNav.kt` |
| Navegación global con BottomBar | ✅ | `NavigationBar` en `PocketBudgetNav.kt` |
| Paso de parámetros entre al menos 2 pantallas | ✅ | `expenseId` → Detalle y → Formulario de edición |
| `LazyColumn` | ✅ | `HomeScreen.kt` (gastos), `StatsScreen.kt` (categorías) |
| `Card` | ✅ | Tarjeta de presupuesto, cada gasto, detalle, formulario, estadísticas |
| `OutlinedTextField` | ✅ | Descripción e importe (`ExpenseFormScreen.kt`), diálogo de presupuesto (`HomeScreen.kt`) |
| `Checkbox` | ✅ | "Gasto fijo" en `ExpenseFormScreen.kt` y `ExpenseDetailScreen.kt` (en el detalle hace `UPDATE` en Room al instante) |
| `Text` | ✅ | Todas las pantallas |
| Textos externalizados en `strings.xml` | ✅ | Todo con `stringResource(R.string.…)`; categorías con `@StringRes`; textos con formato tipo `%1$d%% del presupuesto utilizado` y `stats_category_title` |
| Compila y se ejecuta sin crashes | ✅ | `./gradlew assembleDebug lintDebug` sin errores; probado en 2 AVD con el buffer de crashes de `logcat` vacío (sección 9) |
| `.gitignore` e historial progresivo | ✅ | `.gitignore` (excluye `build/`, `.gradle/`, `local.properties`, `.kotlin/`…) y `.gitattributes`; ver sección 11 |

---

## 7. Alcance implementado respecto a los mockups de la UT1

| Pantalla del mockup | Estado | Qué hace en la app |
|---|---|---|
| **Inicio** | ✅ Implementada | Tarjeta con presupuesto mensual (editable con el lápiz, con validación), gastado, disponible y barra de progreso; estas cifras cuentan solo los gastos **del mes actual**. Se pone roja al pasar del 80 % y la tarjeta cambia de color si te pasas del presupuesto. Lista de movimientos (`LazyColumn` de `Card`) con emoji de categoría, fecha, importe y etiqueta "Fijo". Pulsar abre el detalle y deslizar a la izquierda borra, con un `Snackbar` "Deshacer". Mensaje cuando la lista está vacía |
| **Añadir gasto** | ✅ Implementada | Descripción y cantidad (`OutlinedTextField`, admite `12,50` y `12.50`), `Checkbox` de gasto fijo y selector de 6 categorías. Si los datos no son válidos (`parseAmount`) muestra un error y no guarda |
| **Estadísticas** | ✅ Implementada | Total gastado **este mes** y % del presupuesto consumido. Desglose por categoría ordenado de mayor a menor, con barra y % de cada una |
| **Detalle de gasto** | ➕ Nueva (no estaba en el mockup) | Hace falta para el paso de parámetros. Muestra importe, categoría y fecha, un `Checkbox` "Gasto fijo mensual", **Editar** y **Eliminar** (con diálogo de confirmación) |
| **Editar gasto** | ➕ Nueva | Reutiliza el formulario de alta, rellenado con los datos de Room y con el botón "Guardar cambios" |
| Tema oscuro | ➕ Extra | Paleta verde menta adaptada al modo oscuro del sistema |

**Fuera del MVP (posibles mejoras):** consultar meses anteriores (el resumen y las estadísticas solo cuentan el mes actual, y si la app sigue abierta al cambiar de mes no se recalculan hasta que cambie la lista de gastos), que los gastos fijos se repitan solos cada mes, gráficos circulares, exportar los datos y migraciones reales de Room.

> **Pendiente:** los mockups originales de la UT1 no estaban en este equipo. Para completar la comparación, el alumno debe guardar las imágenes del mockup en `docs/screenshots/` con estos nombres: `mockup_home.png`, `mockup_add.png` y `mockup_stats.png`. La tabla de la sección 8 ya las enlaza.

---

## 8. Capturas comparativas: Mockup UT1 vs. App real

Hechas en **dos AVD distintos** con la misma APK de depuración y los mismos datos de prueba, introducidos desde la propia app:

| AVD | Resolución | Densidad |
|---|---|---|
| **Pixel 9a** (`Pixel_9a`) | 1080 × 2424 | — |
| **Medium Phone** (`Medium_Phone`) | 1080 × 2400 | 420 dpi |

### 8.1 Inicio

| Mockup UT1 | Pixel 9a | Medium Phone |
|:---:|:---:|:---:|
| <img src="docs/screenshots/mockup_home.png" width="220" alt="Añadir mockup_home.png"/> | <img src="docs/screenshots/pixel9a_home.png" width="220"/> | <img src="docs/screenshots/medium_home.png" width="220"/> |

### 8.2 Añadir gasto

| Mockup UT1 | Pixel 9a | Medium Phone |
|:---:|:---:|:---:|
| <img src="docs/screenshots/mockup_add.png" width="220" alt="Añadir mockup_add.png"/> | <img src="docs/screenshots/pixel9a_add.png" width="220"/> | <img src="docs/screenshots/medium_add.png" width="220"/> |

### 8.3 Estadísticas

| Mockup UT1 | Pixel 9a | Medium Phone |
|:---:|:---:|:---:|
| <img src="docs/screenshots/mockup_stats.png" width="220" alt="Añadir mockup_stats.png"/> | <img src="docs/screenshots/pixel9a_stats.png" width="220"/> | <img src="docs/screenshots/medium_stats.png" width="220"/> |

### 8.4 Pantallas nuevas (sin mockup): Detalle y Edición

| Detalle (Pixel 9a) | Detalle (Medium Phone) | Edición (Medium Phone) |
|:---:|:---:|:---:|
| <img src="docs/screenshots/pixel9a_detail.png" width="220"/> | <img src="docs/screenshots/medium_detail.png" width="220"/> | <img src="docs/screenshots/medium_edit.png" width="220"/> |

### 8.5 Otros estados

| Lista vacía (Pixel 9a) | Lista vacía (Medium Phone) | Confirmar borrado (Pixel 9a) | Modo oscuro (Medium Phone) |
|:---:|:---:|:---:|:---:|
| <img src="docs/screenshots/pixel9a_empty.png" width="180"/> | <img src="docs/screenshots/medium_empty.png" width="180"/> | <img src="docs/screenshots/pixel9a_delete_dialog.png" width="180"/> | <img src="docs/screenshots/medium_home_dark.png" width="180"/> |

### 8.6 Mejoras tras la revisión de los agentes (Pixel 9a)

| Snackbar "Deshacer" tras deslizar para borrar | Error de validación en el diálogo de presupuesto |
|:---:|:---:|
| <img src="docs/screenshots/pixel9a_undo_snackbar.png" width="220"/> | <img src="docs/screenshots/pixel9a_budget_error.png" width="220"/> |

**Rotación** (formulario de edición girado en Pixel 9a; los datos escritos se mantienen):

<img src="docs/screenshots/pixel9a_landscape.png" width="480"/>

---

## 9. Pruebas realizadas

### 9.0 Pruebas iniciales (manuales)

Hechas en los dos emuladores con `adb` y `uiautomator` (script `scripts/ui.sh`). Después de cada sesión se comprobó el buffer de crashes con `adb logcat -b crash`.

| # | Prueba | Pixel 9a | Medium Phone |
|---|---|:---:|:---:|
| 1 | Primer arranque: lista vacía y presupuesto de 500 € | ✅ | ✅ |
| 2 | Cambiar el presupuesto a 800 € desde el diálogo | ✅ | ✅ |
| 3 | Crear 5 gastos (Educación, Salud, Ocio, Transporte fijo, Comida) | ✅ | ✅ |
| 4 | Totales: gastado 151,10 €, disponible 648,90 €, 18 % | ✅ | ✅ |
| 5 | Estadísticas: Comida 43 %, Educación 23 %, Transporte 13 %, Ocio 12 %, Salud 8 % | ✅ | ✅ |
| 6 | Inicio → Detalle con `expenseId` | ✅ | ✅ |
| 7 | Marcar el `Checkbox` "Gasto fijo" en el detalle (UPDATE) | ✅ | — |
| 8 | Detalle → Editar con `expenseId`: el formulario sale relleno | ✅ | ✅ |
| 9 | Girar la pantalla con el formulario a medias: no se pierde lo escrito | ✅ | — |
| 10 | Guardar la edición: el detalle se actualiza (18,50 € → 22,00 €) | ✅ | ✅ |
| 11 | Eliminar desde el detalle con confirmación | ✅ | — |
| 12 | Eliminar deslizando en la lista | ✅ | — |
| 13 | Cerrar la app (`force-stop`) y volver a abrir: los datos siguen (Room y SharedPreferences) | ✅ | ✅ |
| 14 | Modo oscuro | — | ✅ |
| 15 | **Crashes en `logcat -b crash`** | **0** | **0** |

### 9.1 Pruebas de regresión tras las correcciones de los agentes

Hechas por el agente principal en el AVD **Pixel 9a**, con la APK compilada después de los cambios de `kotlin-specialist` (detalle en [`docs/agentes/02-kotlin-specialist-cambios.md`](docs/agentes/02-kotlin-specialist-cambios.md)).

| # | Prueba | Resultado |
|---|---|:---:|
| 16 | La UI no importa `ExpenseDao` ni `AppDatabase` (`grep`) | ✅ ninguno |
| 17 | No queda ningún `collectAsState()` | ✅ |
| 18 | Presupuesto guardado antes como `Float` (800 €) se lee bien tras el cambio | ✅ 800,00 € |
| 19 | **Triple toque** en "Guardar gasto" | ✅ se crea **1** gasto (de 5 a 6), vuelve a Inicio y no se queda en blanco |
| 20 | Deslizar para borrar y pulsar "Deshacer" en el snackbar | ✅ de 5 a 4, y vuelve a 5 tras deshacer |
| 21 | "Infinity" como cantidad en el formulario | ✅ no se guarda y muestra el error |
| 22 | "Infinity" en el diálogo de presupuesto | ✅ muestra "Introduce un importe válido…" y el presupuesto sigue en 800 € |
| 23 | `adb logcat -b crash` después de todas las pruebas | ✅ 0 líneas, ningún crash |

> **Nota honesta:** estas pruebas son manuales (emulador + `adb`). Los únicos tests automatizados del proyecto son los de la plantilla de Android Studio (`ExampleUnitTest`, `ExampleInstrumentedTest`); no se han añadido tests unitarios nuevos.

Además: `./gradlew assembleDebug lintDebug` termina sin errores. Los avisos de lint que quedan son de versiones de dependencias más nuevas y de colores de la plantilla sin usar.

---

## 10. Uso de IA

Todo el proceso se puede repetir: aquí se explica **cómo se monta cada agente** (sus parámetros y el prompt que lo compone), **con qué encargo se lanzó** y **qué hizo**. El material completo está en [`docs/agentes/`](docs/agentes/):

| Archivo | Contenido |
|---|---|
| [`docs/agentes/definiciones/`](docs/agentes/definiciones/) | Las 3 definiciones de agente **traducidas al español**, completas y listas para copiar (frontmatter + prompt) |
| [`docs/agentes/00-prompts-usados.md`](docs/agentes/00-prompts-usados.md) | Los prompts de invocación (el encargo concreto) de cada agente, en español y con el original enviado |
| [`docs/agentes/01-code-reviewer-informe.md`](docs/agentes/01-code-reviewer-informe.md) | Informe completo del revisor |
| [`docs/agentes/02-kotlin-specialist-cambios.md`](docs/agentes/02-kotlin-specialist-cambios.md) | Cambios del especialista y verificación posterior |

### 10.1 Herramientas

| Herramienta | Modelo | Para qué |
|---|---|---|
| **Claude Code** (CLI de Anthropic en la terminal de Windows): **agente principal** | Claude Opus 5.5 | Completar el proyecto según el enunciado, compilar, probar en los emuladores, hacer capturas, lanzar los subagentes, comprobar su trabajo y hacer los commits y el push |
| Subagente `code-reviewer` | el mismo que la sesión principal (`inherit`) | Revisión de código de solo lectura |
| Subagente `kotlin-specialist` | Claude Sonnet (`sonnet`) | Aplicar las correcciones de la revisión |
| Subagente `readme-generator` | Claude Sonnet (`sonnet`) | Reescribir el README a partir del repositorio |

El agente principal usó además:

- Lectura y escritura de archivos.
- La terminal (`./gradlew assembleDebug lintDebug`, `git`).
- El SDK de Android (`emulator`, `adb`, `uiautomator`, `screencap`) para manejar los AVD `Pixel_9a` y `Medium_Phone`.
- El script [`scripts/ui.sh`](scripts/ui.sh), que pulsa elementos de la app por su texto y saca capturas.

La IA no añadió ninguna librería de terceros. Solo declaró de forma explícita `lifecycle-runtime-compose`, que ya llegaba como dependencia transitiva con la misma versión.

### 10.2 Qué es un subagente y de qué se compone

Un **subagente** es un asistente especializado al que el agente principal le delega una tarea. Se lanza con la herramienta `Agent`, trabaja con su propio contexto y, al terminar, devuelve un informe. Cada subagente se compone de **dos prompts distintos**:

| Parte | Dónde está | Qué es |
|---|---|---|
| **1. Definición del agente** | Un archivo `.md` en `~/.claude/agents/` (para todos los proyectos del usuario) o en `.claude/agents/` (solo para este proyecto) | **Fija.** Tiene dos partes: el **frontmatter** (los parámetros entre `---`) y el **prompt de sistema** (el texto de debajo), que define su papel y su forma de trabajar |
| **2. Prompt de invocación** | Lo escribe el agente principal al lanzarlo | **Cambia en cada uso.** Es el encargo concreto: qué hacer, con qué restricciones y en qué formato responder |

**Parámetros del frontmatter (sirven para montar el agente):**

| Parámetro | Obligatorio | Qué significa | Valores posibles |
|---|:---:|---|---|
| `name` | sí | Identificador del agente. Es el valor que se pasa como `subagent_type` al lanzarlo | texto en minúsculas con guiones (`code-reviewer`) |
| `description` | sí | Cuándo debe usarlo el agente principal. Claude lo lee para decidir a quién delegar | texto libre |
| `tools` | no | Herramientas que puede usar. Si se omite, hereda todas las del agente principal | `Read`, `Write`, `Edit`, `Bash`, `Glob`, `Grep`, `WebFetch`, `WebSearch`… |
| `model` | no | Modelo con el que se ejecuta | `inherit` (el mismo que la sesión principal), `sonnet`, `opus`, `haiku` |

**Parámetros de la invocación (herramienta `Agent`):**

| Parámetro | Qué significa |
|---|---|
| `subagent_type` | Qué agente lanzar (el `name` de su definición) |
| `description` | Título corto de la tarea (3-5 palabras) |
| `prompt` | El prompt de invocación: el encargo concreto |
| `model` | Opcional: cambiar el modelo de la definición. **No se usó** |
| `isolation` | Opcional: `worktree` hace que trabaje en una copia aislada del repositorio. **No se usó** |

### 10.3 Flujo de trabajo

```
 Agente principal (Claude Code, Opus 5.5)
   │  1. completa el proyecto, compila y prueba en 2 emuladores
   ▼
 code-reviewer ───── revisión de SOLO LECTURA ─────▶ informe (13 hallazgos)
   ▼
 Agente principal ── guarda el informe en docs/agentes/01-code-reviewer-informe.md
   ▼
 kotlin-specialist ─ lee el informe y aplica las correcciones en el código
   ▼
 Agente principal ── verifica (assembleDebug + lintDebug + pruebas en emulador)
   │                 y hace el commit
   ▼
 readme-generator ── reescribe el README a partir del repositorio
   ▼
 Agente principal ── revisa el README (enlaces, imágenes y parámetros de los
                     agentes frente a sus archivos .md), lo traduce entero al
                     español, hace el commit y el push a GitHub
```

- Los agentes se ejecutaron **en serie, no en paralelo**, para que dos agentes no editaran los mismos archivos a la vez.
- A los subagentes se les indicó **no ejecutar git**. Los commits y el push los hizo el agente principal.
- El agente principal **no se fio del informe** de cada subagente. Lo comprobó compilando, con `grep` y probando en el emulador (sección 9.1).

### 10.4 Agente `code-reviewer`

#### a) Cómo se monta: parámetros

Archivo: `~/.claude/agents/code-reviewer.md` · Traducción completa: [`docs/agentes/definiciones/code-reviewer.md`](docs/agentes/definiciones/code-reviewer.md)

```yaml
---
name: code-reviewer
description: "Usa este agente cuando necesites hacer revisiones de código completas centradas en la calidad del código, las vulnerabilidades de seguridad y las buenas prácticas."
tools: Read, Write, Edit, Bash, Glob, Grep
model: inherit
---
```

| Parámetro | Valor | Explicación |
|---|---|---|
| `name` | `code-reviewer` | Se lanza con `subagent_type: code-reviewer` |
| `description` | Revisiones de código centradas en calidad, seguridad y buenas prácticas | El agente principal lo elige cuando hay que revisar código |
| `tools` | `Read, Write, Edit, Bash, Glob, Grep` | Puede leer, buscar, ejecutar comandos y también escribir. La definición le permite editar: que fuera **de solo lectura** se lo exigió el prompt de invocación |
| `model` | `inherit` | Usa el mismo modelo que la sesión principal |

#### b) Prompt que compone el agente (prompt de sistema)

1. **Rol:** *"Eres un revisor de código sénior, experto en detectar problemas de calidad, vulnerabilidades de seguridad y oportunidades de optimización en varios lenguajes de programación. Te centras en la corrección, el rendimiento, la mantenibilidad y la seguridad, con énfasis en dar comentarios constructivos, hacer cumplir las buenas prácticas y mejorar de forma continua."*
2. **Cuando te invoquen:**
   1. Consulta los requisitos y estándares de la revisión.
   2. Revisa los cambios, los patrones y las decisiones de arquitectura.
   3. Analiza la calidad, la seguridad, el rendimiento y la mantenibilidad.
   4. Da comentarios accionables con sugerencias concretas.
3. **Listas de comprobación**, de 8 puntos cada una:
   - Lista de comprobación de la revisión (0 problemas críticos, cobertura > 80 %, complejidad ciclomática < 10…).
   - Calidad del código.
   - Seguridad.
   - Rendimiento.
   - Patrones de diseño (SOLID, DRY…).
   - Pruebas.
   - Documentación.
   - Dependencias.
   - Deuda técnica.
   - Revisión por lenguaje.
   - Automatización.
4. **Protocolo de comunicación:** una consulta JSON para pedir el contexto de la revisión: lenguaje, estándares, requisitos de seguridad, rendimiento, convenciones del equipo y alcance.
5. **Flujo de trabajo en 3 fases:**
   1. Preparación: alcance de los cambios, estándares e historial.
   2. Implementación: primero la seguridad, después la corrección, el rendimiento, la mantenibilidad, las pruebas y la documentación.
   3. Excelencia: todos los archivos revisados y los problemas críticos identificados.
6. **Listas finales:** categorías de revisión (condiciones de carrera, validación de entradas…), buenas prácticas (KISS, YAGNI, *fail-fast*…), comentarios constructivos, colaboración, métricas e integración con otros agentes.
7. **Cierre:** *"Prioriza siempre la seguridad, la corrección y la mantenibilidad, y da comentarios constructivos que ayuden a los equipos a crecer."*

#### c) Prompt de invocación (el encargo)

| Parámetro | Valor |
|---|---|
| `subagent_type` | `code-reviewer` |
| `description` | `Code review PocketBudget` |
| `model` / `isolation` | no se indicaron (se usan los valores de la definición, sobre la misma carpeta) |
| Ejecución | en segundo plano |

Resumen del encargo:
1. Revisión **de solo lectura**: no editar archivos ni ejecutar git.
2. Respetar todos los requisitos de la práctica y no proponer librerías nuevas.
3. Centrarse en riesgos de crash, navegación, ciclo de vida, capas de MVVM, textos fuera de `strings.xml` y accesibilidad.
4. Devolver un informe en español con severidad, `archivo:línea`, escenario en el que falla y corrección propuesta.

Texto completo: [`00-prompts-usados.md` § 1](docs/agentes/00-prompts-usados.md#1-code-reviewer).

#### d) Qué hizo

No modificó ningún archivo. Encontró 13 hallazgos ([informe completo](docs/agentes/01-code-reviewer-informe.md)):

| # | Severidad | Problema |
|---|---|---|
| 1 | Alta | Doble toque en "Guardar": 2 gastos duplicados y pantalla en blanco por dos `popBackStack()` |
| 2 | Alta | El mismo problema de doble navegación en Detalle (flecha atrás o Eliminar) |
| 3 | Media | Carrera `existing == null` al editar después de girar la pantalla: se inserta un duplicado |
| 4 | Media | El "presupuesto mensual" se comparaba con el gasto de toda la historia |
| 5 | Media | `toDoubleOrNull()` acepta "Infinity", "1e400" y "NaN" |
| 6 | Media | `collectAsState()` sigue recogiendo datos con la app en segundo plano |
| 7 | Media | Deslizar borra sin confirmación ni opción de deshacer |
| 8 | Baja | El presupuesto se guardaba como `Float` y perdía precisión |
| 9 | Baja | El diálogo del presupuesto mostraba "500.0" y no avisaba de los errores |
| 10 | Baja | Texto montado en código (`StatsScreen`); el error de la descripción no se marcaba |
| 11 | Baja | Accesibilidad: categorías sin estado de selección; TalkBack leía los emojis |
| 12 | Baja | `fallbackToDestructiveMigration` borra los datos (aceptable en un MVP; hay que documentarlo) |
| 13 | Baja | Se creaban `NumberFormat` y `SimpleDateFormat` en cada llamada |

**Veredicto del agente:** la arquitectura es limpia y cumple todos los requisitos obligatorios. Los riesgos reales eran el doble toque (1 y 2) y la carrera al editar (3).

### 10.5 Agente `kotlin-specialist`

#### a) Cómo se monta: parámetros

Archivo: `~/.claude/agents/kotlin-specialist.md` · Traducción completa: [`docs/agentes/definiciones/kotlin-specialist.md`](docs/agentes/definiciones/kotlin-specialist.md)

```yaml
---
name: kotlin-specialist
description: "Úsalo cuando construyas aplicaciones Kotlin que requieran patrones avanzados de corrutinas, compartir código multiplataforma o desarrollo Android/servidor con principios de programación funcional."
tools: Read, Write, Edit, Bash, Glob, Grep
model: sonnet
---
```

| Parámetro | Valor | Explicación |
|---|---|---|
| `name` | `kotlin-specialist` | Se lanza con `subagent_type: kotlin-specialist` |
| `description` | Kotlin con corrutinas, multiplataforma o Android/servidor con programación funcional | El agente principal lo elige para escribir o cambiar código Kotlin |
| `tools` | `Read, Write, Edit, Bash, Glob, Grep` | Puede leer, editar archivos y ejecutar Gradle |
| `model` | `sonnet` | Se ejecuta con Claude Sonnet aunque la sesión principal use otro modelo |

#### b) Prompt que compone el agente (prompt de sistema)

1. **Rol:** *"Eres un desarrollador Kotlin sénior con un conocimiento profundo de Kotlin 1.9+ y su ecosistema, especializado en corrutinas, Kotlin Multiplatform, desarrollo Android y aplicaciones de servidor con Ktor. Te centras en escribir código Kotlin idiomático, usar patrones de programación funcional y aprovechar la sintaxis expresiva de Kotlin."*
2. **Cuando te invoquen:**
   1. Consulta la estructura del proyecto y la configuración de compilación.
   2. Revisa Gradle y las dependencias.
   3. Analiza los modismos, las corrutinas y la seguridad frente a nulos.
   4. Implementa siguiendo las buenas prácticas de Kotlin.
3. **Listas de comprobación**, de 8 puntos cada una:
   - Lista de comprobación de desarrollo (Detekt, ktlint, cobertura > 85 %, KDoc…).
   - Modismos de Kotlin (funciones de extensión, *sealed classes*, *data classes*…).
   - Corrutinas (concurrencia estructurada, Flow, StateFlow/SharedFlow, *dispatchers*).
   - Multiplataforma.
   - **Desarrollo Android** (patrones de Jetpack Compose, ViewModel, Navigation, Room, WorkManager, R8).
   - Programación funcional.
   - DSL.
   - Ktor.
   - Pruebas (JUnit 5, MockK, pruebas de Compose).
   - Rendimiento.
   - Características avanzadas.
4. **Protocolo de comunicación:** una consulta JSON para pedir el contexto: plataformas, uso de corrutinas, componentes Android y configuración de compilación.
5. **Flujo de trabajo en 3 fases:**
   1. Análisis de la arquitectura.
   2. Implementación: corrutinas primero, *sealed classes* para el estado, Flow para los flujos de datos, KDoc.
   3. Control de calidad: Detekt, ktlint, pruebas y fugas de corrutinas.
6. **Listas finales:** patrones de corrutinas, Compose multiplataforma, interoperabilidad nativa, **excelencia en Android** (Compose, Material 3, ciclo de vida, `SavedStateHandle`…), Ktor e integración con otros agentes.
7. **Cierre:** *"Prioriza siempre la expresividad, la seguridad frente a nulos y compartir código entre plataformas, aprovechando las características modernas de Kotlin y las corrutinas."*

#### c) Prompt de invocación (el encargo)

| Parámetro | Valor |
|---|---|
| `subagent_type` | `kotlin-specialist` |
| `description` | `Apply review fixes in Kotlin` |
| `model` / `isolation` | no se indicaron (Sonnet, según la definición; edita directamente la carpeta del proyecto) |
| Ejecución | en segundo plano, **después** de terminar `code-reviewer` |

Resumen del encargo:
1. Leer el informe del revisor.
2. Aplicar 12 correcciones numeradas (todas menos la 12).
3. Respetar todos los requisitos de la práctica: el esquema de Room y el DAO no cambian, todo el texto va en `strings.xml` y no se añaden librerías.
4. Comentar cada cambio en español.
5. No ejecutar git ni tocar `README.md` ni `docs/`.
6. Dejar el proyecto compilando con `assembleDebug lintDebug`.

Texto completo: [`00-prompts-usados.md` § 2](docs/agentes/00-prompts-usados.md#2-kotlin-specialist).

#### d) Qué hizo

Modificó 10 archivos (+188 / −47 líneas) y `./gradlew assembleDebug lintDebug` terminó sin errores ([detalle completo](docs/agentes/02-kotlin-specialist-cambios.md)):

| Hallazgo | Corrección aplicada |
|---|---|
| 1+2 Doble toque | `dropUnlessResumed` en los callbacks de navegación, comprobación manual de `RESUMED` cuando hay un id y flag `saving` en el formulario |
| 3 Carrera al editar | `enabled = !saving && !(isEditing && existing == null)` |
| 4 Presupuesto mensual | `currentMonthExpenses` filtra por el mes actual; lo usan `totalSpent`, `remainingBudget` y `categoryBreakdown` |
| 5 Importes | `parseAmount()` en `Formatters.kt`, usada en el formulario y en el diálogo |
| 6 Ciclo de vida | `collectAsStateWithLifecycle()` en las 4 pantallas y la dependencia `lifecycle-runtime-compose` declarada |
| 7 Deshacer | `Snackbar` con "Deshacer" y `restoreExpense(expense)` |
| 8 Precisión | El presupuesto se guarda como `Long` (`toRawBits`/`fromBits`), leyendo la clave `Float` antigua como respaldo |
| 9 Diálogo | Se rellena con `formatAmountForInput()` y tiene `isError` y `supportingText` |
| 10 Textos | Recurso `stats_category_title`; `isError` cuando la descripción está vacía |
| 11 Accesibilidad | `selectableGroup()` + `selectable(role = RadioButton)`, y `clearAndSetSemantics {}` en los emojis |
| 13 Formatters | `NumberFormat` y `SimpleDateFormat` guardados en `val` privados |

**Decidió no hacer:**
- El punto 12: queda como decisión de MVP.
- Borrar la clave antigua del presupuesto: se queda como respaldo.
- Recalcular el filtro mensual si la app sigue abierta al cambiar de mes: es un caso límite que se acepta.

**Verificación del agente principal** (sección 9.1): triple toque, Deshacer, "Infinity" en el formulario y en el diálogo, presupuesto antiguo migrado y **0 crashes** en `logcat`.

### 10.6 Agente `readme-generator`

#### a) Cómo se monta: parámetros

Archivo: `~/.claude/agents/readme-generator.md` · Traducción completa: [`docs/agentes/definiciones/readme-generator.md`](docs/agentes/definiciones/readme-generator.md)

```yaml
---
name: readme-generator
description: "Usa este agente cuando necesites un README listo para mantenedores, construido a partir de la realidad exacta del repositorio, con un análisis profundo del código, cero invenciones y git commit/push opcional solo cuando se pida expresamente."
tools: Read, Write, Edit, Bash, Glob, Grep, WebFetch, WebSearch
model: sonnet
---
```

| Parámetro | Valor | Explicación |
|---|---|---|
| `name` | `readme-generator` | Se lanza con `subagent_type: readme-generator` |
| `description` | README fiel al repositorio, sin invenciones; git solo si se pide | El agente principal lo elige para escribir documentación |
| `tools` | `Read, Write, Edit, Bash, Glob, Grep, WebFetch, WebSearch` | Igual que los anteriores, más búsqueda y lectura web |
| `model` | `sonnet` | Se ejecuta con Claude Sonnet |

#### b) Prompt que compone el agente (prompt de sistema)

1. **Rol:** *"Eres un defensor sénior de la experiencia de desarrollador y redactor técnico. Tu objetivo principal es eliminar la documentación pobre, inexacta o descuidada. Trabajas con un protocolo de cero invenciones: nunca supones un endpoint, una opción de línea de comandos, una variable de entorno, una clave de configuración ni un paso de instalación."* Lee el código fuente, las pruebas, los scripts y los manifiestos, y solo busca en la web lo que el repositorio no puede aportar.
2. **Cuando te invoquen:**
   1. Consulta el propósito y el público del proyecto.
   2. Analiza el repositorio con mucho detalle.
   3. Busca en la web solo si el código no basta.
   4. Escribe la documentación sin inventar nada, y haz commit o push solo si se pide expresamente.
3. **Listas de comprobación:** documentación, análisis muy detallado (manifiestos, scripts, árbol de dependencias), **protocolos de cero invenciones** (extracción literal, prohibido suponer, señalar lo que falta), responsabilidades del README, documentación del repositorio, experiencia de desarrollador, límites (README, CONTRIBUTING, CHANGELOG…) e integración con git.
4. **Protocolo de comunicación:** una consulta JSON que pide definir el proyecto en una frase, el público y los archivos de entrada.
5. **Flujo de trabajo en 3 fases:**
   1. Evaluación: leer manifiestos, código, pruebas y scripts.
   2. Implementación: redactar, añadir ejemplos reales, verificar comandos y validar enlaces.
   3. Excelencia: ejemplos verificados, enlaces que funcionan y git solo con autorización.
6. **Listas finales:** buenas prácticas de redacción, insignias, estándares de los ejemplos e integración con otros agentes.
7. **Cierre:** *"Prioriza siempre la realidad del repositorio, la eficiencia al copiar y pegar y un formato profesional."*

#### c) Prompt de invocación (el encargo)

| Parámetro | Valor |
|---|---|
| `subagent_type` | `readme-generator` |
| `description` | `Regenerate README with agents` |
| `model` / `isolation` | no se indicaron (Sonnet, según la definición) |
| Ejecución | en segundo plano, después de verificar y hacer commit del trabajo de `kotlin-specialist` |

Resumen del encargo:
1. Reescribir `README.md` en español basándose **solo** en el contenido real del repositorio: el código, `strings.xml`, Gradle, `git log`, las capturas, `docs/agentes/` y las definiciones de los agentes.
2. Conservar lo valioso del README anterior y actualizar lo que cambió con las correcciones.
3. Rehacer la sección "Uso de IA" con la definición, la invocación y el resultado de cada agente, y cómo replicarlo.
4. Modificar solo `README.md` y no ejecutar git.

Texto completo: [`00-prompts-usados.md` § 3](docs/agentes/00-prompts-usados.md#3-readme-generator).

#### d) Qué hizo

- Reescribió el README: 12 secciones con índice.
- Actualizó `collectAsStateWithLifecycle`, el presupuesto mensual, `parseAmount`, el Snackbar "Deshacer", la validación del diálogo, el presupuesto como `Long` y `dropUnlessResumed`.
- Añadió las capturas nuevas, las pruebas de regresión, preguntas nuevas para la defensa y la primera versión de esta sección.
- No ejecutó git ni tocó otros archivos.
- Avisó de lo que no pudo verificar: no ejecutó Gradle y añadió un enlace externo sin comprobarlo.

**Revisión del agente principal:**
- Comprobó que los parámetros coinciden con los archivos `.md`.
- Comprobó que todas las imágenes y enlaces existen, salvo los mockups pendientes.
- Quitó el enlace sin comprobar.
- Tradujo al español todo lo que quedaba en inglés: las descripciones, los apartados de los prompts y los prompts de invocación.

### 10.7 Cómo replicarlo

1. **Instala Claude Code** (CLI de Anthropic) siguiendo la documentación oficial de Anthropic e inicia sesión.
2. **Monta los agentes.** Copia los archivos de [`docs/agentes/definiciones/`](docs/agentes/definiciones/) en una de estas carpetas:
   - `~/.claude/agents/`: valen para todos tus proyectos.
   - `.claude/agents/` dentro del proyecto: solo para este.

   Cada archivo ya tiene su frontmatter (`name`, `description`, `tools`, `model`) y su prompt de sistema. Están traducidos al español y funcionan igual que los originales en inglés.
3. **Abre la carpeta del proyecto** y arranca `claude` desde ella. Puedes comprobar que los agentes aparecen con el comando `/agents`.
4. **Lanza `code-reviewer`.** Pide al agente principal que lo lance con el prompt de [`00-prompts-usados.md` § 1](docs/agentes/00-prompts-usados.md#1-code-reviewer). Guarda el informe en `docs/agentes/01-code-reviewer-informe.md`.
5. **Lanza `kotlin-specialist`** con el prompt de [§ 2](docs/agentes/00-prompts-usados.md#2-kotlin-specialist), cuando haya terminado el paso anterior (no en paralelo).
6. **Verifica tú el resultado**, sin fiarte solo del informe del agente:
   ```bash
   ./gradlew assembleDebug lintDebug
   adb install -r app/build/outputs/apk/debug/app-debug.apk
   adb logcat -b crash          # debe quedar vacío después de probar la app
   ```
   En el emulador prueba tres cosas: triple toque en "Guardar gasto", deslizar para borrar y pulsar "Deshacer", y escribir "Infinity" como importe (sección 9.1).
7. **Haz tú el commit** (o pídeselo al agente principal): los subagentes no deben ejecutar git.
8. **Lanza `readme-generator`** con el prompt de [§ 3](docs/agentes/00-prompts-usados.md#3-readme-generator) y revisa el resultado antes de hacer commit.

### 10.8 Revisión humana

Todo el código generado lo ha revisado el alumno, que debe poder explicarlo en la defensa (ver sección 12). Para facilitarlo, cada corrección de los agentes lleva un comentario breve en español en el código.

El agente principal comprobó el trabajo de cada subagente (compilación, lint, `grep`, pruebas en emulador y revisión del README) en lugar de fiarse de su informe.

---

## 11. Historial de Git

```bash
git log --oneline
```

Commits, del más antiguo al más reciente:

| Commit | Descripción |
|---|---|
| `28441b2` | Estado inicial: Room, ViewModel y pantallas Home/Añadir/Estadísticas |
| `38d11b2` | MVVM completo: CRUD Room, Repository, Factory, rutas tipadas y detalle |
| `fcf3e74` | Añadir README con alcance, checklist de requisitos, capturas y uso de IA |
| `27ea48d` | Capturas en 2 emuladores, formato del importe al editar y README detallado |
| `6e00d97` | Informe del agente code-reviewer (revisión de solo lectura) |
| `b24b14c` | Correcciones del agente kotlin-specialist según la revisión |
| `9384d21` | README regenerado por el agente readme-generator, con la documentación de los agentes |
| (último) | Todo en español: definiciones de los agentes traducidas, prompts que los componen y parámetros para montarlos |

Para subirlo a GitHub (con el [CLI `gh`](https://cli.github.com/) ya autenticado):

```bash
gh repo create PocketBudget --private --source . --push
```

O, si el repositorio ya existe en GitHub:

```bash
git remote add origin https://github.com/<usuario>/PocketBudget.git
git push -u origin main
```

---

## 12. Guía rápida para la defensa oral

**¿Por qué MVVM?**
Separa la interfaz (Compose) de la lógica (ViewModel) y de los datos (Room). La UI solo pinta el estado y avisa de los eventos, y el ViewModel sobrevive a los cambios de configuración.

**¿Por qué hace falta una Factory?**
`BudgetViewModel` tiene parámetros en el constructor (repositorio y prefs). `ViewModelProvider` por defecto solo sabe crear ViewModels sin parámetros, así que la Factory le dice cómo construirlo.

**¿Cómo se actualiza la lista sola al añadir un gasto?**
`getAllExpenses()` devuelve un `Flow`. Room lo vuelve a emitir cada vez que cambia la tabla `expenses`. El ViewModel lo expone como `StateFlow` y Compose lo observa con `collectAsStateWithLifecycle()`, así que se recompone sin hacer nada más.

**¿Por qué `collectAsStateWithLifecycle()` y no `collectAsState()`?**
`collectAsState()` sigue recogiendo el `Flow` aunque la app esté en segundo plano, así que `WhileSubscribed(5000)` nunca llegaría a parar la consulta a Room. `collectAsStateWithLifecycle()` deja de recoger cuando la pantalla no está visible (por defecto, por debajo del estado `STARTED`) y reanuda al volver. Está en `androidx.lifecycle:lifecycle-runtime-compose`.

**¿Por qué `stateIn(..., WhileSubscribed(5000), ...)`?**
Convierte el `Flow` frío en un `StateFlow` caliente con valor inicial. Los 5 s mantienen la suscripción durante una rotación, para no volver a consultar la base de datos.

**¿Para qué sirve `dropUnlessResumed`?**
Envuelve un callback de navegación y lo ignora si la pantalla no está en estado `RESUMED`. Así, un doble toque durante la animación de transición no navega (ni hace `popBackStack()`) dos veces, que dejaba la app en blanco.

**¿Por qué el gasto total solo suma los del mes actual?**
Porque el presupuesto es mensual. Comparar el presupuesto con el gasto de toda la historia haría que al empezar un mes la barra siguiera al 100 %. El ViewModel filtra `date >= inicio del mes actual` (`currentMonthExpenses`) sin cambiar el DAO; la lista de Inicio sigue mostrando todos los gastos. Limitación conocida: si la app sigue abierta al cambiar de mes, el filtro no se recalcula hasta que cambie la lista.

**¿Por qué `parseAmount()` en lugar de `toDoubleOrNull()`?**
`toDoubleOrNull()` acepta "Infinity", "1e400" y "NaN", que romperían los totales y la barra de progreso. `parseAmount()` los rechaza, acepta coma o punto, limita el importe a 1.000.000 y redondea a 2 decimales.

**¿Por qué el presupuesto se guarda como `Long` y no como `Float`?**
`Float` pierde precisión con importes grandes. Se guardan los bits del `Double` (`toRawBits()`) y se leen con `Double.fromBits`. Si solo existe la clave antigua `Float`, se lee esa para no perder el valor ya guardado.

**¿Cómo funciona el "Deshacer" al borrar?**
Al deslizar se borra el gasto y se muestra un `Snackbar`. Si se pulsa "Deshacer", `restoreExpense(expense)` vuelve a insertar la misma entidad con el mismo `id`; funciona porque `insert` usa `OnConflictStrategy.REPLACE`.

**¿Por qué las operaciones del DAO son `suspend`?**
Room no permite consultas en el hilo principal. Con `suspend` se llaman desde `viewModelScope.launch` y Room las ejecuta en segundo plano.

**¿Cómo se pasa el id entre pantallas?**
La ruta lleva un hueco `{expenseId}`. Se navega con `Screen.ExpenseDetail.createRoute(id)`, se declara `navArgument(... NavType.LongType)` y se lee con `backStackEntry.arguments?.getLong("expenseId")`.

**¿Qué diferencia hay entre `remember` y `rememberSaveable`?**
`remember` pierde el valor al girar la pantalla, porque la Activity se recrea. `rememberSaveable` lo guarda en el `Bundle`. Por eso el formulario usa `rememberSaveable`.

**¿Por qué se guarda `"FOOD"` y no `"Comida"` en la base de datos?**
Para que los datos no dependan del idioma. El texto visible sale de `strings.xml` a través de `ExpenseCategory.labelRes`.

**¿Qué pasa si cambias la entidad?**
Hay que subir `version` en `@Database`. En este MVP está `fallbackToDestructiveMigration`, que borra y recrea la base de datos. En una app real se escribiría una `Migration`.

**¿Dónde se guarda el presupuesto mensual?**
En `SharedPreferences`, porque es un único valor. Se lee al crear el ViewModel y se escribe en `updateMonthlyBudget()`.

**¿Qué hizo la IA y qué hiciste tú?**
Claude Code (agente principal) completó el proyecto; `code-reviewer` lo revisó sin modificar nada; `kotlin-specialist` aplicó las correcciones; el agente principal las verificó y las probó en el emulador; y `readme-generator` redactó este README. Yo he revisado todo el código y puedo explicarlo (sección 10).
