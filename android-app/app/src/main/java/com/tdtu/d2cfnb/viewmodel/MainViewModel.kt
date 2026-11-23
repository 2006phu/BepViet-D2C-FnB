package com.tdtu.d2cfnb.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.google.gson.Gson
import com.tdtu.d2cfnb.data.model.*
import com.tdtu.d2cfnb.data.remote.*
import com.tdtu.d2cfnb.util.Formatters
import com.tdtu.d2cfnb.util.NotificationHelper
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch

data class AppUiState(
    val serverUrl: String = "http://10.0.2.2:3000",
    val isConnected: Boolean = false,
    val isLoading: Boolean = false,
    val role: UserRole = UserRole.NONE,
    val bannerMessage: String? = null,
    val errorMessage: String? = null,
    val newOrderBellAlert: OrderDto? = null,

    // Store & Menu & Vouchers
    val storeInfo: StoreResponse? = null,
    val menu: MenuResponse? = null,
    val vouchers: List<VoucherDto> = emptyList(),

    // Customer Cart & Checkout
    val cart: List<CartItem> = emptyList(),
    val customerName: String = "Lê Phú",
    val customerPhone: String = "0901234567",
    val deliveryAddress: String = "ĐH Tôn Đức Thắng, 19 Nguyễn Hữu Thọ, Quận 7",
    val shippingPartner: String = "AHAMOVE",
    val shippingQuote: ShippingQuoteResponse? = null,
    val voucherCodeInput: String = "",
    val appliedVoucher: VoucherDto? = null,
    val appliedVoucherDiscount: Int = 0,
    val voucherFeedback: String? = null,
    val voucherError: String? = null,
    val paymentMethod: String = "COD",
    val deliveryNote: String = "Gọi trước khi tới cổng",

    // Orders & Tracking
    val orders: List<OrderDto> = emptyList(),
    val activeCustomerOrderId: String? = null,
    val reorderWarnings: List<String> = emptyList()
) {
    val activeCustomerOrder: OrderDto?
        get() = orders.find { it.id == activeCustomerOrderId }
            ?: orders.firstOrNull { it.orderStatus != "DELIVERED" && it.orderStatus != "REJECTED" }
            ?: orders.firstOrNull()

    val cartPricing: CartPricingBreakdown
        get() = CartManager.calculatePricing(
            cart = cart,
            rawVoucherDiscount = appliedVoucherDiscount,
            shippingFee = shippingQuote?.shippingFee ?: 0
        )

    val cartItemCount: Int
        get() = cart.sumOf { it.quantity }
}

class MainViewModel(application: Application) : AndroidViewModel(application) {
    private val _uiState = MutableStateFlow(AppUiState())
    val uiState: StateFlow<AppUiState> = _uiState.asStateFlow()

    private val notificationHelper = NotificationHelper(application.applicationContext)
    private val socketManager = SocketManager()
    private val gson = Gson()
    private var api: ApiService = ApiClientFactory.create(_uiState.value.serverUrl)

    init {
        listenRealtime()
        connectAndRefresh(_uiState.value.serverUrl)
    }

    private fun listenRealtime() {
        viewModelScope.launch {
            socketManager.events.collect { event ->
                when (event) {
                    is RealtimeEvent.NewOrder -> {
                        upsertOrder(event.order)
                        _uiState.update { it.copy(newOrderBellAlert = event.order) }
                        notificationHelper.showMerchantNewOrder(
                            orderCode = event.order.orderCode,
                            customerName = event.order.customerName,
                            totalText = Formatters.vnd(event.order.totalAmount)
                        )
                    }
                    is RealtimeEvent.OrderUpdated -> {
                        upsertOrder(event.order)
                        val msg = when (event.order.orderStatus) {
                            "CONFIRMED" -> "Quán đang chuẩn bị món (${event.order.orderCode})"
                            "REJECTED" -> "Đơn ${event.order.orderCode} bị từ chối: ${event.order.rejectionReason ?: ""}" +
                                if (event.order.paymentStatus == "REFUNDED") " • Đã hoàn tiền!" else ""
                            else -> "Cập nhật đơn ${event.order.orderCode}: ${Formatters.orderStatusLabel(event.order.orderStatus)}"
                        }
                        notificationHelper.showCustomerUpdate(
                            title = "Thông báo từ Quán",
                            body = msg,
                            notificationId = event.order.orderCode.hashCode()
                        )
                        _uiState.update { it.copy(bannerMessage = msg) }
                    }
                    is RealtimeEvent.DriverAssigned -> {
                        upsertOrder(event.order)
                        val body = "Tài xế ${event.order.driverName} (${event.order.driverPlate}) • SĐT: ${event.order.driverPhone}"
                        notificationHelper.showCustomerUpdate(
                            title = "🛵 Đã có tài xế ${event.order.shippingPartner}!",
                            body = body,
                            notificationId = event.order.id.hashCode()
                        )
                        _uiState.update { it.copy(bannerMessage = "Đã đồng bộ tài xế: $body") }
                    }
                    is RealtimeEvent.ShippingProgress -> {
                        upsertOrder(event.order)
                        val stageTitle = Formatters.orderStatusLabel(event.order.orderStatus)
                        notificationHelper.showCustomerUpdate(
                            title = "📍 Tiến độ đơn ${event.order.orderCode}",
                            body = stageTitle,
                            notificationId = (event.order.id + event.order.orderStatus).hashCode()
                        )
                    }
                    is RealtimeEvent.StoreUpdated -> refreshStore()
                    is RealtimeEvent.MenuUpdated -> refreshMenu()
                }
            }
        }
    }

    private fun upsertOrder(order: OrderDto) {
        _uiState.update { state ->
            val exists = state.orders.any { it.id == order.id }
            val nextOrders = if (exists) {
                state.orders.map { if (it.id == order.id) order else it }
            } else {
                listOf(order) + state.orders
            }
            state.copy(orders = nextOrders)
        }
    }

    fun connectAndRefresh(url: String) {
        val clean = url.trim().trimEnd('/')
        api = ApiClientFactory.create(clean)
        _uiState.update { it.copy(serverUrl = clean, errorMessage = null) }
        socketManager.connect(clean)
        refreshAll()
    }

    fun setRole(role: UserRole) {
        _uiState.update { it.copy(role = role, bannerMessage = null, errorMessage = null) }
        refreshAll()
        if (role == UserRole.CUSTOMER && _uiState.value.shippingQuote == null) {
            fetchShippingQuote()
        }
    }

    fun clearBanner() = _uiState.update { it.copy(bannerMessage = null, errorMessage = null) }
    fun dismissBellAlert() = _uiState.update { it.copy(newOrderBellAlert = null) }
    fun clearReorderWarnings() = _uiState.update { it.copy(reorderWarnings = emptyList()) }

    fun refreshAll() {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true) }
            try {
                val store = api.getStore()
                val menu = api.getMenu()
                val vouchers = api.getVouchers().vouchers
                val orders = api.getOrders().orders
                _uiState.update {
                    it.copy(
                        isConnected = true,
                        isLoading = false,
                        storeInfo = store,
                        menu = menu,
                        vouchers = vouchers,
                        orders = orders,
                        errorMessage = null
                    )
                }
                if (_uiState.value.shippingQuote == null) {
                    fetchShippingQuote()
                }
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        isConnected = false,
                        isLoading = false,
                        errorMessage = "Không thể kết nối máy chủ (${_uiState.value.serverUrl}): ${e.localizedMessage ?: "Lỗi mạng"}"
                    )
                }
            }
        }
    }

    private fun refreshStore() {
        viewModelScope.launch {
            runCatching { api.getStore() }.onSuccess { s -> _uiState.update { it.copy(storeInfo = s) } }
        }
    }

    private fun refreshMenu() {
        viewModelScope.launch {
            runCatching { api.getMenu() }.onSuccess { m -> _uiState.update { it.copy(menu = m) } }
        }
    }

    // --- CUSTOMER CART & CHECKOUT ---
    fun addToCart(
        dish: DishDto,
        selectedOptions: List<CartOptionSelection>,
        specialNote: String,
        quantity: Int
    ) {
        _uiState.update { state ->
            val updatedCart = CartManager.addOrIncrement(
                currentCart = state.cart,
                dishId = dish.id,
                dishName = dish.name,
                basePrice = dish.basePrice,
                selectedOptions = selectedOptions,
                specialNote = specialNote,
                quantity = quantity
            )
            state.copy(
                cart = updatedCart,
                bannerMessage = "Đã thêm \"${dish.name}\" vào giỏ hàng"
            )
        }
        revalidateAppliedVoucherIfPresent()
    }

    fun updateCartItemQty(cartItemKey: String, delta: Int) {
        _uiState.update { state ->
            state.copy(cart = CartManager.updateQuantity(state.cart, cartItemKey, delta))
        }
        revalidateAppliedVoucherIfPresent()
    }

    fun clearCart() {
        _uiState.update {
            it.copy(
                cart = emptyList(),
                appliedVoucher = null,
                appliedVoucherDiscount = 0,
                voucherCodeInput = "",
                voucherFeedback = null,
                voucherError = null
            )
        }
    }

    fun updateCustomerInfo(name: String, phone: String, address: String, deliveryNote: String) {
        _uiState.update {
            it.copy(
                customerName = name,
                customerPhone = phone,
                deliveryAddress = address,
                deliveryNote = deliveryNote
            )
        }
    }

    fun selectShippingPartner(partner: String) {
        _uiState.update { it.copy(shippingPartner = partner) }
        fetchShippingQuote()
    }

    fun selectPaymentMethod(method: String) {
        _uiState.update { it.copy(paymentMethod = method) }
    }

    fun fetchShippingQuote() {
        val addr = _uiState.value.deliveryAddress.trim()
        if (addr.isEmpty()) return
        val partner = _uiState.value.shippingPartner
        viewModelScope.launch {
            runCatching {
                api.quoteShipping(ShippingQuoteRequest(deliveryAddress = addr, partner = partner))
            }.onSuccess { quote ->
                _uiState.update { it.copy(shippingQuote = quote, errorMessage = null) }
            }.onFailure { e ->
                _uiState.update { it.copy(errorMessage = "Lỗi báo giá vận chuyển: ${e.message}") }
            }
        }
    }

    fun updateVoucherInput(code: String) {
        _uiState.update { it.copy(voucherCodeInput = code, voucherError = null) }
    }

    fun applyVoucher(codeOverride: String? = null) {
        val code = (codeOverride ?: _uiState.value.voucherCodeInput).trim()
        val foodTotal = _uiState.value.cartPricing.foodTotal
        if (code.isEmpty()) {
            _uiState.update {
                it.copy(appliedVoucher = null, appliedVoucherDiscount = 0, voucherFeedback = null, voucherError = "Vui lòng nhập mã giảm giá")
            }
            return
        }
        viewModelScope.launch {
            try {
                val res = api.validateVoucher(ValidateVoucherRequest(code = code, foodTotal = foodTotal))
                if (res.isSuccessful && res.body()?.valid == true) {
                    val body = res.body()!!
                    _uiState.update {
                        it.copy(
                            voucherCodeInput = body.voucher?.code ?: code.uppercase(),
                            appliedVoucher = body.voucher,
                            appliedVoucherDiscount = body.discountAmount ?: 0,
                            voucherFeedback = "Áp dụng thành công: giảm ${Formatters.vnd(body.discountAmount ?: 0)}đ (chỉ áp dụng tiền món)",
                            voucherError = null
                        )
                    }
                } else {
                    val errBody = res.errorBody()?.string()
                    val parsed = runCatching { gson.fromJson(errBody, VoucherValidateResponse::class.java) }.getOrNull()
                    _uiState.update {
                        it.copy(
                            appliedVoucher = null,
                            appliedVoucherDiscount = 0,
                            voucherFeedback = null,
                            voucherError = parsed?.message ?: "Mã giảm giá không hợp lệ"
                        )
                    }
                }
            } catch (e: Exception) {
                _uiState.update { it.copy(voucherError = "Lỗi kiểm tra mã: ${e.message}") }
            }
        }
    }

    fun removeVoucher() {
        _uiState.update {
            it.copy(
                voucherCodeInput = "",
                appliedVoucher = null,
                appliedVoucherDiscount = 0,
                voucherFeedback = null,
                voucherError = null
            )
        }
    }

    private fun revalidateAppliedVoucherIfPresent() {
        val applied = _uiState.value.appliedVoucher ?: return
        if (_uiState.value.cart.isEmpty()) {
            removeVoucher()
            return
        }
        applyVoucher(applied.code)
    }

    fun placeOrder(onSuccess: (OrderDto) -> Unit) {
        val state = _uiState.value
        if (state.cart.isEmpty()) {
            _uiState.update { it.copy(errorMessage = "Giỏ hàng đang trống.") }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            try {
                val req = CreateOrderRequest(
                    customerName = state.customerName,
                    customerPhone = state.customerPhone,
                    deliveryAddress = state.deliveryAddress,
                    shippingPartner = state.shippingPartner,
                    paymentMethod = state.paymentMethod,
                    voucherCode = state.appliedVoucher?.code,
                    deliveryNote = state.deliveryNote,
                    items = state.cart.map { item ->
                        CreateOrderItemRequest(
                            dishId = item.dishId,
                            quantity = item.quantity,
                            selectedOptionIds = item.selectedOptions.map { it.optionId },
                            specialNote = item.specialNote
                        )
                    }
                )
                val res = api.createOrder(req)
                if (res.isSuccessful && res.body() != null) {
                    val order = res.body()!!.order
                    upsertOrder(order)
                    clearCart()
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            activeCustomerOrderId = order.id,
                            bannerMessage = "Đặt đơn ${order.orderCode} thành công!"
                        )
                    }
                    refreshAll()
                    onSuccess(order)
                } else {
                    val errText = res.errorBody()?.string()
                    val msg = runCatching {
                        gson.fromJson(errText, Map::class.java)["message"]?.toString()
                    }.getOrNull() ?: "Không thể tạo đơn hàng"
                    _uiState.update { it.copy(isLoading = false, errorMessage = msg) }
                }
            } catch (e: Exception) {
                _uiState.update { it.copy(isLoading = false, errorMessage = "Lỗi đặt đơn: ${e.message}") }
            }
        }
    }

    fun selectActiveOrder(orderId: String) {
        _uiState.update { it.copy(activeCustomerOrderId = orderId) }
    }

    fun submitReview(orderId: String, rating: Int, comment: String) {
        viewModelScope.launch {
            runCatching {
                api.submitReview(orderId, SubmitReviewRequest(rating = rating, comment = comment))
            }.onSuccess { res ->
                upsertOrder(res.order)
                _uiState.update { it.copy(bannerMessage = "Cảm ơn bạn đã đánh giá ${rating}★!") }
            }.onFailure { e ->
                _uiState.update { it.copy(errorMessage = "Không thể gửi đánh giá: ${e.message}") }
            }
        }
    }

    fun reorderFromHistory(orderId: String, onReady: () -> Unit) {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true) }
            try {
                val payload = api.reorder(orderId)
                var nextCart = emptyList<CartItem>()
                for (item in payload.availableItems) {
                    nextCart = CartManager.addOrIncrement(
                        currentCart = nextCart,
                        dishId = item.dishId,
                        dishName = item.dishName,
                        basePrice = item.basePrice,
                        selectedOptions = item.selectedOptions.map {
                            CartOptionSelection(it.optionId, it.groupName, it.name, it.extraPrice)
                        },
                        specialNote = item.specialNote,
                        quantity = item.quantity
                    )
                }
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        cart = nextCart,
                        deliveryAddress = payload.deliveryAddress,
                        shippingPartner = payload.shippingPartner,
                        deliveryNote = payload.deliveryNote,
                        appliedVoucher = null,
                        appliedVoucherDiscount = 0,
                        voucherCodeInput = "",
                        reorderWarnings = payload.unavailableWarnings,
                        bannerMessage = "Đã khôi phục ${nextCart.size} dòng món từ đơn ${payload.sourceOrderCode}"
                    )
                }
                fetchShippingQuote()
                onReady()
            } catch (e: Exception) {
                _uiState.update { it.copy(isLoading = false, errorMessage = "Lỗi đặt lại đơn: ${e.message}") }
            }
        }
    }

    // --- MERCHANT ACTIONS ---
    fun confirmOrder(orderId: String) {
        viewModelScope.launch {
            runCatching { api.confirmOrder(orderId) }
                .onSuccess { res ->
                    upsertOrder(res.order)
                    _uiState.update { it.copy(newOrderBellAlert = null, bannerMessage = "Đã xác nhận đơn ${res.order.orderCode}") }
                }
                .onFailure { e -> _uiState.update { it.copy(errorMessage = e.message) } }
        }
    }

    fun rejectOrder(orderId: String, reason: String) {
        viewModelScope.launch {
            runCatching { api.rejectOrder(orderId, RejectOrderRequest(reason)) }
                .onSuccess { res ->
                    upsertOrder(res.order)
                    val extra = if (res.order.paymentStatus == "REFUNDED") " + Đã hoàn tiền!" else ""
                    _uiState.update { it.copy(newOrderBellAlert = null, bannerMessage = "Đã từ chối đơn ${res.order.orderCode}$extra") }
                }
                .onFailure { e -> _uiState.update { it.copy(errorMessage = e.message) } }
        }
    }

    fun callShipper(orderId: String, partner: String?) {
        viewModelScope.launch {
            runCatching { api.callShipper(orderId, CallShipperRequest(partner)) }
                .onSuccess {
                    refreshAll()
                    _uiState.update { it.copy(bannerMessage = "Đã điều phối Shipper thành công!") }
                }
                .onFailure { e -> _uiState.update { it.copy(errorMessage = e.message) } }
        }
    }

    fun advanceShippingStage(orderId: String) {
        viewModelScope.launch {
            runCatching { api.advanceShipping(orderId, AdvanceShippingRequest()) }
                .onSuccess { res ->
                    upsertOrder(res.order)
                    _uiState.update {
                        it.copy(bannerMessage = "Tài xế cập nhật: ${Formatters.orderStatusLabel(res.order.orderStatus)}")
                    }
                }
                .onFailure { e -> _uiState.update { it.copy(errorMessage = e.message) } }
        }
    }

    fun toggleSimulateDelay(orderId: String, simulate: Boolean) {
        viewModelScope.launch {
            runCatching { api.simulateDelay(orderId, SimulateDelayRequest(simulate)) }
                .onSuccess { res -> upsertOrder(res.order) }
        }
    }

    fun createCategory(name: String) {
        viewModelScope.launch {
            runCatching { api.createCategory(CreateCategoryRequest(name)) }
                .onSuccess { menu -> _uiState.update { it.copy(menu = menu, bannerMessage = "Đã thêm nhóm \"$name\"") } }
                .onFailure { e -> _uiState.update { it.copy(errorMessage = e.message) } }
        }
    }

    fun createDish(name: String, categoryId: String, price: Int, description: String) {
        viewModelScope.launch {
            val defaultSizeGroup = CreateOptionGroupRequest(
                name = "Kích cỡ phần ăn",
                type = "SINGLE_REQUIRED",
                items = listOf(
                    CreateOptionItemRequest("Tô thường", 0),
                    CreateOptionItemRequest("Tô lớn", 10000)
                )
            )
            val defaultToppingGroup = CreateOptionGroupRequest(
                name = "Thêm món ăn kèm",
                type = "MULTI_OPTIONAL",
                items = listOf(
                    CreateOptionItemRequest("Thêm chả", 15000),
                    CreateOptionItemRequest("Thêm giò", 20000)
                )
            )
            runCatching {
                api.createDish(
                    CreateDishRequest(
                        name = name,
                        categoryId = categoryId,
                        basePrice = price,
                        description = description,
                        optionGroups = listOf(defaultSizeGroup, defaultToppingGroup)
                    )
                )
            }.onSuccess {
                refreshMenu()
                _uiState.update { it.copy(bannerMessage = "Đã thêm món \"$name\"") }
            }.onFailure { e ->
                _uiState.update { it.copy(errorMessage = e.message) }
            }
        }
    }

    fun toggleDishAvailability(dish: DishDto) {
        viewModelScope.launch {
            runCatching { api.updateDish(dish.id, UpdateDishRequest(isAvailable = !dish.isAvailable)) }
                .onSuccess { menu -> _uiState.update { it.copy(menu = menu) } }
        }
    }

    fun addOptionGroupToDish(dishId: String, groupName: String, type: String, optionName: String, extraPrice: Int) {
        viewModelScope.launch {
            runCatching {
                api.addOptionGroup(
                    dishId,
                    CreateOptionGroupRequest(
                        name = groupName,
                        type = type,
                        items = listOf(CreateOptionItemRequest(optionName, extraPrice))
                    )
                )
            }.onSuccess { menu ->
                _uiState.update { it.copy(menu = menu, bannerMessage = "Đã cập nhật tùy chọn món") }
            }.onFailure { e ->
                _uiState.update { it.copy(errorMessage = e.message) }
            }
        }
    }

    fun createVoucher(
        code: String,
        title: String,
        discountType: String,
        discountValue: Int,
        minOrderAmount: Int,
        maxUses: Int
    ) {
        viewModelScope.launch {
            runCatching {
                api.createVoucher(
                    CreateVoucherRequest(
                        code = code,
                        title = title,
                        discountType = discountType,
                        discountValue = discountValue,
                        maxDiscountCap = if (discountType == "PERCENT") 40000 else null,
                        minOrderAmount = minOrderAmount,
                        expiresAt = "2027-12-31T23:59:59+07:00",
                        maxUses = maxUses
                    )
                )
            }.onSuccess {
                refreshAll()
                _uiState.update { it.copy(bannerMessage = "Đã tạo mã giảm giá ${code.uppercase()}") }
            }.onFailure { e ->
                _uiState.update { it.copy(errorMessage = e.message) }
            }
        }
    }

    fun toggleVoucherActive(voucher: VoucherDto) {
        viewModelScope.launch {
            runCatching { api.updateVoucher(voucher.id, UpdateVoucherRequest(!voucher.isActive)) }
                .onSuccess { refreshAll() }
        }
    }

    fun updateStoreStatus(status: String, durationKey: String? = null) {
        viewModelScope.launch {
            runCatching { api.updateStoreStatus(StoreStatusUpdateRequest(status, durationKey)) }
                .onSuccess { store ->
                    _uiState.update {
                        it.copy(storeInfo = store, bannerMessage = "Trạng thái quán: ${store.availability.displayLabel}")
                    }
                }
                .onFailure { e -> _uiState.update { it.copy(errorMessage = e.message) } }
        }
    }

    fun updateRegularSchedules(schedules: List<RegularScheduleDto>) {
        viewModelScope.launch {
            runCatching { api.updateRegularSchedules(RegularScheduleUpdateRequest(schedules)) }
                .onSuccess { store ->
                    _uiState.update { it.copy(storeInfo = store, bannerMessage = "Đã lưu lịch hoạt động thường ngày") }
                }
        }
    }

    fun addCustomSchedule(date: String, isOpen: Boolean, openTime: String?, closeTime: String?, note: String) {
        viewModelScope.launch {
            runCatching {
                api.addCustomSchedule(CustomScheduleCreateRequest(date, isOpen, openTime, closeTime, note))
            }.onSuccess { store ->
                _uiState.update { it.copy(storeInfo = store, bannerMessage = "Đã thêm lịch tùy chỉnh ($date)") }
            }.onFailure { e ->
                _uiState.update { it.copy(errorMessage = e.message) }
            }
        }
    }

    fun deleteCustomSchedule(id: String) {
        viewModelScope.launch {
            runCatching { api.deleteCustomSchedule(id) }
                .onSuccess { store -> _uiState.update { it.copy(storeInfo = store) } }
        }
    }

    override fun onCleared() {
        super.onCleared()
        socketManager.disconnect()
    }
}
