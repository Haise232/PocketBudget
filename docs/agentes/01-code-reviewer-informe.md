# Informe del agente `code-reviewer`

> Revisión **de solo lectura**: el agente no modificó ningún archivo.
> Este es su informe final, sin editar. Las correcciones las aplicó después el agente `kotlin-specialist` (ver `02-kotlin-specialist-cambios.md`).

## Hallazgos (de más a menos grave)

1. **Alta – ExpenseFormScreen.kt + PocketBudgetNav.kt — Doble toque en "Guardar" ejecuta `onSave` dos veces.**
   Si se pulsa dos veces seguidas "Guardar gasto" en un alta, se insertan **2 gastos iguales** y se llama dos veces a `popBackStack()`. La segunda llamada saca también `home`: el NavHost se queda vacío y la pantalla aparece **en blanco**. Mientras dura la animación de salida, la pantalla que se va sigue aceptando toques.
   *Propuesta:* navegar solo desde la pantalla RESUMED con `dropUnlessResumed { navController.popBackStack() }`, en Detalle, en Formulario y en la flecha atrás. Además, desactivar el botón con una variable `saving`.

2. **Alta – ExpenseDetailScreen.kt — El mismo problema en Detalle.**
   Un doble toque en la flecha atrás, o "Eliminar" seguido de un toque en la flecha durante la transición, saca dos pantallas y deja la app en blanco. Efecto menor: como se navega antes de borrar, durante el fade puede verse un instante "Este gasto ya no existe".
   *Propuesta:* igual que en el punto 1.

3. **Media – ExpenseFormScreen.kt — Carrera `existing == null` en modo edición.**
   Al girar la pantalla en "Editar gasto", `rememberSaveable` conserva los campos, pero `existing` vale `null` unos milisegundos. Si se pulsa Guardar justo entonces, `saveExpense(null, …)` **inserta un duplicado** en lugar de actualizar.
   *Propuesta:* `enabled = !isEditing || existing != null`, o pasar el `expenseId` al ViewModel para que decida entre insert y update.

4. **Media – BudgetViewModel.kt — El "presupuesto mensual" se compara con el gasto de toda la historia.**
   Al empezar un mes nuevo, la barra sigue al 100 % por los gastos del mes anterior, y Estadísticas mezcla todos los meses.
   *Propuesta:* filtrar por el mes actual en el ViewModel, sin cambiar el DAO.

5. **Media – HomeScreen.kt y ExpenseFormScreen.kt — `toDoubleOrNull()` acepta "Infinity", "1e400" y "NaN".**
   Si se pega "Infinity" en Cantidad, se guarda ∞ €. El total pasa a ser ∞ y `amount/totalSpent` da `NaN`. `coerceIn` no corrige un NaN, así que la barra de progreso recibe NaN.
   *Propuesta:* una única función `parseAmount()` en `ui/util` que exija `isFinite()` y un rango razonable, y que redondee a 2 decimales.

6. **Media – varias pantallas — Uso de `collectAsState()`.**
   Con la app en segundo plano, la UI sigue recogiendo el Flow, así que `WhileSubscribed(5000)` nunca llega a parar el Flow de Room.
   *Propuesta:* cambiarlo por `collectAsStateWithLifecycle()`. Ya está en el classpath como dependencia transitiva de navigation-compose, aunque es recomendable declararlo explícitamente.

7. **Media – HomeScreen.kt — El swipe borra al instante, sin confirmación ni deshacer.**
   Un scroll en diagonal puede borrar un gasto sin querer y no hay forma de recuperarlo.
   *Propuesta:* un Snackbar con "Deshacer" que vuelva a insertar el gasto con el mismo id. *Positivo:* `key = { it.id }` es correcto.

8. **Baja – BudgetViewModel.kt — El presupuesto se guarda como `Float`.** Con 123456789,99 se recupera 123456792 €.
   *Propuesta:* guardarlo como `Long` con `toRawBits()` / `Double.fromBits()`.

9. **Baja – HomeScreen.kt — El diálogo de presupuesto muestra "500.0", con punto.** Además, si el valor no es válido no avisa: el botón simplemente no hace nada.
   *Propuesta:* usar `formatAmountForInput()` y añadir `isError` y un texto de ayuda (supportingText).

10. **Baja – Textos montados en código.** StatsScreen monta `"${emoji}  ${label}"` en Kotlin, y el error del formulario solo marca en rojo el campo Cantidad.
    *Propuesta:* mover el texto a un recurso con formato en `strings.xml`.

11. **Baja – Accesibilidad.**
    - Los botones de categoría no anuncian si están seleccionados.
    - TalkBack lee el emoji ("hamburguesa") antes del título.
    - El borrado por swipe no tiene una alternativa accesible.

    *Propuesta:* usar `selectable(role = Role.RadioButton)` dentro de un `selectableGroup()` y `clearAndSetSemantics {}` en los emojis.

12. **Baja – AppDatabase.kt — `fallbackToDestructiveMigration` borra los datos en cada cambio de esquema.** Es aceptable en un MVP, pero hay que documentarlo.

13. **Baja – Formatters.kt — Se crea un `NumberFormat` y un `SimpleDateFormat` en cada llamada** (en cada elemento de la LazyColumn).
    *Propuesta:* reutilizarlos.

## Veredicto del agente

> La arquitectura es limpia y cumple todos los requisitos obligatorios. El riesgo real son la navegación con doble toque (puntos 1 y 2: pantalla en blanco y duplicados) y la carrera `existing == null` en edición (punto 3).

## Lo que el agente valoró como bien hecho

- MVVM correcto: la UI nunca toca el DAO. Hay Repository, una Factory que inyecta el repositorio y las prefs, y el ViewModel tiene ámbito de Activity.
- El DAO tiene CRUD completo: las lecturas devuelven `Flow` y las escrituras son `suspend`, así que no hay riesgo de usar Room en el hilo principal.
- Rutas tipadas con sealed class y `createRoute`. Hay un argumento obligatorio y otro opcional con valor por defecto. La BottomBar usa `saveState`/`restoreState`/`launchSingleTop`.
- Las pantallas separan la parte con estado de la parte sin estado (`*Content`), lo que permite tener Previews.
- `rememberSaveable` en el formulario y los diálogos, y el Checkbox con `toggleable` + `Role.Checkbox`.
- El Detalle tiene los estados Loading / NotFound / Loaded, así que no falla si el gasto no existe.
- La categoría se guarda como clave del enum, con `OTHER` como valor de respaldo. Las divisiones por 0 están protegidas y las `key` de las LazyColumn son estables.
