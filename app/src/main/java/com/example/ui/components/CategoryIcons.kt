package com.example.ui.components

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ReceiptLong
import androidx.compose.material.icons.automirrored.rounded.TrendingUp
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.Category
import androidx.compose.material.icons.rounded.Celebration
import androidx.compose.material.icons.rounded.ChildCare
import androidx.compose.material.icons.rounded.DirectionsCar
import androidx.compose.material.icons.rounded.ElectricBolt
import androidx.compose.material.icons.rounded.Fastfood
import androidx.compose.material.icons.rounded.FitnessCenter
import androidx.compose.material.icons.rounded.Flight
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Laptop
import androidx.compose.material.icons.rounded.LocalCafe
import androidx.compose.material.icons.rounded.LocalGasStation
import androidx.compose.material.icons.rounded.LocalHospital
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Pets
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material.icons.rounded.Redeem
import androidx.compose.material.icons.rounded.Savings
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.ShoppingBag
import androidx.compose.material.icons.rounded.ShoppingCart
import androidx.compose.material.icons.rounded.SportsEsports
import androidx.compose.material.icons.rounded.Subscriptions
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector

object CategoryIcons {
    /** Saved names stay as version 1 wrote them, so old data keeps its icons. */
    val all: Map<String, ImageVector> = linkedMapOf(
        "fastfood" to Icons.Rounded.Fastfood,
        "local_cafe" to Icons.Rounded.LocalCafe,
        "shopping_cart" to Icons.Rounded.ShoppingCart,
        "shopping_bag" to Icons.Rounded.ShoppingBag,
        "directions_car" to Icons.Rounded.DirectionsCar,
        "local_gas" to Icons.Rounded.LocalGasStation,
        "home" to Icons.Rounded.Home,
        "bolt" to Icons.Rounded.ElectricBolt,
        "wifi" to Icons.Rounded.Wifi,
        "phone" to Icons.Rounded.PhoneAndroid,
        "receipt_long" to Icons.AutoMirrored.Rounded.ReceiptLong,
        "subscriptions" to Icons.Rounded.Subscriptions,
        "medical_services" to Icons.Rounded.LocalHospital,
        "fitness_center" to Icons.Rounded.FitnessCenter,
        "school" to Icons.Rounded.School,
        "child" to Icons.Rounded.ChildCare,
        "person" to Icons.Rounded.Person,
        "pets" to Icons.Rounded.Pets,
        "movie" to Icons.Rounded.Movie,
        "sports_esports" to Icons.Rounded.SportsEsports,
        "flight" to Icons.Rounded.Flight,
        "celebration" to Icons.Rounded.Celebration,
        "redeem" to Icons.Rounded.Redeem,
        "build" to Icons.Rounded.Build,
        "payments" to Icons.Rounded.Payments,
        "laptop" to Icons.Rounded.Laptop,
        "trending_up" to Icons.AutoMirrored.Rounded.TrendingUp,
        "account_balance_wallet" to Icons.Rounded.AccountBalanceWallet,
        "savings" to Icons.Rounded.Savings,
        "shield" to Icons.Rounded.Shield,
        "category" to Icons.Rounded.Category
    )

    /** Fired-clay and glaze tones. White reads on every one of them at 4.5:1 or better. */
    val colors = listOf(
        "#2F6FA8", "#3F5FB0", "#6A4C8C", "#A23B5E", "#B03A3A", "#B34F26",
        "#8F5C0F", "#7D6135", "#3A7347", "#1B7370", "#4B5C7A", "#5D687F"
    )

    fun icon(name: String): ImageVector = all[name] ?: Icons.Rounded.Category

    fun color(hex: String): Color = try {
        Color(android.graphics.Color.parseColor(hex))
    } catch (_: IllegalArgumentException) {
        Color(0xFF5D687F)
    }
}
