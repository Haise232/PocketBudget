package com.example.pocketbudget.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Category
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Euro
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.example.pocketbudget.R
import com.example.pocketbudget.data.ExpenseCategory
import com.example.pocketbudget.data.ExpenseEntity
import com.example.pocketbudget.ui.navigation.Screen
import com.example.pocketbudget.ui.theme.PocketBudgetTheme
import com.example.pocketbudget.ui.util.formatAmountForInput
import com.example.pocketbudget.ui.viewmodel.BudgetViewModel
import kotlinx.coroutines.flow.flowOf

/**
 * Pantalla de alta/edición de un gasto.
 * Si [expenseId] es [Screen.NEW_EXPENSE_ID] se crea un gasto nuevo; si no, se edita el existente.
 */
@Composable
fun ExpenseFormScreen(
    expenseId: Long,
    viewModel: BudgetViewModel,
    onNavigateBack: () -> Unit
) {
    val isEditing = expenseId != Screen.NEW_EXPENSE_ID
    val expenseFlow = remember(expenseId) {
        if (isEditing) viewModel.getExpense(expenseId) else flowOf(null)
    }
    val existing by expenseFlow.collectAsState(initial = null)

    ExpenseFormContent(
        isEditing = isEditing,
        existing = existing,
        onSave = { title, amount, category, isRecurring ->
            viewModel.saveExpense(existing, title, amount, category, isRecurring)
            onNavigateBack()
        },
        onNavigateBack = onNavigateBack
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExpenseFormContent(
    isEditing: Boolean,
    existing: ExpenseEntity?,
    onSave: (String, Double, ExpenseCategory, Boolean) -> Unit,
    onNavigateBack: () -> Unit
) {
    // rememberSaveable: el formulario no se pierde al girar la pantalla
    var title by rememberSaveable { mutableStateOf("") }
    var amountText by rememberSaveable { mutableStateOf("") }
    var selectedCategory by rememberSaveable { mutableStateOf(ExpenseCategory.FOOD) }
    var isRecurring by rememberSaveable { mutableStateOf(false) }
    var showError by rememberSaveable { mutableStateOf(false) }
    var prefilled by rememberSaveable { mutableStateOf(false) }

    // En modo edición, rellenamos el formulario una sola vez con los datos de Room
    LaunchedEffect(existing) {
        if (existing != null && !prefilled) {
            title = existing.title
            amountText = formatAmountForInput(existing.amount)
            selectedCategory = ExpenseCategory.fromKey(existing.category)
            isRecurring = existing.isRecurring
            prefilled = true
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = stringResource(if (isEditing) R.string.form_title_edit else R.string.form_title_new),
                        fontWeight = FontWeight.Bold
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(
                            Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(R.string.action_back)
                        )
                    }
                }
            )
        }
    ) { paddingValues ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .verticalScroll(rememberScrollState())
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp)
        ) {
            // Tarjeta contenedora de los campos de texto
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(24.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
            ) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    Text(
                        text = stringResource(R.string.form_section_details),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )

                    OutlinedTextField(
                        value = title,
                        onValueChange = { title = it; showError = false },
                        label = { Text(stringResource(R.string.form_description_label)) },
                        leadingIcon = { Icon(Icons.Default.Description, contentDescription = null) },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        shape = RoundedCornerShape(16.dp)
                    )

                    OutlinedTextField(
                        value = amountText,
                        onValueChange = { amountText = it; showError = false },
                        label = { Text(stringResource(R.string.form_amount_label)) },
                        leadingIcon = { Icon(Icons.Default.Euro, contentDescription = null) },
                        modifier = Modifier.fillMaxWidth(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        isError = showError,
                        shape = RoundedCornerShape(16.dp),
                        suffix = { Text(stringResource(R.string.form_currency_suffix)) }
                    )

                    // Checkbox: toda la fila es pulsable (mejor accesibilidad)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .toggleable(
                                value = isRecurring,
                                onValueChange = { isRecurring = it },
                                role = Role.Checkbox
                            ),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Checkbox(checked = isRecurring, onCheckedChange = null)
                        Text(
                            text = stringResource(R.string.form_recurring_label),
                            style = MaterialTheme.typography.bodyLarge,
                            modifier = Modifier.padding(start = 8.dp)
                        )
                    }
                }
            }

            // Selección de categoría
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Category,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp)
                    )
                    Text(
                        text = stringResource(R.string.form_select_category),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                }

                ExpenseCategory.entries.chunked(3).forEach { rowItems ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        rowItems.forEach { category ->
                            val isSelected = selectedCategory == category
                            Surface(
                                onClick = { selectedCategory = category },
                                modifier = Modifier.weight(1f),
                                shape = RoundedCornerShape(16.dp),
                                color = if (isSelected) MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.surfaceVariant,
                                tonalElevation = if (isSelected) 4.dp else 0.dp
                            ) {
                                Column(
                                    modifier = Modifier.padding(vertical = 12.dp, horizontal = 4.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Text(text = category.emoji, style = MaterialTheme.typography.titleLarge)
                                    Text(
                                        text = stringResource(category.labelRes),
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                                        color = if (isSelected) MaterialTheme.colorScheme.onPrimary
                                        else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
            }

            if (showError) {
                Text(
                    text = stringResource(R.string.form_error),
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Medium
                )
            }

            Button(
                onClick = {
                    // Se aceptan tanto "12.5" como "12,5"
                    val amount = amountText.replace(',', '.').toDoubleOrNull()
                    if (title.isNotBlank() && amount != null && amount > 0) {
                        onSave(title, amount, selectedCategory, isRecurring)
                    } else {
                        showError = true
                    }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp),
                shape = RoundedCornerShape(16.dp)
            ) {
                Text(
                    text = stringResource(if (isEditing) R.string.form_save_edit else R.string.form_save_new),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

@Preview(showBackground = true)
@Composable
fun ExpenseFormPreview() {
    PocketBudgetTheme {
        ExpenseFormContent(
            isEditing = false,
            existing = null,
            onSave = { _, _, _, _ -> },
            onNavigateBack = {}
        )
    }
}
