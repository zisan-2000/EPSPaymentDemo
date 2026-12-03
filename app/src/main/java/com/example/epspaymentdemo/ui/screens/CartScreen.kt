package com.example.epspaymentdemo.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

import com.example.epspaymentdemo.model.Product
import com.example.epspaymentdemo.model.CartItem
import com.example.epspaymentdemo.ui.theme.EPSPaymentDemoTheme

import java.text.NumberFormat
import java.util.Locale


@Composable
fun CartScreen(
    cartItems: List<CartItem>,
    onQuantityChange: (Int, Int) -> Unit,
    onRemove: (Int) -> Unit,
    onContinueShopping: () -> Unit
) {

    // Total Quantity
    val totalQuantity = cartItems.sumOf {
        it.quantity
    }

    // Total Price
    val subtotal = cartItems.sumOf {
        it.totalPrice
    }

    val formatter = remember {
        NumberFormat.getIntegerInstance(Locale.US)
    }

    Surface(
        modifier = Modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background,
        contentColor = MaterialTheme.colorScheme.onBackground
    ) {

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .safeDrawingPadding(),

            contentPadding = PaddingValues(16.dp),

            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {

            // HEADER
            item(key = "header") {

                Column {

                    Text(
                        text = "Shopping Cart",
                        fontSize = 28.sp,
                        fontWeight = FontWeight.Bold
                    )

                    Text(
                        text = "$totalQuantity items in your cart",
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }


            // EMPTY CART
            if (cartItems.isEmpty()) {

                item(key = "empty") {

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 64.dp),

                        horizontalAlignment =
                            Alignment.CenterHorizontally
                    ) {

                        Text("🛒", fontSize = 64.sp)

                        Spacer(Modifier.height(16.dp))

                        Text(
                            text = "Your cart is empty",
                            fontSize = 22.sp,
                            fontWeight = FontWeight.Bold
                        )

                        Spacer(Modifier.height(8.dp))

                        Text("Add some products to get started.")

                        Spacer(Modifier.height(24.dp))

                        Button(
                            onClick = onContinueShopping
                        ) {
                            Text("Continue Shopping")
                        }
                    }
                }
            }


            // CART PRODUCT LIST
            items(
                items = cartItems,
                key = { it.product.id }
            ) { cartItem ->

                Card(
                    modifier = Modifier.fillMaxWidth(),

                    shape = RoundedCornerShape(16.dp),

                    colors = CardDefaults.cardColors(
                        containerColor =
                            MaterialTheme.colorScheme.surface,

                        contentColor =
                            MaterialTheme.colorScheme.onSurface
                    )
                ) {

                    Column(
                        modifier = Modifier.padding(14.dp)
                    ) {

                        Row(
                            verticalAlignment =
                                Alignment.CenterVertically
                        ) {

                            // Product Image
                            Surface(
                                modifier = Modifier.size(72.dp),

                                shape = RoundedCornerShape(12.dp),

                                color = MaterialTheme
                                    .colorScheme.primaryContainer
                            ) {

                                Box(
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = cartItem.product.symbol,
                                        fontSize = 36.sp
                                    )
                                }
                            }

                            Spacer(Modifier.width(12.dp))

                            // Product Information
                            Column(
                                modifier = Modifier.weight(1f)
                            ) {

                                Text(
                                    text = cartItem.product.name,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 16.sp
                                )

                                Text(
                                    text = "৳${formatter.format(cartItem.product.price)} / item",

                                    color = MaterialTheme
                                        .colorScheme.onSurfaceVariant
                                )
                            }

                            // Remove Product
                            TextButton(
                                onClick = {
                                    onRemove(cartItem.product.id)
                                }
                            ) {

                                Text(
                                    text = "Remove",
                                    color = MaterialTheme
                                        .colorScheme.error
                                )
                            }
                        }

                        Spacer(Modifier.height(16.dp))

                        HorizontalDivider()

                        Spacer(Modifier.height(12.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),

                            verticalAlignment =
                                Alignment.CenterVertically
                        ) {

                            // Item Total Price
                            Text(
                                text = "৳${formatter.format(cartItem.totalPrice)}",

                                fontSize = 18.sp,
                                fontWeight = FontWeight.Bold,

                                color = MaterialTheme.colorScheme.primary,

                                modifier = Modifier.weight(1f)
                            )

                            // Decrease Quantity
                            OutlinedButton(
                                onClick = {

                                    onQuantityChange(
                                        cartItem.product.id,
                                        cartItem.quantity - 1
                                    )
                                },

                                enabled = cartItem.quantity > 1,

                                contentPadding = PaddingValues(0.dp),

                                modifier = Modifier.size(40.dp)
                            ) {
                                Text("-")
                            }

                            Text(
                                text = cartItem.quantity.toString(),

                                modifier = Modifier.padding(
                                    horizontal = 12.dp
                                ),

                                fontSize = 18.sp,

                                fontWeight = FontWeight.Bold
                            )

                            // Increase Quantity
                            OutlinedButton(
                                onClick = {

                                    onQuantityChange(
                                        cartItem.product.id,
                                        cartItem.quantity + 1
                                    )
                                },

                                enabled = cartItem.quantity < 99,

                                contentPadding = PaddingValues(0.dp),

                                modifier = Modifier.size(40.dp)
                            ) {
                                Text("+")
                            }
                        }
                    }
                }
            }


            // ORDER SUMMARY
            if (cartItems.isNotEmpty()) {

                item(key = "summary") {

                    Card(
                        modifier = Modifier.fillMaxWidth(),

                        shape = RoundedCornerShape(16.dp),

                        colors = CardDefaults.cardColors(
                            containerColor =
                                MaterialTheme.colorScheme.surface,

                            contentColor =
                                MaterialTheme.colorScheme.onSurface
                        )
                    ) {

                        Column(
                            modifier = Modifier.padding(20.dp)
                        ) {

                            Text(
                                text = "Order Summary",
                                fontSize = 20.sp,
                                fontWeight = FontWeight.Bold
                            )

                            Spacer(Modifier.height(16.dp))

                            Row(
                                modifier = Modifier.fillMaxWidth(),

                                horizontalArrangement =
                                    Arrangement.SpaceBetween
                            ) {

                                Text("Total Items")

                                Text(totalQuantity.toString())
                            }

                            Spacer(Modifier.height(16.dp))

                            HorizontalDivider()

                            Spacer(Modifier.height(16.dp))

                            Row(
                                modifier = Modifier.fillMaxWidth(),

                                horizontalArrangement =
                                    Arrangement.SpaceBetween
                            ) {

                                Text(
                                    text = "Subtotal",
                                    fontSize = 18.sp,
                                    fontWeight = FontWeight.Bold
                                )

                                Text(
                                    text = "৳${formatter.format(subtotal)}",

                                    fontSize = 22.sp,

                                    fontWeight = FontWeight.Bold,

                                    color = MaterialTheme.colorScheme.primary
                                )
                            }

                            Spacer(Modifier.height(24.dp))

                            Button(
                                onClick = {},
                                enabled = false,

                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(56.dp)
                            ) {
                                Text("Proceed to Checkout")
                            }

                            Text(
                                text = "Checkout integration coming later.",
                                modifier = Modifier.padding(top = 8.dp),
                                fontSize = 12.sp,
                                color = MaterialTheme
                                    .colorScheme.onSurfaceVariant
                            )

                            TextButton(
                                onClick = onContinueShopping,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text("Continue Shopping")
                            }
                        }
                    }
                }
            }
        }
    }
}


// PREVIEW
@Preview(
    showBackground = true,
    showSystemUi = true
)
@Composable
fun CartScreenPreview() {

    EPSPaymentDemoTheme {

        val sampleItems = remember {
            mutableStateListOf(
                CartItem(
                    product = Product(
                        1,
                        "Wireless Headphone",
                        1500,
                        "🎧",
                        "Electronics"
                    ),
                    quantity = 2
                ),

                CartItem(
                    product = Product(
                        2,
                        "Smart Watch",
                        2500,
                        "⌚",
                        "Electronics"
                    ),
                    quantity = 1
                )
            )
        }

        CartScreen(
            cartItems = sampleItems,

            onQuantityChange = { id, quantity ->
                val index = sampleItems.indexOfFirst {
                    it.product.id == id
                }

                if (index != -1) {
                    sampleItems[index] = sampleItems[index].copy(
                        quantity = quantity.coerceIn(1, 99)
                    )
                }
            },

            onRemove = { id ->
                sampleItems.removeAll {
                    it.product.id == id
                }
            },

            onContinueShopping = {}
        )
    }
}