package com.example.data.local

import com.example.data.local.entity.CategoryEntity

object DefaultCategories {
    /** Old neon defaults to the brick palette, by exact old value. */
    val recolor = listOf(
        "#FACC15" to "#8F5C0F", "#F43F5E" to "#5D687F", "#38BDF8" to "#2F6FA8", "#EC4899" to "#3A7347",
        "#FB923C" to "#B34F26", "#2DD4BF" to "#1B7370", "#A855F7" to "#6A4C8C", "#F472B6" to "#A23B5E",
        "#EF4444" to "#B03A3A", "#60A5FA" to "#3F5FB0", "#34D399" to "#7D6135", "#818CF8" to "#4B5C7A",
        "#10B981" to "#1B7370", "#06B6D4" to "#2F6FA8", "#3B82F6" to "#3F5FB0", "#F59E0B" to "#8F5C0F",
        "#8B5CF6" to "#5D687F"
    )

    fun list(arabic: Boolean): List<CategoryEntity> {
        fun expense(en: String, ar: String, icon: String, color: String, order: Int) =
            CategoryEntity(name = if (arabic) ar else en, iconName = icon, colorHex = color, isDefault = true, sortOrder = order)
        fun income(en: String, ar: String, icon: String, color: String, order: Int) =
            expense(en, ar, icon, color, order).copy(isIncome = true)
        return listOf(
            expense("Food", "أكل", "fastfood", "#B34F26", 1),
            expense("Groceries", "مسواگ", "shopping_cart", "#3A7347", 2),
            expense("Transport", "نقل", "directions_car", "#1B7370", 3),
            expense("Bills", "فواتير", "receipt_long", "#6A4C8C", 4),
            expense("Home", "بيت", "home", "#7D6135", 5),
            expense("Shopping", "تسوق", "shopping_bag", "#3F5FB0", 6),
            expense("Health", "صحة", "medical_services", "#B03A3A", 7),
            expense("Fun", "ترفيه", "movie", "#A23B5E", 8),
            expense("Subscriptions", "اشتراكات", "subscriptions", "#8F5C0F", 9),
            expense("Education", "تعليم", "school", "#4B5C7A", 10),
            expense("Personal", "شخصي", "person", "#2F6FA8", 11),
            expense("Other", "أخرى", "category", "#5D687F", 12),
            income("Salary", "راتب", "payments", "#1B7370", 1),
            income("Freelance", "عمل حر", "laptop", "#2F6FA8", 2),
            income("Gift", "هدية", "redeem", "#8F5C0F", 3),
            income("Investments", "استثمار", "trending_up", "#3F5FB0", 4),
            income("Other income", "دخل آخر", "account_balance_wallet", "#5D687F", 5)
        )
    }
}
