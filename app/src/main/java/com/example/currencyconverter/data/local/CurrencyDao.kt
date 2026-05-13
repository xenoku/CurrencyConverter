package com.example.currencyconverter.data.local

import androidx.room.*

@Dao
interface CurrencyDao {
    @Query("SELECT * FROM cached_rates WHERE date = :date")
    suspend fun getRatesByDate(date: String): List<CachedRateEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertRates(rates: List<CachedRateEntity>)

    @Query("SELECT * FROM app_state WHERE id = 1")
    suspend fun getAppState(): AppStateEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun saveAppState(state: AppStateEntity)
}