package com.palm.aura.external.webSockets

import android.util.Log
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.launch
import okhttp3.*
import okio.ByteString
import java.util.concurrent.TimeUnit

sealed class WebSocketEvent {
    object Open : WebSocketEvent()
    data class Message(val content: String) : WebSocketEvent()
    data class Error(val throwable: Throwable) : WebSocketEvent()
    data class Closed(val code: Int, val reason: String) : WebSocketEvent()
}

class WebSocketClient private constructor() {
    private val TAG = WebSocketClient::class.simpleName
    private val HOSTNAME = "aura.nagad.com.bd"

    private val clientScope = CoroutineScope(Dispatchers.IO + SupervisorJob())
    private val client: OkHttpClient by lazy { createOkHttpClient() }
    private var webSocket: WebSocket? = null

    private val _events = MutableSharedFlow<WebSocketEvent>(extraBufferCapacity = 10)
    val events: SharedFlow<WebSocketEvent> = _events

    companion object {
        private var instance: WebSocketClient? = null

        fun getInstance(): WebSocketClient {
            return instance ?: synchronized(this) {
                instance ?: WebSocketClient().also { instance = it }
            }
        }
    }

    private fun createOkHttpClient(): OkHttpClient {
        return OkHttpClient.Builder()
            .connectTimeout(10, TimeUnit.SECONDS)
            .readTimeout(0, TimeUnit.SECONDS) // No read timeout for WebSocket
            .hostnameVerifier { hostname, _ -> hostname == HOSTNAME }
            .build()
    }

    fun connect(url: String) {
        if (webSocket != null) {
            Log.w(TAG, "WebSocket already connected")
            return
        }

        Log.i(TAG, "Connecting to WebSocket: $url")

        val request = Request.Builder()
            .url(url)
            .build()

        webSocket = client.newWebSocket(request, createWebSocketListener())
    }

    private fun createWebSocketListener(): WebSocketListener {
        return object : WebSocketListener() {
            override fun onOpen(webSocket: WebSocket, response: Response) {
                Log.i(TAG, "WebSocket opened")
                emitEvent(WebSocketEvent.Open)
            }

            override fun onMessage(webSocket: WebSocket, text: String) {
                Log.i(TAG, "Received text: $text")
                emitEvent(WebSocketEvent.Message(text))
            }

            override fun onMessage(webSocket: WebSocket, bytes: ByteString) {
                Log.i(TAG, "Received binary: ${bytes.hex()}")
                emitEvent(WebSocketEvent.Message(bytes.utf8()))
            }

            override fun onClosing(webSocket: WebSocket, code: Int, reason: String) {
                Log.i(TAG, "WebSocket closing: $code / $reason")
                webSocket.close(1000, null)
                emitEvent(WebSocketEvent.Closed(code, reason))
            }

            override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
                Log.e(TAG, "WebSocket failure", t)
                emitEvent(WebSocketEvent.Error(t))
            }
        }
    }

    private fun emitEvent(event: WebSocketEvent) {
        clientScope.launch {
            _events.emit(event)
        }
    }

    fun close(code: Int = 1000, reason: String = "Client closed connection") {
        webSocket?.close(code, reason)
        webSocket = null
        Log.i(TAG, "WebSocket closed with code $code: $reason")
    }

    fun dispose() {
        close()
        client.dispatcher.executorService.shutdown()
        instance = null
    }
}