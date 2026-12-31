package io.github.abolfazlrwm.hesab.data

import android.app.Application
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
@Config(application = Application::class, sdk = [34])
class BudgetTest {
    private lateinit var database: HesabDatabase
    private lateinit var repository: TransactionRepository

    @Before
    fun setUp() {
        database = HesabDatabase.inMemory(ApplicationProvider.getApplicationContext())
        repository = TransactionRepository(database, "test")
    }

    @After
    fun tearDown() = database.close()

    private suspend fun limits() = repository.observeBudgets().first().associate { it.category to it.amount }

    @Test
    fun aLimitCanBeReplacedAndRemoved() = runTest {
        repository.setBudget(Category.FOOD, 50_000_000)
        repository.setBudget(Category.FOOD, 40_000_000)
        assertEquals(mapOf("FOOD" to 40_000_000L), limits())
        repository.setBudget(Category.FOOD, null)
        assertEquals(emptyMap<String, Long>(), limits())
    }

    @Test
    fun restoringABackupAddsMissingLimitsAndKeepsLocalOnes() = runTest {
        val password = "budget fixture".toCharArray()
        repository.setBudget(Category.FOOD, 50_000_000)
        repository.setBudget(Category.TRANSPORT, 10_000_000)
        val backup = repository.exportBackup(password)
        repository.deleteAll()
        assertEquals(emptyMap<String, Long>(), limits())

        repository.setBudget(Category.FOOD, 70_000_000)
        repository.importBackup(backup, password)
        assertEquals(mapOf("FOOD" to 70_000_000L, "TRANSPORT" to 10_000_000L), limits())
    }
}
