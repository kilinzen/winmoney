package com.example.data.remote

import com.example.data.model.OkxResponse
import com.example.data.model.OkxTickerResponse
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import okhttp3.OkHttpClient
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import retrofit2.Retrofit
import retrofit2.converter.moshi.MoshiConverterFactory
import retrofit2.http.GET
import retrofit2.http.Query
import java.util.concurrent.TimeUnit
import java.text.SimpleDateFormat
import java.util.Date
import java.util.TimeZone
import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec
import android.util.Base64
import org.json.JSONObject
import java.util.Locale

interface OkxApiService {
    @GET("api/v5/market/tickers")
    suspend fun getTickers(
        @Query("instType") instType: String = "SPOT"
    ): OkxResponse<OkxTickerResponse>
}

object OkxClient {
    private val moshi = Moshi.Builder()
        .addLast(KotlinJsonAdapterFactory())
        .build()

    val okHttpClient = OkHttpClient.Builder()
        .connectTimeout(15, java.util.concurrent.TimeUnit.SECONDS)
        .readTimeout(15, java.util.concurrent.TimeUnit.SECONDS)
        .writeTimeout(15, java.util.concurrent.TimeUnit.SECONDS)
        .build()

    private val hosts = listOf(
        "https://www.okx.com/",
        "https://aws.okx.com/"
    )

    val apiServices: List<OkxApiService> by lazy {
        hosts.map { url ->
            Retrofit.Builder()
                .baseUrl(url)
                .client(okHttpClient)
                .addConverterFactory(MoshiConverterFactory.create(moshi))
                .build()
                .create(OkxApiService::class.java)
        }
    }

    val apiService: OkxApiService
        get() = apiServices.first()

    // OKX API v5 signature components
    fun getISO8601Timestamp(): String {
        val df = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss.SSS'Z'", Locale.US)
        df.timeZone = TimeZone.getTimeZone("UTC")
        return df.format(Date())
    }

    fun generateSign(timestamp: String, method: String, requestPath: String, body: String, secretKey: String): String {
        val preHash = timestamp + method.uppercase() + requestPath + body
        val hmacSHA256 = Mac.getInstance("HmacSHA256")
        val secretKeySpec = SecretKeySpec(secretKey.toByteArray(Charsets.UTF_8), "HmacSHA256")
        hmacSHA256.init(secretKeySpec)
        val hashBytes = hmacSHA256.doFinal(preHash.toByteArray(Charsets.UTF_8))
        return Base64.encodeToString(hashBytes, Base64.NO_WRAP)
    }

    // Place a Spot or Contract order
    suspend fun placeMarketOrder(
        apiKey: String,
        apiSecret: String,
        passphrase: String,
        symbol: String,
        side: String,
        sz: String,
        isSimulated: Boolean = false
    ): String {
        val cleanKey = apiKey.cleanKeyForHeader()
        val cleanSecret = apiSecret.cleanKeyForHeader()
        val cleanPassphrase = passphrase.cleanPassphraseForHeader()

        val formattedSymbol = if (symbol.contains("-")) symbol else {
            if (symbol.endsWith("USDT")) {
                symbol.substring(0, symbol.length - 4) + "-USDT"
            } else {
                symbol
            }
        }

        val url = "https://www.okx.com/api/v5/trade/order"
        val path = "/api/v5/trade/order"
        val timestamp = getISO8601Timestamp()

        val payload = if (side.lowercase() == "buy") {
            """{"instId":"$formattedSymbol","tdMode":"cash","side":"buy","ordType":"market","sz":"$sz","tgtCcy":"quote_ccy"}"""
        } else {
            """{"instId":"$formattedSymbol","tdMode":"cash","side":"sell","ordType":"market","sz":"$sz"}"""
        }

        val sign = generateSign(timestamp, "POST", path, payload, cleanSecret)

        val mediaType = "application/json; charset=utf-8".toMediaTypeOrNull()
        val requestBody = payload.toRequestBody(mediaType)

        val requestBuilder = Request.Builder()
            .url(url)
            .post(requestBody)
            .addHeader("OK-ACCESS-KEY", cleanKey)
            .addHeader("OK-ACCESS-SIGN", sign)
            .addHeader("OK-ACCESS-TIMESTAMP", timestamp)
            .addHeader("OK-ACCESS-PASSPHRASE", cleanPassphrase)
            .addHeader("Content-Type", "application/json")
        
        requestBuilder.addHeader("x-simulated-trading", if (isSimulated) "1" else "0")

        val request = requestBuilder.build()

        return withContext(Dispatchers.IO) {
            try {
                okHttpClient.newCall(request).execute().use { response ->
                    val body = response.body?.string() ?: ""
                    body
                }
            } catch (e: Exception) {
                "Exception: ${e.message}"
            }
        }
    }

    // Check account balance in OKX
    suspend fun getAccountBalance(
        apiKey: String,
        apiSecret: String,
        passphrase: String,
        ccy: String = "USDT",
        isSimulated: Boolean = false
    ): String {
        val cleanKey = apiKey.cleanKeyForHeader()
        val cleanSecret = apiSecret.cleanKeyForHeader()
        val cleanPassphrase = passphrase.cleanPassphraseForHeader()

        val path = "/api/v5/account/balance?ccy=$ccy"
        val url = "https://www.okx.com$path"
        val timestamp = getISO8601Timestamp()
        val sign = generateSign(timestamp, "GET", path, "", cleanSecret)

        val requestBuilder = Request.Builder()
            .url(url)
            .get()
            .addHeader("OK-ACCESS-KEY", cleanKey)
            .addHeader("OK-ACCESS-SIGN", sign)
            .addHeader("OK-ACCESS-TIMESTAMP", timestamp)
            .addHeader("OK-ACCESS-PASSPHRASE", cleanPassphrase)
        
        requestBuilder.addHeader("x-simulated-trading", if (isSimulated) "1" else "0")

        val request = requestBuilder.build()

        return withContext(Dispatchers.IO) {
            try {
                okHttpClient.newCall(request).execute().use { response ->
                    response.body?.string() ?: "Empty Response"
                }
            } catch (e: Exception) {
                "Exception: ${e.message}"
            }
        }
    }
}

fun String.cleanKeyForHeader(): String {
    val sb = java.lang.StringBuilder()
    for (char in this) {
        val code = char.code
        // ASCII printable codes excluding Space (code 32): 33 to 126
        if (code in 33..126) {
            sb.append(char)
        }
    }
    var cleaned = sb.toString()
    // Auto-fix common OCR / transcription errors for Hex/UUID keys
    // Replace mistaken letter 'O' or 'o' with digit '0' (hex/uuid keys never contain 'O'/'o')
    cleaned = cleaned.replace('O', '0').replace('o', '0')
    // Replace mistaken 'I', 'i' or 'l' with digit '1' (hex/uuid keys never contain these)
    cleaned = cleaned.replace('I', '1').replace('l', '1').replace('i', '1')
    return cleaned
}

fun String.cleanPassphraseForHeader(): String {
    val sb = java.lang.StringBuilder()
    for (char in this) {
        val code = char.code
        // ASCII printable codes 32..126
        if (code in 32..126) {
            sb.append(char)
        }
    }
    return sb.toString().trim()
}

fun formatOkxBalanceResponse(jsonStr: String, isSimulated: Boolean = false): String {
    if (jsonStr.startsWith("Exception") || jsonStr.startsWith("Error") || jsonStr.trim().isEmpty()) {
        return jsonStr
    }
    try {
        val root = JSONObject(jsonStr)
        val code = root.optString("code", "-1")
        val msg = root.optString("msg", "")
        if (code != "0") {
            var errorMsg = "API 返回錯誤 (代碼 $code)：${if (msg.isNotEmpty()) msg else "未知錯誤"}"
            if (code == "50101") {
                errorMsg += "\n\n💡 模式不匹配限制 (50101) 排查建議：\n" +
                        "1. 【當前設定】：您當前是以【" + (if (isSimulated) "方案 B：官方模擬盤（isSimulated = true）" else "方案 A：真實資金盤（isSimulated = false）") + "】向 OKX 發送連線申請。\n" +
                        "2. 【您名字取為「測試戶」，但它仍屬於實盤】：若此 API 金鑰是在普通實盤界面下建立、只不過將金鑰名稱命名為「測試戶」，它【仍然是實盤金鑰】！您必須在 App 中改選「方案 A：真實資金盤」連結才能成功！\n" +
                        "3. 【如果是 master（主帳戶）模擬盤鑰匙】：若您的 API 金鑰是在 OKX 首頁點選進入「模擬交易」狀態後，在該模擬環境下建立的，則【必須】選擇「方案 B：官方模擬盤」。如果選方案 A 會顯示 50101。\n" +
                        "4. 【如果是子帳戶（Sub-account）】：請特別注意！OKX 官方規定「子帳戶不支持模擬交易（Demo Trading）」。如果您在子帳戶內建立了 API 金鑰，不論您對金鑰寫了什麼，它都強制屬於【真實資金盤（實盤）】！您【必須】選擇「方案 A：真實資金盤」進行連接。若您將子帳戶金鑰套用在「方案 B：官方模擬盤」上，OKX 就會返回 50101 錯誤！\n" +
                        "5. 【檢查金鑰本身權限】：若您是子帳戶實盤，選取「方案 A：真實資金盤」後依舊遭遇 50101，請回到 OKX 網站檢查子帳戶設置，確保該子帳戶已啟用交易、並具有相應權限。"
            }
            if (code == "50113") {
                errorMsg += "\n\n💡 簽名失敗 (50113) 排查建議：\n" +
                        "1. 【自動修正提示】此版本的 App 已自動將您 API 密鑰和私鑰中的『O/o』字母修正為數字『0』、『I/i/l』修正為『1』。請確認您並未打錯其他字符。\n" +
                        "2. 【確認 API 口令 (Passphrase)】請至 OKX 網站再次確認建立 API 時設定的密碼組合是否完全相符（注意英文大小寫及符號）。\n" +
                        "3. 【同步系統時間】OKX 要求請求時間戳記與伺服器時間誤差不得大於 30 秒。若您使用的是手機或特定網路環境，請檢查系統設定並「同步您的網路時間」。"
            }
            return errorMsg
        }
        val dataArray = root.optJSONArray("data")
        if (dataArray == null || dataArray.length() == 0) {
            return "無帳戶數據"
        }
        val data = dataArray.getJSONObject(0)
        val totalEq = data.optString("totalEq", "0")
        val isoEq = data.optString("isoEq", "0")
        val availEq = data.optString("availEq", "")
        val upl = data.optString("upl", "0")
        val uTimeStr = data.optString("uTime", "")
        
        val formattedTime = if (uTimeStr.isNotEmpty()) {
            try {
                val timestamp = uTimeStr.toLong()
                val sdf = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.getDefault())
                sdf.format(Date(timestamp))
            } catch (e: Exception) {
                uTimeStr
            }
        } else {
            "未知"
        }

        val sb = StringBuilder()
        val modeLabel = if (isSimulated) "【官方模擬盤】(Simulated)" else "【實盤帳戶】(Live)"
        sb.append("🟢 OKX $modeLabel 連線成功\n")
        sb.append("• 總權益 (totalEq)：${if (totalEq.isEmpty()) "0" else totalEq} USD\n")
        if (availEq.isNotEmpty() && availEq != "0") {
            sb.append("• 可用權益 (availEq)：$availEq USD\n")
        }
        sb.append("• 逐倉權益 (isoEq)：${if (isoEq.isEmpty()) "0" else isoEq} USD\n")
        if (upl.isNotEmpty() && upl != "0" && upl != "0.0") {
            sb.append("• 未實現盈虧 (upl)：$upl USD\n")
        }
        
        // Check details if any
        val detailsArray = data.optJSONArray("details")
        if (detailsArray != null && detailsArray.length() > 0) {
            sb.append("\n幣種明細：\n")
            for (i in 0 until detailsArray.length()) {
                val detail = detailsArray.getJSONObject(i)
                val ccy = detail.optString("ccy", "")
                val eq = detail.optString("eq", "")
                val availBal = detail.optString("availBal", "")
                if (ccy.isNotEmpty()) {
                    sb.append("• $ccy：餘額 $eq (可用 $availBal)\n")
                }
            }
        }
        
        sb.append("\n⏱️ 數據時間：$formattedTime")
        return sb.toString()
    } catch (e: Exception) {
        return "解析失敗，原始響應：\n$jsonStr"
    }
}

fun formatOkxOrderResponse(jsonStr: String, isSimulated: Boolean = false): String {
    if (jsonStr.startsWith("Exception") || jsonStr.startsWith("Error") || jsonStr.trim().isEmpty()) {
        return jsonStr
    }
    try {
        val root = JSONObject(jsonStr)
        val code = root.optString("code", "-1")
        val msg = root.optString("msg", "")
        if (code != "0") {
            var errorMsg = "❌ OKX 委託失敗 (代碼 $code)：${if (msg.isNotEmpty()) msg else "未知錯誤"}"
            if (code == "50101") {
                errorMsg += "\n\n💡 模式不匹配限制 (50101) 排查建議：\n" +
                        "1. 【當前設定】：您當前是以【" + (if (isSimulated) "方案 B：官方模擬盤（isSimulated = true）" else "方案 A：真實資金盤（isSimulated = false）") + "】向 OKX 發送開平倉申請。\n" +
                        "2. 【您名字取為「測試戶」，但它仍屬於實盤】：若此 API 金鑰是在普通實盤界面下建立、只不過將金鑰名稱命名為「測試戶」，它【仍然是實盤金鑰】！您必須在 App 中改選「方案 A：真實資金盤」連結才能成功！\n" +
                        "3. 【如果是 master（主帳戶）模擬盤鑰匙】：若您的 API 金鑰是在 OKX 首頁點選進入「模擬交易」狀態後，在該模擬環境下建立的，則【必須】選擇「方案 B：官方模擬盤」。如果選方案 A 會顯示 50101。\n" +
                        "4. 【如果是子帳戶（Sub-account）】：請特別注意！OKX 官方規定「子帳戶不支持模擬交易（Demo Trading）」。如果您在子帳戶內建立了 API 金鑰，不論您對金鑰寫了什麼，它都強制屬於【真實資金盤（實盤）】！您【必須】選擇「方案 A：真實資金盤」進行連接。若您將子帳戶金鑰套用在「方案 B：官方模擬盤」上，OKX 就會返回 50101 錯誤！\n" +
                        "5. 【檢查金鑰本身權限】：若您是子帳戶實盤，選取「方案 A：真實資金盤」後依舊遭遇 50101，請回到 OKX 網站檢查子帳戶設置，確保該子帳戶已啟用交易、並具有相應權限。"
            }
            if (code == "50113") {
                errorMsg += "\n\n💡 簽名失敗 (50113) 排查建議：\n" +
                        "1. 【自動修正提示】此版本的 App 已自動將您 API 密鑰和私鑰中的『O/o』字母修正為數字『0』、『I/i/l』修正為『1』。請確認您並未打錯其他字符。\n" +
                        "2. 【確認 API 口令 (Passphrase)】請至 OKX 網站再次確認建立 API 時設定的密碼組合是否完全相符（注意英文大小寫及符號）。\n" +
                        "3. 【同步系統時間】OKX 要求請求時間戳記與伺服器時間誤差不得大於 30 秒。若您使用的是手機或特定網路環境，請檢查系統設定並「同步您的網路時間」。"
            }
            return errorMsg
        }
        val dataArray = root.optJSONArray("data")
        if (dataArray == null || dataArray.length() == 0) {
            return "❌ 無返回委託數據"
        }
        val data = dataArray.getJSONObject(0)
        val ordId = data.optString("ordId", "")
        val sCode = data.optString("sCode", "0")
        val sMsg = data.optString("sMsg", "")
        
        if (sCode != "0" && sCode.isNotEmpty()) {
            return "❌ 委託失敗：(sCode $sCode) $sMsg"
        }
        val modeText = if (isSimulated) "官方模擬盤" else "實盤"
        return "✅ OKX ${modeText}委託成功！\n• 訂單編號 (ordId)：$ordId"
    } catch (e: Exception) {
        return "解析委託結果失敗，原始響應：\n$jsonStr"
    }
}
