package com.eliwaalay.app.data

import androidx.annotation.DrawableRes
import com.eliwaalay.app.R

/**
 * Financial rank tiers based strictly on MONTHLY INCOME converted to USD equivalent
 * (works for ALL currencies: USD, EUR, SYP, LBP).
 * Ranges are continuous with zero gaps and zero overlaps.
 */
data class FinancialRank(
    val level: Int,              // 1..10
    val emoji: String,
    val titleAr: String,
    val titleEn: String,
    val descAr: String,
    val descEn: String,
    val categoryAr: String,
    val categoryEn: String,
    val rangeAr: String,
    val rangeEn: String,
    @DrawableRes val badgeRes: Int,
    val accentHex: Int,
    val bgLightHex: Int,
    val bgDarkHex: Int
) {
    fun title(isAr: Boolean): String = if (isAr) titleAr else titleEn
    fun desc(isAr: Boolean): String = if (isAr) descAr else descEn
    fun category(isAr: Boolean): String = if (isAr) categoryAr else categoryEn
    fun range(isAr: Boolean): String = if (isAr) rangeAr else rangeEn
}

object RankSystem {

    val ALL_RANKS: List<FinancialRank> = listOf(
        FinancialRank(
            level = 1,
            emoji = "🥀",
            titleAr = "مفلس رسمياً",
            titleEn = "Officially Broke",
            descAr = "آخر الشهر بيجي قبل الراتب.",
            descEn = "End of the month arrives before payday.",
            categoryAr = "تحت خط الفقر",
            categoryEn = "Below Poverty Line",
            rangeAr = "0 – 99 $",
            rangeEn = "$0 – $99",
            badgeRes = R.drawable.badge_rank_1,
            accentHex = 0xFFBE123C.toInt(),
            bgLightHex = 0xFFFFE4E6.toInt(),
            bgDarkHex = 0xFF3F1D28.toInt()
        ),
        FinancialRank(
            level = 2,
            emoji = "🪙",
            titleAr = "على الحديدة",
            titleEn = "On the Edge",
            descAr = "المحفظة فيها صدى.",
            descEn = "Your wallet literally echoes.",
            categoryAr = "الطبقة المعدمة",
            categoryEn = "Struggling Tier",
            rangeAr = "100 – 300 $",
            rangeEn = "$100 – $300",
            badgeRes = R.drawable.badge_rank_2,
            accentHex = 0xFF78716C.toInt(),
            bgLightHex = 0xFFF5F5F4.toInt(),
            bgDarkHex = 0xFF2D2B29.toInt()
        ),
        FinancialRank(
            level = 3,
            emoji = "🛠️",
            titleAr = "مكافح مع مرتبة الشرف",
            titleEn = "Honorable Hustler",
            descAr = "كل دولار إلو قصة كفاح.",
            descEn = "Every dollar has a struggle story.",
            categoryAr = "الطبقة الكادحة",
            categoryEn = "Hardworking Class",
            rangeAr = "301 – 500 $",
            rangeEn = "$301 – $500",
            badgeRes = R.drawable.badge_rank_3,
            accentHex = 0xFF0284C7.toInt(),
            bgLightHex = 0xFFE0F2FE.toInt(),
            bgDarkHex = 0xFF172C3D.toInt()
        ),
        FinancialRank(
            level = 4,
            emoji = "⚒️",
            titleAr = "مواطن اقتصادي",
            titleEn = "Thrifty Citizen",
            descAr = "بيخلص الشهر وبيضل معك شي بسيط.",
            descEn = "Month ends with a tiny bit left over.",
            categoryAr = "الطبقة العاملة",
            categoryEn = "Working Class",
            rangeAr = "501 – 700 $",
            rangeEn = "$501 – $700",
            badgeRes = R.drawable.badge_rank_4,
            accentHex = 0xFF475569.toInt(),
            bgLightHex = 0xFFE2E8F0.toInt(),
            bgDarkHex = 0xFF26313F.toInt()
        ),
        FinancialRank(
            level = 5,
            emoji = "🏠",
            titleAr = "ماشي الحال",
            titleEn = "Doing Alright",
            descAr = "فيك تطلب دليفري بلا تأنيب ضمير.",
            descEn = "You can order takeout without guilt.",
            categoryAr = "الطبقة المتوسطة",
            categoryEn = "Middle Class",
            rangeAr = "701 – 999 $",
            rangeEn = "$701 – $999",
            badgeRes = R.drawable.badge_rank_5,
            accentHex = 0xFF0F766E.toInt(),
            bgLightHex = 0xFFCCFBF1.toInt(),
            bgDarkHex = 0xFF163532.toInt()
        ),
        FinancialRank(
            level = 6,
            emoji = "💎",
            titleAr = "برجوازي",
            titleEn = "Bourgeois",
            descAr = "القهوة من برا مش من البيت.",
            descEn = "Coffee comes from cafés, not home.",
            categoryAr = "الطبقة البرجوازية",
            categoryEn = "Bourgeois Class",
            rangeAr = "1,000 – 1,499 $",
            rangeEn = "$1,000 – $1,499",
            badgeRes = R.drawable.badge_rank_6,
            accentHex = 0xFF2563EB.toInt(),
            bgLightHex = 0xFFDBEAFE.toInt(),
            bgDarkHex = 0xFF1A2A4A.toInt()
        ),
        FinancialRank(
            level = 7,
            emoji = "👑",
            titleAr = "ابن العز",
            titleEn = "Living Large",
            descAr = "السعر؟ مش مشكلة.",
            descEn = "The price tag? Not an issue.",
            categoryAr = "الطبقة الميسورة",
            categoryEn = "Affluent Class",
            rangeAr = "1,500 – 2,499 $",
            rangeEn = "$1,500 – $2,499",
            badgeRes = R.drawable.badge_rank_7,
            accentHex = 0xFF7C3AED.toInt(),
            bgLightHex = 0xFFEDE9FE.toInt(),
            bgDarkHex = 0xFF2D2047.toInt()
        ),
        FinancialRank(
            level = 8,
            emoji = "🏆",
            titleAr = "مليونير تحت التدريب",
            titleEn = "Millionaire in Training",
            descAr = "المصاري صارت تشتغل عندك.",
            descEn = "Money started working for you.",
            categoryAr = "طبقة الأثرياء",
            categoryEn = "Wealthy Class",
            rangeAr = "2,500 – 4,999 $",
            rangeEn = "$2,500 – $4,999",
            badgeRes = R.drawable.badge_rank_8,
            accentHex = 0xFFB45309.toInt(),
            bgLightHex = 0xFFFEF3C7.toInt(),
            bgDarkHex = 0xFF3A2D15.toInt()
        ),
        FinancialRank(
            level = 9,
            emoji = "🦁",
            titleAr = "من الطبقة المخملية",
            titleEn = "Velvet Class",
            descAr = "الميزانية؟ شو يعني ميزانية؟",
            descEn = "Budget? What does that even mean?",
            categoryAr = "الطبقة الأرستقراطية",
            categoryEn = "Aristocratic Class",
            rangeAr = "5,000 – 9,999 $",
            rangeEn = "$5,000 – $9,999",
            badgeRes = R.drawable.badge_rank_9,
            accentHex = 0xFF9F1239.toInt(),
            bgLightHex = 0xFFFFE4E6.toInt(),
            bgDarkHex = 0xFF3B1A26.toInt()
        ),
        FinancialRank(
            level = 10,
            emoji = "🌟",
            titleAr = "حوت المال",
            titleEn = "Money Whale",
            descAr = "المصاري بتجيب مصاري.",
            descEn = "Money makes more money.",
            categoryAr = "النخبة المالية",
            categoryEn = "Financial Elite",
            rangeAr = "10,000 $ وما فوق",
            rangeEn = "$10,000+",
            badgeRes = R.drawable.badge_rank_10,
            accentHex = 0xFF047857.toInt(),
            bgLightHex = 0xFFD1FAE5.toInt(),
            bgDarkHex = 0xFF133329.toInt()
        )
    )

    /**
     * Exact continuous, gap-free, overlap-free rank lookup from monthly income in USD.
     */
    fun rankForMonthlyUsd(monthlyUsd: Double): FinancialRank {
        val v = if (monthlyUsd.isNaN() || monthlyUsd < 0.0) 0.0 else monthlyUsd
        return when {
            v < 100.0 -> ALL_RANKS[0]      // 0 – 99
            v < 301.0 -> ALL_RANKS[1]      // 100 – 300
            v < 501.0 -> ALL_RANKS[2]      // 301 – 500
            v < 701.0 -> ALL_RANKS[3]      // 501 – 700
            v < 1000.0 -> ALL_RANKS[4]     // 701 – 999
            v < 1500.0 -> ALL_RANKS[5]     // 1,000 – 1,499
            v < 2500.0 -> ALL_RANKS[6]     // 1,500 – 2,499
            v < 5000.0 -> ALL_RANKS[7]     // 2,500 – 4,999
            v < 10000.0 -> ALL_RANKS[8]    // 5,000 – 9,999
            else -> ALL_RANKS[9]           // 10,000+
        }
    }

    fun getCurrentRank(store: DataStore): Pair<FinancialRank, Double> {
        val baseMonthly = if (store.payCycle == PayCycle.WEEKLY) store.salaryAmount * 4.0 else store.salaryAmount
        val monthlyUsd = store.convertAmount(baseMonthly, store.salaryCurrency, Currency.USD)
        return rankForMonthlyUsd(monthlyUsd) to monthlyUsd
    }
}
