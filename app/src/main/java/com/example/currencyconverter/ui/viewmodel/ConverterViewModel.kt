package com.example.currencyconverter.ui.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.currencyconverter.data.local.AppDatabase
import com.example.currencyconverter.data.local.AppStateEntity
import com.example.currencyconverter.data.local.CachedRateEntity
import com.example.currencyconverter.data.remote.CbrApiService
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import java.text.SimpleDateFormat
import java.util.*

data class ConverterUiState(
    val rates: List<CachedRateEntity> = emptyList(),
    val selectedDateText: String = "",
    val actualRatesDateInfo: String = "",
    val sourceCurrency: CachedRateEntity? = null,
    val targetCurrency: CachedRateEntity? = null,
    val sourceValue: String = "1",
    val targetValue: String = "",
    val isLoading: Boolean = false,
    val errorMessage: String? = null
)

class ConverterViewModel(application: Application) : AndroidViewModel(application) {

    private val db by lazy { AppDatabase.getDatabase(application).currencyDao() }
    private val api: CbrApiService

    private val _uiState = MutableStateFlow(ConverterUiState())
    val uiState: StateFlow<ConverterUiState> = _uiState.asStateFlow()

    private val apiDateFormat = SimpleDateFormat("yyyy/MM/dd", Locale.US)
    private val uiDateFormat = SimpleDateFormat("dd.MM.yyyy", Locale.US)

    // Рубль - базовая валюта по умолчанию
    private val rubleEntity = CachedRateEntity("RUB", "", "RUB", "Российский рубль", 1, 1.0)

    init {
        val retrofit = Retrofit.Builder()
            .baseUrl("https://www.cbr-xml-daily.ru/")
            .addConverterFactory(GsonConverterFactory.create())
            .build()
        api = retrofit.create(CbrApiService::class.java)

        viewModelScope.launch(Dispatchers.IO) {
            try {
                val savedState = db.getAppState()
                val initialDateStr = savedState?.selectedDate ?: uiDateFormat.format(Date())

                _uiState.update {
                    it.copy(
                        selectedDateText = initialDateStr,
                        sourceValue = savedState?.sourceValue ?: "1"
                    )
                }

                loadRatesForDate(initialDateStr, savedState)
            } catch (e: Exception) {
                _uiState.update { it.copy(errorMessage = "Ошибка БД: ${e.localizedMessage}") }
            }
        }
    }

    private inline fun <T> MutableStateFlow<T>.update(function: (T) -> T) {
        while (true) {
            val prev = value
            val next = function(prev)
            if (compareAndSet(prev, next)) return
        }
    }

    fun onDateChanged(newDateStr: String) {
        _uiState.value = _uiState.value.copy(selectedDateText = newDateStr)
        if (newDateStr.length == 10) { // Ожидаем корректный ввод дд.мм.гггг
            loadRatesForDate(newDateStr)
        }
    }

    private fun loadRatesForDate(dateStr: String, savedState: AppStateEntity? = null) {
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isLoading = true, errorMessage = null)
            try {
                val parsedDate = uiDateFormat.parse(dateStr) ?: Date()
                val calendar = Calendar.getInstance().apply { time = parsedDate }

                var foundRates: List<CachedRateEntity> = emptyList()
                var daysOffset = 0
                var currentCheckingDate = calendar.time

                // Если на выбранную дату курса нет, шагаем назад до 10 дней
                while (foundRates.isEmpty() && daysOffset < 10) {
                    val checkDateStr = uiDateFormat.format(currentCheckingDate)

                    // Пытаемся взять из БД
                    val localRates = db.getRatesByDate(checkDateStr)
                    if (localRates.isNotEmpty()) {
                        foundRates = localRates
                        break
                    }

                    // Пытаемся скачать из Сети
                    val isToday = uiDateFormat.format(Date()) == checkDateStr
                    val response = if (isToday) {
                        api.getDailyRate()
                    } else {
                        val y = SimpleDateFormat("yyyy", Locale.US).format(currentCheckingDate)
                        val m = SimpleDateFormat("MM", Locale.US).format(currentCheckingDate)
                        val d = SimpleDateFormat("dd", Locale.US).format(currentCheckingDate)
                        api.getArchiveRate(y, m, d)
                    }

                    if (response.isSuccessful && response.body() != null) {
                        val body = response.body()!!
                        val networkRates = body.valute.values.map {
                            CachedRateEntity(
                                id = "${checkDateStr}_${it.charCode}",
                                date = checkDateStr,
                                charCode = it.charCode,
                                name = it.name,
                                nominal = it.nominal,
                                value = it.value
                            )
                        }
                        db.insertRates(networkRates)
                        foundRates = networkRates
                        break
                    }

                    calendar.add(Calendar.DAY_OF_YEAR, -1)
                    currentCheckingDate = calendar.time
                    daysOffset++
                }

                if (foundRates.isNotEmpty()) {
                    val actualDate = foundRates.first().date
                    val fullList = listOf(rubleEntity) + foundRates

                    // Восстановление выбранных валют
                    val source = fullList.find { it.charCode == (savedState?.sourceCurrencyCode ?: "RUB") } ?: rubleEntity
                    val target = fullList.find { it.charCode == (savedState?.targetCurrencyCode ?: "BGN") } ?: fullList.getOrNull(1)

                    _uiState.value = _uiState.value.copy(
                        rates = fullList,
                        actualRatesDateInfo = "Курс на $actualDate",
                        sourceCurrency = source,
                        targetCurrency = target,
                        isLoading = false
                    )
                    calculateConversion(isSourceChanged = true)
                } else {
                    _uiState.value = _uiState.value.copy(isLoading = false, errorMessage = "Курсы не найдены")
                }
            } catch (e: Exception) {
                _uiState.value = _uiState.value.copy(isLoading = false, errorMessage = e.localizedMessage)
            }
        }
    }

    fun onSourceCurrencySelected(currency: CachedRateEntity) {
        _uiState.value = _uiState.value.copy(sourceCurrency = currency)
        calculateConversion(isSourceChanged = true)
        saveCurrentState()
    }

    fun onTargetCurrencySelected(currency: CachedRateEntity) {
        _uiState.value = _uiState.value.copy(targetCurrency = currency)
        calculateConversion(isSourceChanged = true)
        saveCurrentState()
    }

    fun onSourceValueChanged(newValue: String) {
        _uiState.value = _uiState.value.copy(sourceValue = newValue)
        calculateConversion(isSourceChanged = true)
        saveCurrentState()
    }

    fun onTargetValueChanged(newValue: String) {
        _uiState.value = _uiState.value.copy(targetValue = newValue)
        calculateConversion(isSourceChanged = false)
    }

    private fun calculateConversion(isSourceChanged: Boolean) {
        val state = _uiState.value
        val src = state.sourceCurrency ?: return
        val tgt = state.targetCurrency ?: return

        if (isSourceChanged) {
            val srcAmount = state.sourceValue.toDoubleOrNull() ?: 0.0
            val rubles = srcAmount * (src.value / src.nominal)
            val tgtAmount = rubles / (tgt.value / tgt.nominal)
            _uiState.value = _uiState.value.copy(
                targetValue = if (tgtAmount == 0.0) "" else String.format(Locale.US, "%.4f", tgtAmount)
            )
        } else {
            val tgtAmount = state.targetValue.toDoubleOrNull() ?: 0.0
            val rubles = tgtAmount * (tgt.value / tgt.nominal)
            val srcAmount = rubles / (src.value / src.nominal)
            _uiState.value = _uiState.value.copy(
                sourceValue = if (srcAmount == 0.0) "" else String.format(Locale.US, "%.4f", srcAmount)
            )
        }
    }

    private fun saveCurrentState() {
        val state = _uiState.value
        viewModelScope.launch {
            db.saveAppState(
                AppStateEntity(
                    selectedDate = state.selectedDateText,
                    sourceCurrencyCode = state.sourceCurrency?.charCode ?: "RUB",
                    targetCurrencyCode = state.targetCurrency?.charCode ?: "BGN",
                    sourceValue = state.sourceValue
                )
            )
        }
    }
}