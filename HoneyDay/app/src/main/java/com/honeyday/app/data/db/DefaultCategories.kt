package com.honeyday.app.data.db

/** Sabit kimlikli varsayılan kategoriler (yedek/geri yükleme ve demo verisi için kararlı). */
object DefaultCategories {
    // Gelir
    const val SALARY = 1L
    const val EXTRA_INCOME = 2L
    const val BONUS = 3L
    const val GIFT = 4L
    const val OTHER_INCOME = 5L

    // Gider
    const val MARKET = 10L
    const val SHOPPING = 11L
    const val TRANSPORT = 12L
    const val BILLS = 13L
    const val RENT = 14L
    const val HEALTH = 15L
    const val ENTERTAINMENT = 16L
    const val FOOD = 17L
    const val CLOTHING = 18L
    const val EDUCATION = 19L
    const val OTHER_EXPENSE = 20L

    // Borç kategorileri
    const val DEBT_PERSONAL = 30L
    const val DEBT_FAMILY = 31L
    const val DEBT_BANK = 32L
    const val DEBT_SHOP = 33L
    const val DEBT_OTHER = 34L

    val all: List<CategoryEntity> = listOf(
        CategoryEntity(SALARY, "Maaş", CategoryKind.INCOME, "salary", true),
        CategoryEntity(EXTRA_INCOME, "Ek gelir", CategoryKind.INCOME, "extra", true),
        CategoryEntity(BONUS, "Prim", CategoryKind.INCOME, "bonus", true),
        CategoryEntity(GIFT, "Hediye", CategoryKind.INCOME, "gift", true),
        CategoryEntity(OTHER_INCOME, "Diğer", CategoryKind.INCOME, "other", true),
        CategoryEntity(MARKET, "Market", CategoryKind.EXPENSE, "market", true),
        CategoryEntity(SHOPPING, "Alışveriş", CategoryKind.EXPENSE, "shopping", true),
        CategoryEntity(TRANSPORT, "Ulaşım", CategoryKind.EXPENSE, "transport", true),
        CategoryEntity(BILLS, "Fatura", CategoryKind.EXPENSE, "bills", true),
        CategoryEntity(RENT, "Kira", CategoryKind.EXPENSE, "rent", true),
        CategoryEntity(HEALTH, "Sağlık", CategoryKind.EXPENSE, "health", true),
        CategoryEntity(ENTERTAINMENT, "Eğlence", CategoryKind.EXPENSE, "fun", true),
        CategoryEntity(FOOD, "Yemek", CategoryKind.EXPENSE, "food", true),
        CategoryEntity(CLOTHING, "Giyim", CategoryKind.EXPENSE, "clothing", true),
        CategoryEntity(EDUCATION, "Eğitim", CategoryKind.EXPENSE, "education", true),
        CategoryEntity(OTHER_EXPENSE, "Diğer", CategoryKind.EXPENSE, "other", true),
        CategoryEntity(DEBT_PERSONAL, "Kişisel", CategoryKind.DEBT, "person", true),
        CategoryEntity(DEBT_FAMILY, "Aile", CategoryKind.DEBT, "family", true),
        CategoryEntity(DEBT_BANK, "Banka / Kredi", CategoryKind.DEBT, "bank", true),
        CategoryEntity(DEBT_SHOP, "Esnaf / Mağaza", CategoryKind.DEBT, "shop", true),
        CategoryEntity(DEBT_OTHER, "Diğer", CategoryKind.DEBT, "other", true),
    )
}
