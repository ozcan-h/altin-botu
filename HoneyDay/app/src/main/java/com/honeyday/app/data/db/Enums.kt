package com.honeyday.app.data.db

enum class AccountType(val label: String) {
    CHECKING("Vadesiz hesap"),
    DEPOSIT("Vadeli / birikim hesabı"),
    CASH("Nakit"),
    OTHER("Diğer"),
}

enum class CategoryKind { INCOME, EXPENSE, DEBT }

enum class TxType(val label: String) {
    INCOME("Gelir"),
    EXPENSE("Gider"),
    TRANSFER("Transfer"),
}

enum class CardTxType(val label: String) {
    PURCHASE("Harcama"),
    REFUND("İade / İptal"),
}

enum class ReminderCategory(val label: String, val emoji: String) {
    BILL("Fatura ödeme", "🧾"),
    CARD_PAYMENT("Kredi kartı ödeme", "💳"),
    DEBT_PAYMENT("Borç ödeme", "🤝"),
    PAYDAY("Maaş günü", "💰"),
    BIRTHDAY("Doğum günü", "🎂"),
    ANNIVERSARY("Yıl dönümü", "💝"),
    APPOINTMENT("Randevu", "📅"),
    SHOPPING("Alışveriş", "🛍️"),
    PERSONAL("Kişisel hatırlatma", "🍯"),
    OTHER("Diğer", "🐝"),
}

enum class SpecialDateType(val label: String, val emoji: String) {
    BIRTHDAY("Doğum günü", "🎂"),
    ANNIVERSARY("Yıl dönümü", "💝"),
    OTHER("Özel gün", "🌼"),
}
