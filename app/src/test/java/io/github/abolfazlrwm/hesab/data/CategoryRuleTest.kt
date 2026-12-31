package io.github.abolfazlrwm.hesab.data

import android.app.Application
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.abolfazlrwm.hesab.sms.RawSms
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
@Config(application = Application::class, sdk = [34])
class CategoryRuleTest {
    private lateinit var database: HesabDatabase
    private lateinit var repository: TransactionRepository
    private var time = 1_765_000_000_000L

    @Before
    fun setUp() {
        database = HesabDatabase.inMemory(ApplicationProvider.getApplicationContext())
        repository = TransactionRepository(database, "test")
    }

    @After
    fun tearDown() = database.close()

    /** Records one more payment to [destination], a minute after the last one. */
    private suspend fun pay(destination: String): TransactionEntity {
        time += 60_000
        val body = "انتقال مبلغ 1,000,000 ریال از حساب 0101234567890 به $destination\nمانده 5,000,000 ریال"
        assertEquals(1, repository.ingest(listOf(RawSms("0999 992 0000", body, time))))
        return repository.observeRecent(1).first().single()
    }

    private suspend fun categoryOf(row: TransactionEntity) = repository.observe(row.id).first()?.categoryEnum

    private suspend fun counterpartyOf(row: TransactionEntity) = repository.observeDetail(row.id).first()?.counterparty

    @Test
    fun aCorrectionStaysOnItsEntryUnlessItIsRemembered() = runTest {
        val earlier = pay("کارت 8820")
        val corrected = pay("کارت 8820")
        repository.setCategory(corrected, Category.HOUSING, rememberForCounterparty = false)
        val later = pay("کارت 8820")

        assertEquals(Category.HOUSING, categoryOf(corrected))
        assertEquals(Category.TRANSFER_OUT, categoryOf(earlier))
        assertEquals(Category.TRANSFER_OUT, categoryOf(later))
    }

    @Test
    fun numbersThatShareTheirLastFourDigitsStayApartWhenTheBankPrintsMore() = runTest {
        val rent = pay("حساب 0109876543210")
        val others = listOf(pay("حساب 0105555553210"), pay("کارت 3210"))
        assertEquals(0, counterpartyOf(rent)?.otherRows)

        repository.setCategory(rent, Category.HOUSING, rememberForCounterparty = true)

        assertEquals(Category.HOUSING, categoryOf(pay("حساب 0109876543210")))
        for (row in others + pay("حساب 0105555553210") + pay("کارت 3210")) {
            assertEquals(Category.TRANSFER_OUT, categoryOf(row))
        }
    }

    @Test
    fun aForgottenCategoryKeepsPastEntriesAndReleasesNewOnes() = runTest {
        repository.setCategory(pay("کارت 8820"), Category.HOUSING, rememberForCounterparty = true)
        val second = pay("کارت 8820")
        assertEquals(Category.HOUSING, counterpartyOf(second)?.remembered)
        assertEquals(1, counterpartyOf(second)?.otherRows)

        repository.forgetCategory(second)

        assertNull(counterpartyOf(second)?.remembered)
        assertEquals(Category.HOUSING, categoryOf(second))
        assertEquals(Category.TRANSFER_OUT, categoryOf(pay("کارت 8820")))
    }

    @Test
    fun aFourDigitRuleFromAnOlderVersionAppliesUntilItIsReplaced() = runTest {
        val rules = database.categoryRuleDao()
        rules.upsert(CategoryRule("cp:out:3210", "FOOD"))
        val row = pay("حساب 0109876543210")
        assertEquals(Category.FOOD, row.categoryEnum)
        assertEquals(Category.FOOD, counterpartyOf(row)?.remembered)

        repository.setCategory(row, Category.HOUSING, rememberForCounterparty = true)

        assertEquals(listOf(CategoryRule("cp:out:account:0109876543210", "HOUSING")), rules.getAll())
        assertEquals(Category.TRANSFER_OUT, categoryOf(pay("حساب 0105555553210")))
    }
}
