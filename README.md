# PocketBudget 💶

MVP de una app Android para controlar los gastos personales frente a un presupuesto mensual.
Desarrollada con **Kotlin + Jetpack Compose (Material 3)**, arquitectura **MVVM**, **Navigation Compose** y persistencia local con **Room**.

---

## 1. Cómo ejecutarlo

1. Abrir la carpeta del proyecto en Android Studio.
2. Esperar a que termine la sincronización de Gradle.
3. Ejecutar la configuración `app` en un emulador (minSdk 33 → Android 13 o superior).

Desde la terminal: `./gradlew assembleDebug`

---

## 2. Arquitectura

```
UI (Compose)  ──eventos──▶  BudgetViewModel  ──▶  ExpenseRepository  ──▶  ExpenseDao  ──▶  Room (SQLite)
     ▲                          │ StateFlow                                   │ Flow
     └──────────────────────────┴─────────────────────────────────────────────┘
```

| Capa | Archivo | Qué hace |
|------|---------|----------|
| Entidad | `data/ExpenseEntity.kt` | `@Entity` tabla `expenses` (id, título, importe, categoría, `isRecurring`, fecha) |
| DAO | `data/ExpenseDao.kt` | `@Dao` con CRUD completo: `getAllExpenses()` y `getExpenseById()` devuelven `Flow`; `insert`, `update`, `delete` son `suspend` |
| Base de datos | `data/AppDatabase.kt` | `RoomDatabase` Singleton (`@Volatile` + `synchronized`) |
| Repositorio | `data/ExpenseRepository.kt` | Única puerta de acceso a los datos para el ViewModel |
| ViewModel | `ui/viewmodel/BudgetViewModel.kt` | Expone `StateFlow` (gastos, total, disponible, desglose) y las acciones |
| Factory | `ui/viewmodel/BudgetViewModelFactory.kt` | `ViewModelProvider.Factory` que inyecta repositorio y `SharedPreferences` |
| Navegación | `ui/navigation/PocketBudgetNav.kt` | `sealed class Screen` + `NavHost` + BottomBar |
| Pantallas | `ui/screens/*.kt` | Inicio, Detalle, Formulario (alta/edición) y Estadísticas |

**La UI nunca accede al DAO**: las pantallas solo reciben el `BudgetViewModel`, y este solo conoce el `ExpenseRepository`.

El ViewModel se crea en `MainActivity` con:

```kotlin
val viewModel = ViewModelProvider(this, BudgetViewModelFactory(application))[BudgetViewModel::class.java]
```

---

## 3. Checklist de requisitos técnicos

| Requisito | Dónde se cumple |
|-----------|-----------------|
| ≥ 1 `@Entity` | `ExpenseEntity` |
| `@Dao` con CRUD completo y `Flow` | `ExpenseDao` (Create `insertExpense`, Read `getAllExpenses`/`getExpenseById` con `Flow`, Update `updateExpense`, Delete `deleteExpense`) |
| `RoomDatabase` | `AppDatabase` |
| ViewModel con `ViewModelProvider.Factory` | `BudgetViewModelFactory` + `MainActivity` |
| Prohibido DAO desde la UI | Repositorio intermedio; las pantallas solo reciben el ViewModel |
| Rutas tipadas con `sealed class` | `Screen.Home`, `Screen.Stats`, `Screen.ExpenseDetail`, `Screen.ExpenseForm` |
| Navegación global | `NavigationBar` (BottomBar) con Inicio / Estadísticas |
| Paso de parámetros entre ≥ 2 pantallas | `expenseId` (Long): Inicio → **Detalle** (`expense_detail/{expenseId}`) y Detalle → **Formulario de edición** (`expense_form?expenseId={expenseId}`) |
| `LazyColumn` | Lista de gastos (Inicio) y desglose por categoría (Estadísticas) |
| `Card` | Resumen de presupuesto, cada gasto, detalle, estadísticas |
| `OutlinedTextField` | Descripción e importe del formulario; diálogo de presupuesto |
| `Checkbox` | "Gasto fijo" en el formulario y en el detalle (se guarda en Room con `update`) |
| `Text` | En todas las pantallas |
| Textos en `strings.xml` | Todos los textos visibles usan `stringResource(R.string.…)`; las categorías usan `@StringRes` |

---

## 4. Alcance implementado respecto a los mockups de la UT1

> ✏️ **Revisar/ajustar con los mockups reales de la UT1.**

| Pantalla del mockup | Estado | Notas |
|---------------------|--------|-------|
| Inicio (resumen de presupuesto + lista de movimientos) | ✅ Implementada | Tarjeta con presupuesto, gastado, disponible y barra de progreso. Lista con `LazyColumn`. Borrado deslizando hacia la izquierda |
| Añadir gasto | ✅ Implementada | Descripción, cantidad, categoría y checkbox de gasto fijo. Validación de campos |
| Estadísticas | ✅ Implementada | Total y porcentaje del presupuesto; desglose por categoría con barras |
| Detalle de gasto | ➕ Añadida | No estaba en el mockup: hace falta para pasar parámetros entre pantallas y para editar o borrar |
| Editar gasto | ➕ Añadida | Reutiliza el formulario de alta en modo edición |
| _(otras pantallas del mockup)_ | ⏳ Fuera del MVP | _Indicar aquí lo que se queda para siguientes versiones_ |

Funcionalidad:
- Crear, ver, editar y borrar gastos (persisten en Room al cerrar la app).
- Presupuesto mensual editable (guardado en `SharedPreferences`).
- El estado del formulario sobrevive a la rotación (`rememberSaveable`) y el ViewModel también (`ViewModelProvider`).
- Tema claro/oscuro con paleta verde menta.

---

## 5. Capturas comparativas: Mockup UT1 vs. App real

Capturas en dos emuladores (AVD) distintos: **Pixel 9a** y **Medium Phone**.
Las imágenes están en `docs/screenshots/`.

### Inicio

| Mockup UT1 | Pixel 9a | Medium Phone |
|:---:|:---:|:---:|
| <img src="docs/screenshots/mockup_home.png" width="220"/> | <img src="docs/screenshots/pixel9a_home.png" width="220"/> | <img src="docs/screenshots/medium_home.png" width="220"/> |

### Añadir gasto

| Mockup UT1 | Pixel 9a | Medium Phone |
|:---:|:---:|:---:|
| <img src="docs/screenshots/mockup_add.png" width="220"/> | <img src="docs/screenshots/pixel9a_add.png" width="220"/> | <img src="docs/screenshots/medium_add.png" width="220"/> |

### Estadísticas

| Mockup UT1 | Pixel 9a | Medium Phone |
|:---:|:---:|:---:|
| <img src="docs/screenshots/mockup_stats.png" width="220"/> | <img src="docs/screenshots/pixel9a_stats.png" width="220"/> | <img src="docs/screenshots/medium_stats.png" width="220"/> |

### Detalle (pantalla nueva, sin mockup)

| Pixel 9a | Medium Phone |
|:---:|:---:|
| <img src="docs/screenshots/pixel9a_detail.png" width="220"/> | <img src="docs/screenshots/medium_detail.png" width="220"/> |

---

## 6. Uso de IA

> ✏️ **Revisar y completar con tu uso real.**

| Herramienta | Para qué se usó |
|-------------|-----------------|
| Claude Code (Anthropic) | Revisar el proyecto frente a los requisitos de la práctica y completar lo que faltaba: CRUD completo en el DAO (`update`, `getById`), `ExpenseRepository`, `BudgetViewModelFactory`, rutas tipadas con parámetro `expenseId`, pantallas de Detalle y Edición, `Checkbox` de gasto fijo, externalizar los textos a `strings.xml`, inicializar el repositorio Git y redactar la base de este README |
| _(otras: Gemini en Android Studio, ChatGPT, Copilot…)_ | _…_ |

Todo el código generado se ha revisado, compilado y probado manualmente en los emuladores, y puedo explicar su funcionamiento:
el flujo de datos Room → `Flow` → `StateFlow` → `collectAsState()`, el papel de la Factory, por qué la UI no ve el DAO y cómo se pasa `expenseId` con `navArgument`.
