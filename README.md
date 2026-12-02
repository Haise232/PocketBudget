# PocketBudget 💶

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
10. [Uso de IA](#10-uso-de-ia)
11. [Historial de Git](#11-historial-de-git)
12. [Guía rápida para la defensa oral](#12-guía-rápida-para-la-defensa-oral)

---

## 1. Cómo ejecutarlo

**Desde Android Studio**

1. `File > Open…` y elegir la carpeta `PocketBudget`.
2. Esperar a que termine *Gradle Sync*.
3. Elegir un emulador con **Android 13 (API 33) o superior** (`minSdk = 33`).
4. Pulsar ▶ **Run 'app'**.

**Desde la terminal**

```bash
./gradlew assembleDebug                 # genera app/build/outputs/apk/debug/app-debug.apk
adb install -r app/build/outputs/apk/debug/app-debug.apk
adb shell am start -n com.example.pocketbudget/.MainActivity
```

> La primera vez la app arranca vacía, con un presupuesto por defecto de **500 €**. Pulsa ✏️ en la tarjeta verde para cambiarlo, y **"Añadir gasto"** para crear el primer gasto.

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
| Lifecycle (ViewModel) | 2.11.0 |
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
    └── util/Formatters.kt             ← formato de moneda y fecha (es-ES)

app/src/main/res/values/strings.xml    ← TODOS los textos de la interfaz
docs/screenshots/                      ← capturas usadas en este README
scripts/ui.sh                          ← script adb para automatizar las capturas
```

---

## 4. Arquitectura MVVM + Room

### 4.1 Flujo de datos

```
┌──────────────┐   eventos (onClick…)   ┌──────────────────┐  suspend / Flow  ┌───────────────────┐        ┌───────────┐       ┌────────────┐
│  UI Compose  │ ─────────────────────▶ │ BudgetViewModel  │ ───────────────▶ │ ExpenseRepository │ ─────▶ │ ExpenseDao│ ────▶ │ Room/SQLite│
│  (screens/)  │ ◀───────────────────── │  (StateFlow)     │ ◀─────────────── │                   │ ◀───── │  (Flow)   │ ◀──── │            │
└──────────────┘  collectAsState()      └──────────────────┘                  └───────────────────┘        └───────────┘       └────────────┘
```

1. **Lectura:** el DAO devuelve `Flow<List<ExpenseEntity>>`. El ViewModel lo convierte en `StateFlow` con `stateIn(viewModelScope, WhileSubscribed(5000), …)`. La pantalla lo lee con `collectAsState()`. Cuando Room cambia, el `Flow` emite y Compose recompone solo.
2. **Escritura:** la pantalla llama a una función del ViewModel (`saveExpense`, `deleteExpense`, `setRecurring`…). El ViewModel lanza una corrutina en `viewModelScope` y llama al repositorio, que llama al DAO (`suspend`). No hace falta "refrescar" la lista: el `Flow` de lectura emite el nuevo estado.
3. **Datos derivados:** `totalSpent`, `remainingBudget` y `categoryBreakdown` se calculan en el ViewModel con `map` y `combine` sobre los `Flow`, no en la UI.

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

### 4.4 Estado de la UI

- Patrón *state hoisting*: cada pantalla tiene un composable "con ViewModel" (`HomeScreen`) y otro "sin estado" que recibe datos y lambdas (`HomeScreenContent`). El segundo es el que se usa en los `@Preview`.
- El formulario usa `rememberSaveable`, así que no se pierde lo escrito al girar la pantalla (comprobado; ver sección 9).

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

### 5.4 BottomBar

- `NavigationBar` con **Inicio** y **Estadísticas**. Solo se muestra en esas dos pantallas.
- Al cambiar de pestaña se usa `popUpTo(startDestination) { saveState = true }`, `launchSingleTop` y `restoreState`, para no acumular pantallas en la pila y conservar el scroll de cada pestaña.

---

## 6. Checklist de requisitos técnicos

| Requisito del enunciado | ✔ | Dónde está |
|---|:---:|---|
| Al menos 1 `@Entity` | ✅ | `data/ExpenseEntity.kt` |
| 1 `@Dao` con CRUD completo y `Flow` | ✅ | `data/ExpenseDao.kt` (ver tabla 4.2) |
| `RoomDatabase` | ✅ | `data/AppDatabase.kt` |
| ViewModel creado con `ViewModelProvider.Factory` | ✅ | `ui/viewmodel/BudgetViewModelFactory.kt` + `MainActivity.kt` |
| Prohibido acceder al DAO desde la UI | ✅ | Repositorio intermedio; `ui/screens/*` no importa nada de `ExpenseDao` |
| Rutas tipadas con `sealed class` | ✅ | `Screen` en `ui/navigation/PocketBudgetNav.kt` |
| Navegación global con BottomBar | ✅ | `NavigationBar` en `PocketBudgetNav.kt` |
| Paso de parámetros entre al menos 2 pantallas | ✅ | `expenseId` → Detalle y → Formulario de edición |
| `LazyColumn` | ✅ | `HomeScreen.kt` (gastos), `StatsScreen.kt` (categorías) |
| `Card` | ✅ | Tarjeta de presupuesto, cada gasto, detalle, formulario, estadísticas |
| `OutlinedTextField` | ✅ | Descripción e importe (`ExpenseFormScreen.kt`), diálogo de presupuesto (`HomeScreen.kt`) |
| `Checkbox` | ✅ | "Gasto fijo" en `ExpenseFormScreen.kt` y `ExpenseDetailScreen.kt` (en el detalle hace `UPDATE` en Room al instante) |
| `Text` | ✅ | Todas las pantallas |
| Textos externalizados en `strings.xml` | ✅ | Todo con `stringResource(R.string.…)`; categorías con `@StringRes`; textos con formato tipo `%1$d%% del presupuesto utilizado` |
| Compila y se ejecuta sin crashes | ✅ | `./gradlew assembleDebug lintDebug` sin errores; probado en 2 AVD con el buffer de crashes de `logcat` vacío (sección 9) |
| `.gitignore` e historial progresivo | ✅ | `.gitignore` (excluye `build/`, `.gradle/`, `local.properties`, `.kotlin/`…) y `.gitattributes`; ver sección 11 |

---

## 7. Alcance implementado respecto a los mockups de la UT1

| Pantalla del mockup | Estado | Qué hace en la app |
|---|---|---|
| **Inicio** | ✅ Implementada | Tarjeta con presupuesto mensual (editable con ✏️), gastado, disponible y barra de progreso. Se pone roja al pasar del 80 % y la tarjeta cambia de color si te pasas del presupuesto. Lista de movimientos (`LazyColumn` de `Card`) con emoji de categoría, fecha, importe y etiqueta "Fijo". Pulsar abre el detalle y deslizar a la izquierda borra. Mensaje cuando la lista está vacía |
| **Añadir gasto** | ✅ Implementada | Descripción y cantidad (`OutlinedTextField`, admite `12,50` y `12.50`), `Checkbox` de gasto fijo y selector de 6 categorías. Si los datos no son válidos muestra un error y no guarda |
| **Estadísticas** | ✅ Implementada | Total gastado y % del presupuesto consumido. Desglose por categoría ordenado de mayor a menor, con barra y % de cada una |
| **Detalle de gasto** | ➕ Nueva (no estaba en el mockup) | Hace falta para el paso de parámetros. Muestra importe, categoría y fecha, un `Checkbox` "Gasto fijo mensual", **Editar** y **Eliminar** (con diálogo de confirmación) |
| **Editar gasto** | ➕ Nueva | Reutiliza el formulario de alta, rellenado con los datos de Room y con el botón "Guardar cambios" |
| Tema oscuro | ➕ Extra | Paleta verde menta adaptada al modo oscuro del sistema |

**Fuera del MVP (posibles mejoras):** filtrar gastos por mes, que los gastos fijos se repitan solos cada mes, gráficos circulares, exportar los datos y migraciones reales de Room.

> ⚠️ **Pendiente:** los mockups originales de la UT1 no estaban en este equipo. Para completar la comparación hay que guardar las imágenes del mockup en `docs/screenshots/` con estos nombres: `mockup_home.png`, `mockup_add.png` y `mockup_stats.png`. La tabla de la sección 8 ya las enlaza.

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

**Rotación** (formulario de edición girado en Pixel 9a; los datos escritos se mantienen):

<img src="docs/screenshots/pixel9a_landscape.png" width="480"/>

---

## 9. Pruebas realizadas

Pruebas manuales en los dos emuladores, hechas con `adb` y `uiautomator` (script `scripts/ui.sh`). Después de cada sesión se comprobó el buffer de crashes con `adb logcat -b crash`.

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

Además: `./gradlew assembleDebug lintDebug` termina sin errores. Los avisos de lint que quedan son de versiones de dependencias más nuevas y de colores de la plantilla sin usar.

---

## 10. Uso de IA

### 10.1 Herramientas

| Herramienta | Modelo | Para qué |
|---|---|---|
| **Claude Code** (CLI de Anthropic, en la terminal de Windows) | Claude Opus 5.5 | Revisar el proyecto frente a los requisitos y completarlo, compilar, probar en emuladores, sacar las capturas y redactar este README |

### 10.2 Agentes y subagentes

- **No se usó ningún subagente.** Todo lo hizo una sola sesión de Claude Code (el agente principal). No se lanzaron agentes especializados como `kotlin-specialist` o `code-reviewer`, ni se delegó trabajo en paralelo.
- **No se configuró ningún agente nuevo** para este proyecto. En el equipo hay definiciones de agentes instaladas a nivel de usuario (`~/.claude/agents/`), pero no se crearon ni modificaron, y ninguna se invocó.
- No hay configuración de Claude dentro del repositorio: ni carpeta `.claude/`, ni `CLAUDE.md`, ni hooks.

### 10.3 Herramientas que usó el agente

| Herramienta | Uso |
|---|---|
| Lectura y escritura de archivos | Leer todo el código y escribir o editar los `.kt`, `strings.xml` y este README |
| Terminal (Git Bash / PowerShell) | `./gradlew assembleDebug lintDebug`, `git init` / `git commit`, gestionar los emuladores |
| Android SDK: `emulator`, `adb`, `uiautomator`, `screencap` | Arrancar los AVD `Pixel_9a` y `Medium_Phone`, instalar la APK, pulsar y escribir en la app, leer el árbol de vistas, hacer capturas y revisar `logcat` |
| `scripts/ui.sh` | Script escrito durante la sesión para pulsar elementos por su texto y hacer capturas. Se incluye en el repositorio para poder repetir el proceso |

### 10.4 Qué se hizo con IA, paso a paso

1. **Análisis:** comparar el proyecto con el enunciado. Faltaban `update` y `getById` en el DAO, la Factory, el paso de parámetros, el `Checkbox`, los textos en `strings.xml`, el repositorio Git y el README.
2. **Capa de datos:** completar el CRUD del DAO, añadir el campo `isRecurring`, el enum `ExpenseCategory` y `ExpenseRepository`, y subir la base de datos a la versión 2.
3. **ViewModel:** quitar `AndroidViewModel`, inyectar dependencias por constructor y crear `BudgetViewModelFactory`.
4. **Navegación:** `sealed class Screen` con `createRoute(id)`, `navArgument` de tipo `Long` y las pantallas nuevas de Detalle y Formulario (alta/edición).
5. **UI:** pasar todos los textos a `strings.xml`, añadir el `Checkbox`, arreglar el contraste del modo oscuro y el doble margen superior, y aceptar decimales con coma.
6. **Verificación:** compilar y pasar lint, y probar en 2 emuladores (sección 9). Durante las pruebas apareció un detalle: al editar, la cantidad salía como `20.0`. Se corrigió para que salga `20,00` y se repitió la prueba.
7. **Documentación:** capturas y este README.

### 10.5 Revisión humana

Todo el código generado lo ha revisado el alumno, y debe poder explicarlo en la defensa (ver sección 12). La IA no ha añadido dependencias nuevas: todas las librerías ya estaban en `libs.versions.toml`.

---

## 11. Historial de Git

```bash
git log --oneline
```

Commits en orden:

1. **Estado inicial:** Room, ViewModel y las pantallas Inicio, Añadir y Estadísticas (punto de partida).
2. **MVVM completo:** CRUD de Room, Repository, Factory, rutas tipadas y detalle.
3. **README:** alcance, checklist de requisitos, capturas y uso de IA.
4. **Capturas en 2 emuladores**, formato del importe al editar y README detallado.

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
`getAllExpenses()` devuelve un `Flow`. Room lo vuelve a emitir cada vez que cambia la tabla `expenses`. El ViewModel lo expone como `StateFlow` y Compose lo observa con `collectAsState()`, así que se recompone sin hacer nada más.

**¿Por qué `stateIn(..., WhileSubscribed(5000), ...)`?**
Convierte el `Flow` frío en un `StateFlow` caliente con valor inicial. Los 5 s mantienen la suscripción durante una rotación, para no volver a consultar la base de datos.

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
