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

Todo el proceso es reproducible: las definiciones de los agentes, los prompts exactos y los resultados están descritos aquí y en [`docs/agentes/`](docs/agentes/).

### 10.1 Herramientas

| Herramienta | Modelo | Para qué |
|---|---|---|
| **Claude Code** (CLI de Anthropic, en la terminal de Windows): agente principal | Claude Opus 5.5 | Completar el proyecto frente al enunciado, compilar, probar en emuladores, sacar capturas, lanzar los subagentes, verificar su trabajo y hacer los commits |
| Subagente `code-reviewer` | `inherit` (el mismo modelo que la sesión principal) | Revisión de código de solo lectura |
| Subagente `kotlin-specialist` | `sonnet` (Claude Sonnet) | Aplicar las correcciones del informe |
| Subagente `readme-generator` | `sonnet` (Claude Sonnet) | Reescribir este README |

El agente principal usó además: lectura y escritura de archivos, terminal (`./gradlew assembleDebug lintDebug`, `git`), Android SDK (`emulator`, `adb`, `uiautomator`, `screencap`) para arrancar los AVD `Pixel_9a` y `Medium_Phone`, instalar la APK, pulsar y escribir en la app, hacer capturas y revisar `logcat`, y el script `scripts/ui.sh` (incluido en el repositorio para repetir el proceso). No se añadieron dependencias de terceros por IA, salvo declarar de forma explícita `lifecycle-runtime-compose`, que ya llegaba como dependencia transitiva con la misma versión.

### 10.2 Flujo de trabajo

```
 Agente principal (Claude Code, Opus 5.5)
   │  1. completa el proyecto, compila y prueba en 2 emuladores
   ▼
 code-reviewer ──── revisión de SOLO LECTURA ────▶ informe (13 hallazgos)
   ▼
 Agente principal ── guarda el informe en docs/agentes/01-code-reviewer-informe.md
   ▼
 kotlin-specialist ─ lee el informe y aplica las correcciones en el código
   ▼
 Agente principal ── verifica (assembleDebug + lintDebug + pruebas en emulador)
   │                 y hace el commit
   ▼
 readme-generator ── reescribe este README a partir del repositorio
   ▼
 Agente principal ── revisa el README (enlaces, imágenes, parámetros de los
                     agentes frente a sus archivos .md) y hace el commit
```

- Los agentes se ejecutaron **en serie, no en paralelo**, para que dos agentes no editaran los mismos archivos a la vez.
- A los subagentes se les indicó **no ejecutar comandos de git**: los commits los hizo el agente principal.
- El agente principal **no se fio del informe** de cada subagente: comprobó el resultado compilando, con `grep` y probando en el emulador (sección 9.1).

### 10.3 Agente `code-reviewer`

#### a) Definición del agente

Archivo: `~/.claude/agents/code-reviewer.md` (a nivel de usuario; también puede ir en `.claude/agents/` dentro del proyecto).

| Parámetro (frontmatter) | Valor en el archivo | Qué significa |
|---|---|---|
| `name` | `code-reviewer` | Identificador del agente; es el `subagent_type` con el que se invoca |
| `description` | "Use this agent when you need to conduct comprehensive code reviews focusing on code quality, security vulnerabilities, and best practices." | Cuándo debe usarlo el agente principal |
| `tools` | `Read, Write, Edit, Bash, Glob, Grep` | Herramientas que puede usar (la definición permite escribir; que fuese de solo lectura lo exigió el prompt de la invocación) |
| `model` | `inherit` | Modelo con el que corre: el mismo que la sesión principal (`sonnet` sería Claude Sonnet) |

Secciones de su *system prompt*: lista "When invoked", "Code review checklist", "Code quality assessment", "Security review", "Performance analysis", "Design patterns", "Test review", "Documentation review", "Dependency analysis", "Technical debt", "Language-specific review", "Review automation"; **Communication Protocol** (Code Review Context); **Development Workflow** con tres fases (1. Review Preparation, 2. Implementation Phase, 3. Review Excellence); y listas finales (Review categories, Best practices enforcement, Constructive feedback, Team collaboration, Review metrics, Integration with other agents).

#### b) Parámetros de la invocación

| Parámetro | Valor |
|---|---|
| `subagent_type` | `code-reviewer` |
| `description` | `Code review PocketBudget` |
| `model` (override) | ninguno: se usa el de la definición (`inherit`) |
| `isolation` | ninguno: trabaja sobre la misma carpeta |
| Ejecución | en segundo plano; el resultado vuelve como informe al agente principal |
| Entrada | revisión **de solo lectura** del proyecto, con los requisitos del enunciado como restricciones, sin añadir librerías, informe en español de menos de ~900 palabras |

Prompt exacto: [`docs/agentes/00-prompts-usados.md`](docs/agentes/00-prompts-usados.md#1-code-reviewer).

#### c) Qué hizo

Informe completo: [`docs/agentes/01-code-reviewer-informe.md`](docs/agentes/01-code-reviewer-informe.md). No modificó ningún archivo. 13 hallazgos:

| # | Severidad | Problema |
|---|---|---|
| 1 | Alta | Doble toque en "Guardar": 2 gastos duplicados y pantalla en blanco por dos `popBackStack()` |
| 2 | Alta | Mismo problema de doble navegación en Detalle (flecha atrás / Eliminar) |
| 3 | Media | Carrera `existing == null` al editar tras girar: se inserta un duplicado |
| 4 | Media | El "presupuesto mensual" se comparaba con el gasto de toda la historia |
| 5 | Media | `toDoubleOrNull()` acepta "Infinity", "1e400" y "NaN" |
| 6 | Media | `collectAsState()` sigue recogiendo con la app en segundo plano |
| 7 | Media | El swipe borra sin confirmación ni deshacer |
| 8 | Baja | Presupuesto guardado como `Float`: pierde precisión |
| 9 | Baja | Diálogo de presupuesto muestra "500.0" y no avisa de errores |
| 10 | Baja | Texto montado en código (`StatsScreen`); el error de descripción no se marca |
| 11 | Baja | Accesibilidad: categorías sin estado de selección, emojis leídos por TalkBack |
| 12 | Baja | `fallbackToDestructiveMigration` borra datos (aceptable en un MVP, documentarlo) |
| 13 | Baja | `NumberFormat` y `SimpleDateFormat` creados en cada llamada |

**Veredicto:** arquitectura limpia que cumple todos los requisitos obligatorios; el riesgo real son la navegación con doble toque (1 y 2) y la carrera de edición (3). Destacó como bien hecho: MVVM sin acceso de la UI al DAO, CRUD con `Flow`/`suspend`, rutas tipadas, separación pantalla con estado / sin estado, `rememberSaveable` y estados Loading/NotFound/Loaded en el detalle.

### 10.4 Agente `kotlin-specialist`

#### a) Definición del agente

Archivo: `~/.claude/agents/kotlin-specialist.md`.

| Parámetro (frontmatter) | Valor en el archivo | Qué significa |
|---|---|---|
| `name` | `kotlin-specialist` | Identificador; es el `subagent_type` |
| `description` | "Use when building Kotlin applications requiring advanced coroutine patterns, multiplatform code sharing, or Android/server-side development with functional programming principles." | Cuándo debe usarlo el agente principal |
| `tools` | `Read, Write, Edit, Bash, Glob, Grep` | Herramientas permitidas |
| `model` | `sonnet` | Corre en Claude Sonnet, aunque la sesión principal use otro modelo |

Secciones de su *system prompt*: "When invoked", "Kotlin development checklist", "Kotlin idioms mastery", "Coroutines excellence", "Multiplatform strategies", "Android development", "Functional programming", "DSL design patterns", "Server-side with Ktor", "Testing methodology", "Performance patterns", "Advanced features"; **Communication Protocol** (Kotlin Project Assessment); **Development Workflow** (1. Architecture Analysis, 2. Implementation Phase, 3. Quality Assurance); y listas finales (Coroutine patterns, Compose multiplatform, Native interop, Android excellence, Ktor patterns, Integration with other agents).

#### b) Parámetros de la invocación

| Parámetro | Valor |
|---|---|
| `subagent_type` | `kotlin-specialist` |
| `description` | `Apply review fixes in Kotlin` |
| `model` (override) | ninguno: se usa el de la definición (`sonnet`) |
| `isolation` | ninguno: edita directamente la carpeta del proyecto |
| Ejecución | en segundo plano, **después** de que terminara `code-reviewer` (en serie) |
| Entrada | el informe guardado en `docs/agentes/01-code-reviewer-informe.md` y una lista de correcciones numeradas, con restricciones del enunciado, "no ejecutar git", "no tocar README ni docs" y "debe compilar" |

Prompt exacto: [`docs/agentes/00-prompts-usados.md`](docs/agentes/00-prompts-usados.md#2-kotlin-specialist).

#### c) Qué hizo

Detalle completo: [`docs/agentes/02-kotlin-specialist-cambios.md`](docs/agentes/02-kotlin-specialist-cambios.md). 10 archivos modificados (+188 / −47 líneas); `./gradlew assembleDebug lintDebug` sin errores.

| Hallazgo | Corrección aplicada |
|---|---|
| 1+2 Doble toque | `dropUnlessResumed` en los callbacks de navegación; comprobación manual de `RESUMED` cuando hay id; flag `saving` en el formulario |
| 3 Carrera al editar | `enabled = !saving && !(isEditing && existing == null)` |
| 4 Presupuesto mensual | `currentMonthExpenses` filtra por el mes actual; lo usan `totalSpent`, `remainingBudget` y `categoryBreakdown` |
| 5 Importes | `parseAmount()` en `Formatters.kt`, usada en formulario y diálogo |
| 6 Ciclo de vida | `collectAsStateWithLifecycle()` en las 4 pantallas y dependencia `lifecycle-runtime-compose` declarada |
| 7 Deshacer | `Snackbar` con "Deshacer" y `restoreExpense(expense)` |
| 8 Precisión | Presupuesto como `Long` (`toRawBits`/`fromBits`), con lectura de respaldo de la clave `Float` antigua |
| 9 Diálogo | Prefill con `formatAmountForInput()` + `isError` y `supportingText` |
| 10 Textos | Recurso `stats_category_title`; `isError` en la descripción vacía |
| 11 Accesibilidad | `selectableGroup()` + `selectable(role = RadioButton)`; `clearAndSetSemantics {}` en emojis |
| 13 Formatters | `NumberFormat` y `SimpleDateFormat` en `val` privados |

**Decidió no hacer:** punto 12 (migración real de Room: queda como decisión de MVP); borrar la clave antigua `monthly_budget` (se queda como respaldo); recalcular el filtro mensual si la app sigue abierta al cambiar de mes (caso límite aceptado).

**Verificación posterior** (agente principal, sección 9.1): `grep` de DAO/`collectAsState`, presupuesto antiguo migrado, triple toque, deshacer, "Infinity" en formulario y diálogo, y 0 crashes en `logcat`.

### 10.5 Agente `readme-generator`

#### a) Definición del agente

Archivo: `~/.claude/agents/readme-generator.md`.

| Parámetro (frontmatter) | Valor en el archivo | Qué significa |
|---|---|---|
| `name` | `readme-generator` | Identificador; es el `subagent_type` |
| `description` | "Use this agent when you need a maintainer-ready README built from exact repository reality, with deep codebase scanning, zero hallucination, and optional git commit/push only when explicitly requested." | Cuándo debe usarlo el agente principal |
| `tools` | `Read, Write, Edit, Bash, Glob, Grep, WebFetch, WebSearch` | Herramientas permitidas (incluye consulta web) |
| `model` | `sonnet` | Corre en Claude Sonnet |

Secciones de su *system prompt*: "When invoked", "Documentation checklist", "Ultradetailed scanning", "Zero-hallucination protocols", "README responsibilities", "Repository documentation", "DX priorities", "Documentation boundaries", "Repository integration"; **Communication Protocol** (Documentation Context Assessment); **Development Workflow** (1. Assessment Phase, 2. Implementation Phase, 3. Documentation Excellence); y listas finales (Writing best practices, Badge strategies, Example standards, Integration with other agents). Su regla principal es no inventar comandos, versiones ni resultados que no estén en el repositorio, y hacer `git commit`/`push` solo si se le pide expresamente.

#### b) Parámetros de la invocación

| Parámetro | Valor |
|---|---|
| `subagent_type` | `readme-generator` |
| `description` | `Regenerate README with agents` |
| `model` (override) | ninguno: se usa el de la definición (`sonnet`) |
| `isolation` | ninguno |
| Ejecución | en segundo plano |
| Entrada | Reescribir `README.md` en español basándose solo en el contenido real del repositorio (código, `strings.xml`, `libs.versions.toml`, `build.gradle.kts`, `git log`, capturas y `docs/agentes/`) y en las definiciones de los agentes; conservar lo valioso del README anterior, actualizar lo cambiado tras las correcciones y sustituir la sección "Uso de IA"; modificar solo `README.md` y no ejecutar comandos de git |

#### c) Qué hizo

Reescribió este README: actualizó `collectAsState` a `collectAsStateWithLifecycle`, el cálculo mensual del presupuesto, `parseAmount`, el Snackbar "Deshacer", la validación del diálogo, el presupuesto como `Long`, `dropUnlessResumed`, las capturas nuevas y las pruebas de regresión, y sustituyó la sección "Uso de IA" por esta. No ejecutó git ni tocó otros archivos.

### 10.6 Cómo replicarlo

1. **Instala Claude Code** (CLI de Anthropic) siguiendo la documentación oficial de Anthropic e inicia sesión.
2. **Copia las definiciones de los agentes** (`code-reviewer.md`, `kotlin-specialist.md`, `readme-generator.md`) a `~/.claude/agents/` (valen para todos tus proyectos) o a `.claude/agents/` dentro de este proyecto. Los parámetros del frontmatter están en las tablas de arriba.
3. **Abre la carpeta del proyecto** y arranca `claude` desde ella.
4. **Pide al agente principal que lance `code-reviewer`** con el prompt de [`docs/agentes/00-prompts-usados.md`](docs/agentes/00-prompts-usados.md#1-code-reviewer) (`subagent_type: code-reviewer`). Guarda su informe en `docs/agentes/01-code-reviewer-informe.md`.
5. **Pide que lance `kotlin-specialist`** con el prompt de [`docs/agentes/00-prompts-usados.md`](docs/agentes/00-prompts-usados.md#2-kotlin-specialist), una vez terminado el paso anterior (no en paralelo).
6. **Verifica tú el resultado**, sin fiarte solo del informe del agente:
   ```bash
   ./gradlew assembleDebug lintDebug
   adb install -r app/build/outputs/apk/debug/app-debug.apk
   adb logcat -b crash          # debe quedar vacío tras probar la app
   ```
   Prueba en el emulador: triple toque en "Guardar gasto", deslizar para borrar y "Deshacer", y "Infinity" como importe (sección 9.1).
7. **Haz el commit tú** (o pídeselo al agente principal): los subagentes no deben ejecutar git.
8. **Lanza `readme-generator`** (`subagent_type: readme-generator`) para regenerar el README a partir del repositorio ya actualizado.

### 10.7 Revisión humana

Todo el código generado lo ha revisado el alumno y debe poder explicarlo en la defensa (ver sección 12): cada corrección de los agentes lleva comentarios breves en español en el código para facilitarlo. El agente principal verificó el trabajo de cada subagente (compilación, lint, `grep` y pruebas en emulador) en lugar de fiarse de su informe.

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
| (último) | README regenerado por el agente readme-generator, con la documentación de los agentes |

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
