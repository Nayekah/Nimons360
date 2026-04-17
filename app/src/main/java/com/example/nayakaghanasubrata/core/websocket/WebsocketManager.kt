package com.example.nayakaghanasubrata.core.websocket

import android.util.Log
import com.google.gson.Gson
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

    private val _presenceUpdates = MutableSharedFlow<WsMemberPresencePayload>(extraBufferCapacity = 64)
    val presenceUpdates = _presenceUpdates.asSharedFlow()

    private val client = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(0, TimeUnit.MILLISECONDS)
        .build()

    fun connect(token: String) {
        if (webSocket != null) return      
        val request = Request.Builder()
            .url(WS_URL)
            .addHeader("Authorization", "Bearer $token")
            .build()
        webSocket = client.newWebSocket(request, Listener())
        Log.d(TAG, "WebSocket connecting…")
    }

    fun disconnect() {
        webSocket?.close(1000, "User left Map screen")
        webSocket = null
        Log.d(TAG, "WebSocket disconnected")
    }

    fun sendPing() {
        val msg = gson.toJson(WsPingMessage(timestamp = Instant.now().toString()))
        webSocket?.send(msg)
    }

    fun sendPresence(payload: WsUpdatePresencePayload) {
        val msg = gson.toJson(
            WsUpdatePresenceMessage(
                payload = payload,
                timestamp = Instant.now().toString()
            )
        )
        webSocket?.send(msg)
    }

    

    private inner class Listener : WebSocketListener() {

        override fun onOpen(webSocket: WebSocket, response: Response) {
            Log.d(TAG, "WebSocket opened: ${response.code}")
        }

        override fun onMessage(webSocket: WebSocket, text: String) {
            try {
                val incoming = gson.fromJson(text, WsIncomingMessage::class.java)
                when (incoming.type) {
                    "pong" -> Log.v(TAG, "pong received")
                    "member_presence_updated" -> {
                        incoming.payload?.let { _presenceUpdates.tryEmit(it) }
                    }
                    else -> Log.w(TAG, "Unknown WS message type: ${incoming.type}")
                }
            } catch (e: Exception) {
                Log.e(TAG, "Failed to parse WS message: $text", e)
            }
        }

        override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
            Log.e(TAG, "WebSocket failure: ${t.message}", t)
            this@WebSocketManager.webSocket = null
        }

        override fun onClosed(webSocket: WebSocket, code: Int, reason: String) {
            Log.d(TAG, "WebSocket closed: $code - $reason")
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