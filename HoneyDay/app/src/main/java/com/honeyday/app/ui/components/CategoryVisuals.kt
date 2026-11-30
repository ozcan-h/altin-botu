package com.honeyday.app.ui.components

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.TrendingUp
import androidx.compose.material.icons.rounded.AccountBalance
import androidx.compose.material.icons.rounded.AttachMoney
import androidx.compose.material.icons.rounded.CardGiftcard
import androidx.compose.material.icons.rounded.Category
import androidx.compose.material.icons.rounded.Celebration
import androidx.compose.material.icons.rounded.Checkroom
import androidx.compose.material.icons.rounded.DirectionsBus
import androidx.compose.material.icons.rounded.FamilyRestroom
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.LocalHospital
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Receipt
import androidx.compose.material.icons.rounded.Restaurant
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.ShoppingBag
import androidx.compose.material.icons.rounded.ShoppingCart
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.Store
import androidx.compose.material.icons.rounded.Work
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import com.honeyday.app.ui.theme.HoneyColors

object CategoryVisuals {
    fun icon(key: String?): ImageVector = when (key) {
        "salary" -> Icons.Rounded.Work
        "extra" -> Icons.AutoMirrored.Rounded.TrendingUp
        "bonus" -> Icons.Rounded.Star
        "gift" -> Icons.Rounded.CardGiftcard
        "market" -> Icons.Rounded.ShoppingCart
        "shopping" -> Icons.Rounded.ShoppingBag
        "transport" -> Icons.Rounded.DirectionsBus
        "bills" -> Icons.Rounded.Receipt
        "rent" -> Icons.Rounded.Home
        "health" -> Icons.Rounded.LocalHospital
        "fun" -> Icons.Rounded.Celebration
        "food" -> Icons.Rounded.Restaurant
        "clothing" -> Icons.Rounded.Checkroom
        "education" -> Icons.Rounded.School
        "person" -> Icons.Rounded.Person
        "family" -> Icons.Rounded.FamilyRestroom
        "bank" -> Icons.Rounded.AccountBalance
        "shop" -> Icons.Rounded.Store
        "money" -> Icons.Rounded.AttachMoney
        "other" -> Icons.Rounded.MoreHoriz
        else -> Icons.Rounded.Category
    }

    fun color(key: String?, id: Long = 0): Color = when (key) {
        "salary", "extra", "bonus", "gift" -> HoneyColors.Positive
        "market" -> HoneyColors.HoneyDeep
        "shopping" -> HoneyColors.Negative
        "transport" -> Color(0xFF9CC3D5)
        "bills" -> HoneyColors.Brown
        "rent" -> Color(0xFFD9A066)
        "health" -> Color(0xFFE59A9A)
        "fun" -> HoneyColors.Lavender
        "food" -> Color(0xFFE8B66A)
        "clothing" -> Color(0xFFD7A9C4)
        "education" -> Color(0xFF8FB3A8)
        else -> HoneyColors.chart[(id % HoneyColors.chart.size).toInt()]
    }
}
