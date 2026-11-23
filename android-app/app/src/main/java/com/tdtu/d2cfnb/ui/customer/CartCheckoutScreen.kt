package com.tdtu.d2cfnb.ui.customer

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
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
import com.tdtu.d2cfnb.data.model.CartItem
import com.tdtu.d2cfnb.data.model.OrderDto
import com.tdtu.d2cfnb.ui.components.*
import com.tdtu.d2cfnb.ui.theme.*
import com.tdtu.d2cfnb.util.Formatters
import com.tdtu.d2cfnb.viewmodel.AppUiState
import com.tdtu.d2cfnb.viewmodel.MainViewModel

@Composable
fun CartCheckoutScreen(
    uiState: AppUiState,
    viewModel: MainViewModel,
    onBackToMenu: () -> Unit,
    onOrderPlaced: (OrderDto) -> Unit
) {
    val pricing = uiState.cartPricing
    val isStoreOpen = uiState.storeInfo?.availability?.isAcceptingOrders ?: true

    if (uiState.reorderWarnings.isNotEmpty()) {
        AlertDialog(
            onDismissRequest = { viewModel.clearReorderWarnings() },
            title = { Text("Lưu ý khi đặt lại đơn", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    uiState.reorderWarnings.forEach { warn ->
                        Text("• $warn", fontSize = 13.5.sp, color = AlertRed)
                    }
                    Spacer(Modifier.height(6.dp))
                    Text("Các món và tùy chọn còn khả dụng đã được giữ nguyên trong giỏ hàng.", fontSize = 13.sp)
                }
            },
            confirmButton = {
                Button(onClick = { viewModel.clearReorderWarnings() }) { Text("Đã hiểu") }
            }
        )
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(WarmCreamBg)
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBackToMenu) {
                Icon(Icons.Default.ArrowBack, contentDescription = "Quay lại")
            }
            Text("Giỏ hàng & Thanh toán", fontSize = 20.sp, fontWeight = FontWeight.ExtraBold, color = InkPrimary)
        }

        StoreStatusBanner(availability = uiState.storeInfo?.availability)

        if (uiState.cart.isEmpty()) {
            EmptyStateBox(
                title = "Giỏ hàng đang trống",
                subtitle = "Hãy chọn món từ thực đơn hoặc dùng tính năng Đặt lại đơn cũ."
            )
            Button(
                onClick = onBackToMenu,
                modifier = Modifier.fillMaxWidth().height(48.dp)
            ) {
                Text("Quay lại Thực đơn")
            }
            return
        }

        // 1. Separated Cart Items
        Surface(
            color = SurfaceWhite,
            shape = RoundedCornerShape(16.dp),
            border = BorderStroke(1.dp, SoftSandSurface)
        ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Chi tiết món (${uiState.cart.size} dòng riêng biệt)",
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.5.sp,
                        color = InkPrimary
                    )
                    TextButton(onClick = { viewModel.clearCart() }) {
                        Text("Xóa hết", color = AlertRed, fontSize = 12.5.sp)
                    }
                }

                uiState.cart.forEachIndexed { idx, item ->
                    CartLineCard(
                        item = item,
                        onDelta = { delta -> viewModel.updateCartItemQty(item.cartItemKey, delta) }
                    )
                    if (idx < uiState.cart.lastIndex) {
                        HorizontalDivider(color = SoftSandSurface)
                    }
                }
            }
        }

        // 2. Delivery Address & Auto Shipping Partner Quote
        Surface(
            color = SurfaceWhite,
            shape = RoundedCornerShape(16.dp),
            border = BorderStroke(1.dp, SoftSandSurface)
        ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Địa chỉ & Báo giá Vận chuyển Tự động", fontWeight = FontWeight.Bold, fontSize = 15.5.sp)

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = uiState.customerName,
                        onValueChange = { viewModel.updateCustomerInfo(it, uiState.customerPhone, uiState.deliveryAddress, uiState.deliveryNote) },
                        label = { Text("Người nhận") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = uiState.customerPhone,
                        onValueChange = { viewModel.updateCustomerInfo(uiState.customerName, it, uiState.deliveryAddress, uiState.deliveryNote) },
                        label = { Text("Số điện thoại") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }

                val sampleAddresses = listOf(
                    "ĐH Tôn Đức Thắng, 19 Nguyễn Hữu Thọ, Quận 7",
                    "Lotte Mart Quận 7, Nguyễn Hữu Thọ",
                    "Chợ Bến Thành, Quận 1, TP.HCM",
                    "Landmark 81, Bình Thạnh, TP.HCM"
                )
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    sampleAddresses.forEach { addr ->
                        AssistChip(
                            onClick = {
                                viewModel.updateCustomerInfo(uiState.customerName, uiState.customerPhone, addr, uiState.deliveryNote)
                                viewModel.fetchShippingQuote()
                            },
                            label = { Text(addr.substringBefore(","), fontSize = 11.5.sp) }
                        )
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = uiState.deliveryAddress,
                        onValueChange = { viewModel.updateCustomerInfo(uiState.customerName, uiState.customerPhone, it, uiState.deliveryNote) },
                        label = { Text("Địa chỉ giao hàng") },
                        modifier = Modifier.weight(1f)
                    )
                    FilledTonalButton(onClick = { viewModel.fetchShippingQuote() }) {
                        Text("Tính ship")
                    }
                }

                OutlinedTextField(
                    value = uiState.deliveryNote,
                    onValueChange = { viewModel.updateCustomerInfo(uiState.customerName, uiState.customerPhone, uiState.deliveryAddress, it) },
                    label = { Text("Ghi chú cho tài xế") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                Text("Chọn đơn vị vận chuyển:", fontWeight = FontWeight.SemiBold, fontSize = 13.5.sp)
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    PartnerOptionCard(
                        partner = "AHAMOVE",
                        title = "AhaMove",
                        selected = uiState.shippingPartner == "AHAMOVE",
                        quoteText = if (uiState.shippingPartner == "AHAMOVE" && uiState.shippingQuote != null)
                            "${uiState.shippingQuote.distanceKm} km • ${Formatters.vnd(uiState.shippingQuote.shippingFee)}"
                        else "Từ 15.000đ",
                        onClick = { viewModel.selectShippingPartner("AHAMOVE") },
                        modifier = Modifier.weight(1f)
                    )
                    PartnerOptionCard(
                        partner = "LALAMOVE",
                        title = "Lalamove",
                        selected = uiState.shippingPartner == "LALAMOVE",
                        quoteText = if (uiState.shippingPartner == "LALAMOVE" && uiState.shippingQuote != null)
                            "${uiState.shippingQuote.distanceKm} km • ${Formatters.vnd(uiState.shippingQuote.shippingFee)}"
                        else "Từ 16.000đ",
                        onClick = { viewModel.selectShippingPartner("LALAMOVE") },
                        modifier = Modifier.weight(1f)
                    )
                }

                uiState.shippingQuote?.let { quote ->
                    Surface(color = HerbGreenBg, shape = RoundedCornerShape(10.dp), modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier.padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Default.LocalShipping, contentDescription = null, tint = HerbGreen, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = "${quote.partnerDisplayName}: ${quote.distanceKm} km (~${quote.etaMinutes} phút) • Phí ship ${Formatters.vnd(quote.shippingFee)}",
                                fontSize = 12.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = HerbGreen
                            )
                        }
                    }
                }
            }
        }

        // 3. Voucher Section
        Surface(
            color = SurfaceWhite,
            shape = RoundedCornerShape(16.dp),
            border = BorderStroke(1.dp, SoftSandSurface)
        ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Mã giảm giá (Voucher)", fontWeight = FontWeight.Bold, fontSize = 15.5.sp)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    uiState.vouchers.forEach { v ->
                        AssistChip(
                            onClick = {
                                viewModel.updateVoucherInput(v.code)
                                viewModel.applyVoucher(v.code)
                            },
                            label = { Text(v.code, fontSize = 12.sp, fontWeight = FontWeight.Bold) }
                        )
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = uiState.voucherCodeInput,
                        onValueChange = { viewModel.updateVoucherInput(it) },
                        label = { Text("Nhập mã voucher") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    if (uiState.appliedVoucher != null) {
                        OutlinedButton(onClick = { viewModel.removeVoucher() }) {
                            Text("Gỡ mã")
                        }
                    } else {
                        Button(onClick = { viewModel.applyVoucher() }) {
                            Text("Áp dụng")
                        }
                    }
                }

                uiState.voucherFeedback?.let {
                    Text(it, color = HerbGreen, fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold)
                }
                uiState.voucherError?.let {
                    Text(it, color = AlertRed, fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold)
                }
            }
        }

        // 4. Payment Method
        Surface(
            color = SurfaceWhite,
            shape = RoundedCornerShape(16.dp),
            border = BorderStroke(1.dp, SoftSandSurface)
        ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Phương thức thanh toán", fontWeight = FontWeight.Bold, fontSize = 15.5.sp)
                Row(
                    modifier = Modifier.fillMaxWidth().clickable { viewModel.selectPaymentMethod("COD") },
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    RadioButton(selected = uiState.paymentMethod == "COD", onClick = { viewModel.selectPaymentMethod("COD") })
                    Text("Tiền mặt khi nhận hàng (COD)", fontSize = 14.sp)
                }
                Row(
                    modifier = Modifier.fillMaxWidth().clickable { viewModel.selectPaymentMethod("PREPAID") },
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    RadioButton(selected = uiState.paymentMethod == "PREPAID", onClick = { viewModel.selectPaymentMethod("PREPAID") })
                    Column {
                        Text("Thanh toán trước (Ví / Chuyển khoản)", fontSize = 14.sp)
                        Text("Tự động hoàn tiền ngay nếu quán hết món từ chối đơn", fontSize = 11.5.sp, color = HerbGreen)
                    }
                }
            }
        }

        // 5. Transparent Billing Breakdown
        Surface(
            color = SurfaceWhite,
            shape = RoundedCornerShape(16.dp),
            border = BorderStroke(1.5.dp, TerracottaPrimary.copy(alpha = 0.25f))
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text("Chi tiết thanh toán minh bạch", fontWeight = FontWeight.Bold, fontSize = 15.5.sp)
                Spacer(Modifier.height(8.dp))
                PriceRow("Tiền món ăn", Formatters.vnd(pricing.dishSubtotal))
                PriceRow("Tiền món thêm (Topping)", Formatters.vnd(pricing.addonSubtotal))
                PriceRow(
                    label = "Giảm giá khuyến mãi",
                    amountText = if (pricing.voucherDiscount > 0) "-${Formatters.vnd(pricing.voucherDiscount)}" else "0đ",
                    color = if (pricing.voucherDiscount > 0) HerbGreen else InkPrimary
                )
                PriceRow(
                    label = "Phí giao hàng (${uiState.shippingPartner}${uiState.shippingQuote?.let { " • ${it.distanceKm} km" } ?: ""})",
                    amountText = "+${Formatters.vnd(pricing.shippingFee)}"
                )
                Text(
                    text = "* Lưu ý: Mã giảm giá không áp dụng trừ vào phí giao hàng.",
                    fontSize = 11.5.sp,
                    color = InkSecondary,
                    modifier = Modifier.padding(vertical = 4.dp)
                )
                HorizontalDivider(modifier = Modifier.padding(vertical = 6.dp))
                PriceRow(
                    label = "Tổng thanh toán",
                    amountText = Formatters.vnd(pricing.totalAmount),
                    highlight = true,
                    color = TerracottaPrimary
                )
            }
        }

        Button(
            onClick = { viewModel.placeOrder(onOrderPlaced) },
            enabled = isStoreOpen && !uiState.isLoading,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth().height(52.dp)
        ) {
            Text(
                text = if (!isStoreOpen) "Quán hiện đang tạm ngưng nhận đơn"
                else "Đặt món ngay • ${Formatters.vnd(pricing.totalAmount)}",
                fontWeight = FontWeight.Bold,
                fontSize = 15.5.sp
            )
        }

        Spacer(Modifier.height(16.dp))
    }
}

@Composable
private fun CartLineCard(item: CartItem, onDelta: (Int) -> Unit) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Top
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(item.dishName, fontWeight = FontWeight.Bold, fontSize = 15.sp, color = InkPrimary)
                if (item.selectedOptions.isNotEmpty()) {
                    Text(
                        text = item.selectedOptions.joinToString(" • ") {
                            if (it.extraPrice > 0) "${it.name} (+${Formatters.vnd(it.extraPrice)})" else it.name
                        },
                        fontSize = 12.5.sp,
                        color = InkSecondary
                    )
                }
            }
            Text(
                text = Formatters.vnd(item.lineTotal),
                fontWeight = FontWeight.Bold,
                fontSize = 14.5.sp,
                color = TerracottaPrimary
            )
        }

        if (item.specialNote.isNotBlank()) {
            Spacer(Modifier.height(4.dp))
            KitchenSpecialNoteBox(note = item.specialNote)
        }

        Spacer(Modifier.height(6.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.End,
            verticalAlignment = Alignment.CenterVertically
        ) {
            OutlinedIconButton(onClick = { onDelta(-1) }, modifier = Modifier.size(30.dp)) {
                Icon(Icons.Default.Remove, contentDescription = "Giảm", modifier = Modifier.size(16.dp))
            }
            Text(
                text = "${item.quantity}",
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(horizontal = 12.dp)
            )
            OutlinedIconButton(onClick = { onDelta(1) }, modifier = Modifier.size(30.dp)) {
                Icon(Icons.Default.Add, contentDescription = "Tăng", modifier = Modifier.size(16.dp))
            }
        }
    }
}

@Composable
private fun PartnerOptionCard(
    partner: String,
    title: String,
    selected: Boolean,
    quoteText: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier.clickable(onClick = onClick),
        shape = RoundedCornerShape(12.dp),
        color = if (selected) TerracottaPrimary.copy(alpha = 0.08f) else SoftSandSurface,
        border = BorderStroke(1.5.dp, if (selected) TerracottaPrimary else Color.Transparent)
    ) {
        Column(modifier = Modifier.padding(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    Icons.Default.TwoWheeler,
                    contentDescription = null,
                    tint = if (selected) TerracottaPrimary else InkSecondary,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(Modifier.width(6.dp))
                Text(title, fontWeight = FontWeight.Bold, fontSize = 14.sp, color = InkPrimary)
            }
            Spacer(Modifier.height(4.dp))
            Text(
                text = quoteText,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                color = if (selected) TerracottaPrimary else InkSecondary
            )
        }
    }
}
