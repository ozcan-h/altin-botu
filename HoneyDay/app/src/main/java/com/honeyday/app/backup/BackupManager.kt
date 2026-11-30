package com.honeyday.app.backup

import android.content.Context
import android.net.Uri
import androidx.room.withTransaction
import com.honeyday.app.data.db.AccountEntity
import com.honeyday.app.data.db.BudgetEntity
import com.honeyday.app.data.db.CardPaymentEntity
import com.honeyday.app.data.db.CardTransactionEntity
import com.honeyday.app.data.db.CategoryEntity
import com.honeyday.app.data.db.CreditCardEntity
import com.honeyday.app.data.db.DebtEntity
import com.honeyday.app.data.db.DebtPaymentEntity
import com.honeyday.app.data.db.HoneyDayDatabase
import com.honeyday.app.data.db.ReceivableCollectionEntity
import com.honeyday.app.data.db.ReceivableEntity
import com.honeyday.app.data.db.RecurringPaymentEntity
import com.honeyday.app.data.db.ReminderEntity
import com.honeyday.app.data.db.SavingsGoalEntity
import com.honeyday.app.data.db.SavingsTransactionEntity
import com.honeyday.app.data.db.SpecialDateEntity
import com.honeyday.app.data.db.TransactionEntity
import com.honeyday.app.domain.ReminderScheduler
import com.honeyday.app.security.BackupCrypto
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import javax.inject.Inject
import javax.inject.Singleton

@Serializable
data class BackupPayload(
    val schemaVersion: Int,
    val exportedAt: Long,
    val accounts: List<AccountEntity>,
    val categories: List<CategoryEntity>,
    val transactions: List<TransactionEntity>,
    val debts: List<DebtEntity>,
    val debtPayments: List<DebtPaymentEntity>,
    val receivables: List<ReceivableEntity>,
    val receivableCollections: List<ReceivableCollectionEntity>,
    val creditCards: List<CreditCardEntity>,
    val cardTransactions: List<CardTransactionEntity>,
    val cardPayments: List<CardPaymentEntity>,
    val budgets: List<BudgetEntity>,
    val savingsGoals: List<SavingsGoalEntity>,
    val savingsTransactions: List<SavingsTransactionEntity>,
    val reminders: List<ReminderEntity>,
    val recurringPayments: List<RecurringPaymentEntity>,
    val specialDates: List<SpecialDateEntity>,
)

/** Dosya kabı: şifreli yedekte [payload] yoktur, [data] alanı şifreli JSON'dur. */
@Serializable
data class BackupFile(
    val format: String,
    val version: Int = 1,
    val encrypted: Boolean,
    val kdf: String? = null,
    val iterations: Int? = null,
    val salt: String? = null,
    val iv: String? = null,
    val data: String? = null,
    val payload: BackupPayload? = null,
)

class BackupException(message: String) : Exception(message)

object BackupCodec {
    const val FORMAT = "honeyday-backup"
    val json = Json { ignoreUnknownKeys = true; encodeDefaults = true; prettyPrint = false }

    fun encode(payload: BackupPayload, password: CharArray?): String {
        val file = if (password != null && password.isNotEmpty()) {
            val plain = json.encodeToString(BackupPayload.serializer(), payload).toByteArray(Charsets.UTF_8)
            val sealed = BackupCrypto.encrypt(plain, password)
            BackupFile(FORMAT, encrypted = true, kdf = "PBKDF2WithHmacSHA256/AES-256-GCM", iterations = sealed.iterations,
                salt = sealed.salt, iv = sealed.iv, data = sealed.data)
        } else {
            BackupFile(FORMAT, encrypted = false, payload = payload)
        }
        return json.encodeToString(BackupFile.serializer(), file)
    }

    fun isEncrypted(text: String): Boolean = parseFile(text).encrypted

    private fun parseFile(text: String): BackupFile {
        val file = try { json.decodeFromString(BackupFile.serializer(), text) } catch (e: Exception) {
            throw BackupException("Dosya bir HoneyDay yedeği değil veya bozuk")
        }
        if (file.format != FORMAT) throw BackupException("Dosya bir HoneyDay yedeği değil")
        return file
    }

    fun decode(text: String, password: CharArray?): BackupPayload {
        val file = parseFile(text)
        val payload = if (file.encrypted) {
            if (password == null || password.isEmpty()) throw BackupException("Bu yedek şifreli; parola gerekli")
            val plain = try {
                BackupCrypto.decrypt(
                    BackupCrypto.Sealed(file.salt!!, file.iv!!, file.data!!, file.iterations ?: BackupCrypto.ITERATIONS), password,
                )
            } catch (e: BackupCrypto.WrongPasswordException) {
                throw BackupException("Parola hatalı veya yedek dosyası bozuk")
            }
            json.decodeFromString(BackupPayload.serializer(), plain.toString(Charsets.UTF_8))
        } else file.payload ?: throw BackupException("Yedek içeriği boş")
        if (payload.schemaVersion > HoneyDayDatabase.VERSION) {
            throw BackupException("Bu yedek uygulamanın daha yeni bir sürümüyle oluşturulmuş")
        }
        return payload
    }
}

@Singleton
class BackupManager @Inject constructor(
    @ApplicationContext private val context: Context,
    private val db: HoneyDayDatabase,
    private val scheduler: ReminderScheduler,
) {
    suspend fun createPayload(): BackupPayload = withContext(Dispatchers.IO) {
        db.withTransaction {
            BackupPayload(
                schemaVersion = HoneyDayDatabase.VERSION,
                exportedAt = System.currentTimeMillis(),
                accounts = db.accountDao().getAll(),
                categories = db.categoryDao().getAll(),
                transactions = db.transactionDao().getAll(),
                debts = db.debtDao().getAll(),
                debtPayments = db.debtDao().getAllPayments(),
                receivables = db.receivableDao().getAll(),
                receivableCollections = db.receivableDao().getAllCollections(),
                creditCards = db.cardDao().getAll(),
                cardTransactions = db.cardDao().getAllTransactions(),
                cardPayments = db.cardDao().getAllPayments(),
                budgets = db.budgetDao().getAll(),
                savingsGoals = db.savingsDao().getAllGoals(),
                savingsTransactions = db.savingsDao().getAllTransactions(),
                reminders = db.reminderDao().getAll(),
                recurringPayments = db.recurringPaymentDao().getAll(),
                specialDates = db.specialDateDao().getAll(),
            )
        }
    }

    suspend fun export(uri: Uri, password: CharArray?) = withContext(Dispatchers.IO) {
        val text = BackupCodec.encode(createPayload(), password)
        context.contentResolver.openOutputStream(uri, "wt")?.use { it.write(text.toByteArray(Charsets.UTF_8)) }
            ?: throw BackupException("Dosyaya yazılamadı")
    }

    suspend fun readText(uri: Uri): String = withContext(Dispatchers.IO) {
        context.contentResolver.openInputStream(uri)?.use { it.readBytes().toString(Charsets.UTF_8) }
            ?: throw BackupException("Dosya okunamadı")
    }

    suspend fun restore(text: String, password: CharArray?) = withContext(Dispatchers.IO) {
        val payload = BackupCodec.decode(text, password)
        val oldReminderIds = db.reminderDao().getAll().map { it.id }
        replaceAll(db, payload)
        oldReminderIds.forEach { scheduler.cancel(it) }
        scheduler.rescheduleAll()
    }

    suspend fun wipeAll() = withContext(Dispatchers.IO) {
        val oldReminderIds = db.reminderDao().getAll().map { it.id }
        db.withTransaction {
            deleteAll(db)
            db.categoryDao().insertAll(com.honeyday.app.data.db.DefaultCategories.all)
        }
        oldReminderIds.forEach { scheduler.cancel(it) }
    }

    companion object {
        suspend fun deleteAll(db: HoneyDayDatabase) {
            db.reminderDao().deleteAll()
            db.transactionDao().deleteAll()
            db.debtDao().deleteAllPayments()
            db.receivableDao().deleteAllCollections()
            db.cardDao().deleteAllTransactions()
            db.cardDao().deleteAllPayments()
            db.savingsDao().deleteAllTransactions()
            db.budgetDao().deleteAll()
            db.recurringPaymentDao().deleteAll()
            db.debtDao().deleteAll()
            db.receivableDao().deleteAll()
            db.cardDao().deleteAll()
            db.savingsDao().deleteAllGoals()
            db.specialDateDao().deleteAll()
            db.accountDao().deleteAll()
            db.categoryDao().deleteAll()
        }

        /** Mevcut verileri tek transaction içinde yedekteki verilerle değiştirir. */
        suspend fun replaceAll(db: HoneyDayDatabase, p: BackupPayload) = db.withTransaction {
            deleteAll(db)
            db.categoryDao().insertAll(p.categories)
            db.accountDao().insertAll(p.accounts)
            db.recurringPaymentDao().insertAll(p.recurringPayments)
            db.transactionDao().insertAll(p.transactions)
            db.debtDao().insertAll(p.debts)
            db.debtDao().insertAllPayments(p.debtPayments)
            db.receivableDao().insertAll(p.receivables)
            db.receivableDao().insertAllCollections(p.receivableCollections)
            db.cardDao().insertAll(p.creditCards)
            db.cardDao().insertAllTransactions(p.cardTransactions)
            db.cardDao().insertAllPayments(p.cardPayments)
            db.budgetDao().insertAll(p.budgets)
            db.savingsDao().insertAllGoals(p.savingsGoals)
            db.savingsDao().insertAllTransactions(p.savingsTransactions)
            val (roots, children) = p.reminders.partition { it.parentId == null }
            db.reminderDao().insertAll(roots)
            db.reminderDao().insertAll(children)
            db.specialDateDao().insertAll(p.specialDates)
        }
    }
}
