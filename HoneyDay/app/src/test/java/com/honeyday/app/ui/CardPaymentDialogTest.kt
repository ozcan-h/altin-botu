package com.honeyday.app.ui

import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import com.honeyday.app.account
import com.honeyday.app.card
import com.honeyday.app.data.db.CardTransactionEntity
import com.honeyday.app.data.db.CardTxType
import com.honeyday.app.domain.CardCalculator
import com.honeyday.app.tl
import com.honeyday.app.ui.screens.cards.CardPaymentDialog
import com.honeyday.app.ui.theme.HoneyDayTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.time.LocalDate

/** Kart ödemesinde istenen tutarın yazılabildiğini ve kısayolların tutarı doldurduğunu doğrular. */
@RunWith(RobolectricTestRunner::class)
class CardPaymentDialogTest {
    @get:Rule val compose = createComposeRule()

    private val summary = CardCalculator.summarize(
        card(statementDay = 1, dueDay = 28, minPct = 20),
        listOf(CardTransactionEntity(1, 1, "Alışveriş", tl(5_000), LocalDate.now().minusMonths(1), CardTxType.PURCHASE, 10)),
        emptyList(), LocalDate.now(),
    )

    private fun show(onPay: (Long) -> Unit) = compose.setContent {
        HoneyDayTheme { CardPaymentDialog(summary, listOf(account(1, tl(10_000))), {}, { _, amount, _, _ -> onPay(amount) }) }
    }

    @Test fun `istenen tutar yazilarak odeme yapilir`() {
        var paid = -1L
        show { paid = it }
        compose.onNodeWithText("Ödenecek tutar (istediğin tutarı yaz)").performTextInput("1.234,56")
        compose.onNodeWithText("Öde").performClick()
        assertEquals(123_456L, paid)
    }

    @Test fun `asgari kisayolu tutari doldurur`() {
        var paid = -1L
        show { paid = it }
        compose.onNodeWithText("Asgari", substring = true).performScrollTo().performClick()
        compose.onNodeWithText("Öde").performClick()
        assertEquals(summary.minimumPayment, paid)
        assertEquals(tl(1_000), paid)
    }

    @Test fun `bos tutarla odeme yapilmaz`() {
        var paid = -1L
        show { paid = it }
        compose.onNodeWithText("Öde").performClick()
        compose.onNodeWithText("Geçerli bir tutar girin").assertExists()
        assertEquals(-1L, paid)
    }
}
