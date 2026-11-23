package com.tdtu.d2cfnb.data.remote

import com.google.gson.Gson
import com.tdtu.d2cfnb.data.model.OrderDto
import io.socket.client.IO
import io.socket.client.Socket
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow

sealed class RealtimeEvent {
    data class NewOrder(val order: OrderDto) : RealtimeEvent()
    data class OrderUpdated(val order: OrderDto) : RealtimeEvent()
    data class DriverAssigned(val order: OrderDto) : RealtimeEvent()
    data class ShippingProgress(val order: OrderDto) : RealtimeEvent()
    data object StoreUpdated : RealtimeEvent()
    data object MenuUpdated : RealtimeEvent()
}

class SocketManager {
    private var socket: Socket? = null
    private val gson = Gson()
    private val _events = MutableSharedFlow<RealtimeEvent>(extraBufferCapacity = 32)
    val events: SharedFlow<RealtimeEvent> = _events.asSharedFlow()

    fun connect(baseUrl: String) {
        disconnect()
        try {
            val cleanUrl = baseUrl.trimEnd('/')
            val opts = IO.Options().apply {
                reconnection = true
                forceNew = true
            }
            val s = IO.socket(cleanUrl, opts)
            s.on(Socket.EVENT_CONNECT) {
                s.emit("join_merchant")
                s.emit("join_customer")
            }
            s.on("new_order") { args ->
                parseOrder(args)?.let { _events.tryEmit(RealtimeEvent.NewOrder(it)) }
            }
            s.on("order_status_updated") { args ->
                parseOrder(args)?.let { _events.tryEmit(RealtimeEvent.OrderUpdated(it)) }
            }
            s.on("driver_assigned") { args ->
                parseOrder(args)?.let { _events.tryEmit(RealtimeEvent.DriverAssigned(it)) }
            }
            s.on("shipping_progress") { args ->
                parseOrder(args)?.let { _events.tryEmit(RealtimeEvent.ShippingProgress(it)) }
            }
            s.on("store_status_updated") {
                _events.tryEmit(RealtimeEvent.StoreUpdated)
            }
            s.on("menu_updated") {
                _events.tryEmit(RealtimeEvent.MenuUpdated)
            }
            s.connect()
            socket = s
        } catch (_: Exception) {
            // Connection failures surface via API state banner
        }
    }

    private fun parseOrder(args: Array<Any>): OrderDto? {
        if (args.isEmpty()) return null
        return try {
            gson.fromJson(args[0].toString(), OrderDto::class.java)
        } catch (_: Exception) {
            null
        }
    }

    fun disconnect() {
        socket?.disconnect()
        socket?.off()
        socket = null
    }
}
