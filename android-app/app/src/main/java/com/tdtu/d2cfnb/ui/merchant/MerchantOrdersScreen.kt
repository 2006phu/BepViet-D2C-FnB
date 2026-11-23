package com.tdtu.d2cfnb.ui.merchant

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tdtu.d2cfnb.data.model.OrderDto
import com.tdtu.d2cfnb.ui.components.EmptyStateBox
import com.tdtu.d2cfnb.ui.components.KitchenSpecialNoteBox
import com.tdtu.d2cfnb.ui.components.OrderStatusPill
import com.tdtu.d2cfnb.ui.theme.*
import com.tdtu.d2cfnb.util.Formatters
import com.tdtu.d2cfnb.viewmodel.AppUiState
import com.tdtu.d2cfnb.viewmodel.MainViewModel

@Composable
fun MerchantOrdersScreen(
    uiState: AppUiState,
    viewModel: MainViewModel
) {
    var filterTab by remember { mutableStateOf("ACTIVE") } // ACTIVE | ALL | DONE
    var rejectTargetOrder by remember { mutableStateOf<OrderDto?>(null) }
    var shipperTargetOrder by remember { mutableStateOf<OrderDto?>(null) }

    val filteredOrders = remember(uiState.orders, filterTab) {
        when (filterTab) {
            "ACTIVE" -> uiState.orders.filter {
                it.orderStatus !in listOf("DELIVERED", "REJECTED")
            }
            "DONE" -> uiState.orders.filter {
                it.orderStatus in listOf("DELIVERED", "REJECTED")
            }
            else -> uiState.orders
        }
    }

    Column(modifier = Modifier.fillMaxSize().background(WarmCreamBg)) {
        // Flashing Bell Banner when a new order arrives via Socket.IO
        uiState.newOrderBellAlert?.let { alertOrder ->
            Surface(
                color = Color(0xFFD32F2F),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                        Icon(Icons.Default.NotificationsActive, contentDescription = null, tint = Color.White)
                        Spacer(Modifier.width(8.dp))
                        Column {
                            Text(
                                text = "🔔 ĐƠN HÀNG MỚI ${alertOrder.orderCode}!",
                                color = Color.White,
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 14.sp
                            )
                            Text(
                                text = "${alertOrder.customerName} • ${Formatters.vnd(alertOrder.totalAmount)}",
                                color = Color.White.copy(alpha = 0.9f),
                                fontSize = 12.sp
                            )
                        }
                    }
                    TextButton(onClick = { viewModel.dismissBellAlert() }) {
                        Text("Đã thấy", color = Color.White, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        // Filter chips
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            val activeCount = uiState.orders.count { it.orderStatus !in listOf("DELIVERED", "REJECTED") }
            FilterChip(
                selected = filterTab == "ACTIVE",
                onClick = { filterTab = "ACTIVE" },
                label = { Text("Đang xử lý ($activeCount)") }
            )
            FilterChip(
                selected = filterTab == "ALL",
                onClick = { filterTab = "ALL" },
                label = { Text("Tất cả (${uiState.orders.size})") }
            )
            FilterChip(
                selected = filterTab == "DONE",
                onClick = { filterTab = "DONE" },
                label = { Text("Hoàn tất/Hủy") }
            )
        }

        if (filteredOrders.isEmpty()) {
            EmptyStateBox(
                title = "Chưa có đơn hàng ở mục này",
                subtitle = "Đơn mới từ khách hàng sẽ tự động báo chuông và hiện tại đây."
            )
        } else {
            LazyColumn(
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                items(filteredOrders, key = { it.id }) { order ->
                    MerchantOrderCard(
                        order = order,
                        onConfirm = { viewModel.confirmOrder(order.id) },
                        onOpenReject = { rejectTargetOrder = order },
                        onOpenCallShipper = { shipperTargetOrder = order },
                        onAdvanceShipping = { viewModel.advanceShippingStage(order.id) },
                        onToggleDelay = { sim -> viewModel.toggleSimulateDelay(order.id, sim) }
                    )
                }
            }
        }
    }

    rejectTargetOrder?.let { order ->
        RejectOrderDialog(
            order = order,
            onDismiss = { rejectTargetOrder = null },
            onConfirmReject = { reason ->
                viewModel.rejectOrder(order.id, reason)
                rejectTargetOrder = null
            }
        )
    }

    shipperTargetOrder?.let { order ->
        CallShipperDialog(
            order = order,
            storeAddress = uiState.storeInfo?.store?.address ?: "19 Nguyễn Hữu Thọ, Quận 7",
            onDismiss = { shipperTargetOrder = null },
            onConfirmDispatch = { partner ->
                viewModel.callShipper(order.id, partner)
                shipperTargetOrder = null
            }
        )
    }
}

@Composable
private fun MerchantOrderCard(
    order: OrderDto,
    onConfirm: () -> Unit,
    onOpenReject: () -> Unit,
    onOpenCallShipper: () -> Unit,
    onAdvanceShipping: () -> Unit,
    onToggleDelay: (Boolean) -> Unit
) {
    Surface(
        color = SurfaceWhite,
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(
            width = if (order.orderStatus == "PENDING") 2.dp else 1.dp,
            color = if (order.orderStatus == "PENDING") TerracottaPrimary else SoftSandSurface
        ),
        shadowElevation = 2.dp
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text("Đơn ${order.orderCode}", fontWeight = FontWeight.ExtraBold, fontSize = 17.sp, color = InkPrimary)
                    Text("${order.customerName} • ${order.customerPhone}", fontSize = 12.5.sp, color = InkSecondary)
                }
                OrderStatusPill(order.orderStatus)
            }

            if (order.isDelayedRisk) {
                Surface(
                    color = AlertRedBg,
                    shape = RoundedCornerShape(8.dp),
                    border = BorderStroke(1.dp, AlertRed)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Default.ReportProblem, contentDescription = null, tint = AlertRed, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = "CẢNH BÁO RỦI RO: Đơn hàng đang giao quá lâu! Cần kiểm tra với tài xế.",
                            color = AlertRed,
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp
                        )
                    }
                }
            }

            Text(
                text = "Giao đến: ${order.deliveryAddress} (${order.distanceKm} km)",
                fontSize = 12.5.sp,
                color = InkSecondary
            )

            // Kitchen Item Breakdown with Highlighted Special Notes
            Surface(color = WarmCreamBg, shape = RoundedCornerShape(12.dp)) {
                Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("PHIẾU BẾP (${order.items.size} dòng món):", fontWeight = FontWeight.Bold, fontSize = 12.sp, color = TdtuNavy)
                    order.items.forEach { item ->
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "${item.quantity}x ${item.dishName}",
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 14.5.sp,
                                    color = InkPrimary
                                )
                                Text(Formatters.vnd(item.lineTotal), fontWeight = FontWeight.SemiBold, fontSize = 13.5.sp)
                            }
                            if (item.selectedOptions.isNotEmpty()) {
                                Text(
                                    text = item.selectedOptions.joinToString(" • ") { it.name },
                                    fontSize = 12.5.sp,
                                    color = InkSecondary
                                )
                            }
                            if (item.specialNote.isNotBlank()) {
                                KitchenSpecialNoteBox(note = item.specialNote)
                            }
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "${Formatters.paymentStatusLabel(order.paymentStatus, order.paymentMethod)} • Thu hộ: ${Formatters.vnd(order.codAmount)}",
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = if (order.paymentStatus == "REFUNDED") HerbGreen else InkSecondary
                )
                Text(
                    text = Formatters.vnd(order.totalAmount),
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 16.sp,
                    color = TerracottaPrimary
                )
            }

            if (order.orderStatus == "PENDING") {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedButton(
                        onClick = onOpenReject,
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = AlertRed),
                        border = BorderStroke(1.dp, AlertRed),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Từ chối đơn", fontWeight = FontWeight.Bold)
                    }
                    Button(
                        onClick = onConfirm,
                        colors = ButtonDefaults.buttonColors(containerColor = HerbGreen),
                        modifier = Modifier.weight(1.4f)
                    ) {
                        Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Xác nhận nhận đơn", fontWeight = FontWeight.Bold)
                    }
                }
            } else if (order.orderStatus == "CONFIRMED") {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedButton(
                        onClick = onOpenReject,
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = AlertRed),
                        modifier = Modifier.weight(0.8f)
                    ) {
                        Text("Báo hết món")
                    }
                    Button(
                        onClick = onOpenCallShipper,
                        colors = ButtonDefaults.buttonColors(containerColor = TdtuNavy),
                        modifier = Modifier.weight(1.4f)
                    ) {
                        Icon(Icons.Default.TwoWheeler, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Gọi Shipper (${order.shippingPartner})", fontWeight = FontWeight.Bold)
                    }
                }
            } else if (order.orderStatus in listOf("DRIVER_ARRIVED", "PICKED_UP", "DELIVERING")) {
                Surface(color = Color(0xFFF3E5F5), shape = RoundedCornerShape(10.dp)) {
                    Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = "Tài xế ${order.shippingPartner}: ${order.driverName} • ${order.driverPlate} (${order.driverPhone})",
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.5.sp,
                            color = Color(0xFF4A148C)
                        )
                        val nextLabel = when (order.orderStatus) {
                            "DRIVER_ARRIVED" -> "Đã lấy món"
                            "PICKED_UP" -> "Đang giao"
                            else -> "Hoàn thành"
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Checkbox(
                                    checked = order.simulateDelay,
                                    onCheckedChange = onToggleDelay
                                )
                                Text("Cảnh báo giao lâu", fontSize = 12.sp)
                            }
                            Button(
                                onClick = onAdvanceShipping,
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                            ) {
                                Text("Tài xế: $nextLabel", fontSize = 12.5.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            } else if (order.orderStatus == "REJECTED") {
                Text(
                    text = "Lý do từ chối: ${order.rejectionReason ?: ""} ${order.refundNote?.let { "• $it" } ?: ""}",
                    fontSize = 12.5.sp,
                    color = AlertRed,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
    }
}

@Composable
private fun RejectOrderDialog(
    order: OrderDto,
    onDismiss: () -> Unit,
    onConfirmReject: (String) -> Unit
) {
    var reason by remember { mutableStateOf("Hết chả cá") }
    val presets = listOf("Hết chả cá", "Hết giò heo", "Hết riêu cua", "Bếp đang quá tải")

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Từ chối đơn ${order.orderCode}", fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (order.paymentMethod == "PREPAID") {
                    Surface(color = HerbGreenBg, shape = RoundedCornerShape(8.dp)) {
                        Text(
                            text = "Đơn đã thanh toán trước ${Formatters.vnd(order.totalAmount)}. Hệ thống sẽ TỰ ĐỘNG HOÀN TIỀN cho khách hàng ngay khi từ chối.",
                            color = HerbGreen,
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(8.dp)
                        )
                    }
                }
                Text("Chọn nhanh lý do hết nguyên liệu:", fontSize = 13.sp)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    presets.forEach { p ->
                        AssistChip(onClick = { reason = p }, label = { Text(p, fontSize = 12.sp) })
                    }
                }
                OutlinedTextField(
                    value = reason,
                    onValueChange = { reason = it },
                    label = { Text("Lý do gửi khách hàng") },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirmReject(reason) },
                colors = ButtonDefaults.buttonColors(containerColor = AlertRed)
            ) {
                Text("Xác nhận từ chối")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Hủy") }
        }
    )
}

@Composable
private fun CallShipperDialog(
    order: OrderDto,
    storeAddress: String,
    onDismiss: () -> Unit,
    onConfirmDispatch: (String) -> Unit
) {
    var partner by remember { mutableStateOf(order.shippingPartner) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Điều phối Shipper Tự động", fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Thông tin truyền tự động sang đối tác:", fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                Text("• Điểm lấy hàng: $storeAddress", fontSize = 12.5.sp)
                Text("• Điểm giao hàng: ${order.deliveryAddress}", fontSize = 12.5.sp)
                Text("• Tiền thu hộ (COD): ${Formatters.vnd(order.codAmount)}", fontSize = 12.5.sp, fontWeight = FontWeight.Bold, color = TerracottaPrimary)
                Text("• Ghi chú giao hàng: ${order.deliveryNote.ifBlank { "Không có" }}", fontSize = 12.5.sp)

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    FilterChip(
                        selected = partner == "AHAMOVE",
                        onClick = { partner = "AHAMOVE" },
                        label = { Text("AhaMove") }
                    )
                    FilterChip(
                        selected = partner == "LALAMOVE",
                        onClick = { partner = "LALAMOVE" },
                        label = { Text("Lalamove") }
                    )
                }
            }
        },
        confirmButton = {
            Button(onClick = { onConfirmDispatch(partner) }) {
                Text("Gửi yêu cầu tìm tài xế")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Đóng") }
        }
    )
}
