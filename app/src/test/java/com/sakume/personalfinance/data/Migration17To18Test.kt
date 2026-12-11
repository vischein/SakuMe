package com.sakume.personalfinance.data

import android.content.Context
import androidx.room.Room
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.core.app.ApplicationProvider
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class Migration17To18Test {
    private lateinit var helper: SupportSQLiteOpenHelper
    private lateinit var db: SupportSQLiteDatabase

    private val expectedIndexes = listOf(
        "index_transactions_debtId_dateMillis",
        "index_transactions_dateMillis",
        "index_bills_paymentTransactionId",
        "index_bills_paidAccountId",
        "index_bills_parentBillId",
        "index_debts_paymentTransactionId",
        "index_debts_paidAccountId",
    )

    @Before fun setUp() {
        val callback = object : SupportSQLiteOpenHelper.Callback(17) {
            override fun onCreate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE TABLE transactions (id TEXT NOT NULL PRIMARY KEY, type TEXT NOT NULL, amount INTEGER NOT NULL, " +
                        "category TEXT NOT NULL, accountId TEXT NOT NULL, dateMillis INTEGER NOT NULL, note TEXT NOT NULL, " +
                        "investmentAssetId TEXT, transferGroupId TEXT, debtId TEXT, feeAssetId TEXT, categoryId TEXT NOT NULL)"
                )
                db.execSQL(
                    "CREATE TABLE bills (id TEXT NOT NULL PRIMARY KEY, provider TEXT NOT NULL, itemName TEXT NOT NULL, " +
                        "amount INTEGER NOT NULL, dueDateMillis INTEGER NOT NULL, tenorMonths INTEGER NOT NULL, " +
                        "installmentIndex INTEGER NOT NULL, isPaid INTEGER NOT NULL, paidAccountId TEXT, parentBillId TEXT, " +
                        "paidAtMillis INTEGER, paymentTransactionId TEXT)"
                )
                db.execSQL(
                    "CREATE TABLE debts (id TEXT NOT NULL PRIMARY KEY, type TEXT NOT NULL, person TEXT NOT NULL, " +
                        "description TEXT NOT NULL, amount INTEGER NOT NULL, isPaid INTEGER NOT NULL, createdAtMillis INTEGER NOT NULL, " +
                        "paidAtMillis INTEGER, paidAccountId TEXT, paymentTransactionId TEXT, paidAmount INTEGER NOT NULL, dueDateMillis INTEGER)"
                )
            }
            override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) {}
        }
        val config = SupportSQLiteOpenHelper.Configuration.builder(ApplicationProvider.getApplicationContext<Context>())
            .name(null).callback(callback).build()
        helper = FrameworkSQLiteOpenHelperFactory().create(config)
        db = helper.writableDatabase
    }

    @After fun tearDown() { helper.close() }

    private fun indexNames(): Set<String> {
        val names = mutableSetOf<String>()
        db.query("SELECT name FROM sqlite_master WHERE type = 'index' AND name LIKE 'index_%'").use { c ->
            while (c.moveToNext()) names += c.getString(0)
        }
        return names
    }

    @Test fun migrationCreatesAllIndexesAndKeepsRows() {
        db.execSQL("INSERT INTO bills VALUES ('b1', 'PLN', 'Listrik', 100000, 1700000000000, 1, 1, 1, 'a1', NULL, 1700000001000, 't1')")
        db.execSQL("INSERT INTO debts VALUES ('d1', 'utang', 'Budi', 'Pinjam', 50000, 0, 1700000000000, NULL, NULL, 't2', 0, NULL)")
        db.execSQL("INSERT INTO transactions VALUES ('t1', 'expense', 100000, 'Lainnya', 'a1', 1700000001000, '', NULL, NULL, 'd1', NULL, 'lainnya')")

        AppDatabase.MIGRATION_17_18.migrate(db)

        assertTrue(indexNames().containsAll(expectedIndexes))
        db.query("SELECT id FROM bills WHERE paymentTransactionId = 't1'").use { c ->
            assertTrue(c.moveToFirst())
            assertEquals("b1", c.getString(0))
        }
        db.query("SELECT COUNT(*) FROM transactions").use { c ->
            assertTrue(c.moveToFirst())
            assertEquals(1, c.getInt(0))
        }
    }

    @Test fun migrationIsSafeToRunTwice() {
        AppDatabase.MIGRATION_17_18.migrate(db)
        AppDatabase.MIGRATION_17_18.migrate(db)
        assertTrue(indexNames().containsAll(expectedIndexes))
    }

    @Test fun roomEntitiesDeclareTheSameIndexesAsTheMigration() {
        val room = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext<Context>(), AppDatabase::class.java)
            .allowMainThreadQueries().build()
        val created = mutableSetOf<String>()
        room.openHelper.writableDatabase.query("SELECT name FROM sqlite_master WHERE type = 'index' AND name LIKE 'index_%'").use { c ->
            while (c.moveToNext()) created += c.getString(0)
        }
        room.close()
        assertTrue(created.containsAll(expectedIndexes))
    }

    @Test fun targetedQueriesUseIndexes() {
        val room = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext<Context>(), AppDatabase::class.java)
            .allowMainThreadQueries().build()
        val sdb = room.openHelper.writableDatabase
        val queries = mapOf(
            "SELECT * FROM bills WHERE paymentTransactionId = 'x' LIMIT 1" to "index_bills_paymentTransactionId",
            "SELECT * FROM debts WHERE paymentTransactionId = 'x' LIMIT 1" to "index_debts_paymentTransactionId",
            "SELECT * FROM transactions WHERE debtId = 'x' AND id != 'y' ORDER BY dateMillis DESC LIMIT 1" to "index_transactions_debtId_dateMillis",
            "SELECT * FROM transactions WHERE transferGroupId = 'x'" to "index_transactions_transferGroupId",
            "SELECT EXISTS(SELECT 1 FROM bills WHERE paidAccountId = 'x')" to "index_bills_paidAccountId",
            "SELECT * FROM investment_contributions WHERE transactionId = 'x'" to "index_investment_contributions_transactionId",
        )
        queries.forEach { (sql, index) ->
            val plan = StringBuilder()
            sdb.query("EXPLAIN QUERY PLAN $sql").use { c -> while (c.moveToNext()) plan.append(c.getString(3)).append(';') }
            assertTrue("$sql -> $plan", plan.contains(index))
        }
        room.close()
    }
}
