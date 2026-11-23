package com.tdtu.d2cfnb.ui.merchant

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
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
import com.tdtu.d2cfnb.data.model.DishDto
import com.tdtu.d2cfnb.data.model.RegularScheduleDto
import com.tdtu.d2cfnb.data.model.VoucherDto
import com.tdtu.d2cfnb.ui.components.StoreStatusBanner
import com.tdtu.d2cfnb.ui.theme.*
import com.tdtu.d2cfnb.util.Formatters
import com.tdtu.d2cfnb.viewmodel.AppUiState
import com.tdtu.d2cfnb.viewmodel.MainViewModel

@Composable
fun MerchantMenuScreen(
    uiState: AppUiState,
    viewModel: MainViewModel
) {
    val menu = uiState.menu
    var showAddCategory by remember { mutableStateOf(false) }
    var showAddDish by remember { mutableStateOf(false) }
    var optionTargetDish by remember { mutableStateOf<DishDto?>(null) }

    Column(modifier = Modifier.fillMaxSize().background(WarmCreamBg)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedButton(onClick = { showAddCategory = true }, modifier = Modifier.weight(1f)) {
                Icon(Icons.Default.CreateNewFolder, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("+ Nhóm món", fontSize = 13.sp)
            }
            Button(onClick = { showAddDish = true }, modifier = Modifier.weight(1f)) {
                Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("+ Thêm món", fontSize = 13.sp)
            }
        }

        if (menu != null) {
            LazyColumn(
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(menu.dishes, key = { it.id }) { dish ->
                    val catName = menu.categories.find { it.id == dish.categoryId }?.name ?: ""
                    Surface(
                        color = SurfaceWhite,
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, SoftSandSurface)
                    ) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(catName, fontSize = 11.5.sp, color = TerracottaPrimary, fontWeight = FontWeight.Bold)
                                    Text(dish.name, fontWeight = FontWeight.Bold, fontSize = 15.5.sp)
                                    Text(Formatters.vnd(dish.basePrice), fontWeight = FontWeight.SemiBold, color = InkSecondary, fontSize = 13.5.sp)
                                }
                                Column(horizontalAlignment = Alignment.End) {
                                    Switch(
                                        checked = dish.isAvailable,
                                        onCheckedChange = { viewModel.toggleDishAvailability(dish) }
                                    )
                                    Text(
                                        text = if (dish.isAvailable) "Đang bán" else "Hết hàng",
                                        fontSize = 11.sp,
                                        color = if (dish.isAvailable) HerbGreen else AlertRed,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }

                            dish.optionGroups.forEach { grp ->
                                val tag = if (grp.type == "SINGLE_REQUIRED") "Chọn 1 (Bắt buộc)" else "Chọn nhiều"
                                Text(
                                    text = "• ${grp.name} [$tag]: ${grp.items.joinToString(", ") { it.name }}",
                                    fontSize = 12.sp,
                                    color = InkSecondary
                                )
                            }

                            TextButton(
                                onClick = { optionTargetDish = dish },
                                contentPadding = PaddingValues(0.dp)
                            ) {
                                Text("+ Thêm nhóm tùy chọn (Size / Topping)", fontSize = 12.5.sp)
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAddCategory) {
        var catName by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showAddCategory = false },
            title = { Text("Thêm nhóm thực đơn", fontWeight = FontWeight.Bold) },
            text = {
                OutlinedTextField(
                    value = catName,
                    onValueChange = { catName = it },
                    label = { Text("Tên nhóm (VD: Tráng miệng)") },
                    singleLine = true
                )
            },
            confirmButton = {
                Button(onClick = {
                    if (catName.isNotBlank()) viewModel.createCategory(catName)
                    showAddCategory = false
                }) { Text("Lưu") }
            },
            dismissButton = { TextButton(onClick = { showAddCategory = false }) { Text("Hủy") } }
        )
    }

    if (showAddDish && menu != null) {
        var name by remember { mutableStateOf("") }
        var priceText by remember { mutableStateOf("45000") }
        var desc by remember { mutableStateOf("") }
        var selectedCatId by remember { mutableStateOf(menu.categories.firstOrNull()?.id ?: "") }

        AlertDialog(
            onDismissRequest = { showAddDish = false },
            title = { Text("Thêm món ăn mới", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        menu.categories.forEach { cat ->
                            FilterChip(
                                selected = selectedCatId == cat.id,
                                onClick = { selectedCatId = cat.id },
                                label = { Text(cat.name) }
                            )
                        }
                    }
                    OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Tên món") })
                    OutlinedTextField(value = priceText, onValueChange = { priceText = it }, label = { Text("Giá gốc (VNĐ)") })
                    OutlinedTextField(value = desc, onValueChange = { desc = it }, label = { Text("Mô tả") })
                }
            },
            confirmButton = {
                Button(onClick = {
                    val price = priceText.toIntOrNull() ?: 40000
                    if (name.isNotBlank() && selectedCatId.isNotBlank()) {
                        viewModel.createDish(name, selectedCatId, price, desc)
                    }
                    showAddDish = false
                }) { Text("Tạo món") }
            },
            dismissButton = { TextButton(onClick = { showAddDish = false }) { Text("Hủy") } }
        )
    }

    optionTargetDish?.let { dish ->
        var grpName by remember { mutableStateOf("Món ăn kèm mới") }
        var grpType by remember { mutableStateOf("MULTI_OPTIONAL") }
        var optName by remember { mutableStateOf("Thêm chả cốm") }
        var optPrice by remember { mutableStateOf("15000") }

        AlertDialog(
            onDismissRequest = { optionTargetDish = null },
            title = { Text("Thêm tùy chọn cho ${dish.name}", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = grpType == "SINGLE_REQUIRED",
                            onClick = { grpType = "SINGLE_REQUIRED" },
                            label = { Text("Chọn 1 bắt buộc") }
                        )
                        FilterChip(
                            selected = grpType == "MULTI_OPTIONAL",
                            onClick = { grpType = "MULTI_OPTIONAL" },
                            label = { Text("Chọn nhiều") }
                        )
                    }
                    OutlinedTextField(value = grpName, onValueChange = { grpName = it }, label = { Text("Tên nhóm") })
                    OutlinedTextField(value = optName, onValueChange = { optName = it }, label = { Text("Tên lựa chọn") })
                    OutlinedTextField(value = optPrice, onValueChange = { optPrice = it }, label = { Text("Phụ thu (VNĐ)") })
                }
            },
            confirmButton = {
                Button(onClick = {
                    viewModel.addOptionGroupToDish(dish.id, grpName, grpType, optName, optPrice.toIntOrNull() ?: 0)
                    optionTargetDish = null
                }) { Text("Thêm") }
            },
            dismissButton = { TextButton(onClick = { optionTargetDish = null }) { Text("Hủy") } }
        )
    }
}

@Composable
fun MerchantVoucherScreen(
    uiState: AppUiState,
    viewModel: MainViewModel
) {
    var showCreate by remember { mutableStateOf(false) }

    Column(modifier = Modifier.fillMaxSize().background(WarmCreamBg)) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Quản lý Mã Giảm Giá", fontWeight = FontWeight.Bold, fontSize = 17.sp)
            Button(onClick = { showCreate = true }) {
                Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("Tạo Voucher")
            }
        }

        LazyColumn(
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            items(uiState.vouchers, key = { it.id }) { v ->
                VoucherRowCard(v = v, onToggle = { viewModel.toggleVoucherActive(v) })
            }
        }
    }

    if (showCreate) {
        var code by remember { mutableStateOf("BEPVIET15") }
        var title by remember { mutableStateOf("Giảm 15% mừng khai trương") }
        var discountType by remember { mutableStateOf("PERCENT") }
        var valueText by remember { mutableStateOf("15") }
        var minOrderText by remember { mutableStateOf("80000") }
        var maxUsesText by remember { mutableStateOf("50") }

        AlertDialog(
            onDismissRequest = { showCreate = false },
            title = { Text("Tạo Voucher Khuyến mãi", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = discountType == "PERCENT",
                            onClick = { discountType = "PERCENT"; valueText = "15" },
                            label = { Text("Theo %") }
                        )
                        FilterChip(
                            selected = discountType == "FIXED",
                            onClick = { discountType = "FIXED"; valueText = "25000" },
                            label = { Text("Số tiền cố định") }
                        )
                    }
                    OutlinedTextField(value = code, onValueChange = { code = it }, label = { Text("Mã Voucher") })
                    OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Mô tả ưu đãi") })
                    OutlinedTextField(
                        value = valueText,
                        onValueChange = { valueText = it },
                        label = { Text(if (discountType == "PERCENT") "Phần trăm (%)" else "Số tiền giảm (VNĐ)") }
                    )
                    OutlinedTextField(value = minOrderText, onValueChange = { minOrderText = it }, label = { Text("Đơn tối thiểu (VNĐ)") })
                    OutlinedTextField(value = maxUsesText, onValueChange = { maxUsesText = it }, label = { Text("Số lượt tối đa") })
                }
            },
            confirmButton = {
                Button(onClick = {
                    viewModel.createVoucher(
                        code = code,
                        title = title,
                        discountType = discountType,
                        discountValue = valueText.toIntOrNull() ?: 10,
                        minOrderAmount = minOrderText.toIntOrNull() ?: 0,
                        maxUses = maxUsesText.toIntOrNull() ?: 50
                    )
                    showCreate = false
                }) { Text("Phát hành") }
            },
            dismissButton = { TextButton(onClick = { showCreate = false }) { Text("Hủy") } }
        )
    }
}

@Composable
private fun VoucherRowCard(v: VoucherDto, onToggle: () -> Unit) {
    Surface(
        color = SurfaceWhite,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, SoftSandSurface)
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Surface(color = TerracottaPrimary.copy(alpha = 0.12f), shape = RoundedCornerShape(6.dp)) {
                        Text(
                            text = v.code,
                            color = TerracottaPrimary,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 13.sp,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                        )
                    }
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = if (v.discountType == "PERCENT") "Giảm ${v.discountValue}%" else "Giảm ${Formatters.vnd(v.discountValue)}",
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp
                    )
                }
                Text(v.title, fontSize = 13.sp, color = InkPrimary)
                Text(
                    text = "Đơn tối thiểu: ${Formatters.vnd(v.minOrderAmount)} • Đã dùng: ${v.usedCount}/${v.maxUses} • HSD: ${v.expiresAt.take(10)}",
                    fontSize = 11.5.sp,
                    color = InkSecondary
                )
            }
            Switch(checked = v.isActive, onCheckedChange = { onToggle() })
        }
    }
}

@Composable
fun MerchantStatusScreen(
    uiState: AppUiState,
    viewModel: MainViewModel
) {
    val storeInfo = uiState.storeInfo ?: return
    var showAddCustom by remember { mutableStateOf(false) }

    val editableRegular = remember(storeInfo.regularSchedules) {
        mutableStateListOf<RegularScheduleDto>().apply { addAll(storeInfo.regularSchedules) }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(WarmCreamBg)
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        StoreStatusBanner(availability = storeInfo.availability)

        // 1. Operational Status Switcher
        Surface(
            color = SurfaceWhite,
            shape = RoundedCornerShape(16.dp),
            border = BorderStroke(1.dp, SoftSandSurface)
        ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Trạng thái hoạt động tức thời", fontWeight = FontWeight.Bold, fontSize = 15.5.sp)

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    Button(
                        onClick = { viewModel.updateStoreStatus("OPEN") },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (storeInfo.store.manualStatus == "OPEN") HerbGreen else SoftSandSurface,
                            contentColor = if (storeInfo.store.manualStatus == "OPEN") Color.White else InkPrimary
                        ),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Đang mở cửa", fontWeight = FontWeight.Bold)
                    }
                    Button(
                        onClick = { viewModel.updateStoreStatus("CLOSED") },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (storeInfo.store.manualStatus == "CLOSED") AlertRed else SoftSandSurface,
                            contentColor = if (storeInfo.store.manualStatus == "CLOSED") Color.White else InkPrimary
                        ),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Đóng cửa", fontWeight = FontWeight.Bold)
                    }
                }

                Text("Chế độ Quán bận (Tạm ngưng nhận đơn):", fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf("15m" to "15 phút", "30m" to "30 phút", "1h" to "1 tiếng", "1d" to "1 ngày").forEach { (key, label) ->
                        FilledTonalButton(onClick = { viewModel.updateStoreStatus("BUSY", key) }) {
                            Icon(Icons.Default.HourglassTop, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(label)
                        }
                    }
                }
            }
        }

        // 2. Regular Weekly Schedule
        Surface(
            color = SurfaceWhite,
            shape = RoundedCornerShape(16.dp),
            border = BorderStroke(1.dp, SoftSandSurface)
        ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Lịch hoạt động thường ngày", fontWeight = FontWeight.Bold, fontSize = 15.5.sp)
                    Button(onClick = { viewModel.updateRegularSchedules(editableRegular.toList()) }) {
                        Text("Lưu lịch")
                    }
                }

                editableRegular.forEachIndexed { idx, sched ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = Formatters.dayOfWeekLabel(sched.dayOfWeek),
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.width(80.dp)
                        )
                        Text(
                            text = if (sched.isOpen) "${sched.openTime} - ${sched.closeTime}" else "Nghỉ định kỳ",
                            fontSize = 13.sp,
                            color = if (sched.isOpen) InkPrimary else AlertRed,
                            modifier = Modifier.weight(1f)
                        )
                        Switch(
                            checked = sched.isOpen,
                            onCheckedChange = { checked ->
                                editableRegular[idx] = sched.copy(isOpen = checked)
                            }
                        )
                    }
                }
            }
        }

        // 3. Custom Open/Close Schedule
        Surface(
            color = SurfaceWhite,
            shape = RoundedCornerShape(16.dp),
            border = BorderStroke(1.dp, SoftSandSurface)
        ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Lịch mở/đóng cửa tùy chỉnh", fontWeight = FontWeight.Bold, fontSize = 15.5.sp)
                    OutlinedButton(onClick = { showAddCustom = true }) {
                        Text("+ Thêm ngày")
                    }
                }

                storeInfo.customSchedules.forEach { cs ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "${cs.date} • ${if (cs.isOpen) "Mở (${cs.openTime}-${cs.closeTime})" else "Đóng cửa"}",
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 13.5.sp
                            )
                            if (cs.note.isNotBlank()) {
                                Text(cs.note, fontSize = 12.sp, color = InkSecondary)
                            }
                        }
                        IconButton(onClick = { viewModel.deleteCustomSchedule(cs.id) }) {
                            Icon(Icons.Default.Delete, contentDescription = "Xóa", tint = AlertRed)
                        }
                    }
                }
            }
        }
    }

    if (showAddCustom) {
        var date by remember { mutableStateOf("2026-12-25") }
        var isOpen by remember { mutableStateOf(false) }
        var openTime by remember { mutableStateOf("08:00") }
        var closeTime by remember { mutableStateOf("18:00") }
        var note by remember { mutableStateOf("Nghỉ lễ Giáng Sinh") }

        AlertDialog(
            onDismissRequest = { showAddCustom = false },
            title = { Text("Thêm lịch tùy chỉnh", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = date, onValueChange = { date = it }, label = { Text("Ngày (YYYY-MM-DD)") })
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = isOpen, onCheckedChange = { isOpen = it })
                        Text("Quán vẫn mở cửa khung giờ đặc biệt")
                    }
                    if (isOpen) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(value = openTime, onValueChange = { openTime = it }, label = { Text("Mở") }, modifier = Modifier.weight(1f))
                            OutlinedTextField(value = closeTime, onValueChange = { closeTime = it }, label = { Text("Đóng") }, modifier = Modifier.weight(1f))
                        }
                    }
                    OutlinedTextField(value = note, onValueChange = { note = it }, label = { Text("Ghi chú") })
                }
            },
            confirmButton = {
                Button(onClick = {
                    viewModel.addCustomSchedule(date, isOpen, openTime, closeTime, note)
                    showAddCustom = false
                }) { Text("Lưu lịch") }
            },
            dismissButton = { TextButton(onClick = { showAddCustom = false }) { Text("Hủy") } }
        )
    }
}
