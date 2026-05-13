package com.example.currencyconverter.data.remote

import com.google.gson.annotations.SerializedName

data class CbrResponse(
    @SerializedName("Date") val date: String,
    @SerializedName("Valute") val valute: Map<String, ValuteInfo>
)

data class ValuteInfo(
    @SerializedName("ID") val id: String,
    @SerializedName("CharCode") val charCode: String,
    @SerializedName("Nominal") val nominal: Int,
    @SerializedName("Name") val name: String,
    @SerializedName("Value") val value: Double
)