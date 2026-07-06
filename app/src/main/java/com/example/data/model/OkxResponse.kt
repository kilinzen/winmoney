package com.example.data.model

import com.squareup.moshi.Json
import com.squareup.moshi.JsonClass

@JsonClass(generateAdapter = true)
data class OkxResponse<T>(
    @Json(name = "code") val code: String,
    @Json(name = "msg") val msg: String,
    @Json(name = "data") val data: List<T>
)

@JsonClass(generateAdapter = true)
data class OkxTickerResponse(
    @Json(name = "instId") val instId: String,
    @Json(name = "last") val last: String?,
    @Json(name = "open24h") val open24h: String?,
    @Json(name = "high24h") val high24h: String?,
    @Json(name = "low24h") val low24h: String?,
    @Json(name = "vol24h") val vol24h: String?,
    @Json(name = "ts") val ts: String?
)
