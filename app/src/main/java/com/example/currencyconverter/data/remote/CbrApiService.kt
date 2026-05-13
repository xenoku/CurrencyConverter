package com.example.currencyconverter.data.remote

import retrofit2.Response
import retrofit2.http.GET
import retrofit2.http.Path

interface CbrApiService {
    // Текущие курсы
    @GET("daily_json.js")
    suspend fun getDailyRate(): Response<CbrResponse>

    // Архивные курсы
    @GET("archive/{year}/{month}/{day}/daily_json.js")
    suspend fun getArchiveRate(
        @Path("year") year: String,
        @Path("month") month: String,
        @Path("day") day: String
    ): Response<CbrResponse>
}