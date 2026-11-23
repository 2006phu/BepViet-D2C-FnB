package com.tdtu.d2cfnb

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.viewmodel.compose.viewModel
import com.tdtu.d2cfnb.data.model.UserRole
import com.tdtu.d2cfnb.ui.RoleSelectScreen
import com.tdtu.d2cfnb.ui.customer.*
import com.tdtu.d2cfnb.ui.merchant.*
import com.tdtu.d2cfnb.ui.theme.*
import com.tdtu.d2cfnb.viewmodel.MainViewModel

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            BepVietTheme {
                D2CFnbRootApp()
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun D2CFnbRootApp(viewModel: MainViewModel = viewModel()) {
    val uiState by viewModel.uiState.collectAsState()
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { }

    LaunchedEffect(Unit) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) {
                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
    }

    LaunchedEffect(uiState.bannerMessage, uiState.errorMessage) {
        val msg = uiState.errorMessage ?: uiState.bannerMessage
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg, duration = SnackbarDuration.Short)
            viewModel.clearBanner()
        }
    }

    when (uiState.role) {
        UserRole.NONE -> {
            Scaffold(snackbarHost = { SnackbarHost(snackbarHostState) }) { padding ->
                Box(modifier = Modifier.padding(padding)) {
                    RoleSelectScreen(
                        uiState = uiState,
                        onSelectRole = { viewModel.setRole(it) },
                        onReconnect = { viewModel.connectAndRefresh(it) }
                    )
                }
            }
        }

        UserRole.CUSTOMER -> {
            var customerTab by remember { mutableIntStateOf(0) } // 0: Menu, 1: Cart, 2: Tracking, 3: History

            Scaffold(
                snackbarHost = { SnackbarHost(snackbarHostState) },
                topBar = {
                    TopAppBar(
                        title = {
                            Column {
                                Text("BếpViệt D2C", fontWeight = FontWeight.ExtraBold, fontSize = 18.sp)
                                Text("Khách hàng • Đặt món trực tiếp", fontSize = 11.5.sp, color = InkSecondary)
                            }
                        },
                        actions = {
                            TextButton(onClick = { viewModel.setRole(UserRole.MERCHANT) }) {
                                Icon(Icons.Default.SwapHoriz, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Sang Quán", fontWeight = FontWeight.Bold, fontSize = 12.5.sp)
                            }
                            IconButton(onClick = { viewModel.refreshAll() }) {
                                Icon(Icons.Default.Refresh, contentDescription = "Làm mới")
                            }
                        }
                    )
                },
                bottomBar = {
                    NavigationBar(containerColor = SurfaceWhite) {
                        NavigationBarItem(
                            selected = customerTab == 0,
                            onClick = { customerTab = 0 },
                            icon = { Icon(Icons.Default.RestaurantMenu, contentDescription = null) },
                            label = { Text("Thực đơn") }
                        )
                        NavigationBarItem(
                            selected = customerTab == 1,
                            onClick = { customerTab = 1 },
                            icon = {
                                BadgedBox(badge = {
                                    if (uiState.cartItemCount > 0) Badge { Text("${uiState.cartItemCount}") }
                                }) {
                                    Icon(Icons.Default.ShoppingCart, contentDescription = null)
                                }
                            },
                            label = { Text("Giỏ hàng") }
                        )
                        NavigationBarItem(
                            selected = customerTab == 2,
                            onClick = { customerTab = 2 },
                            icon = { Icon(Icons.Default.DeliveryDining, contentDescription = null) },
                            label = { Text("Theo dõi") }
                        )
                        NavigationBarItem(
                            selected = customerTab == 3,
                            onClick = { customerTab = 3 },
                            icon = { Icon(Icons.Default.History, contentDescription = null) },
                            label = { Text("Lịch sử") }
                        )
                    }
                }
            ) { padding ->
                Box(modifier = Modifier.padding(padding).fillMaxSize()) {
                    when (customerTab) {
                        0 -> CustomerMenuScreen(
                            uiState = uiState,
                            onAddToCart = { dish, opts, note, qty -> viewModel.addToCart(dish, opts, note, qty) },
                            onOpenCart = { customerTab = 1 }
                        )
                        1 -> CartCheckoutScreen(
                            uiState = uiState,
                            viewModel = viewModel,
                            onBackToMenu = { customerTab = 0 },
                            onOrderPlaced = { customerTab = 2 }
                        )
                        2 -> OrderTrackingScreen(uiState = uiState, viewModel = viewModel)
                        else -> OrderHistoryScreen(
                            uiState = uiState,
                            onSelectOrder = { orderId ->
                                viewModel.selectActiveOrder(orderId)
                                customerTab = 2
                            },
                            onReorder = { orderId ->
                                viewModel.reorderFromHistory(orderId) {
                                    customerTab = 1
                                }
                            }
                        )
                    }
                }
            }
        }

        UserRole.MERCHANT -> {
            var merchantTab by remember { mutableIntStateOf(0) } // 0: Orders, 1: Menu, 2: Vouchers, 3: Status

            Scaffold(
                snackbarHost = { SnackbarHost(snackbarHostState) },
                topBar = {
                    TopAppBar(
                        colors = TopAppBarDefaults.topAppBarColors(
                            containerColor = TdtuNavy,
                            titleContentColor = Color.White,
                            actionIconContentColor = Color.White
                        ),
                        title = {
                            Column {
                                Text("BếpViệt Quán & Bếp", color = Color.White, fontWeight = FontWeight.ExtraBold, fontSize = 18.sp)
                                Text("Chủ quán • Xử lý đơn & Điều phối", fontSize = 11.5.sp, color = Color.White.copy(alpha = 0.85f))
                            }
                        },
                        actions = {
                            TextButton(onClick = { viewModel.setRole(UserRole.CUSTOMER) }) {
                                Icon(Icons.Default.SwapHoriz, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Sang Khách", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 12.5.sp)
                            }
                            IconButton(onClick = { viewModel.refreshAll() }) {
                                Icon(Icons.Default.Refresh, contentDescription = "Làm mới", tint = Color.White)
                            }
                        }
                    )
                },
                bottomBar = {
                    NavigationBar(containerColor = SurfaceWhite) {
                        val pendingCount = uiState.orders.count { it.orderStatus == "PENDING" }
                        NavigationBarItem(
                            selected = merchantTab == 0,
                            onClick = { merchantTab = 0 },
                            icon = {
                                BadgedBox(badge = {
                                    if (pendingCount > 0) Badge { Text("$pendingCount") }
                                }) {
                                    Icon(Icons.Default.ReceiptLong, contentDescription = null)
                                }
                            },
                            label = { Text("Đơn hàng") }
                        )
                        NavigationBarItem(
                            selected = merchantTab == 1,
                            onClick = { merchantTab = 1 },
                            icon = { Icon(Icons.Default.MenuBook, contentDescription = null) },
                            label = { Text("Thực đơn") }
                        )
                        NavigationBarItem(
                            selected = merchantTab == 2,
                            onClick = { merchantTab = 2 },
                            icon = { Icon(Icons.Default.ConfirmationNumber, contentDescription = null) },
                            label = { Text("Khuyến mãi") }
                        )
                        NavigationBarItem(
                            selected = merchantTab == 3,
                            onClick = { merchantTab = 3 },
                            icon = { Icon(Icons.Default.Schedule, contentDescription = null) },
                            label = { Text("Trạng thái") }
                        )
                    }
                }
            ) { padding ->
                Box(modifier = Modifier.padding(padding).fillMaxSize()) {
                    when (merchantTab) {
                        0 -> MerchantOrdersScreen(uiState = uiState, viewModel = viewModel)
                        1 -> MerchantMenuScreen(uiState = uiState, viewModel = viewModel)
                        2 -> MerchantVoucherScreen(uiState = uiState, viewModel = viewModel)
                        else -> MerchantStatusScreen(uiState = uiState, viewModel = viewModel)
                    }
                }
            }
        }
    }
}
