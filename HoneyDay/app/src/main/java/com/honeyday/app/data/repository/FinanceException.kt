package com.honeyday.app.data.repository

/** Kullanıcıya gösterilecek doğrulama / iş kuralı hatası. */
class FinanceException(message: String) : Exception(message)

internal fun require(condition: Boolean, message: () -> String) {
    if (!condition) throw FinanceException(message())
}
