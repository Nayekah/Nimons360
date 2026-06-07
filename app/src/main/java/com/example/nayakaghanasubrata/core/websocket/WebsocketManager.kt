package com.example.nayakaghanasubrata.core.websocket

import android.util.Log
import com.example.nayakaghanasubrata.BuildConfig
import com.google.gson.Gson
import com.google.gson.JsonParser
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import java.time.Instant
import java.util.concurrent.TimeUnit

private const val TAG = "WebSocketManager"
private const val WS_URL = "wss://mad.labpro.hmif.dev/ws/live"

class WebSocketManager private constructor() {

    private val gson = Gson()
    private var webSocket: WebSocket? = null

    @Volatile
    private var isOpen: Boolean = false

    private val _presenceUpdates = MutableSharedFlow<WsMemberPresencePayload>(extraBufferCapacity = 64)
    val presenceUpdates = _presenceUpdates.asSharedFlow()

    private val client = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(0, TimeUnit.MILLISECONDS)
        .build()

    fun connect(token: String) {
        if (webSocket != null && isOpen) return
        if (webSocket != null && !isOpen) {
            webSocket?.cancel()
            webSocket = null
        }

        val request = Request.Builder()
            .url(WS_URL)
            .addHeader("Authorization", "Bearer $token")
            .build()

        webSocket = client.newWebSocket(request, Listener())
        Log.d(TAG, "WebSocket connecting...")
    }

    fun disconnect() {
        webSocket?.close(1000, "User left Map screen")
        webSocket = null
        isOpen = false
        Log.d(TAG, "WebSocket disconnected")
    }

    fun sendPing(): Boolean {
        val msg = gson.toJson(WsPingMessage(timestamp = Instant.now().toString()))
        val sent = webSocket?.send(msg) == true
        if (!sent) {
            isOpen = false
            webSocket = null
        }
        return sent
    }

    fun sendPresence(payload: WsUpdatePresencePayload): Boolean {
        val msg = gson.toJson(
            WsUpdatePresenceMessage(
                payload = payload,
                timestamp = Instant.now().toString()
            )
        )

        val sent = webSocket?.send(msg) == true
        if (!sent) {
            Log.w(TAG, "Failed to send presence: socket is not writable")
            isOpen = false
            webSocket = null
        }
        return sent
    }

    private inner class Listener : WebSocketListener() {

        override fun onOpen(webSocket: WebSocket, response: Response) {
            isOpen = true
            Log.d(TAG, "WebSocket opened: ${response.code}")
        }

        override fun onMessage(webSocket: WebSocket, text: String) {
            try {
                val root = JsonParser.parseString(text).asJsonObject
                val type = root.get("type")?.asString.orEmpty()
                when (type) {
                    "pong" -> Log.v(TAG, "pong received")
                    "member_presence_updated" -> {
                        val payload = root.getAsJsonObject("payload")
                        if (payload != null) {
                            val parsed = gson.fromJson(payload, WsMemberPresencePayload::class.java)
                            _presenceUpdates.tryEmit(parsed)
                        }
                    }

                    "error" -> {
                        if (BuildConfig.DEBUG) Log.w(TAG, "WS error event received, size=${text.length}")
                        else Log.w(TAG, "WS error event received")
                    }

                    else -> {
                        if (BuildConfig.DEBUG) Log.w(TAG, "Unknown WS message type: $type, size=${text.length}")
                        else Log.w(TAG, "Unknown WS message type: $type")
                    }
                }
            } catch (e: Exception) {
                if (BuildConfig.DEBUG) Log.e(TAG, "Failed to parse WS message, type=$type, size=${text.length}: ${e.javaClass.simpleName}")
                else Log.e(TAG, "Failed to parse WS message")
            }
        }

        override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
            if (BuildConfig.DEBUG) Log.e(TAG, "WebSocket failure: ${t.javaClass.simpleName}, code=${response?.code}")
            else Log.e(TAG, "WebSocket failure")
            isOpen = false
            this@WebSocketManager.webSocket = null
        }

        override fun onClosed(webSocket: WebSocket, code: Int, reason: String) {
            Log.d(TAG, "WebSocket closed: $code - $reason")
            isOpen = false
            this@WebSocketManager.webSocket = null
        }
    }

    companion object {
        @Volatile
        private var INSTANCE: WebSocketManager? = null

        fun getInstance(): WebSocketManager =
            INSTANCE ?: synchronized(this) {
                INSTANCE ?: WebSocketManager().also { INSTANCE = it }
            }
    }
}