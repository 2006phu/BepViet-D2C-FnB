package com.tdtu.d2cfnb.ui.customer

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tdtu.d2cfnb.data.model.*
import com.tdtu.d2cfnb.ui.components.EmptyStateBox
import com.tdtu.d2cfnb.ui.components.StoreStatusBanner
import com.tdtu.d2cfnb.ui.theme.*
import com.tdtu.d2cfnb.util.Formatters
import com.tdtu.d2cfnb.viewmodel.AppUiState

@Composable
fun CustomerMenuScreen(
    uiState: AppUiState,
    onAddToCart: (DishDto, List<CartOptionSelection>, String, Int) -> Unit,
    onOpenCart: () -> Unit,
    modifier: Modifier = Modifier
) {
    val menu = uiState.menu
    var selectedCategoryId by remember { mutableStateOf("ALL") }
    var activeDish by remember { mutableStateOf<DishDto?>(null) }

    val dishes = remember(menu, selectedCategoryId) {
        val all = menu?.dishes ?: emptyList()
        if (selectedCategoryId == "ALL") all else all.filter { it.categoryId == selectedCategoryId }
    }

    Box(modifier = modifier.fillMaxSize().background(WarmCreamBg)) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                start = 16.dp,
                end = 16.dp,
                top = 12.dp,
                bottom = if (uiState.cart.isNotEmpty()) 96.dp else 20.dp
            ),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                StoreStatusBanner(availability = uiState.storeInfo?.availability)
            }

            item {
                Column {
                    Text(
                        text = uiState.storeInfo?.store?.name ?: "Quán Bún Riêu & Bún Chả Cá Cô Ba",
                        fontSize = 20.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = InkPrimary
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = uiState.storeInfo?.store?.address ?: "19 Nguyễn Hữu Thọ, Quận 7, TP.HCM",
                        fontSize = 12.5.sp,
                        color = InkSecondary
                    )
                }
            }

            if (menu != null) {
                item {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FilterChip(
                            selected = selectedCategoryId == "ALL",
                            onClick = { selectedCategoryId = "ALL" },
                            label = { Text("Tất cả (${menu.dishes.size})") }
                        )
                        menu.categories.forEach { cat ->
                            FilterChip(
                                selected = selectedCategoryId == cat.id,
                                onClick = { selectedCategoryId = cat.id },
                                label = { Text(cat.name) }
                            )
                        }
                    }
                }
            }

            if (dishes.isEmpty()) {
                item {
                    EmptyStateBox(
                        title = "Chưa có món ăn",
                        subtitle = "Vui lòng kiểm tra kết nối backend hoặc chọn nhóm món khác."
                    )
                }
            } else {
                items(dishes, key = { it.id }) { dish ->
                    val categoryName = menu?.categories?.find { it.id == dish.categoryId }?.name ?: ""
                    DishMenuCard(
                        dish = dish,
                        categoryName = categoryName,
                        onSelect = { activeDish = dish }
                    )
                }
            }
        }

        if (uiState.cart.isNotEmpty()) {
            FloatingCartBar(
                itemCount = uiState.cartItemCount,
                lineCount = uiState.cart.size,
                foodTotal = uiState.cartPricing.foodTotal,
                onClick = onOpenCart,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(16.dp)
            )
        }
    }

    activeDish?.let { dish ->
        DishCustomizationSheet(
            dish = dish,
            onDismiss = { activeDish = null },
            onConfirmAdd = { selectedOptions, note, qty ->
                onAddToCart(dish, selectedOptions, note, qty)
                activeDish = null
            }
        )
    }
}

@Composable
private fun DishMenuCard(
    dish: DishDto,
    categoryName: String,
    onSelect: () -> Unit
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(enabled = dish.isAvailable, onClick = onSelect),
        shape = RoundedCornerShape(16.dp),
        color = if (dish.isAvailable) SurfaceWhite else Color(0xFFF3F0ED),
        border = BorderStroke(1.dp, SoftSandSurface),
        shadowElevation = if (dish.isAvailable) 2.dp else 0.dp
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(64.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(TerracottaPrimary.copy(alpha = if (dish.isAvailable) 0.12f else 0.05f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.RamenDining,
                    contentDescription = null,
                    tint = if (dish.isAvailable) TerracottaPrimary else InkSecondary,
                    modifier = Modifier.size(34.dp)
                )
            }
            Spacer(Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (categoryName.isNotEmpty()) {
                        Surface(color = SoftSandSurface, shape = RoundedCornerShape(6.dp)) {
                            Text(
                                text = categoryName,
                                fontSize = 10.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = InkSecondary,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                        Spacer(Modifier.width(6.dp))
                    }
                    if (!dish.isAvailable) {
                        Surface(color = AlertRedBg, shape = RoundedCornerShape(6.dp)) {
                            Text(
                                text = "Tạm hết",
                                fontSize = 10.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = AlertRed,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }
                }
                Spacer(Modifier.height(4.dp))
                Text(dish.name, fontWeight = FontWeight.Bold, fontSize = 16.sp, color = InkPrimary)
                if (dish.description.isNotBlank()) {
                    Text(
                        text = dish.description,
                        fontSize = 12.5.sp,
                        color = InkSecondary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(Modifier.height(6.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = Formatters.vnd(dish.basePrice),
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 15.5.sp,
                        color = TerracottaPrimary
                    )
                    if (dish.isAvailable) {
                        FilledTonalButton(
                            onClick = onSelect,
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                            modifier = Modifier.height(32.dp)
                        ) {
                            Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Tùy chọn", fontSize = 12.sp)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun FloatingCartBar(
    itemCount: Int,
    lineCount: Int,
    foodTotal: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(16.dp),
        color = TerracottaPrimary,
        shadowElevation = 8.dp
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Surface(color = Color.White, shape = CircleShape) {
                    Text(
                        text = "$itemCount",
                        color = TerracottaPrimary,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 13.sp,
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp)
                    )
                }
                Spacer(Modifier.width(10.dp))
                Column {
                    Text(
                        text = "Giỏ hàng ($lineCount dòng riêng biệt)",
                        color = Color.White,
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp
                    )
                    Text(
                        text = "Nhấn để xem & báo giá ship",
                        color = Color.White.copy(alpha = 0.85f),
                        fontSize = 11.5.sp
                    )
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = Formatters.vnd(foodTotal),
                    color = Color.White,
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 16.sp
                )
                Spacer(Modifier.width(4.dp))
                Icon(Icons.Default.ArrowForward, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DishCustomizationSheet(
    dish: DishDto,
    onDismiss: () -> Unit,
    onConfirmAdd: (List<CartOptionSelection>, String, Int) -> Unit
) {
    val singleSelections = remember(dish.id) {
        mutableStateMapOf<String, String>().apply {
            dish.optionGroups.filter { it.type == "SINGLE_REQUIRED" }.forEach { grp ->
                val defaultItem = grp.items.firstOrNull { it.name.contains("thường", true) && it.isAvailable }
                    ?: grp.items.firstOrNull { it.isAvailable }
                if (defaultItem != null) put(grp.id, defaultItem.id)
            }
        }
    }
    val multiSelections = remember(dish.id) { mutableStateMapOf<String, Boolean>() }
    var specialNote by remember(dish.id) { mutableStateOf("") }
    var quantity by remember(dish.id) { mutableIntStateOf(1) }

    val selectedOptions = buildList {
        dish.optionGroups.forEach { grp ->
            if (grp.type == "SINGLE_REQUIRED") {
                val chosenId = singleSelections[grp.id]
                val item = grp.items.find { it.id == chosenId }
                if (item != null) {
                    add(CartOptionSelection(item.id, grp.name, item.name, item.extraPrice))
                }
            } else {
                grp.items.forEach { item ->
                    if (multiSelections[item.id] == true) {
                        add(CartOptionSelection(item.id, grp.name, item.name, item.extraPrice))
                    }
                }
            }
        }
    }

    val allRequiredSatisfied = dish.optionGroups
        .filter { it.type == "SINGLE_REQUIRED" }
        .all { singleSelections[it.id] != null }

    val unitTotal = dish.basePrice + selectedOptions.sumOf { it.extraPrice }
    val lineTotal = unitTotal * quantity
    val quickNotes = listOf("Không hành", "Nhiều hành", "Không cay", "Dị ứng đậu phộng", "Mắm tôm riêng")

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = SurfaceWhite
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 18.dp, vertical = 6.dp)
        ) {
            Text(dish.name, fontSize = 20.sp, fontWeight = FontWeight.ExtraBold, color = InkPrimary)
            if (dish.description.isNotBlank()) {
                Text(dish.description, fontSize = 13.sp, color = InkSecondary)
            }
            Spacer(Modifier.height(4.dp))
            Text(
                text = "Giá gốc: ${Formatters.vnd(dish.basePrice)}",
                fontWeight = FontWeight.Bold,
                color = TerracottaPrimary,
                fontSize = 15.sp
            )

            Spacer(Modifier.height(14.dp))

            dish.optionGroups.forEach { grp ->
                val isRequired = grp.type == "SINGLE_REQUIRED"
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(grp.name, fontWeight = FontWeight.Bold, fontSize = 15.sp, color = InkPrimary)
                    Surface(
                        color = if (isRequired) AlertRedBg else SoftSandSurface,
                        shape = RoundedCornerShape(6.dp)
                    ) {
                        Text(
                            text = if (isRequired) "Bắt buộc • Chọn 1" else "Tùy chọn • Chọn nhiều",
                            color = if (isRequired) AlertRed else InkSecondary,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                }
                Spacer(Modifier.height(6.dp))

                grp.items.forEach { opt ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(enabled = opt.isAvailable) {
                                if (isRequired) {
                                    singleSelections[grp.id] = opt.id
                                } else {
                                    multiSelections[opt.id] = !(multiSelections[opt.id] ?: false)
                                }
                            }
                            .padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (isRequired) {
                            RadioButton(
                                selected = singleSelections[grp.id] == opt.id,
                                enabled = opt.isAvailable,
                                onClick = { singleSelections[grp.id] = opt.id }
                            )
                        } else {
                            Checkbox(
                                checked = multiSelections[opt.id] == true,
                                enabled = opt.isAvailable,
                                onCheckedChange = { multiSelections[opt.id] = it }
                            )
                        }
                        Text(
                            text = opt.name + if (!opt.isAvailable) " (Hết)" else "",
                            modifier = Modifier.weight(1f),
                            fontSize = 14.sp,
                            color = if (opt.isAvailable) InkPrimary else InkSecondary
                        )
                        Text(
                            text = if (opt.extraPrice > 0) "+${Formatters.vnd(opt.extraPrice)}" else "Miễn phí",
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 13.5.sp,
                            color = if (opt.extraPrice > 0) TerracottaPrimary else HerbGreen
                        )
                    }
                }
                HorizontalDivider(modifier = Modifier.padding(vertical = 10.dp))
            }

            Text("Ghi chú đặc biệt cho bếp", fontWeight = FontWeight.Bold, fontSize = 15.sp, color = InkPrimary)
            Spacer(Modifier.height(6.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                quickNotes.forEach { chipText ->
                    val selected = specialNote.equals(chipText, ignoreCase = true)
                    AssistChip(
                        onClick = {
                            specialNote = if (specialNote.isBlank()) chipText
                            else if (specialNote.contains(chipText, ignoreCase = true)) specialNote
                            else "$specialNote, $chipText"
                        },
                        label = { Text(chipText, fontSize = 12.sp) },
                        colors = AssistChipDefaults.assistChipColors(
                            containerColor = if (selected) KitchenWarnBg else SoftSandSurface
                        )
                    )
                }
            }
            Spacer(Modifier.height(6.dp))
            OutlinedTextField(
                value = specialNote,
                onValueChange = { specialNote = it },
                placeholder = { Text("VD: Không hành, không cay, dị ứng đậu phộng...") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(Modifier.height(16.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    FilledIconButton(
                        onClick = { if (quantity > 1) quantity -= 1 },
                        colors = IconButtonDefaults.filledIconButtonColors(containerColor = SoftSandSurface)
                    ) {
                        Icon(Icons.Default.Remove, contentDescription = "Giảm")
                    }
                    Text(
                        text = "$quantity",
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 17.sp,
                        modifier = Modifier.padding(horizontal = 14.dp)
                    )
                    FilledIconButton(
                        onClick = { quantity += 1 },
                        colors = IconButtonDefaults.filledIconButtonColors(containerColor = SoftSandSurface)
                    ) {
                        Icon(Icons.Default.Add, contentDescription = "Tăng")
                    }
                }

                Button(
                    onClick = { onConfirmAdd(selectedOptions, specialNote, quantity) },
                    enabled = allRequiredSatisfied,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.height(48.dp)
                ) {
                    Text(
                        text = "Thêm vào giỏ • ${Formatters.vnd(lineTotal)}",
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.5.sp
                    )
                }
            }

            Spacer(Modifier.height(20.dp))
        }
    }
}
