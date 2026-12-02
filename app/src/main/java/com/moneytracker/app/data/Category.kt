package com.moneytracker.app.data

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.TrendingUp
import androidx.compose.material.icons.filled.AttachMoney
import androidx.compose.material.icons.filled.CardGiftcard
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.Flight
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Laptop
import androidx.compose.material.icons.filled.LocalGasStation
import androidx.compose.material.icons.filled.LocalHospital
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.Receipt
import androidx.compose.material.icons.filled.Redeem
import androidx.compose.material.icons.filled.Replay
import androidx.compose.material.icons.filled.Restaurant
import androidx.compose.material.icons.filled.Savings
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.ShoppingBag
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.material.icons.filled.Smartphone
import androidx.compose.material.icons.filled.Spa
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material.icons.filled.Subscriptions
import androidx.compose.material.icons.filled.Work
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector

enum class TransactionType { EXPENSE, INCOME }

enum class Category(
    val label: String,
    val type: TransactionType,
    val icon: ImageVector,
    val color: Color,
) {
    FOOD("Food & Dining", TransactionType.EXPENSE, Icons.Filled.Restaurant, Color(0xFFEF6C00)),
    GROCERIES("Groceries", TransactionType.EXPENSE, Icons.Filled.ShoppingCart, Color(0xFF43A047)),
    TRANSPORT("Transport", TransactionType.EXPENSE, Icons.Filled.DirectionsCar, Color(0xFF1E88E5)),
    FUEL("Fuel", TransactionType.EXPENSE, Icons.Filled.LocalGasStation, Color(0xFF6D4C41)),
    SHOPPING("Shopping", TransactionType.EXPENSE, Icons.Filled.ShoppingBag, Color(0xFFD81B60)),
    BILLS("Bills & Utilities", TransactionType.EXPENSE, Icons.Filled.Receipt, Color(0xFF5E35B1)),
    RECHARGE("Mobile & Internet", TransactionType.EXPENSE, Icons.Filled.Smartphone, Color(0xFF00897B)),
    RENT("Rent & Home", TransactionType.EXPENSE, Icons.Filled.Home, Color(0xFF8E24AA)),
    HEALTH("Health", TransactionType.EXPENSE, Icons.Filled.LocalHospital, Color(0xFFE53935)),
    ENTERTAINMENT("Entertainment", TransactionType.EXPENSE, Icons.Filled.Movie, Color(0xFFFFB300)),
    SUBSCRIPTIONS("Subscriptions", TransactionType.EXPENSE, Icons.Filled.Subscriptions, Color(0xFF3949AB)),
    EDUCATION("Education", TransactionType.EXPENSE, Icons.Filled.School, Color(0xFF00ACC1)),
    TRAVEL("Travel", TransactionType.EXPENSE, Icons.Filled.Flight, Color(0xFF039BE5)),
    PERSONAL("Personal Care", TransactionType.EXPENSE, Icons.Filled.Spa, Color(0xFFF06292)),
    GIFTS("Gifts & Donations", TransactionType.EXPENSE, Icons.Filled.CardGiftcard, Color(0xFFC0CA33)),
    INVESTMENT("Investments", TransactionType.EXPENSE, Icons.AutoMirrored.Filled.TrendingUp, Color(0xFF7CB342)),
    OTHER_EXPENSE("Other", TransactionType.EXPENSE, Icons.Filled.MoreHoriz, Color(0xFF78909C)),

    SALARY("Salary", TransactionType.INCOME, Icons.Filled.Work, Color(0xFF2E7D32)),
    BUSINESS("Business", TransactionType.INCOME, Icons.Filled.Storefront, Color(0xFF00838F)),
    FREELANCE("Freelance", TransactionType.INCOME, Icons.Filled.Laptop, Color(0xFF1565C0)),
    INTEREST("Interest & Returns", TransactionType.INCOME, Icons.Filled.Savings, Color(0xFF558B2F)),
    GIFT_RECEIVED("Gifts Received", TransactionType.INCOME, Icons.Filled.Redeem, Color(0xFFAD1457)),
    REFUND("Refund", TransactionType.INCOME, Icons.Filled.Replay, Color(0xFF6A1B9A)),
    OTHER_INCOME("Other Income", TransactionType.INCOME, Icons.Filled.AttachMoney, Color(0xFF546E7A));

    companion object {
        fun forType(type: TransactionType): List<Category> = entries.filter { it.type == type }
        fun default(type: TransactionType): Category =
            if (type == TransactionType.EXPENSE) FOOD else SALARY
    }
}

enum class PaymentMethod(val label: String) {
    UPI("UPI"), CASH("Cash"), CARD("Card"), BANK("Bank"), OTHER("Other")
}
