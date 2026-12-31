package io.github.abolfazlrwm.hesab.ui

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.CallMade
import androidx.compose.material.icons.automirrored.outlined.CallReceived
import androidx.compose.material.icons.automirrored.outlined.ReceiptLong
import androidx.compose.material.icons.automirrored.outlined.TrendingUp
import androidx.compose.material.icons.automirrored.outlined.Undo
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.DirectionsCar
import androidx.compose.material.icons.outlined.House
import androidx.compose.material.icons.outlined.MedicalServices
import androidx.compose.material.icons.outlined.MoreHoriz
import androidx.compose.material.icons.outlined.Movie
import androidx.compose.material.icons.outlined.Payments
import androidx.compose.material.icons.outlined.Percent
import androidx.compose.material.icons.outlined.Restaurant
import androidx.compose.material.icons.outlined.School
import androidx.compose.material.icons.outlined.ShoppingCart
import androidx.compose.material.icons.outlined.SwapHoriz
import androidx.compose.material.icons.outlined.Work
import androidx.compose.ui.graphics.vector.ImageVector
import io.github.abolfazlrwm.hesab.data.Category

val Category.icon: ImageVector
    get() = when (this) {
        Category.PURCHASE -> Icons.Outlined.ShoppingCart
        Category.FOOD -> Icons.Outlined.Restaurant
        Category.TRANSPORT -> Icons.Outlined.DirectionsCar
        Category.HOUSING -> Icons.Outlined.House
        Category.BILLS -> Icons.AutoMirrored.Outlined.ReceiptLong
        Category.HEALTH -> Icons.Outlined.MedicalServices
        Category.EDUCATION -> Icons.Outlined.School
        Category.ENTERTAINMENT -> Icons.Outlined.Movie
        Category.CASH -> Icons.Outlined.Payments
        Category.TRANSFER_OUT -> Icons.AutoMirrored.Outlined.CallMade
        Category.OWN_TRANSFER_OUT, Category.OWN_TRANSFER_IN -> Icons.Outlined.SwapHoriz
        Category.FEES -> Icons.Outlined.Percent
        Category.OTHER_OUT -> Icons.Outlined.MoreHoriz
        Category.SALARY -> Icons.Outlined.Work
        Category.INTEREST -> Icons.AutoMirrored.Outlined.TrendingUp
        Category.TRANSFER_IN -> Icons.AutoMirrored.Outlined.CallReceived
        Category.REFUND -> Icons.AutoMirrored.Outlined.Undo
        Category.OTHER_IN -> Icons.Outlined.Add
    }
