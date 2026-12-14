package com.example.core.common

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import com.example.ui.icons.AppIcons

data class CategoryVisualStyle(
    val emoji: String,
    val vector: ImageVector,
    val accentColor: Color,
    val suggestedGroup: String
)

data class CategoryGroupPreset(
    val name: String,
    val emoji: String,
    val vector: ImageVector,
    val accentColor: Color
)

object CategoryIconMapper {
    private val ColorBakery = Color(0xFFD97706)
    private val ColorGroceries = Color(0xFF0D9488)
    private val ColorProduce = Color(0xFF16A34A)
    private val ColorMeat = Color(0xFFDC2626)
    private val ColorDairy = Color(0xFF0284C7)
    private val ColorCafe = Color(0xFF92400E)
    private val ColorWater = Color(0xFF06B6D4)
    private val ColorDining = Color(0xFFEA580C)
    private val ColorFuel = Color(0xFFB45309)
    private val ColorGas = Color(0xFFE11D48)
    private val ColorPower = Color(0xFFEAB308)
    private val ColorTelecom = Color(0xFF4F46E5)
    private val ColorHealth = Color(0xFF059669)
    private val ColorHome = Color(0xFF2563EB)
    private val ColorCar = Color(0xFF334155)
    private val ColorEdu = Color(0xFF7C3AED)
    private val ColorClothes = Color(0xFFDB2777)
    private val ColorFamily = Color(0xFF9333EA)
    private val ColorDefault = Color(0xFF0F766E)

    val CATEGORY_GROUPS = listOf(
        CategoryGroupPreset("مواد غذائية", "🛒", Icons.Default.ShoppingCart, ColorGroceries),
        CategoryGroupPreset("وقود وطاقة", "⛽", AppIcons.LocalGasStation, ColorFuel),
        CategoryGroupPreset("فواتير واتصالات", "📶", AppIcons.Wifi, ColorTelecom),
        CategoryGroupPreset("صحة ودواء", "💊", AppIcons.LocalPharmacy, ColorHealth),
        CategoryGroupPreset("منزل وصيانة", "🏠", Icons.Default.Home, ColorHome),
        CategoryGroupPreset("مواصلات وسيارة", "🚗", AppIcons.DirectionsCar, ColorCar),
        CategoryGroupPreset("مطاعم وضيافة", "🍽️", AppIcons.Restaurant, ColorDining),
        CategoryGroupPreset("تعليم وقرطاسية", "📚", AppIcons.School, ColorEdu),
        CategoryGroupPreset("ملابس وعناية", "👔", AppIcons.Spa, ColorClothes),
        CategoryGroupPreset("أخرى", "🧾", AppIcons.ReceiptLong, ColorDefault)
    )

    private data class KeywordRule(
        val keywords: List<String>,
        val style: CategoryVisualStyle
    ) {
        val normalizedKeywords: List<String> by lazy {
            keywords.map { ArabicTextUtils.normalizeArabic(it) }.filter { it.isNotEmpty() }.distinct()
        }
        val normalizedKeywordSet: Set<String> by lazy {
            normalizedKeywords.toHashSet()
        }
    }

    private val visualCache: MutableMap<String, CategoryVisualStyle> = java.util.Collections.synchronizedMap(
        object : LinkedHashMap<String, CategoryVisualStyle>(512, 0.75f, true) {
            override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, CategoryVisualStyle>?): Boolean = size > 512
        }
    )

    private val normalizedGroupSet: Set<String> by lazy {
        CATEGORY_GROUPS.map { ArabicTextUtils.normalizeArabic(it.name) }.toHashSet()
    }

    private val RULES: List<KeywordRule> by lazy {
        listOf(
            // Bread & Bakery (specifically bakery — never pizza!)
            KeywordRule(
                listOf(
                    "خبز", "روتي", "عيش", "صامولي", "مخبز", "فرن", "تميس", "فطير",
                    "كعك", "معجنات", "شباتي", "ملوح", "لحوح", "bread", "bakery"
                ),
                CategoryVisualStyle("🥖", AppIcons.Restaurant, ColorBakery, "مواد غذائية")
            ),
            // Pizza only when explicitly pizza
            KeywordRule(
                listOf("بيتزا", "pizza"),
                CategoryVisualStyle("🍕", AppIcons.Restaurant, ColorDining, "مطاعم وضيافة")
            ),
            // Coffee & Tea
            KeywordRule(
                listOf("قهوه", "قهوة", "بن", "شاي", "كرك", "نسكافيه", "كابتشينو", "عصير", "مشروب", "coffee", "tea"),
                CategoryVisualStyle("☕", AppIcons.LocalCafe, ColorCafe, "مطاعم وضيافة")
            ),
            // Water
            KeywordRule(
                listOf("ماء", "مياه", "وايت", "تحليه", "تحلية", "قاروره", "قارورة", "water"),
                CategoryVisualStyle("💧", AppIcons.WaterDrop, ColorWater, "مواد غذائية")
            ),
            // Dairy & Breakfast
            KeywordRule(
                listOf("حليب", "لبن", "جبن", "زبادي", "قشطه", "قشطة", "بيض", "عسل", "سمن", "زبدة", "milk", "cheese"),
                CategoryVisualStyle("🥛", AppIcons.LocalCafe, ColorDairy, "مواد غذائية")
            ),
            // Meat, Poultry & Fish
            KeywordRule(
                listOf("لحم", "لحوم", "دجاج", "سمك", "تونه", "تونة", "مفروم", "كبده", "كبدة", "meat", "chicken", "fish"),
                CategoryVisualStyle("🥩", AppIcons.Restaurant, ColorMeat, "مواد غذائية")
            ),
            // Vegetables & Fruits
            KeywordRule(
                listOf(
                    "خضار", "خضروات", "طماط", "طماطم", "بطاط", "بصل", "ثوم", "خيار", "جزر",
                    "فواكه", "فاكهه", "موز", "تفاح", "برتقال", "مانجو", "عنب", "تمر", "رمان", "ليمون", "سلطه"
                ),
                CategoryVisualStyle("🥬", Icons.Default.ShoppingCart, ColorProduce, "مواد غذائية")
            ),
            // Restaurants & Dining
            KeywordRule(
                listOf("مطعم", "غداء", "عشاء", "فطور", "وجبه", "وجبة", "برجر", "شاورما", "بروست", "مندي", "مظبي", "سفري", "restaurant"),
                CategoryVisualStyle("🍽️", AppIcons.Restaurant, ColorDining, "مطاعم وضيافة")
            ),
            // Cooking Gas
            KeywordRule(
                listOf("غاز", "دبه", "دبة", "انبوبه", "أنبوبة", "اسطوانة"),
                CategoryVisualStyle("🔥", AppIcons.LocalGasStation, ColorGas, "وقود وطاقة")
            ),
            // Fuel & Petrol
            KeywordRule(
                listOf("بترول", "بنزين", "ديزل", "وقود", "محطه", "محطة", "سولار", "fuel", "petrol"),
                CategoryVisualStyle("⛽", AppIcons.LocalGasStation, ColorFuel, "وقود وطاقة")
            ),
            // Electricity & Solar
            KeywordRule(
                listOf("كهرباء", "كهربا", "ماطور", "مولد", "طاقه شمسيه", "طاقة شمسية", "بطاريه", "بطارية", "شحن كهرباء", "اناره"),
                CategoryVisualStyle("⚡", AppIcons.Bolt, ColorPower, "وقود وطاقة")
            ),
            // Internet & Telecom
            KeywordRule(
                listOf("انترنت", "نت", "واي فاي", "wifi", "رصيد", "باقه", "باقة", "شريحه", "شريحة", "اتصالات", "تلفون", "جوال", "عدن نت", "يمن موبايل", "سبافون"),
                CategoryVisualStyle("📶", AppIcons.Wifi, ColorTelecom, "فواتير واتصالات")
            ),
            // Health & Medicine
            KeywordRule(
                listOf("دواء", "ادويه", "أدوية", "صيدليه", "صيدلية", "علاج", "طبيب", "دكتور", "مستشفى", "عياده", "عيادة", "فحص", "تحليل", "اشعه", "نظارة", "اسنان", "pharmacy", "medicine"),
                CategoryVisualStyle("💊", AppIcons.LocalPharmacy, ColorHealth, "صحة ودواء")
            ),
            // Car & Transport
            KeywordRule(
                listOf("سياره", "سيارة", "مواصلات", "تاكسي", "باص", "مشوار", "اجره", "أجرة", "توصيل", "بنشر", "اطار", "إطار", "زيت سياره", "ميكانيكي", "غسيل سياره", "taxi", "car"),
                CategoryVisualStyle("🚗", AppIcons.DirectionsCar, ColorCar, "مواصلات وسيارة")
            ),
            // Home, Rent & Maintenance
            KeywordRule(
                listOf("ايجار", "إيجار", "سكن", "شقه", "شقة", "بيت", "منزل", "صيانه", "صيانة", "سباكه", "سباكة", "نجار", "اثاث", "أثاث", "مفروشات", "منظفات", "صابون", "تايد", "كلور", "غسيل", "rent", "home"),
                CategoryVisualStyle("🏠", Icons.Default.Home, ColorHome, "منزل وصيانة")
            ),
            // Tools & Repair
            KeywordRule(
                listOf("تصليح", "ادوات", "أدوات", "عده", "عدة", "مفك", "دهان", "بويه", "اسمنت"),
                CategoryVisualStyle("🛠️", Icons.Default.Build, ColorHome, "منزل وصيانة")
            ),
            // Groceries & Pantry
            KeywordRule(
                listOf("بقاله", "بقالة", "سوبرماركت", "مقاضي", "تموين", "مواد غذائيه", "رز", "سكر", "دقيق", "زيت", "معكرونة", "بهارات", "ملح", "معلبات", "grocery"),
                CategoryVisualStyle("🛒", Icons.Default.ShoppingCart, ColorGroceries, "مواد غذائية")
            ),
            // Education & Books
            KeywordRule(
                listOf("مدرسه", "مدرسة", "جامعه", "جامعة", "رسوم", "اقساط", "أقساط", "كتاب", "كتب", "دفتر", "دفاتر", "قرطاسيه", "قرطاسية", "قلم", "اقلام", "حقيبه مدرسيه", "school", "book"),
                CategoryVisualStyle("📚", AppIcons.School, ColorEdu, "تعليم وقرطاسية")
            ),
            // Clothes & Personal Care
            KeywordRule(
                listOf("ملابس", "ثوب", "قميص", "بنطلون", "فستان", "عبايه", "عباية", "حذاء", "احذيه", "شوز", "حلاق", "عطر", "كريم", "عنايه", "clothes"),
                CategoryVisualStyle("👔", AppIcons.Spa, ColorClothes, "ملابس وعناية")
            ),
            // Gifts & Kids
            KeywordRule(
                listOf("هديه", "هدية", "هدايا", "عيديه", "عيدية", "مناسبه", "عزومه", "ضيافه", "gift"),
                CategoryVisualStyle("🎁", AppIcons.EmojiEvents, ColorFamily, "أخرى")
            ),
            KeywordRule(
                listOf("اطفال", "أطفال", "طفل", "حفاضات", "بامبرز", "لعاب", "العاب"),
                CategoryVisualStyle("🧸", AppIcons.Spa, ColorFamily, "أخرى")
            ),
            // Bills & General Payments
            KeywordRule(
                listOf("فاتوره", "فاتورة", "فواتير", "سداد", "رسوم", "ضريبه", "دفع", "حواله", "تحويل", "قرض", "دين"),
                CategoryVisualStyle("💳", AppIcons.Payments, ColorTelecom, "فواتير واتصالات")
            )
        ).also { rules ->
            // Force eager pre-normalization once when RULES initializes
            rules.forEach { it.normalizedKeywordSet }
        }
    }

    fun visualFor(name: String, categoryGroup: String = ""): CategoryVisualStyle {
        val cacheKey = if (name.length <= 64 && categoryGroup.length <= 48) {
            "$name\u0000$categoryGroup"
        } else null
        if (cacheKey != null) {
            visualCache[cacheKey]?.let { return it }
        }

        val normItem = ArabicTextUtils.normalizeArabic(name)
        val normGroup = ArabicTextUtils.normalizeArabic(categoryGroup)

        val resolved = (if (normItem.isNotEmpty()) findMatchingRule(normItem) else null)
            ?: (if (normGroup.isNotEmpty()) findMatchingRule(normGroup) else null)
            ?: CategoryVisualStyle(
                emoji = "🧾",
                vector = AppIcons.ReceiptLong,
                accentColor = ColorDefault,
                suggestedGroup = categoryGroup.ifBlank { "أخرى" }
            )

        if (cacheKey != null) {
            visualCache[cacheKey] = resolved
        }
        return resolved
    }

    private fun findMatchingRule(normalizedText: String): CategoryVisualStyle? {
        val tokens = if (normalizedText.indexOf(' ') >= 0) normalizedText.split(' ') else listOf(normalizedText)
        // Exact token match first so "خبز" matches bread even before substring collisions
        for (rule in RULES) {
            val kwSet = rule.normalizedKeywordSet
            if (normalizedText in kwSet || tokens.any { it.isNotEmpty() && it in kwSet }) {
                return rule.style
            }
        }
        // Prefix or substring match second
        for (rule in RULES) {
            val kws = rule.normalizedKeywords
            for (i in kws.indices) {
                if (normalizedText.contains(kws[i])) {
                    return rule.style
                }
            }
        }
        return null
    }

    fun iconFor(name: String, categoryGroup: String = ""): String =
        visualFor(name, categoryGroup).emoji

    fun inferCategoryGroup(itemName: String): String {
        if (itemName.isBlank()) return ""
        return visualFor(itemName).suggestedGroup
    }

    fun isKnownCategoryGroup(text: String): Boolean {
        val norm = ArabicTextUtils.normalizeArabic(text)
        if (norm.isEmpty()) return false
        return norm in normalizedGroupSet
    }
}
