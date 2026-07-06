package com.example.data.model

data class CryptoTickerResponse(
    val symbol: String,
    val priceChange: String?,
    val priceChangePercent: String?,
    val weightedAvgPrice: String?,
    val prevClosePrice: String?,
    val lastPrice: String?,
    val lastQty: String?,
    val bidPrice: String?,
    val bidQty: String?,
    val askPrice: String?,
    val askQty: String?,
    val openPrice: String?,
    val highPrice: String?,
    val lowPrice: String?,
    val volume: String?,
    val quoteVolume: String?,
    val openTime: Long?,
    val closeTime: Long?,
    val firstId: Long?,
    val lastId: Long?,
    val count: Long?
)

data class CryptoTicker(
    val symbol: String,
    val name: String,
    val price: Double,
    val priceChangePercent: Double,
    val high: Double,
    val low: Double,
    val volume: Double,
    val quoteVolume: Double,
    val isWatched: Boolean = false,
    val openInterest: Double = 50000000.0,
    val cvd: Double = 0.0
) {
    val displaySymbol: String
        get() = symbol.replace("USDT", "")

    val formattedPrice: String
        get() = when {
            price >= 1000 -> String.format("$%,.2f", price)
            price >= 1 -> String.format("$%.4f", price)
            else -> String.format("$%.6f", price)
        }

    val formattedChangePercent: String
        get() = String.format("%+2.2f%%", priceChangePercent)
}
