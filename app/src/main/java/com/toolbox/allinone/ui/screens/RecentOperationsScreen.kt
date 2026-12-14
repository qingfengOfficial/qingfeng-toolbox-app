package com.toolbox.allinone.ui.screens

import androidx.compose.runtime.Composable
import androidx.navigation.NavController

/**
 * Compatibility entry for older routes. The product now has one canonical record center.
 */
@Composable
fun RecentOperationsScreen(navController: NavController) {
    RecordsScreen(navController)
}
