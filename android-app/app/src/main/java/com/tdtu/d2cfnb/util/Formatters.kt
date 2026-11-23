package com.tdtu.d2cfnb.util

import java.text.NumberFormat
import java.util.Locale

object Formatters {
    private val vnFormat: NumberFormat = NumberFormat.getInstance(Locale("vi", "VN"))

    fun vnd(amount: Int): String = "${vnFormat.format(amount)}đ"

    fun orderStatusLabel(status: String): String = when (status) {
        "PENDING" -> "Chờ quán xác nhận"
        "CONFIRMED" -> "Quán đang chuẩn bị món"
        "REJECTED" -> "Đã từ chối đơn"
        "FINDING_DRIVER" -> "Đang tìm tài xế"
        "DRIVER_ARRIVED" -> "Tài xế đã đến quán"
        "PICKED_UP" -> "Tài xế đã lấy món"
        "DELIVERING" -> "Đang giao hàng"
        "DELIVERED" -> "Giao thành công"
        else -> status
    }

    fun paymentStatusLabel(status: String, method: String): String = when (status) {
        "REFUNDED" -> "Đã hoàn tiền"
        "PAID" -> if (method == "PREPAID") "Đã thanh toán trước" else "Đã thu tiền"
        else -> "Thu hộ COD"
    }

    fun dayOfWeekLabel(dow: Int): String = when (dow) {
        0 -> "Chủ nhật"
        1 -> "Thứ 2"
        2 -> "Thứ 3"
        3 -> "Thứ 4"
        4 -> "Thứ 5"
        5 -> "Thứ 6"
        6 -> "Thứ 7"
        else -> "Ngày $dow"
    }

    fun shortTime(iso: String?): String {
        if (iso.isNullOrBlank()) return ""
        val tIndex = iso.indexOf('T')
        if (tIndex >= 0 && iso.length >= tIndex + 6) {
            return iso.substring(tIndex + 1, tIndex + 6)
        }
        return iso
    }
}
