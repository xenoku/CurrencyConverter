package com.example.currencyconverter.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "cached_rates")
data class CachedRateEntity(
    @PrimaryKey val id: String,
    val date: String,
    val charCode: String,
    val name: String,
    val nominal: Int,
    val value: Double
)

@Entity(tableName = "app_state")
data class AppStateEntity(
    @PrimaryKey val id: Int = 1,
    val selectedDate: String,
    val sourceCurrencyCode: String,
    val targetCurrencyCode: String,
    val sourceValue: String
)