package com.example.epspaymentdemo.ui.screens

import androidx.activity.compose.BackHandler

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items as rowItems

import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable

import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

import com.example.epspaymentdemo.model.Product
import com.example.epspaymentdemo.ui.components.ProductCard
import com.example.epspaymentdemo.ui.theme.EPSPaymentDemoTheme

import java.text.NumberFormat
import java.util.Locale


// PRODUCT DATA
private val products = listOf(
    Product(1, "Wireless Headphone", 1500, "🎧", "Electronics"),
    Product(2, "Smart Watch", 2500, "⌚", "Electronics"),
    Product(3, "Laptop", 45000, "💻", "Electronics"),
    Product(4, "Backpack", 1200, "🎒", "Accessories"),
    Product(5, "T-Shirt", 850, "👕", "Fashion"),
    Product(6, "Sneakers", 3200, "👟", "Fashion"),
    Product(7, "Smartphone", 25000, "📱", "Electronics"),
    Product(8, "Wireless Mouse", 650, "🖱️", "Accessories")
)


// CATEGORY DATA
private val categories = listOf(
    "Electronics",
    "Fashion",
    "Accessories",
    "Watches",
    "Shoes",
    "Computers",
    "Mobiles"
)


@Composable
fun HomeScreen(
    cartCount: Int,
    onAddToCart: (Product, Int) -> Unit,
    onCartClick: () -> Unit
) {

    // Search State
    var searchQuery by rememberSaveable {
        mutableStateOf("")
    }

    // Selected Product
    var selectedProductId by rememberSaveable {
        mutableIntStateOf(-1)
    }

    val selectedProduct = products.find {
        it.id == selectedProductId
    }

    val gridState = rememberLazyGridState()

    val formatter = remember {
        NumberFormat.getIntegerInstance(Locale.US)
    }

    BackHandler(
        enabled = selectedProduct != null
    ) {
        selectedProductId = -1
    }


    // PRODUCT DETAILS SCREEN
    if (selectedProduct != null) {

        ProductDetailsScreen(
            product = selectedProduct,

            cartCount = cartCount,

            onBack = {
                selectedProductId = -1
            },

            onAddToCart = { quantity ->

                onAddToCart(
                    selectedProduct,
                    quantity
                )
            }
        )

        return
    }


    // SEARCH FILTER
    val filteredProducts = products.filter { product ->

        product.name.contains(
            searchQuery.trim(),
            ignoreCase = true
        )
    }


    Surface(
        modifier = Modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background,
        contentColor = MaterialTheme.colorScheme.onBackground
    ) {

        LazyVerticalGrid(
            columns = GridCells.Fixed(2),

            state = gridState,

            modifier = Modifier
                .fillMaxSize()
                .safeDrawingPadding()
                .imePadding(),

            contentPadding = PaddingValues(16.dp),

            verticalArrangement = Arrangement.spacedBy(16.dp),

            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {

            // HEADER
            item(
                key = "header",
                span = { GridItemSpan(maxLineSpan) }
            ) {

                Row(
                    modifier = Modifier.fillMaxWidth(),

                    verticalAlignment = Alignment.CenterVertically
                ) {

                    Column(
                        modifier = Modifier.weight(1f)
                    ) {

                        Text(
                            text = "ShopMate",
                            fontSize = 28.sp,
                            fontWeight = FontWeight.Bold
                        )

                        Text(
                            text = "Find your favorite products",
                            fontSize = 14.sp,

                            color = MaterialTheme
                                .colorScheme.onSurfaceVariant
                        )
                    }

                    // CLICKABLE CART BUTTON
                    FilledTonalButton(
                        onClick = onCartClick
                    ) {
                        Text("🛒 $cartCount")
                    }
                }
            }


            // SEARCH BAR
            item(
                key = "search",
                span = { GridItemSpan(maxLineSpan) }
            ) {

                OutlinedTextField(
                    value = searchQuery,

                    onValueChange = {
                        searchQuery = it
                    },

                    placeholder = {
                        Text("Search products...")
                    },

                    singleLine = true,

                    shape = RoundedCornerShape(14.dp),

                    modifier = Modifier.fillMaxWidth()
                )
            }


            // PROMOTIONAL BANNER
            item(
                key = "banner",
                span = { GridItemSpan(maxLineSpan) }
            ) {

                Card(
                    modifier = Modifier.fillMaxWidth(),

                    shape = RoundedCornerShape(20.dp),

                    colors = CardDefaults.cardColors(
                        containerColor =
                            MaterialTheme.colorScheme.primary,

                        contentColor =
                            MaterialTheme.colorScheme.onPrimary
                    )
                ) {

                    Column(
                        modifier = Modifier.padding(24.dp)
                    ) {

                        Text(
                            text = "SPECIAL OFFER",
                            fontSize = 12.sp
                        )

                        Spacer(Modifier.height(8.dp))

                        Text(
                            text = "Up to 30% OFF",
                            fontSize = 28.sp,
                            fontWeight = FontWeight.Bold
                        )

                        Spacer(Modifier.height(8.dp))

                        Text("Explore our latest collection")
                    }
                }
            }


            // CATEGORY HEADER
            item(
                key = "category_header",
                span = { GridItemSpan(maxLineSpan) }
            ) {

                Text(
                    text = "Categories",
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold
                )
            }


            // CATEGORY LIST
            item(
                key = "categories",
                span = { GridItemSpan(maxLineSpan) }
            ) {

                LazyRow(
                    horizontalArrangement =
                        Arrangement.spacedBy(12.dp)
                ) {

                    rowItems(
                        items = categories,
                        key = { it }
                    ) { category ->

                        Card(
                            modifier = Modifier.width(136.dp),

                            shape = RoundedCornerShape(12.dp),

                            colors = CardDefaults.cardColors(
                                containerColor =
                                    MaterialTheme.colorScheme.surface,

                                contentColor =
                                    MaterialTheme.colorScheme.onSurface
                            )
                        ) {

                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(60.dp),

                                contentAlignment = Alignment.Center
                            ) {

                                Text(
                                    text = category,
                                    fontWeight = FontWeight.Medium
                                )
                            }
                        }
                    }
                }
            }


            // PRODUCT HEADER
            item(
                key = "products_header",
                span = { GridItemSpan(maxLineSpan) }
            ) {

                Row(
                    modifier = Modifier.fillMaxWidth(),

                    verticalAlignment = Alignment.CenterVertically,

                    horizontalArrangement =
                        Arrangement.SpaceBetween
                ) {

                    Text(
                        text = "Featured Products",
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold
                    )

                    Text(
                        text = "${filteredProducts.size} Products",

                        fontSize = 12.sp,

                        color = MaterialTheme
                            .colorScheme.onSurfaceVariant
                    )
                }
            }


            // EMPTY STATE
            if (filteredProducts.isEmpty()) {

                item(
                    key = "empty",
                    span = { GridItemSpan(maxLineSpan) }
                ) {

                    Text(
                        text = "No products found",

                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(24.dp),

                        textAlign = TextAlign.Center,

                        color = MaterialTheme
                            .colorScheme.onSurfaceVariant
                    )
                }
            }


            // PRODUCT GRID
            items(
                items = filteredProducts,
                key = { it.id }
            ) { product ->

                ProductCard(
                    name = product.name,

                    price = "৳${formatter.format(product.price)}",

                    symbol = product.symbol,

                    // ADD PRODUCT TO CART
                    onAddToCart = {

                        onAddToCart(
                            product,
                            1
                        )
                    },

                    onProductClick = {
                        selectedProductId = product.id
                    },

                    modifier = Modifier.fillMaxWidth()
                )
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
fun HomeScreenPreview() {

    EPSPaymentDemoTheme {

        var cartCount by remember {
            mutableIntStateOf(0)
        }

        HomeScreen(
            cartCount = cartCount,

            onAddToCart = { _, quantity ->
                cartCount += quantity
            },

            onCartClick = {}
        )
    }
}