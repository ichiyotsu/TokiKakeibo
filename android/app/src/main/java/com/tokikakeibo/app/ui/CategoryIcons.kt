package com.tokikakeibo.app.ui

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.CardGiftcard
import androidx.compose.material.icons.filled.Category
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.LocalHospital
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material.icons.filled.Restaurant
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.ShoppingBag
import androidx.compose.material.icons.filled.SportsEsports
import androidx.compose.material.icons.filled.TrendingUp
import androidx.compose.ui.graphics.vector.ImageVector

/** 分类图标键 → Material 图标。自定义分类可从这些键里选。 */
object CategoryIcons {
    val keys: List<String> = listOf(
        "food", "transport", "shopping", "housing", "fun", "medical",
        "education", "telecom", "salary", "bonus", "invest", "other",
    )

    fun icon(key: String): ImageVector = when (key) {
        "food" -> Icons.Filled.Restaurant
        "transport" -> Icons.Filled.DirectionsCar
        "shopping" -> Icons.Filled.ShoppingBag
        "housing" -> Icons.Filled.Home
        "fun" -> Icons.Filled.SportsEsports
        "medical" -> Icons.Filled.LocalHospital
        "education" -> Icons.Filled.School
        "telecom" -> Icons.Filled.PhoneAndroid
        "salary" -> Icons.Filled.AccountBalanceWallet
        "bonus" -> Icons.Filled.CardGiftcard
        "invest" -> Icons.Filled.TrendingUp
        else -> Icons.Filled.Category
    }
}

/** 自定义分类可选颜色（ARGB）。 */
val CATEGORY_COLORS: List<Long> = listOf(
    0xFF6750A4, 0xFF1E88E5, 0xFF00897B, 0xFF43A047, 0xFFEF6C00,
    0xFFE53935, 0xFFD81B60, 0xFF8E24AA, 0xFF3949AB, 0xFF757575,
)
