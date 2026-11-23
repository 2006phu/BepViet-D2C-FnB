package com.tdtu.d2cfnb.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tdtu.d2cfnb.data.model.StoreAvailabilityDto
import com.tdtu.d2cfnb.ui.theme.*
import com.tdtu.d2cfnb.util.Formatters

@Composable
fun StoreStatusBanner(availability: StoreAvailabilityDto?, modifier: Modifier = Modifier) {
    if (availability == null) return
    val isOpen = availability.isAcceptingOrders
    val bgColor = when {
        isOpen -> HerbGreenBg
        availability.status == "BUSY" -> Color(0xFFFFF3E0)
        else -> AlertRedBg
    }
    val textColor = when {
        isOpen -> HerbGreen
        availability.status == "BUSY" -> Color(0xFFE65100)
        else -> AlertRed
    }
    val icon = when {
        isOpen -> Icons.Default.CheckCircle
        availability.status == "BUSY" -> Icons.Default.HourglassTop
        else -> Icons.Default.Cancel
    }

    Surface(
        modifier = modifier.fillMaxWidth(),
        color = bgColor,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, textColor.copy(alpha = 0.25f))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(icon, contentDescription = null, tint = textColor, modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(8.dp))
            Text(
                text = availability.displayLabel,
                color = textColor,
                fontWeight = FontWeight.SemiBold,
                fontSize = 13.sp
            )
        }
    }
}

@Composable
fun OrderStatusPill(status: String) {
    val (bg, fg) = when (status) {
        "PENDING" -> Color(0xFFFFF3E0) to Color(0xFFE65100)
        "CONFIRMED" -> Color(0xFFE3F2FD) to Color(0xFF1565C0)
        "REJECTED" -> AlertRedBg to AlertRed
        "FINDING_DRIVER", "DRIVER_ARRIVED", "PICKED_UP", "DELIVERING" -> Color(0xFFF3E5F5) to Color(0xFF6A1B9A)
        "DELIVERED" -> HerbGreenBg to HerbGreen
        else -> SoftSandSurface to InkSecondary
    }

    Surface(
        color = bg,
        shape = RoundedCornerShape(999.dp)
    ) {
        Text(
            text = Formatters.orderStatusLabel(status),
            color = fg,
            fontSize = 11.5.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
        )
    }
}

@Composable
fun KitchenSpecialNoteBox(note: String, modifier: Modifier = Modifier) {
    if (note.isBlank()) return
    Surface(
        modifier = modifier.fillMaxWidth(),
        color = KitchenWarnBg,
        shape = RoundedCornerShape(8.dp),
        border = BorderStroke(1.5.dp, KitchenWarnBorder)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Default.Warning,
                contentDescription = "Lưu ý bếp",
                tint = Color(0xFFD84315),
                modifier = Modifier.size(18.dp)
            )
            Spacer(Modifier.width(6.dp))
            Text(
                text = "LƯU Ý BẾP: ${note.uppercase()}",
                color = Color(0xFFBF360C),
                fontWeight = FontWeight.ExtraBold,
                fontSize = 12.5.sp
            )
        }
    }
}

@Composable
fun PriceRow(label: String, amountText: String, highlight: Boolean = false, color: Color = InkPrimary) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 3.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            fontSize = if (highlight) 15.5.sp else 13.5.sp,
            fontWeight = if (highlight) FontWeight.Bold else FontWeight.Normal,
            color = if (highlight) InkPrimary else InkSecondary,
            modifier = Modifier.weight(1f)
        )
        Text(
            text = amountText,
            fontSize = if (highlight) 16.5.sp else 14.sp,
            fontWeight = if (highlight) FontWeight.ExtraBold else FontWeight.SemiBold,
            color = color
        )
    }
}

@Composable
fun EmptyStateBox(title: String, subtitle: String) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(
            Icons.Default.RestaurantMenu,
            contentDescription = null,
            tint = TerracottaPrimary.copy(alpha = 0.45f),
            modifier = Modifier.size(56.dp)
        )
        Spacer(Modifier.height(10.dp))
        Text(title, fontWeight = FontWeight.Bold, fontSize = 16.sp, color = InkPrimary)
        Spacer(Modifier.height(4.dp))
        Text(subtitle, fontSize = 13.sp, color = InkSecondary)
    }
}
