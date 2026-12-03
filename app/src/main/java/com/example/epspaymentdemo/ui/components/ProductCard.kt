package com.example.epspaymentdemo.ui.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

import com.example.epspaymentdemo.ui.theme.EPSPaymentDemoTheme


@Composable
fun ProductCard(
    name: String,
    price: String,
    symbol: String,
    onAddToCart: () -> Unit,
    onProductClick: () -> Unit,
    modifier: Modifier = Modifier,
    imageRes: Int? = null
) {

    Card(

        // NEW: Clickable Product Card
        onClick = onProductClick,

        modifier = modifier,

        shape = RoundedCornerShape(16.dp),

        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface,
            contentColor = MaterialTheme.colorScheme.onSurface
        )

    ) {

        Column(
            modifier = Modifier.padding(12.dp)
        ) {

            // PRODUCT IMAGE
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(110.dp)
                    .background(
                        MaterialTheme.colorScheme.primaryContainer,
                        RoundedCornerShape(12.dp)
                    ),

                contentAlignment = Alignment.Center
            ) {

                if (imageRes != null) {

                    Image(
                        painter = painterResource(id = imageRes),
                        contentDescription = name,
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(8.dp)
                    )

                } else {

                    Text(
                        text = symbol,
                        fontSize = 40.sp
                    )
                }
            }

            Spacer(Modifier.height(12.dp))

            // PRODUCT NAME
            Text(
                text = name,
                fontSize = 16.sp,
                fontWeight = FontWeight.Medium,
                minLines = 2,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )

            Spacer(Modifier.height(4.dp))

            // PRODUCT PRICE
            Text(
                text = price,
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary
            )

            Spacer(Modifier.height(12.dp))

            // ADD TO CART
            Button(
                onClick = onAddToCart,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(10.dp)
            ) {
                Text(
                    text = "Add to Cart",
                    fontSize = 12.sp
                )
            }
        }
    }
}


@Preview(showBackground = true)
@Composable
fun ProductCardPreview() {

    EPSPaymentDemoTheme {

        ProductCard(
            name = "Wireless Headphone",
            price = "৳1,500",
            symbol = "🎧",
            onAddToCart = {},
            onProductClick = {},
            modifier = Modifier.width(180.dp)
        )
    }
}