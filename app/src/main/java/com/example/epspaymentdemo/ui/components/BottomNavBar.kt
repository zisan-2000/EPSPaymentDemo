package com.example.epspaymentdemo.ui.components

import androidx.compose.material3.*
import androidx.compose.runtime.Composable

@Composable
fun BottomNavBar(
    selectedTab: Int,
    onTabSelected: (Int) -> Unit
) {

    val items = listOf(
        "Home",
        "Auth",
        "Checkout",
        "Verify",
        "Cart"
    )

    val symbols = listOf(
        "⌂",
        "⚿",
        "▣",
        "✓",
        "🛒"
    )

    NavigationBar(
        containerColor = MaterialTheme.colorScheme.surface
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

                    selectedIconColor =
                        MaterialTheme.colorScheme.primary,

                    selectedTextColor =
                        MaterialTheme.colorScheme.primary,

                    indicatorColor =
                        MaterialTheme.colorScheme.primaryContainer,

                    unselectedIconColor =
                        MaterialTheme.colorScheme.onSurfaceVariant,

                    unselectedTextColor =
                        MaterialTheme.colorScheme.onSurfaceVariant
                )
            )
        }
    }
}