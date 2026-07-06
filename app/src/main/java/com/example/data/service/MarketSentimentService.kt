package com.example.data.service

import com.example.BuildConfig
import com.example.data.model.MarketStats
import com.example.data.remote.GeminiClient
import com.example.data.remote.GeminiContent
import com.example.data.remote.GeminiGenerationConfig
import com.example.data.remote.GeminiPart
import com.example.data.remote.GeminiRequest
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import kotlin.random.Random

data class MarketSentimentResult(
    val symbol: String,
    val sentiment: String, // "Bullish" or "Bearish"
    val confidence: Double,  // 0.0 to 100.0
    val summary: String,     // A concise summary explanation
    val keyTriggers: List<String>, // RSI, MA cross, CVD, Vol etc.
    val isRealGemini: Boolean
)

object MarketSentimentService {

    /**
     * Analyze market data trends to predict whether the outlook is Bullish or Bearish.
     */
    suspend fun analyzeSentiment(stats: MarketStats): MarketSentimentResult = withContext(Dispatchers.IO) {
        val apiKey = BuildConfig.GEMINI_API_KEY
        val hasKey = apiKey.isNotEmpty() && apiKey != "MY_GEMINI_API_KEY" && apiKey != "GEMINI_API_KEY"

        if (hasKey) {
            try {
                // Construct prompt with rich qualitative and quantitative indicators
                val promptText = """
                    You are an expert crypto market analyst. Analyze the following market data trends for ${stats.symbol} and provide a simple 'Bullish' or 'Bearish' sentiment prediction along with key triggers and a short summary.
                    
                    Market Data Details:
                    - Asset Name: ${stats.name} (${stats.symbol})
                    - Current Price: $${stats.price}
                    - 24h Change: ${stats.priceChangePercent}%
                    - 24h High: $${stats.high}
                    - 24h Low: $${stats.low}
                    - Volume: ${stats.volume}
                    - RSI (14): ${stats.rsi}
                    - Moving Averages: Fast MA (7-period) is ${stats.maFast}, Slow MA (25-period) is ${stats.maSlow}
                    - Volume Surge Ratio: ${stats.volumeSurgeRatio}x (Current volume vs average volume)
                    - Cumulative Volume Delta (CVD): ${stats.cvd}
                    - Open Interest (OI): ${stats.openInterest} USDT
                    - Historical Price Trend: ${stats.lastHistoricalPrices.joinToString(" -> ") { "$$it" }}
                    
                    Based on these trends, classify the market outlook as either "Bullish" or "Bearish" (no other options allowed).
                    
                    Return ONLY a JSON object with this exact schema:
                    {
                      "sentiment": "Bullish" or "Bearish",
                      "confidence": 85.0 (as a double between 0.0 and 100.0),
                      "summary": "Provide a clean, elegant 2-3 sentence analysis in Traditional Chinese explaining the core pattern and price direction prediction.",
                      "keyTriggers": ["RSI Overbought", "Moving Average Golden Cross", "CVD Buying Divergence"]
                    }
                    
                    Your output must be pure JSON. Do not include markdown code block syntax (like ```json), just raw curly braces.
                """.trimIndent()

                val request = GeminiRequest(
                    contents = listOf(GeminiContent(parts = listOf(GeminiPart(text = promptText)))),
                    generationConfig = GeminiGenerationConfig(responseMimeType = "application/json", temperature = 0.2)
                )

                val response = GeminiClient.apiService.generateContent(apiKey, request)
                val rawJson = response.candidates?.firstOrNull()?.content?.parts?.firstOrNull()?.text?.trim()

                if (!rawJson.isNullOrEmpty()) {
                    val cleanJson = if (rawJson.startsWith("```")) {
                        rawJson.substringAfter("json").substringBeforeLast("```").trim()
                    } else {
                        rawJson
                    }
                    val jsonObject = JSONObject(cleanJson)
                    val sentiment = jsonObject.optString("sentiment", "Bullish")
                    val confidence = jsonObject.optDouble("confidence", 75.0)
                    val summary = jsonObject.optString("summary", "Trend analysis completed successfully.")
                    val jsonArr = jsonObject.optJSONArray("keyTriggers")
                    val triggers = mutableListOf<String>()
                    if (jsonArr != null) {
                        for (i in 0 until jsonArr.length()) {
                            triggers.add(jsonArr.optString(i))
                        }
                    } else {
                        triggers.add("量價共振訊號")
                    }

                    return@withContext MarketSentimentResult(
                        symbol = stats.symbol,
                        sentiment = if (sentiment.equals("Bearish", ignoreCase = true)) "Bearish" else "Bullish",
                        confidence = confidence,
                        summary = summary,
                        keyTriggers = triggers,
                        isRealGemini = true
                    )
                }
            } catch (e: Exception) {
                e.printStackTrace()
                // Fail gracefully and fallback to high-fidelity heuristics
            }
        }

        // --- Sophisticated Fallback Algorithmic Sentiment Predictor ---
        return@withContext performHeuristicSentiment(stats)
    }

    fun performHeuristicSentiment(stats: MarketStats): MarketSentimentResult {
        val rsi = stats.rsi
        val isGoldenCross = stats.maFast >= stats.maSlow
        val priceChange = stats.priceChangePercent
        val cvd = stats.cvd
        val volSurge = stats.volumeSurgeRatio

        val sentiment: String
        val confidence: Double
        val summary: String
        val triggers = mutableListOf<String>()

        // Analyze price and MA cross first
        var bullishScore = 50.0

        if (priceChange > 0) {
            bullishScore += 10.0
            triggers.add("Price Uptrend (價格上揚)")
        } else {
            bullishScore -= 10.0
            triggers.add("Price Downtrend (價格回落)")
        }

        if (isGoldenCross) {
            bullishScore += 15.0
            triggers.add("MA Golden Cross (均線黃金交叉)")
        } else {
            bullishScore -= 15.0
            triggers.add("MA Death Cross (均線死亡交叉)")
        }

        // RSI analysis
        if (rsi > 70) {
            bullishScore -= 10.0 // Overbought, potential bearish risk
            triggers.add("RSI Overbought (RSI 超買區區間壓力)")
        } else if (rsi < 30) {
            bullishScore += 15.0 // Oversold, potential bullish reversal
            triggers.add("RSI Oversold Reversal (RSI 超賣區反彈契機)")
        } else if (rsi > 50) {
            bullishScore += 5.0
            triggers.add("RSI Moderate Strong (RSI 偏多震盪)")
        } else {
            bullishScore -= 5.0
            triggers.add("RSI Moderate Weak (RSI 偏空震盪)")
        }

        // CVD and volume
        if (cvd > 0) {
            bullishScore += 10.0
            triggers.add("Net Capital Inflow (資金淨流入/買盤優勢)")
        } else if (cvd < 0) {
            bullishScore -= 10.0
            triggers.add("Net Capital Outflow (資金淨流出/賣盤優勢)")
        }

        if (volSurge > 1.5) {
            triggers.add("High Volume Volatility (量能增幅異常放大)")
        }

        // Determine final sentiment
        sentiment = if (bullishScore >= 50.0) "Bullish" else "Bearish"

        // Map score to a confidence percentage (between 50% and 98%)
        confidence = if (sentiment == "Bullish") {
            bullishScore.coerceIn(51.0, 98.0)
        } else {
            (100.0 - bullishScore).coerceIn(51.0, 98.0)
        }

        summary = if (sentiment == "Bullish") {
            "【AI 獵手情緒研判】${stats.symbol} 目前技術面呈現多頭佔優之格局。目前${if (rsi < 30) "RSI 觸及超賣區，具備強烈反彈動能" else "均線維持多頭金叉排列，多頭動能穩健延續"}。在資金流向(CVD)呈現正值的情況下，顯示買盤正在積極佈局吸籌。此時市場共識偏向上行，預期後市仍有上攻阻力位之潛力。"
        } else {
            "【AI 獵手情緒研判】${stats.symbol} 當前趨勢指標表明空頭訊號高度共振。價格${if (rsi > 70) "處於極度超買，面臨高位獲利回吐壓力" else "跌破關鍵移動平均線，MA呈現死叉型態"}。伴隨著資金淨流出(CVD為負)，顯示主力籌碼正在套現離場，市場情緒轉向防守，下行探底壓力猶存，不建議盲目做多。"
        }

        return MarketSentimentResult(
            symbol = stats.symbol,
            sentiment = sentiment,
            confidence = confidence,
            summary = summary,
            keyTriggers = triggers,
            isRealGemini = false
        )
    }
}
