package com.example.currencyconverter

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.currencyconverter.data.local.CachedRateEntity
import com.example.currencyconverter.ui.viewmodel.ConverterViewModel

class MainActivity : ComponentActivity() {
    private val viewModel: ConverterViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme {
                Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                    ConverterScreen(viewModel)
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ConverterScreen(viewModel: ConverterViewModel) {
    val state by viewModel.uiState.collectAsState()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = "Конвертер валют",
            fontSize = 28.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(bottom = 16.dp)
        )

        // Поле ввода даты
        OutlinedTextField(
            value = state.selectedDateText,
            onValueChange = { viewModel.onDateChanged(it) },
            label = { Text("Дата (дд.мм.гггг)") },
            modifier = Modifier.fillMaxWidth(0.7f),
            singleLine = true
        )

        Spacer(modifier = Modifier.height(8.dp))

        // На какую дату фактически взят курс
        if (state.actualRatesDateInfo.isNotEmpty()) {
            Text(
                text = state.actualRatesDateInfo,
                fontSize = 14.sp,
                color = MaterialTheme.colorScheme.primary,
                fontWeight = FontWeight.Medium
            )
        }

        if (state.isLoading) {
            CircularProgressIndicator(modifier = Modifier.padding(16.dp))
        }

        state.errorMessage?.let {
            Text(text = it, color = MaterialTheme.colorScheme.error, modifier = Modifier.padding(8.dp))
        }

        Spacer(modifier = Modifier.height(24.dp))

        // Верхний блок валюты
        CurrencyRow(
            label = "Из валюты",
            selectedCurrency = state.sourceCurrency,
            value = state.sourceValue,
            currencies = state.rates,
            onCurrencySelected = { viewModel.onSourceCurrencySelected(it) },
            onValueChanged = { viewModel.onSourceValueChanged(it) }
        )

        Spacer(modifier = Modifier.height(16.dp))

        // Нижний блок валюты
        CurrencyRow(
            label = "В валюту",
            selectedCurrency = state.targetCurrency,
            value = state.targetValue,
            currencies = state.rates,
            onCurrencySelected = { viewModel.onTargetCurrencySelected(it) },
            onValueChanged = { viewModel.onTargetValueChanged(it) }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CurrencyRow(
    label: String,
    selectedCurrency: CachedRateEntity?,
    value: String,
    currencies: List<CachedRateEntity>,
    onCurrencySelected: (CachedRateEntity) -> Unit,
    onValueChanged: (String) -> Unit
) {
    var expanded by remember { mutableStateOf(false) }

    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Выпадающий список
        ExposedDropdownMenuBox(
            expanded = expanded,
            onExpandedChange = { expanded = !expanded },
            modifier = Modifier.weight(1.5f)
        ) {
            OutlinedTextField(
                value = selectedCurrency?.let { "${it.name} (${it.charCode})" } ?: "Выберите валюту",
                onValueChange = {},
                readOnly = true,
                label = { Text(label) },
                trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded) },
                modifier = Modifier.menuAnchor()
            )
            ExposedDropdownMenu(
                expanded = expanded,
                onDismissRequest = { expanded = false }
            ) {
                currencies.forEach { currency ->
                    DropdownMenuItem(
                        text = { Text("${currency.name} (${currency.charCode})") },
                        onClick = {
                            onCurrencySelected(currency)
                            expanded = false
                        }
                    )
                }
            }
        }

        // Поле для ввода суммы числового значения
        OutlinedTextField(
            value = value,
            onValueChange = onValueChanged,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            modifier = Modifier.weight(1f),
            singleLine = true
        )
    }
}