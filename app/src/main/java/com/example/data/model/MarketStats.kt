package com.example.data.model

data class MarketStats(
    val symbol: String,
    val name: String,
    val price: Double,
    val priceChangePercent: Double,
    val high: Double,
    val low: Double,
    val volume: Double,
    val rsi: Double,
    val maFast: Double,
    val maSlow: Double,
    val volumeSurgeRatio: Double, // current vol / avg vol
    val lastHistoricalPrices: List<Double> = emptyList(),
    val openInterest: Double = 50000000.0, // 合約持倉量
    val cvd: Double = 0.0 // 累計成交量差
) {
    val displaySymbol: String
        get() = symbol.replace("USDT", "")

    val formattedPrice: String
        get() = when {
            price >= 10000 -> String.format("$%,.2f", price)
            price >= 1000 -> String.format("$%,.2f", price)
            price >= 1 -> String.format("$%.4f", price)
            else -> String.format("$%.6f", price)
        }

    val formattedVolume: String
        get() = when {
            volume >= 1_000_000 -> String.format("%.2fM", volume / 1_000_000.0)
            volume >= 1_000 -> String.format("%.2fK", volume / 1_000.0)
            else -> String.format("%.2f", volume)
        }
}
