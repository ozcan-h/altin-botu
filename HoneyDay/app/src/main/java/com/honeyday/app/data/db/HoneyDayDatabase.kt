package com.honeyday.app.data.db

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        AccountEntity::class,
        CategoryEntity::class,
        TransactionEntity::class,
        DebtEntity::class,
        DebtPaymentEntity::class,
        ReceivableEntity::class,
        ReceivableCollectionEntity::class,
        CreditCardEntity::class,
        CardTransactionEntity::class,
        CardPaymentEntity::class,
        BudgetEntity::class,
        SavingsGoalEntity::class,
        SavingsTransactionEntity::class,
        ReminderEntity::class,
        RecurringPaymentEntity::class,
        SpecialDateEntity::class,
    ],
    version = HoneyDayDatabase.VERSION,
    exportSchema = true,
)
@TypeConverters(Converters::class)
abstract class HoneyDayDatabase : RoomDatabase() {
    abstract fun accountDao(): AccountDao
    abstract fun categoryDao(): CategoryDao
    abstract fun transactionDao(): TransactionDao
    abstract fun debtDao(): DebtDao
    abstract fun receivableDao(): ReceivableDao
    abstract fun cardDao(): CardDao
    abstract fun budgetDao(): BudgetDao
    abstract fun savingsDao(): SavingsDao
    abstract fun reminderDao(): ReminderDao
    abstract fun recurringPaymentDao(): RecurringPaymentDao
    abstract fun specialDateDao(): SpecialDateDao

    companion object {
        const val VERSION = 3
        const val NAME = "honeyday.db"

        /** v1 → v2: kart harcamalarına taksit sayısı eklendi (mevcut kayıtlar tek çekim kabul edilir). */
        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE card_transactions ADD COLUMN installments INTEGER NOT NULL DEFAULT 1")
            }
        }

        /**
         * v2 → v3: kart eklenirken girilen mevcut borcun kesilmiş ekstreye ait kısmı. Varsayılan 0:
         * mevcut borç, kartın eklendiği tarihten sonraki ilk ekstreye yansır (yanlış "gecikti" uyarısı oluşmaz).
         */
        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE credit_cards ADD COLUMN openingStatementDebt INTEGER NOT NULL DEFAULT 0")
            }
        }

        /**
         * Şema değişikliklerinde yeni Migration nesneleri buraya eklenir; şema JSON'ları
         * app/schemas klasörüne dışa aktarılır. Yıkıcı (veri silen) geçiş KULLANILMAZ.
         */
        val MIGRATIONS: Array<Migration> = arrayOf(MIGRATION_1_2, MIGRATION_2_3)

        /** Veritabanı ilk oluşturulduğunda varsayılan kategorileri ekler. */
        val SEED_CALLBACK = object : Callback() {
            override fun onCreate(db: SupportSQLiteDatabase) {
                DefaultCategories.all.forEach { c ->
                    db.execSQL(
                        "INSERT INTO categories (id, name, kind, iconKey, isDefault) VALUES (?, ?, ?, ?, 1)",
                        arrayOf<Any>(c.id, c.name, c.kind.name, c.iconKey),
                    )
                }
            }
        }
    }
}
