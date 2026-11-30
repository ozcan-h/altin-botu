package com.honeyday.app.security

import com.honeyday.app.backup.BackupCodec
import com.honeyday.app.backup.BackupException
import com.honeyday.app.backup.BackupPayload
import com.honeyday.app.d
import com.honeyday.app.data.db.AccountEntity
import com.honeyday.app.data.db.AccountType
import com.honeyday.app.data.db.DefaultCategories
import com.honeyday.app.data.db.TransactionEntity
import com.honeyday.app.data.db.TxType
import com.honeyday.app.tl
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

class SecurityTest {
    @Test fun `PIN hash doğrulanır ve düz metin saklanmaz`() {
        val salt = PinHasher.newSalt()
        val hash = PinHasher.hash("2468", salt)
        assertNotEquals("2468", hash)
        assertTrue(PinHasher.verify("2468", salt, hash))
        assertFalse(PinHasher.verify("2469", salt, hash))
        assertNotEquals(hash, PinHasher.hash("2468", PinHasher.newSalt()))
        assertTrue(PinHasher.isValidPin("123456"))
        assertFalse(PinHasher.isValidPin("123"))
        assertFalse(PinHasher.isValidPin("12a4"))
    }

    @Test fun `AES-GCM şifreleme gidiş-dönüş ve yanlış parola`() {
        val plain = "Gizli finans verisi 🍯".toByteArray()
        val sealed = BackupCrypto.encrypt(plain, "parola123".toCharArray(), iterations = 1_000)
        assertEquals("Gizli finans verisi 🍯", String(BackupCrypto.decrypt(sealed, "parola123".toCharArray())))
        try { BackupCrypto.decrypt(sealed, "yanlis".toCharArray()); fail() } catch (e: BackupCrypto.WrongPasswordException) { }
    }

    private fun payload() = BackupPayload(
        schemaVersion = 1, exportedAt = 0,
        accounts = listOf(AccountEntity(1, "Maaş", "Ziraat", AccountType.CHECKING, tl(1_000), createdAt = d("2026-01-01"))),
        categories = DefaultCategories.all,
        transactions = listOf(TransactionEntity(1, "Market", tl(250), d("2026-11-07"), TxType.EXPENSE, 10, 1, createdAt = 5)),
        debts = emptyList(), debtPayments = emptyList(), receivables = emptyList(), receivableCollections = emptyList(),
        creditCards = emptyList(), cardTransactions = emptyList(), cardPayments = emptyList(), budgets = emptyList(),
        savingsGoals = emptyList(), savingsTransactions = emptyList(), reminders = emptyList(), recurringPayments = emptyList(), specialDates = emptyList(),
    )

    @Test fun `şifreli yedek kodlanır ve çözülür`() {
        val text = BackupCodec.encode(payload(), "parola123".toCharArray())
        assertTrue(BackupCodec.isEncrypted(text))
        assertFalse(text.contains("Market")) // veri düz metin olarak görünmez
        val back = BackupCodec.decode(text, "parola123".toCharArray())
        assertEquals(payload(), back)
        try { BackupCodec.decode(text, "yanlis".toCharArray()); fail() } catch (e: BackupException) { }
        try { BackupCodec.decode(text, null); fail() } catch (e: BackupException) { }
    }

    @Test fun `şifresiz JSON dışa aktarım okunabilir`() {
        val text = BackupCodec.encode(payload(), null)
        assertFalse(BackupCodec.isEncrypted(text))
        assertTrue(text.contains("\"date\":\"2026-11-07\""))
        assertEquals(payload(), BackupCodec.decode(text, null))
    }

    @Test fun `geçersiz dosya reddedilir`() {
        try { BackupCodec.decode("{\"hello\":1}", null); fail() } catch (e: BackupException) { }
        try { BackupCodec.decode("bozuk", null); fail() } catch (e: BackupException) { }
    }
}
