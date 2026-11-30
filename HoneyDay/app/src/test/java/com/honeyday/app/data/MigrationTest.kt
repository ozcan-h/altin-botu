package com.honeyday.app.data

import androidx.room.testing.MigrationTestHelper
import androidx.test.platform.app.InstrumentationRegistry
import com.honeyday.app.data.db.HoneyDayDatabase
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** v1 veritabanındaki kart harcamalarının v2'ye (taksit alanı) veri kaybı olmadan taşındığını doğrular. */
@RunWith(RobolectricTestRunner::class)
class MigrationTest {
    @get:Rule val helper = MigrationTestHelper(InstrumentationRegistry.getInstrumentation(), HoneyDayDatabase::class.java)

    @Test fun `v1den v2ye gecis mevcut kart harcamalarini tek cekim olarak korur`() {
        helper.createDatabase("migration-test", 1).apply {
            execSQL("INSERT INTO credit_cards (id, bankName, cardName, `limit`, openingDebt, statementDay, dueDay, minPaymentPercent, colorIndex, isArchived, createdAt) VALUES (1, 'QNB', 'Bonus', 4000000, 0, 20, 30, 20, 0, 0, 20000)")
            execSQL("INSERT INTO card_transactions (id, cardId, title, amount, date, type, categoryId, description, createdAt) VALUES (1, 1, 'Elbise', 189900, 20400, 'PURCHASE', NULL, '', 1)")
            close()
        }
        val db = helper.runMigrationsAndValidate("migration-test", 2, true, HoneyDayDatabase.MIGRATION_1_2)
        db.query("SELECT title, amount, installments FROM card_transactions WHERE id = 1").use { c ->
            c.moveToFirst()
            assertEquals("Elbise", c.getString(0))
            assertEquals(189_900L, c.getLong(1))
            assertEquals(1, c.getInt(2))
        }
    }

    @Test fun `v2den v3e gecis kartlari korur ve ekstre borcunu sifir yapar`() {
        helper.createDatabase("migration-test-3", 2).apply {
            execSQL("INSERT INTO credit_cards (id, bankName, cardName, `limit`, openingDebt, statementDay, dueDay, minPaymentPercent, colorIndex, isArchived, createdAt) VALUES (1, 'QNB', 'Bonus', 6000000, 3300000, 10, 20, 20, 0, 0, 20422)")
            close()
        }
        val db = helper.runMigrationsAndValidate("migration-test-3", 3, true, HoneyDayDatabase.MIGRATION_2_3)
        db.query("SELECT openingDebt, openingStatementDebt FROM credit_cards WHERE id = 1").use { c ->
            c.moveToFirst()
            assertEquals(3_300_000L, c.getLong(0))
            assertEquals(0L, c.getLong(1))
        }
    }
}
