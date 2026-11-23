package com.tdtu.d2cfnb.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tdtu.d2cfnb.data.model.UserRole
import com.tdtu.d2cfnb.ui.theme.*
import com.tdtu.d2cfnb.viewmodel.AppUiState

@Composable
fun RoleSelectScreen(
    uiState: AppUiState,
    onSelectRole: (UserRole) -> Unit,
    onReconnect: (String) -> Unit
) {
    var serverInput by remember(uiState.serverUrl) { mutableStateOf(uiState.serverUrl) }
    var showServerEditor by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(WarmCreamBg)
            .verticalScroll(rememberScrollState())
            .padding(20.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Spacer(Modifier.height(16.dp))

        // Hero Banner
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(24.dp))
                .background(
                    Brush.linearGradient(listOf(TerracottaPrimary, AmberSecondary))
                )
                .padding(24.dp)
        ) {
            Column {
                Surface(
                    color = Color.White.copy(alpha = 0.2f),
                    shape = RoundedCornerShape(999.dp)
                ) {
                    Text(
                        text = "TDTU • Phát triển Ứng dụng Di động",
                        color = Color.White,
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
                Spacer(Modifier.height(12.dp))
                Text(
                    text = "BếpViệt D2C Platform",
                    color = Color.White,
                    fontSize = 26.sp,
                    fontWeight = FontWeight.ExtraBold
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = uiState.storeInfo?.store?.name ?: "Quán Bún Riêu & Bún Chả Cá Cô Ba",
                    color = Color.White.copy(alpha = 0.95f),
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = "Đặt món trực tiếp • Tự động gọi AhaMove / Lalamove",
                    color = Color.White.copy(alpha = 0.85f),
                    fontSize = 13.sp
                )
            }
        }

        Spacer(Modifier.height(14.dp))

        // Connection status pill
        Surface(
            color = if (uiState.isConnected) HerbGreenBg else AlertRedBg,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                    Icon(
                        if (uiState.isConnected) Icons.Default.CloudDone else Icons.Default.CloudOff,
                        contentDescription = null,
                        tint = if (uiState.isConnected) HerbGreen else AlertRed,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = if (uiState.isConnected) "Đã kết nối Backend (${uiState.serverUrl})"
                        else "Chưa kết nối (${uiState.serverUrl})",
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.Medium,
                        color = if (uiState.isConnected) HerbGreen else AlertRed
                    )
                }
                TextButton(onClick = { showServerEditor = !showServerEditor }) {
                    Text("Cấu hình", fontSize = 12.sp)
                }
            }
        }

        if (showServerEditor) {
            Spacer(Modifier.height(8.dp))
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                OutlinedTextField(
                    value = serverInput,
                    onValueChange = { serverInput = it },
                    label = { Text("Backend URL (Emulator: http://10.0.2.2:3000)") },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                Spacer(Modifier.width(8.dp))
                Button(onClick = { onReconnect(serverInput) }) {
                    Text("Lưu")
                }
            }
        }

        Spacer(Modifier.height(20.dp))

        Text(
            text = "Chọn vai trò trải nghiệm",
            fontSize = 17.sp,
            fontWeight = FontWeight.Bold,
            color = InkPrimary,
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(Modifier.height(12.dp))

        RoleCard(
            title = "Khách hàng (Đặt món)",
            subtitle = "Tùy biến kích cỡ/topping, tách dòng giỏ hàng, báo giá ship tự động theo km, áp voucher, theo dõi tài xế realtime & đặt lại đơn cũ.",
            icon = Icons.Default.ShoppingBag,
            accentColor = TerracottaPrimary,
            badge = "Customer Flow",
            onClick = { onSelectRole(UserRole.CUSTOMER) }
        )

        Spacer(Modifier.height(14.dp))

        RoleCard(
            title = "Chủ quán / Bếp (Quản lý & Điều phối)",
            subtitle = "Chuông báo đơn mới, làm nổi bật ghi chú đặc biệt tại bếp, từ chối + hoàn tiền tự động, gọi Shipper & quản lý thực đơn/voucher/lịch mở cửa.",
            icon = Icons.Default.Storefront,
            accentColor = TdtuNavy,
            badge = "Merchant & Kitchen",
            onClick = { onSelectRole(UserRole.MERCHANT) }
        )

        Spacer(Modifier.height(24.dp))

        Surface(
            color = SoftSandSurface,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(14.dp)) {
                Text("Thông tin nhóm thực hiện (TDTU)", fontWeight = FontWeight.Bold, fontSize = 13.sp, color = InkPrimary)
                Spacer(Modifier.height(4.dp))
                Text("• Lê Phú (524H0121) — Trưởng nhóm", fontSize = 12.5.sp, color = InkSecondary)
                Text("• Vũ Giang Huy (524H0095) — Thành viên", fontSize = 12.5.sp, color = InkSecondary)
            }
        }
    }
}

@Composable
private fun RoleCard(
    title: String,
    subtitle: String,
    icon: ImageVector,
    accentColor: Color,
    badge: String,
    onClick: () -> Unit
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(18.dp),
        color = SurfaceWhite,
        border = BorderStroke(1.5.dp, accentColor.copy(alpha = 0.28f)),
        shadowElevation = 3.dp
    ) {
        Row(
            modifier = Modifier.padding(18.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(56.dp)
                    .clip(CircleShape)
                    .background(accentColor.copy(alpha = 0.12f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = null, tint = accentColor, modifier = Modifier.size(30.dp))
            }
            Spacer(Modifier.width(16.dp))
            Column(modifier = Modifier.weight(1f)) {
                Surface(color = accentColor.copy(alpha = 0.12f), shape = RoundedCornerShape(6.dp)) {
                    Text(
                        text = badge,
                        color = accentColor,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                    )
                }
                Spacer(Modifier.height(6.dp))
                Text(title, fontWeight = FontWeight.Bold, fontSize = 16.5.sp, color = InkPrimary)
                Spacer(Modifier.height(4.dp))
                Text(subtitle, fontSize = 12.5.sp, color = InkSecondary, lineHeight = 17.sp)
            }
            Icon(Icons.Default.ChevronRight, contentDescription = null, tint = accentColor)
        }
    }
}
