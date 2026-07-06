package com.example.data.remote

import android.util.Log
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

data class TelegramUpdate(
    val updateId: Long,
    val chatId: String,
    val text: String,
    val username: String
)

/**
 * High-performance, real-time Telegram Bot Notification Client
 * Fully supports asynchronous message posting and HTML parsing tags for visual rich layouts.
 */
object TelegramClient {
    private const val TAG = "TelegramClient"

    /**
     * Send a notification message through Telegram Bot API
     * @param token Telegram Bot Token
     * @param chatId Telegram Chat ID (user ID, group ID etc)
     * @param message Text formatting content, supports HTML tag subset
     * @return true if successful, false otherwise
     */
    suspend fun sendMessage(token: String, chatId: String, message: String): Boolean = withContext(Dispatchers.IO) {
        if (token.isBlank() || chatId.isBlank()) {
            Log.w(TAG, "Empty Telegram configurations, message aborted.")
            return@withContext false
        }
        try {
            val url = "https://api.telegram.org/bot${token.trim()}/sendMessage"
            
            // Build the JSON payload to safely encode special characters and unicode points
            val payload = JSONObject().apply {
                put("chat_id", chatId.trim())
                put("text", message)
                put("parse_mode", "HTML")
                put("disable_web_page_preview", true)
            }
            
            val requestBody = payload.toString().toRequestBody("application/json; charset=utf-8".toMediaTypeOrNull())
            val request = Request.Builder()
                .url(url)
                .post(requestBody)
                .build()

            OkxClient.okHttpClient.newCall(request).execute().use { response ->
                if (response.isSuccessful) {
                    Log.d(TAG, "Telegram notification sent successfully.")
                    true
                } else {
                    val sc = response.code
                    val body = response.body?.string() ?: ""
                    Log.e(TAG, "Failed Telegram dispatch: HTTP $sc -> $body")
                    false
                }
            }
        } catch (e: Exception) {
            Log.e(TAG, "Exception during Telegram notification dispatch", e)
            false
        }
    }

    /**
     * Fetch incoming updates from the Telegram Bot API
     * @param token Telegram Bot Token
     * @param offset Identifier of the first update to be returned
     * @return List of parsed TelegramUpdate objects
     */
    suspend fun getUpdates(token: String, offset: Long): List<TelegramUpdate> = withContext(Dispatchers.IO) {
        if (token.isBlank()) return@withContext emptyList()
        val list = mutableListOf<TelegramUpdate>()
        try {
            val url = "https://api.telegram.org/bot${token.trim()}/getUpdates?offset=$offset&limit=10&timeout=0"
            val request = Request.Builder()
                .url(url)
                .get()
                .build()

            OkxClient.okHttpClient.newCall(request).execute().use { response ->
                if (response.isSuccessful) {
                    val body = response.body?.string() ?: ""
                    val json = JSONObject(body)
                    if (json.optBoolean("ok", false)) {
                        val result = json.optJSONArray("result")
                        if (result != null) {
                            for (i in 0 until result.length()) {
                                val item = result.getJSONObject(i)
                                val updateId = item.optLong("update_id")
                                val message = item.optJSONObject("message")
                                if (message != null) {
                                    val chat = message.optJSONObject("chat")
                                    val chatId = chat?.optLong("id")?.toString() ?: ""
                                    val text = message.optString("text") ?: ""
                                    val from = message.optJSONObject("from")
                                    val username = from?.optString("username") 
                                        ?: from?.optString("first_name") 
                                        ?: "熱心用戶"
                                    list.add(TelegramUpdate(updateId, chatId, text, username))
                                }
                            }
                        }
                    }
                } else {
                    Log.w(TAG, "Failed Telegram getUpdates: HTTP ${response.code}")
                }
            }
        } catch (e: Exception) {
            Log.e(TAG, "Exception during Telegram getUpdates", e)
        }
        list
    }
}
