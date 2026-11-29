
package com.example.epspaymentdemo.ui.components

import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

@Composable
fun BottomNavBar(
    selectedTab: Int,
    onTabSelected: (Int) -> Unit
) {

    val items = listOf(
        "Authentication",
        "Checkout",
        "Verify"
    )

    val symbols = listOf(
        "⚿",
        "▣",
        "✓"
    )

    NavigationBar(
        containerColor = Color.White
    ) {

        items.forEachIndexed { index, item ->

            NavigationBarItem(

                selected = selectedTab == index,

                onClick = {
                    onTabSelected(index)
                },

                icon = {
                    Text(symbols[index])
                },

                label = {
                    Text(item)
                },

                colors = NavigationBarItemDefaults.colors(
                    selectedIconColor = Color(0xFF2563EB),
                    selectedTextColor = Color(0xFF2563EB),
                    indicatorColor = Color(0xFFEFF6FF),
                    unselectedIconColor = Color(0xFF64748B),
                    unselectedTextColor = Color(0xFF64748B)
                )
            )
        }
    }
}
