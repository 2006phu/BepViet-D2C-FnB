package com.tdtu.d2cfnb.ui.customer

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tdtu.d2cfnb.data.model.OrderDto
import com.tdtu.d2cfnb.ui.components.*
import com.tdtu.d2cfnb.ui.theme.*
import com.tdtu.d2cfnb.util.Formatters
import com.tdtu.d2cfnb.viewmodel.AppUiState
import com.tdtu.d2cfnb.viewmodel.MainViewModel

@Composable
fun OrderTrackingScreen(
    uiState: AppUiState,
    viewModel: MainViewModel
) {
    val order = uiState.activeCustomerOrder
    val context = LocalContext.current

    if (order == null) {
        EmptyStateBox(
            title = "Chưa có đơn hàng nào",
            subtitle = "Hãy chọn món từ Thực đơn để đặt đơn hàng đầu tiên!"
        )
        return
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(WarmCreamBg)
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Header card
        Surface(
            color = SurfaceWhite,
            shape = RoundedCornerShape(16.dp),
            border = BorderStroke(1.dp, SoftSandSurface)
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Đơn ${order.orderCode}", fontWeight = FontWeight.ExtraBold, fontSize = 18.sp)
                    OrderStatusPill(order.orderStatus)
                }
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "Thanh toán: ${Formatters.paymentStatusLabel(order.paymentStatus, order.paymentMethod)} • ${order.shippingPartner}",
                    fontSize = 12.5.sp,
                    color = InkSecondary
                )
            }
        }

        // Rejection + Auto Refund Alert
        if (order.orderStatus == "REJECTED") {
            Surface(
                color = AlertRedBg,
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.5.dp, AlertRed.copy(alpha = 0.4f))
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Cancel, contentDescription = null, tint = AlertRed)
                        Spacer(Modifier.width(8.dp))
                        Text("Đơn hàng đã bị quán từ chối", fontWeight = FontWeight.Bold, color = AlertRed, fontSize = 15.5.sp)
                    }
                    Text(
                        text = "Lý do: ${order.rejectionReason ?: "Hết nguyên liệu"}",
                        fontWeight = FontWeight.SemiBold,
                        color = InkPrimary,
                        fontSize = 14.sp
                    )
                    if (order.paymentStatus == "REFUNDED" && !order.refundNote.isNullOrBlank()) {
                        Surface(color = HerbGreenBg, shape = RoundedCornerShape(10.dp), modifier = Modifier.fillMaxWidth()) {
                            Row(modifier = Modifier.padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.AccountBalanceWallet, contentDescription = null, tint = HerbGreen, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text(order.refundNote, color = HerbGreen, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                            }
                        }
                    }
                }
            }
        }

        // Synced Driver Card (Module 4)
        if (!order.driverName.isNullOrBlank()) {
            Surface(
                color = SurfaceWhite,
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.5.dp, TdtuNavy.copy(alpha = 0.3f))
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .background(TdtuNavy.copy(alpha = 0.12f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Default.SportsMotorsports, contentDescription = null, tint = TdtuNavy, modifier = Modifier.size(28.dp))
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Tài xế ${order.shippingPartner} (${order.partnerTrackingCode ?: ""})",
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = TdtuNavy
                        )
                        Text(order.driverName, fontWeight = FontWeight.ExtraBold, fontSize = 16.sp, color = InkPrimary)
                        Text("Biển số: ${order.driverPlate ?: "---"} • SĐT: ${order.driverPhone ?: "---"}", fontSize = 13.sp, color = InkSecondary)
                    }
                    if (!order.driverPhone.isNullOrBlank()) {
                        FilledTonalIconButton(onClick = {
                            val intent = Intent(Intent.ACTION_DIAL, Uri.parse("tel:${order.driverPhone}"))
                            context.startActivity(intent)
                        }) {
                            Icon(Icons.Default.Call, contentDescription = "Gọi tài xế", tint = HerbGreen)
                        }
                    }
                }
            }
        }

        // 4-Stage Delivery Stepper (Module 5)
        if (order.orderStatus != "REJECTED") {
            ShippingProgressStepper(order = order)
        }

        // Rating & Feedback Card (Module 5: unlocked when DELIVERED)
        if (order.orderStatus == "DELIVERED") {
            ReviewSectionCard(order = order, onSubmit = { stars, comment ->
                viewModel.submitReview(order.id, stars, comment)
            })
        }

        // Order items & billing summary
        Surface(
            color = SurfaceWhite,
            shape = RoundedCornerShape(16.dp),
            border = BorderStroke(1.dp, SoftSandSurface)
        ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Chi tiết đơn hàng", fontWeight = FontWeight.Bold, fontSize = 15.sp)
                order.items.forEach { item ->
                    Column(modifier = Modifier.fillMaxWidth()) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("${item.quantity}x ${item.dishName}", fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                            Text(Formatters.vnd(item.lineTotal), fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                        }
                        if (item.selectedOptions.isNotEmpty()) {
                            Text(
                                text = item.selectedOptions.joinToString(", ") { it.name },
                                fontSize = 12.sp,
                                color = InkSecondary
                            )
                        }
                        if (item.specialNote.isNotBlank()) {
                            Spacer(Modifier.height(3.dp))
                            KitchenSpecialNoteBox(note = item.specialNote)
                        }
                    }
                }
                HorizontalDivider()
                PriceRow("Tiền món + Topping", Formatters.vnd(order.dishSubtotal + order.addonSubtotal))
                if (order.voucherDiscount > 0) {
                    PriceRow("Khuyến mãi (${order.voucherCode ?: ""})", "-${Formatters.vnd(order.voucherDiscount)}", color = HerbGreen)
                }
                PriceRow("Phí giao hàng (${order.distanceKm} km)", "+${Formatters.vnd(order.shippingFee)}")
                PriceRow("Tổng cộng", Formatters.vnd(order.totalAmount), highlight = true, color = TerracottaPrimary)
            }
        }

        // Timeline logs
        Surface(
            color = SurfaceWhite,
            shape = RoundedCornerShape(16.dp),
            border = BorderStroke(1.dp, SoftSandSurface)
        ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Nhật ký trạng thái", fontWeight = FontWeight.Bold, fontSize = 14.5.sp)
                order.statusLogs.forEach { log ->
                    Row(verticalAlignment = Alignment.Top) {
                        Text(Formatters.shortTime(log.createdAt), fontSize = 12.sp, color = InkSecondary, modifier = Modifier.width(48.dp))
                        Text("• ${log.message}", fontSize = 12.5.sp, color = InkPrimary)
                    }
                }
            }
        }
    }
}

@Composable
private fun ShippingProgressStepper(order: OrderDto) {
    val stages = listOf(
        "DRIVER_ARRIVED" to "Đã đến quán",
        "PICKED_UP" to "Đã lấy món",
        "DELIVERING" to "Đang giao",
        "DELIVERED" to "Hoàn thành"
    )
    val orderIndex = listOf("PENDING", "CONFIRMED", "FINDING_DRIVER", "DRIVER_ARRIVED", "PICKED_UP", "DELIVERING", "DELIVERED")
    val currentIdx = orderIndex.indexOf(order.orderStatus)

    Surface(
        color = SurfaceWhite,
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, SoftSandSurface)
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Text("Lộ trình giao hàng (Push Notification báo rung)", fontWeight = FontWeight.Bold, fontSize = 14.5.sp)
            Spacer(Modifier.height(12.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                stages.forEach { (code, label) ->
                    val stageIdx = orderIndex.indexOf(code)
                    val reached = currentIdx >= stageIdx
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.weight(1f)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(30.dp)
                                .clip(CircleShape)
                                .background(if (reached) HerbGreen else SoftSandSurface),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = if (reached) Icons.Default.Check else Icons.Default.Circle,
                                contentDescription = null,
                                tint = if (reached) Color.White else InkSecondary.copy(alpha = 0.4f),
                                modifier = Modifier.size(16.dp)
                            )
                        }
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = label,
                            fontSize = 11.sp,
                            fontWeight = if (reached) FontWeight.Bold else FontWeight.Normal,
                            color = if (reached) HerbGreen else InkSecondary
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ReviewSectionCard(order: OrderDto, onSubmit: (Int, String) -> Unit) {
    var selectedStars by remember(order.id) { mutableIntStateOf(5) }
    var comment by remember(order.id) { mutableStateOf("") }

    Surface(
        color = SurfaceWhite,
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.5.dp, AmberSecondary.copy(alpha = 0.4f))
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Đánh giá & Phản hồi đơn hàng", fontWeight = FontWeight.Bold, fontSize = 15.sp)
            if (order.review != null) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    repeat(5) { idx ->
                        Icon(
                            Icons.Default.Star,
                            contentDescription = null,
                            tint = if (idx < order.review.rating) Color(0xFFFFB300) else SoftSandSurface,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    Spacer(Modifier.width(8.dp))
                    Text("${order.review.rating}/5 sao", fontWeight = FontWeight.Bold, color = InkPrimary)
                }
                if (order.review.comment.isNotBlank()) {
                    Text("\"${order.review.comment}\"", fontSize = 13.5.sp, color = InkSecondary)
                }
            } else {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    (1..5).forEach { star ->
                        IconButton(onClick = { selectedStars = star }, modifier = Modifier.size(36.dp)) {
                            Icon(
                                Icons.Default.Star,
                                contentDescription = "$star sao",
                                tint = if (star <= selectedStars) Color(0xFFFFB300) else SoftSandSurface,
                                modifier = Modifier.size(30.dp)
                            )
                        }
                    }
                }
                OutlinedTextField(
                    value = comment,
                    onValueChange = { comment = it },
                    placeholder = { Text("Chia sẻ cảm nhận về món ăn và giao hàng...") },
                    modifier = Modifier.fillMaxWidth()
                )
                Button(
                    onClick = { onSubmit(selectedStars, comment) },
                    modifier = Modifier.align(Alignment.End)
                ) {
                    Text("Gửi đánh giá $selectedStars★")
                }
            }
        }
    }
}

@Composable
fun OrderHistoryScreen(
    uiState: AppUiState,
    onSelectOrder: (String) -> Unit,
    onReorder: (String) -> Unit
) {
    if (uiState.orders.isEmpty()) {
        EmptyStateBox(
            title = "Chưa có lịch sử đơn hàng",
            subtitle = "Các đơn đã đặt sẽ xuất hiện tại đây để bạn theo dõi và đặt lại nhanh."
        )
        return
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize().background(WarmCreamBg),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        items(uiState.orders, key = { it.id }) { order ->
            Surface(
                modifier = Modifier.fillMaxWidth().clickable { onSelectOrder(order.id) },
                shape = RoundedCornerShape(16.dp),
                color = SurfaceWhite,
                border = BorderStroke(1.dp, SoftSandSurface)
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Đơn ${order.orderCode}", fontWeight = FontWeight.ExtraBold, fontSize = 16.sp)
                        OrderStatusPill(order.orderStatus)
                    }
                    Text(
                        text = order.items.joinToString("\n") {
                            val noteSuffix = if (it.specialNote.isNotBlank()) " [${it.specialNote}]" else ""
                            "• ${it.quantity}x ${it.dishName}$noteSuffix"
                        },
                        fontSize = 13.sp,
                        color = InkPrimary
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Tổng: ${Formatters.vnd(order.totalAmount)} (${order.shippingPartner})",
                            fontWeight = FontWeight.Bold,
                            color = TerracottaPrimary,
                            fontSize = 14.5.sp
                        )
                        order.review?.let { rev ->
                            Text("★ ${rev.rating}/5", color = Color(0xFFE65100), fontWeight = FontWeight.Bold, fontSize = 13.sp)
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        OutlinedButton(
                            onClick = { onSelectOrder(order.id) },
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("Xem chi tiết")
                        }
                        if (order.orderStatus == "DELIVERED") {
                            Button(
                                onClick = { onReorder(order.id) },
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Đặt lại đơn này")
                            }
                        }
                    }
                }
            }
        }
    }
}
