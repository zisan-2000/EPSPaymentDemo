package com.example.epspaymentdemo.model

data class CartItem(
    val product: Product,
    val quantity: Int = 1
) {

    val totalPrice: Long
        get() = product.price.toLong() * quantity
}