package com.example.epspaymentdemo.viewmodel

import androidx.lifecycle.ViewModel

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

import com.example.epspaymentdemo.model.Product
import com.example.epspaymentdemo.model.CartItem
import com.example.epspaymentdemo.model.CartUiState


class CartViewModel : ViewModel() {

    // ========================================
    // PRIVATE MUTABLE STATE
    // ========================================

    private val _uiState = MutableStateFlow(
        CartUiState()
    )


    // ========================================
    // PUBLIC READ-ONLY STATE
    // ========================================

    val uiState: StateFlow<CartUiState> =
        _uiState.asStateFlow()


    // ========================================
    // ADD TO CART
    // ========================================

    fun addToCart(
        product: Product,
        quantity: Int = 1
    ) {

        if (quantity <= 0) return

        _uiState.update { currentState ->

            val existingItem =
                currentState.cartItems.find {

                    it.product.id == product.id
                }

            val updatedItems = if (existingItem != null) {

                // Product already exists
                currentState.cartItems.map { item ->

                    if (item.product.id == product.id) {

                        item.copy(

                            quantity = (
                                    item.quantity +
                                            quantity.coerceAtMost(99)
                                    ).coerceIn(1, 99)
                        )

                    } else {

                        item
                    }
                }

            } else {

                // Add new product
                currentState.cartItems + CartItem(

                    product = product,

                    quantity = quantity.coerceIn(1, 99)
                )
            }

            // Return updated state
            currentState.copy(
                cartItems = updatedItems
            )
        }
    }


    // ========================================
    // UPDATE QUANTITY
    // ========================================

    fun updateQuantity(
        productId: Int,
        newQuantity: Int
    ) {

        _uiState.update { currentState ->

            val updatedItems =
                currentState.cartItems.map { item ->

                    if (item.product.id == productId) {

                        item.copy(

                            quantity =
                                newQuantity.coerceIn(1, 99)
                        )

                    } else {

                        item
                    }
                }

            currentState.copy(
                cartItems = updatedItems
            )
        }
    }


    // ========================================
    // REMOVE PRODUCT
    // ========================================

    fun removeFromCart(productId: Int) {

        _uiState.update { currentState ->

            currentState.copy(

                cartItems =
                    currentState.cartItems.filterNot {

                        it.product.id == productId
                    }
            )
        }
    }


    // ========================================
    // CLEAR CART
    // ========================================

    fun clearCart() {

        _uiState.update {

            CartUiState()
        }
    }
}