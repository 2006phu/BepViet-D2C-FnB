package com.tdtu.d2cfnb.data.model

import kotlin.math.max
import kotlin.math.min

enum class UserRole {
    NONE, CUSTOMER, MERCHANT
}

data class StoreDto(
    val id: Int,
    val name: String,
    val address: String,
    val lat: Double,
    val lng: Double,
    val phone: String,
    val manualStatus: String,
    val busyUntil: String?,
    val busyLabel: String?
)

data class StoreAvailabilityDto(
    val isAcceptingOrders: Boolean,
    val status: String,
    val manualStatus: String,
    val displayLabel: String,
    val reopenAt: String?
)

data class RegularScheduleDto(
    val dayOfWeek: Int,
    val isOpen: Boolean,
    val openTime: String,
    val closeTime: String
)

data class CustomScheduleDto(
    val id: String,
    val date: String,
    val isOpen: Boolean,
    val openTime: String?,
    val closeTime: String?,
    val note: String
)

data class StoreResponse(
    val store: StoreDto,
    val availability: StoreAvailabilityDto,
    val regularSchedules: List<RegularScheduleDto>,
    val customSchedules: List<CustomScheduleDto>
)

data class CategoryDto(
    val id: String,
    val name: String,
    val sortOrder: Int
)

data class OptionItemDto(
    val id: String,
    val groupId: String,
    val name: String,
    val extraPrice: Int,
    val isAvailable: Boolean
)

data class OptionGroupDto(
    val id: String,
    val dishId: String,
    val name: String,
    val type: String, // SINGLE_REQUIRED | MULTI_OPTIONAL
    val sortOrder: Int,
    val items: List<OptionItemDto>
)

data class DishDto(
    val id: String,
    val categoryId: String,
    val name: String,
    val description: String,
    val basePrice: Int,
    val imageUrl: String,
    val isAvailable: Boolean,
    val optionGroups: List<OptionGroupDto>
)

data class MenuResponse(
    val categories: List<CategoryDto>,
    val dishes: List<DishDto>
)

data class VoucherDto(
    val id: String,
    val code: String,
    val title: String,
    val discountType: String, // PERCENT | FIXED
    val discountValue: Int,
    val maxDiscountCap: Int?,
    val minOrderAmount: Int,
    val expiresAt: String,
    val maxUses: Int,
    val usedCount: Int,
    val isActive: Boolean
)

data class VouchersResponse(
    val vouchers: List<VoucherDto>
)

data class VoucherValidateResponse(
    val valid: Boolean,
    val voucher: VoucherDto?,
    val discountAmount: Int?,
    val errorCode: String?,
    val message: String?
)

data class ShippingQuoteResponse(
    val partner: String,
    val partnerDisplayName: String,
    val deliveryAddress: String,
    val deliveryLat: Double,
    val deliveryLng: Double,
    val distanceKm: Double,
    val shippingFee: Int,
    val etaMinutes: Int,
    val pricingRule: String
)

data class SelectedOrderOptionDto(
    val optionId: String,
    val groupId: String,
    val groupName: String,
    val groupType: String,
    val name: String,
    val extraPrice: Int
)

data class OrderItemDto(
    val id: String,
    val dishId: String,
    val dishName: String,
    val basePrice: Int,
    val quantity: Int,
    val selectedOptions: List<SelectedOrderOptionDto>,
    val addonsUnitPrice: Int,
    val specialNote: String,
    val lineTotal: Int
)

data class OrderStatusLogDto(
    val id: String,
    val status: String,
    val message: String,
    val createdAt: String
)

data class ReviewDto(
    val id: String,
    val rating: Int,
    val comment: String,
    val createdAt: String
)

data class OrderDto(
    val id: String,
    val orderCode: String,
    val customerName: String,
    val customerPhone: String,
    val deliveryAddress: String,
    val deliveryLat: Double,
    val deliveryLng: Double,
    val distanceKm: Double,
    val shippingPartner: String,
    val dishSubtotal: Int,
    val addonSubtotal: Int,
    val voucherCode: String?,
    val voucherDiscount: Int,
    val shippingFee: Int,
    val totalAmount: Int,
    val paymentMethod: String,
    val paymentStatus: String,
    val codAmount: Int,
    val deliveryNote: String,
    val orderStatus: String,
    val rejectionReason: String?,
    val refundNote: String?,
    val driverName: String?,
    val driverPhone: String?,
    val driverPlate: String?,
    val partnerTrackingCode: String?,
    val simulateDelay: Boolean,
    val isDelayedRisk: Boolean,
    val dispatchedAt: String?,
    val statusUpdatedAt: String,
    val createdAt: String,
    val items: List<OrderItemDto>,
    val statusLogs: List<OrderStatusLogDto>,
    val review: ReviewDto?
)

data class OrdersResponse(val orders: List<OrderDto>)
data class OrderResponse(val order: OrderDto)

data class ReorderAvailableItemDto(
    val dishId: String,
    val dishName: String,
    val basePrice: Int,
    val quantity: Int,
    val selectedOptions: List<SelectedOrderOptionDto>,
    val selectedOptionIds: List<String>,
    val addonsUnitPrice: Int,
    val specialNote: String
)

data class ReorderResponse(
    val sourceOrderCode: String,
    val deliveryAddress: String,
    val shippingPartner: String,
    val deliveryNote: String,
    val availableItems: List<ReorderAvailableItemDto>,
    val unavailableWarnings: List<String>
)

// Request Bodies
data class StoreStatusUpdateRequest(val status: String, val durationKey: String? = null)
data class RegularScheduleUpdateRequest(val schedules: List<RegularScheduleDto>)
data class CustomScheduleCreateRequest(
    val date: String,
    val isOpen: Boolean,
    val openTime: String?,
    val closeTime: String?,
    val note: String
)

data class CreateCategoryRequest(val name: String, val sortOrder: Int = 99)
data class CreateOptionItemRequest(val name: String, val extraPrice: Int)
data class CreateOptionGroupRequest(val name: String, val type: String, val items: List<CreateOptionItemRequest>)
data class CreateDishRequest(
    val name: String,
    val categoryId: String,
    val basePrice: Int,
    val description: String,
    val optionGroups: List<CreateOptionGroupRequest> = emptyList()
)
data class UpdateDishRequest(
    val name: String? = null,
    val basePrice: Int? = null,
    val isAvailable: Boolean? = null
)

data class CreateVoucherRequest(
    val code: String,
    val title: String,
    val discountType: String,
    val discountValue: Int,
    val maxDiscountCap: Int? = null,
    val minOrderAmount: Int,
    val expiresAt: String,
    val maxUses: Int
)
data class UpdateVoucherRequest(val isActive: Boolean)
data class ValidateVoucherRequest(val code: String, val foodTotal: Int)

data class ShippingQuoteRequest(val deliveryAddress: String, val partner: String)

data class CreateOrderItemRequest(
    val dishId: String,
    val quantity: Int,
    val selectedOptionIds: List<String>,
    val specialNote: String
)

data class CreateOrderRequest(
    val customerName: String,
    val customerPhone: String,
    val deliveryAddress: String,
    val shippingPartner: String,
    val paymentMethod: String,
    val voucherCode: String?,
    val deliveryNote: String,
    val items: List<CreateOrderItemRequest>
)

data class RejectOrderRequest(val reason: String)
data class CallShipperRequest(val partner: String? = null)
data class AdvanceShippingRequest(val targetStatus: String? = null)
data class SimulateDelayRequest(val simulateDelay: Boolean)
data class SubmitReviewRequest(val rating: Int, val comment: String)

// Local Cart Models + Pure Pricing Logic
data class CartOptionSelection(
    val optionId: String,
    val groupName: String,
    val name: String,
    val extraPrice: Int
)

data class CartItem(
    val cartItemKey: String,
    val dishId: String,
    val dishName: String,
    val basePrice: Int,
    val selectedOptions: List<CartOptionSelection>,
    val specialNote: String,
    val quantity: Int
) {
    val addonsUnitPrice: Int
        get() = selectedOptions.sumOf { it.extraPrice }

    val unitPrice: Int
        get() = basePrice + addonsUnitPrice

    val lineTotal: Int
        get() = unitPrice * quantity
}

data class CartPricingBreakdown(
    val dishSubtotal: Int,
    val addonSubtotal: Int,
    val foodTotal: Int,
    val voucherDiscount: Int,
    val shippingFee: Int,
    val totalAmount: Int
)

object CartManager {
    fun normalizeNote(note: String): String =
        note.trim().replace(Regex("\\s+"), " ").lowercase()

    fun buildCartItemKey(dishId: String, optionIds: List<String>, specialNote: String): String {
        val sortedIds = optionIds.map { it.trim() }.filter { it.isNotEmpty() }.distinct().sorted()
        return "${dishId.trim()}::${sortedIds.joinToString(",")}::${normalizeNote(specialNote)}"
    }

    fun addOrIncrement(
        currentCart: List<CartItem>,
        dishId: String,
        dishName: String,
        basePrice: Int,
        selectedOptions: List<CartOptionSelection>,
        specialNote: String,
        quantity: Int
    ): List<CartItem> {
        val cleanNote = specialNote.trim()
        val key = buildCartItemKey(dishId, selectedOptions.map { it.optionId }, cleanNote)
        val existingIdx = currentCart.indexOfFirst { it.cartItemKey == key }
        return if (existingIdx >= 0) {
            currentCart.mapIndexed { idx, item ->
                if (idx == existingIdx) item.copy(quantity = item.quantity + max(1, quantity)) else item
            }
        } else {
            currentCart + CartItem(
                cartItemKey = key,
                dishId = dishId,
                dishName = dishName,
                basePrice = basePrice,
                selectedOptions = selectedOptions,
                specialNote = cleanNote,
                quantity = max(1, quantity)
            )
        }
    }

    fun updateQuantity(currentCart: List<CartItem>, cartItemKey: String, delta: Int): List<CartItem> {
        return currentCart.mapNotNull { item ->
            if (item.cartItemKey == cartItemKey) {
                val nextQty = item.quantity + delta
                if (nextQty <= 0) null else item.copy(quantity = nextQty)
            } else {
                item
            }
        }
    }

    /**
     * Formula: (dishSubtotal + addonSubtotal) - voucherDiscount + shippingFee
     * Strictly guarantees voucherDiscount NEVER subtracts from shippingFee.
     */
    fun calculatePricing(
        cart: List<CartItem>,
        rawVoucherDiscount: Int,
        shippingFee: Int
    ): CartPricingBreakdown {
        val dishSubtotal = cart.sumOf { it.basePrice * it.quantity }
        val addonSubtotal = cart.sumOf { it.addonsUnitPrice * it.quantity }
        val foodTotal = dishSubtotal + addonSubtotal
        val appliedDiscount = min(foodTotal, max(0, rawVoucherDiscount))
        val safeShippingFee = max(0, shippingFee)
        val totalAmount = (foodTotal - appliedDiscount) + safeShippingFee
        return CartPricingBreakdown(
            dishSubtotal = dishSubtotal,
            addonSubtotal = addonSubtotal,
            foodTotal = foodTotal,
            voucherDiscount = appliedDiscount,
            shippingFee = safeShippingFee,
            totalAmount = totalAmount
        )
    }
}
