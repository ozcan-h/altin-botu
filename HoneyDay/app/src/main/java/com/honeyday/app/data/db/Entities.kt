@file:UseSerializers(LocalDateSerializer::class)

package com.honeyday.app.data.db

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import com.honeyday.app.core.RepeatType
import kotlinx.serialization.Serializable
import kotlinx.serialization.UseSerializers
import java.time.LocalDate

/*
 * Tüm tutarlar kuruş cinsinden Long'dur ve her zaman pozitiftir (yön, kayıt türüyle belirlenir).
 * Bakiyeler ve borç kalanları SAKLANMAZ; hareketlerden hesaplanır. Böylece aynı tutarın
 * iki kez sayılması ya da tutarsız bakiye oluşması mümkün değildir.
 */

@Serializable
@Entity(tableName = "accounts")
data class AccountEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val bankName: String,
    val type: AccountType,
    val initialBalance: Long,
    val isArchived: Boolean = false,
    val createdAt: LocalDate,
)

@Serializable
@Entity(tableName = "categories", indices = [Index("kind")])
data class CategoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val kind: CategoryKind,
    val iconKey: String,
    val isDefault: Boolean = false,
)

@Serializable
@Entity(
    tableName = "transactions",
    foreignKeys = [
        ForeignKey(AccountEntity::class, ["id"], ["accountId"], onDelete = ForeignKey.RESTRICT),
        ForeignKey(AccountEntity::class, ["id"], ["toAccountId"], onDelete = ForeignKey.RESTRICT),
        ForeignKey(CategoryEntity::class, ["id"], ["categoryId"], onDelete = ForeignKey.RESTRICT),
        ForeignKey(RecurringPaymentEntity::class, ["id"], ["recurringPaymentId"], onDelete = ForeignKey.SET_NULL),
    ],
    indices = [Index("accountId"), Index("toAccountId"), Index("categoryId"), Index("date"), Index("recurringPaymentId")],
)
data class TransactionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val amount: Long,
    val date: LocalDate,
    val type: TxType,
    val categoryId: Long?,
    /** Gelir/giderde ilgili hesap; transferde kaynak hesap. */
    val accountId: Long,
    /** Yalnızca transferlerde hedef hesap. */
    val toAccountId: Long? = null,
    val description: String = "",
    val recurringPaymentId: Long? = null,
    val createdAt: Long = System.currentTimeMillis(),
)

@Serializable
@Entity(
    tableName = "debts",
    foreignKeys = [
        ForeignKey(AccountEntity::class, ["id"], ["accountId"], onDelete = ForeignKey.RESTRICT),
        ForeignKey(CategoryEntity::class, ["id"], ["categoryId"], onDelete = ForeignKey.RESTRICT),
    ],
    indices = [Index("accountId"), Index("categoryId")],
)
data class DebtEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val creditor: String,
    val amount: Long,
    val date: LocalDate,
    val dueDate: LocalDate? = null,
    val description: String = "",
    val categoryId: Long? = null,
    /** Borç olarak alınan para bir hesaba girdiyse o hesap (opsiyonel). */
    val accountId: Long? = null,
    val createdAt: Long = System.currentTimeMillis(),
)

@Serializable
@Entity(
    tableName = "debt_payments",
    foreignKeys = [
        ForeignKey(DebtEntity::class, ["id"], ["debtId"], onDelete = ForeignKey.CASCADE),
        ForeignKey(AccountEntity::class, ["id"], ["accountId"], onDelete = ForeignKey.RESTRICT),
    ],
    indices = [Index("debtId"), Index("accountId")],
)
data class DebtPaymentEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val debtId: Long,
    val amount: Long,
    val date: LocalDate,
    /** Ödemenin yapıldığı hesap (opsiyonel; boşsa hesap bakiyesi etkilenmez). */
    val accountId: Long? = null,
    val note: String = "",
)

@Serializable
@Entity(
    tableName = "receivables",
    foreignKeys = [ForeignKey(AccountEntity::class, ["id"], ["accountId"], onDelete = ForeignKey.RESTRICT)],
    indices = [Index("accountId")],
)
data class ReceivableEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val debtor: String,
    val amount: Long,
    val date: LocalDate,
    val expectedDate: LocalDate? = null,
    val description: String = "",
    /** Borç verilen para bir hesaptan çıktıysa o hesap (opsiyonel). */
    val accountId: Long? = null,
    val createdAt: Long = System.currentTimeMillis(),
)

@Serializable
@Entity(
    tableName = "receivable_collections",
    foreignKeys = [
        ForeignKey(ReceivableEntity::class, ["id"], ["receivableId"], onDelete = ForeignKey.CASCADE),
        ForeignKey(AccountEntity::class, ["id"], ["accountId"], onDelete = ForeignKey.RESTRICT),
    ],
    indices = [Index("receivableId"), Index("accountId")],
)
data class ReceivableCollectionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val receivableId: Long,
    val amount: Long,
    val date: LocalDate,
    val accountId: Long? = null,
    val note: String = "",
)

@Serializable
@Entity(tableName = "credit_cards")
data class CreditCardEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val bankName: String,
    val cardName: String,
    val limit: Long,
    /**
     * Kart uygulamaya eklenirken mevcut olan toplam borç. Kesilmiş ekstreye ait olmayan kısmı,
     * kartın eklendiği tarihten sonraki ilk ekstreye yansır.
     */
    val openingDebt: Long = 0,
    /** [openingDebt] içinden, kart eklenirken zaten kesilmiş ve henüz ödenmemiş son ekstreye ait kısım. */
    @androidx.room.ColumnInfo(defaultValue = "0")
    val openingStatementDebt: Long = 0,
    /** Ekstre kesim günü (1-31; kısa aylarda ayın son gününe çekilir). */
    val statementDay: Int,
    /** Son ödeme günü (1-31). */
    val dueDay: Int,
    /** Asgari ödeme oranı (%). */
    val minPaymentPercent: Int = 20,
    val colorIndex: Int = 0,
    val isArchived: Boolean = false,
    val createdAt: LocalDate,
)

@Serializable
@Entity(
    tableName = "card_transactions",
    foreignKeys = [
        ForeignKey(CreditCardEntity::class, ["id"], ["cardId"], onDelete = ForeignKey.RESTRICT),
        ForeignKey(CategoryEntity::class, ["id"], ["categoryId"], onDelete = ForeignKey.RESTRICT),
    ],
    indices = [Index("cardId"), Index("categoryId"), Index("date")],
)
data class CardTransactionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val cardId: Long,
    val title: String,
    val amount: Long,
    val date: LocalDate,
    val type: CardTxType,
    val categoryId: Long?,
    val description: String = "",
    val createdAt: Long = System.currentTimeMillis(),
    /** Taksit sayısı (1 = tek çekim). [amount] her zaman toplam tutardır. */
    @androidx.room.ColumnInfo(defaultValue = "1")
    val installments: Int = 1,
)

@Serializable
@Entity(
    tableName = "card_payments",
    foreignKeys = [
        ForeignKey(CreditCardEntity::class, ["id"], ["cardId"], onDelete = ForeignKey.RESTRICT),
        ForeignKey(AccountEntity::class, ["id"], ["accountId"], onDelete = ForeignKey.RESTRICT),
    ],
    indices = [Index("cardId"), Index("accountId"), Index("date")],
)
data class CardPaymentEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val cardId: Long,
    val accountId: Long,
    val amount: Long,
    val date: LocalDate,
    val note: String = "",
)

@Serializable
@Entity(
    tableName = "budgets",
    foreignKeys = [ForeignKey(CategoryEntity::class, ["id"], ["categoryId"], onDelete = ForeignKey.CASCADE)],
    indices = [Index("categoryId", unique = true)],
)
data class BudgetEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val categoryId: Long,
    val monthlyLimit: Long,
)

@Serializable
@Entity(tableName = "savings_goals")
data class SavingsGoalEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val targetAmount: Long,
    val targetDate: LocalDate? = null,
    val description: String = "",
    val createdAt: LocalDate,
)

@Serializable
@Entity(
    tableName = "savings_transactions",
    foreignKeys = [ForeignKey(SavingsGoalEntity::class, ["id"], ["goalId"], onDelete = ForeignKey.CASCADE)],
    indices = [Index("goalId")],
)
data class SavingsTransactionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val goalId: Long,
    /** Pozitif: birikime ekleme, negatif: birikimden çıkarma. */
    val amount: Long,
    val date: LocalDate,
    val note: String = "",
)

@Serializable
@Entity(
    tableName = "reminders",
    foreignKeys = [
        ForeignKey(DebtEntity::class, ["id"], ["debtId"], onDelete = ForeignKey.SET_NULL),
        ForeignKey(ReceivableEntity::class, ["id"], ["receivableId"], onDelete = ForeignKey.SET_NULL),
        ForeignKey(ReminderEntity::class, ["id"], ["parentId"], onDelete = ForeignKey.SET_NULL),
    ],
    indices = [Index("debtId"), Index("receivableId"), Index("parentId"), Index("date")],
)
data class ReminderEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val description: String = "",
    /** İlk etkinlik tarihi (tekrarlar bu tarihten hesaplanır). */
    val date: LocalDate,
    /** Gün içi dakika (09:30 -> 570). */
    val timeMinutes: Int,
    val category: ReminderCategory,
    /** Etkinlikten kaç dakika önce bildirim gönderileceği. */
    val notifyOffsetMinutes: Int = 0,
    val repeat: RepeatType = RepeatType.NONE,
    val repeatInterval: Int = 1,
    val isCompleted: Boolean = false,
    val completedAt: Long? = null,
    /** Bildirimi gönderilmiş son tekrar tarihi (çift bildirim önleme). */
    val lastNotifiedDate: LocalDate? = null,
    /** Tamamlanmış son tekrar tarihi (tekrarlayanlar için). */
    val lastCompletedDate: LocalDate? = null,
    /** Tamamlanan tekrar kopyalarında ana hatırlatıcı. */
    val parentId: Long? = null,
    val debtId: Long? = null,
    val receivableId: Long? = null,
    val createdAt: Long = System.currentTimeMillis(),
)

@Serializable
@Entity(
    tableName = "recurring_payments",
    foreignKeys = [
        ForeignKey(AccountEntity::class, ["id"], ["accountId"], onDelete = ForeignKey.SET_NULL),
        ForeignKey(CategoryEntity::class, ["id"], ["categoryId"], onDelete = ForeignKey.SET_NULL),
    ],
    indices = [Index("accountId"), Index("categoryId")],
)
data class RecurringPaymentEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val amount: Long,
    val categoryId: Long?,
    val accountId: Long?,
    val startDate: LocalDate,
    val repeat: RepeatType,
    val repeatInterval: Int = 1,
    /** Planın bitiş (son ödeme) tarihi; boşsa süresiz. */
    val endDate: LocalDate? = null,
    /** Sıradaki ödenmemiş tekrarın sırası (0 = başlangıç tarihi). */
    val paidCount: Int = 0,
    val nextDueDate: LocalDate,
    val notifyDaysBefore: Int = 1,
    val notifyEnabled: Boolean = true,
    val isActive: Boolean = true,
    val lastNotifiedDue: LocalDate? = null,
)

@Serializable
@Entity(tableName = "special_dates")
data class SpecialDateEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val type: SpecialDateType,
    val month: Int,
    val day: Int,
    val year: Int? = null,
    val notifyDaysBefore: Int = 1,
    val note: String = "",
)
