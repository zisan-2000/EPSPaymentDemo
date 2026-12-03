package com.example.epspaymentdemo.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

import com.example.epspaymentdemo.model.Product
import com.example.epspaymentdemo.ui.theme.EPSPaymentDemoTheme

import java.text.NumberFormat
import java.util.Locale


@Composable
fun ProductDetailsScreen(
    product: Product,
    cartCount: Int,
    onBack: () -> Unit,
    onAddToCart: (Int) -> Unit
) {

    // Quantity State
    var quantity by rememberSaveable(product.id) {
        mutableIntStateOf(1)
    }

    // Dynamic Price Calculation
    val totalPrice = product.price.toLong() * quantity

    // Currency Formatting
    val formatter = remember {
        NumberFormat.getIntegerInstance(Locale.US)
    }

    Surface(
        modifier = Modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background,
        contentColor = MaterialTheme.colorScheme.onBackground
    ) {

        Column(
            modifier = Modifier
                .fillMaxSize()
                .safeDrawingPadding()
                .verticalScroll(rememberScrollState())
                .padding(16.dp)
        ) {

            // HEADER
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {

                TextButton(onClick = onBack) {
                    Text("← Back")
                }

                Text(
                    text = "Product Details",
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f)
                )

                Text(
                    text = "🛒 $cartCount",
                    color = MaterialTheme.colorScheme.primary
                )
            }

            Spacer(Modifier.height(16.dp))

            // PRODUCT IMAGE PLACEHOLDER
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(240.dp)
                    .background(
                        MaterialTheme.colorScheme.primaryContainer,
                        RoundedCornerShape(20.dp)
                    ),

                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = product.symbol,
                    fontSize = 100.sp
                )
            }

            Spacer(Modifier.height(24.dp))

            // CATEGORY
            Text(
                text = product.category,
                fontSize = 14.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Spacer(Modifier.height(8.dp))

            // PRODUCT NAME
            Text(
                text = product.name,
                fontSize = 28.sp,
                fontWeight = FontWeight.Bold
            )

            Spacer(Modifier.height(8.dp))

            // UNIT PRICE
            Text(
                text = "৳${formatter.format(product.price)}",
                fontSize = 24.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary
            )

            Spacer(Modifier.height(20.dp))

            Text(
                text = "Description",
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold
            )

            Spacer(Modifier.height(8.dp))

            Text(
                text = "Demo product from our ${product.category} collection.",
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Spacer(Modifier.height(24.dp))

            HorizontalDivider()

            Spacer(Modifier.height(16.dp))

            // QUANTITY MANAGEMENT
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {

                Text(
                    text = "Quantity",
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Medium,
                    modifier = Modifier.weight(1f)
                )

                OutlinedButton(
                    onClick = {
                        quantity--
                    },
                    enabled = quantity > 1
                ) {
                    Text("-")
                }

                Text(
                    text = quantity.toString(),
                    modifier = Modifier.padding(horizontal = 16.dp),
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold
                )

                OutlinedButton(
                    onClick = {
                        quantity++
                    },
                    enabled = quantity < 99
                ) {
                    Text("+")
                }
            }

            Spacer(Modifier.height(24.dp))

            // TOTAL PRICE
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {

                Text(
                    text = "Total Price",
                    fontSize = 18.sp
                )

                Text(
                    text = "৳${formatter.format(totalPrice)}",
                    fontSize = 24.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )
            }

            Spacer(Modifier.height(24.dp))

            // ADD TO CART BUTTON
            Button(
                onClick = {
                    onAddToCart(quantity)
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp),
                shape = RoundedCornerShape(14.dp)
            ) {

                Text(
                    text = "Add to Cart",
                    fontSize = 16.sp
                )
            }

            Spacer(Modifier.height(24.dp))
        }
    }
}


// PREVIEW
@Preview(
    showBackground = true,
    showSystemUi = true
)
@Composable
fun ProductDetailsScreenPreview() {

    EPSPaymentDemoTheme {

        ProductDetailsScreen(
            product = Product(
                id = 1,
                name = "Wireless Headphone",
                price = 1500,
                symbol = "🎧",
                category = "Electronics"
            ),
            cartCount = 0,
            onBack = {},
            onAddToCart = {}
        )
    }
}