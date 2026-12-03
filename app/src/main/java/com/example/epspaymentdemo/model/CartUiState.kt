package com.example.epspaymentdemo.model

data class CartUiState(

    val cartItems: List<CartItem> = emptyList()

) {

    // Total Product Quantity
    val cartCount: Int
        get() = cartItems.sumOf {
            it.quantity
        }


    // Total Cart Price
    val subtotal: Long
        get() = cartItems.sumOf {
            it.totalPrice
        }


    // Check Empty Cart
    val isEmpty: Boolean
        get() = cartItems.isEmpty()
}