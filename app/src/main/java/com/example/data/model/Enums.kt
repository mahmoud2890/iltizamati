package com.example.data.model

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.Category
import androidx.compose.material.icons.rounded.CreditCard
import androidx.compose.material.icons.rounded.DirectionsCar
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.LocalHospital
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.ShoppingBag
import androidx.compose.material.icons.rounded.Subscriptions
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import com.example.ui.theme.CatExpense
import com.example.ui.theme.CatInstallment
import com.example.ui.theme.CatOther
import com.example.ui.theme.CatSavingsCircle

/**
 * Defines the behavioral type of an item inside a category key (مفتاح).
 * For example, items inside "أقساط وفواتير" can be monthly bills or fixed-term installments,
 * and items inside "جمعيات" support payout turn tracking (دور القبض).
 */
enum class ObligationCategory(
    val titleAr: String,
    val shortTitleAr: String,
    val color: Color,
    val icon: ImageVector
) {
    EXPENSE("مصروف / فاتورة شهرية", "فاتورة", CatExpense, Icons.Rounded.ReceiptLong),
    INSTALLMENT("قسط بمدة محددة", "قسط", CatInstallment, Icons.Rounded.CreditCard),
    SAVINGS_CIRCLE("جمعية شهرية", "جمعية", CatSavingsCircle, Icons.Rounded.Groups),
    OTHER("اشتراك / التزام آخر", "أخرى", CatOther, Icons.Rounded.AccountBalanceWallet);

    companion object {
        fun fromKey(key: String?): ObligationCategory {
            return entries.firstOrNull { it.name == key } ?: EXPENSE
        }
    }
}

enum class GroupIconOption(val key: String, val icon: ImageVector) {
    HOME("HOME", Icons.Rounded.Home),
    RECEIPT("RECEIPT", Icons.Rounded.ReceiptLong),
    GROUPS("GROUPS", Icons.Rounded.Groups),
    BUILD("BUILD", Icons.Rounded.Build),
    CREDIT_CARD("CREDIT_CARD", Icons.Rounded.CreditCard),
    CAR("CAR", Icons.Rounded.DirectionsCar),
    HEALTH("HEALTH", Icons.Rounded.LocalHospital),
    SCHOOL("SCHOOL", Icons.Rounded.School),
    SHOPPING("SHOPPING", Icons.Rounded.ShoppingBag),
    SUBSCRIPTIONS("SUBSCRIPTIONS", Icons.Rounded.Subscriptions),
    WALLET("WALLET", Icons.Rounded.AccountBalanceWallet),
    CATEGORY("CATEGORY", Icons.Rounded.Category);

    companion object {
        fun fromKey(key: String?): ImageVector {
            return entries.firstOrNull { it.key == key }?.icon ?: Icons.Rounded.Category
        }
    }
}

object GroupColorPalette {
    val options: List<Long> = listOf(
        0xFF1E6F8C, // Teal Blue (مصاريف منزلية)
        0xFF4E56A6, // Royal Indigo (أقساط وفواتير)
        0xFFB87D14, // Warm Gold (جمعيات)
        0xFFB85A34, // Terracotta (صيانات)
        0xFF16805A, // Emerald Sage (تعليم وصحة)
        0xFF52606D, // Deep Slate (اشتراكات وأخرى)
        0xFF8B3F75, // Plum Berry
        0xFF2D6A4F  // Forest Pine
    )

    fun colorFromValue(value: Long): Color = Color(value)
}

enum class PaymentMethod(val titleAr: String) {
    CASH("نقدي / كاش"),
    INSTAPAY("إنستاباي"),
    BANK_TRANSFER("تحويل بنكي"),
    CARD("بطاقة بنكية"),
    WALLET("محفظة إلكترونية");

    companion object {
        fun fromKey(key: String?): PaymentMethod {
            return entries.firstOrNull { it.name == key } ?: CASH
        }
    }
}

enum class DueStatus(val titleAr: String) {
    PAID("مدفوع"),
    OVERDUE("متأخر"),
    DUE_SOON("مستحق قريباً"),
    UPCOMING("قادم")
}

enum class DarkModePref(val titleAr: String) {
    SYSTEM("تلقائي"),
    LIGHT("فاتح"),
    DARK("داكن");

    companion object {
        fun fromKey(key: String?): DarkModePref {
            return entries.firstOrNull { it.name == key } ?: SYSTEM
        }
    }
}

enum class MonthCalcMode(val titleAr: String, val subtitleAr: String) {
    CALENDAR("شهر عادي", "يتبع أيام الشهر الفعلية (28 / 30 / 31 يوم)"),
    FIXED_30("ثابت 30 يوماً", "تُحسب الدورات ومواعيد الاستحقاق كل 30 يوماً فعلياً");

    companion object {
        fun fromKey(key: String?): MonthCalcMode {
            return entries.firstOrNull { it.name == key } ?: CALENDAR
        }
    }
}

