package com.example.nayakaghanasubrata.core.websocket

import com.google.gson.annotations.SerializedName

data class WsPingMessage(
    val type: String = "ping",
    val payload: Map<String, Any> = emptyMap(),
    val timestamp: String = java.time.Instant.now().toString()
)

data class WsUpdatePresencePayload(
    val name: String,
    val latitude: Double,
    val longitude: Double,
    val rotation: Float,
    val batteryLevel: Int,
    val isCharging: Boolean,
    val internetStatus: String,
    val profileImageUrl: String? = null,
    val metadata: Map<String, Any> = emptyMap()
)

data class WsUpdatePresenceMessage(
    val type: String = "update_presence",
    val payload: WsUpdatePresencePayload,
    val timestamp: String = java.time.Instant.now().toString()
)

data class WsIncomingMessage(
    val type: String,
    val payload: WsMemberPresencePayload?,
    val timestamp: String?
)

data class WsMemberPresencePayload(
    @SerializedName("userId")    val userId: Int,
    @SerializedName("email")     val email: String,
    @SerializedName("fullName")  val fullName: String,
    @SerializedName("latitude")  val latitude: Double,
    @SerializedName("longitude") val longitude: Double,
    @SerializedName("rotation")  val rotation: Float,
    @SerializedName("batteryLevel")   val batteryLevel: Int,
    @SerializedName("isCharging")     val isCharging: Boolean,
    @SerializedName("internetStatus") val internetStatus: String,
    @SerializedName("metadata")       val metadata: Map<String, Any>?,
    @SerializedName("profileImageUrl") val profileImageUrl: String? = null,
)
