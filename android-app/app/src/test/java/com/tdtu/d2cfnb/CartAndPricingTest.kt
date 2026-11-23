package com.tdtu.d2cfnb

import com.tdtu.d2cfnb.data.model.CartItem
import com.tdtu.d2cfnb.data.model.CartManager
import com.tdtu.d2cfnb.data.model.CartOptionSelection
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test

class CartAndPricingTest {

    @Test
    fun cartSeparatesSameDishWithDifferentNotes() {
        var cart = emptyList<CartItem>()
        val regularSize = listOf(
            CartOptionSelection("opt-regular", "Kích cỡ phần ăn", "Tô thường", 0)
        )

        cart = CartManager.addOrIncrement(cart, "dish-bun-rieu", "Bún Riêu", 45000, regularSize, "không hành", 1)
        cart = CartManager.addOrIncrement(cart, "dish-bun-rieu", "Bún Riêu", 45000, regularSize, "nhiều hành", 1)

        // Must be 2 separate rows, NOT merged into quantity 2
        assertEquals(2, cart.size)
        assertEquals(1, cart[0].quantity)
        assertEquals(1, cart[1].quantity)
        assertNotEquals(cart[0].cartItemKey, cart[1].cartItemKey)

        // Adding another bowl with equivalent trimmed/cased note DOES increment existing row
        cart = CartManager.addOrIncrement(cart, "dish-bun-rieu", "Bún Riêu", 45000, regularSize, "  Không   hành ", 1)
        assertEquals(2, cart.size)
        assertEquals(2, cart[0].quantity)
    }

    @Test
    fun pricingFormulaNeverDeductsVoucherFromShippingFee() {
        var cart = emptyList<CartItem>()
        val sizeAndTopping = listOf(
            CartOptionSelection("opt-large", "Kích cỡ phần ăn", "Tô lớn", 10000),
            CartOptionSelection("opt-cha", "Thêm món ăn kèm", "Thêm chả", 15000)
        )
        cart = CartManager.addOrIncrement(cart, "dish-bun-rieu", "Bún Riêu", 45000, sizeAndTopping, "", 1)

        // Food = 45,000 + 25,000 = 70,000; Voucher = 20,000; Ship = 18,000 -> Total = 68,000
        val normal = CartManager.calculatePricing(cart, rawVoucherDiscount = 20000, shippingFee = 18000)
        assertEquals(45000, normal.dishSubtotal)
        assertEquals(25000, normal.addonSubtotal)
        assertEquals(70000, normal.foodTotal)
        assertEquals(20000, normal.voucherDiscount)
        assertEquals(18000, normal.shippingFee)
        assertEquals(68000, normal.totalAmount)

        // Voucher 100,000 > Food 70,000 -> Voucher capped at 70,000; Shipping 18,000 intact!
        val capped = CartManager.calculatePricing(cart, rawVoucherDiscount = 100000, shippingFee = 18000)
        assertEquals(70000, capped.voucherDiscount)
        assertEquals(18000, capped.totalAmount)
    }
}
