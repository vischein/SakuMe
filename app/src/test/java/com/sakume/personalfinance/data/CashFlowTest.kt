package com.sakume.personalfinance.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CashFlowTest {
    private var seq = 0

    private fun tx(
        type: String,
        amount: Long,
        categoryId: String = "",
        date: Long = 1_000L,
        inv: String? = null,
        group: String? = null,
        debt: String? = null,
        fee: String? = null
    ) = TransactionEntity(
        id = "t${seq++}",
        type = type,
        amount = amount,
        category = "",
        accountId = "a1",
        dateMillis = date,
        investmentAssetId = inv,
        transferGroupId = group,
        debtId = debt,
        feeAssetId = fee,
        categoryId = categoryId
    )

    @Test fun plainTransactionsAreIncomeAndExpense() {
        assertEquals(FlowKind.INCOME, classifyFlow(tx("income", 10, CategoryIds.GAJI)))
        assertEquals(FlowKind.EXPENSE, classifyFlow(tx("expense", 10, CategoryIds.MAKAN)))
        assertEquals(FlowKind.INCOME, classifyFlow(tx("INCOME", 10)))
    }

    @Test fun investmentContributionAndWithdrawalAreNotIncomeOrExpense() {
        assertEquals(FlowKind.SAVED, classifyFlow(tx("expense", 10, CategoryIds.INVESTASI, inv = "i1")))
        assertEquals(FlowKind.WITHDRAWN, classifyFlow(tx("income", 10, CategoryIds.INVESTASI, inv = "i1")))
        assertEquals(FlowKind.SAVED, classifyFlow(tx("expense", 10, CategoryIds.TABUNGAN, inv = "g1")))
        assertEquals(FlowKind.WITHDRAWN, classifyFlow(tx("income", 10, CategoryIds.TABUNGAN, inv = "g1")))
    }

    @Test fun manualEntryInSavingsCategoryWithoutAssetLinkIsStillSaved() {
        assertEquals(FlowKind.SAVED, classifyFlow(tx("expense", 10, CategoryIds.INVESTASI)))
        assertEquals(FlowKind.WITHDRAWN, classifyFlow(tx("income", 10, CategoryIds.TABUNGAN)))
    }

    @Test fun adminFeeOnInvestmentIsARealExpense() {
        assertEquals(FlowKind.EXPENSE, classifyFlow(tx("expense", 5, CategoryIds.ADMIN_BANK, fee = "i1")))
    }

    @Test fun debtPaymentsAreDebtKinds() {
        assertEquals(FlowKind.DEBT_PAID, classifyFlow(tx("expense", 10, CategoryIds.UTANG, debt = "d1")))
        assertEquals(FlowKind.DEBT_RECEIVED, classifyFlow(tx("income", 10, CategoryIds.UTANG, debt = "d2")))
        assertEquals(FlowKind.DEBT_PAID, classifyFlow(tx("expense", 10, CategoryIds.UTANG)))
    }

    @Test fun transfersAndUnknownTypesAreExcluded() {
        assertEquals(FlowKind.TRANSFER, classifyFlow(tx("transfer_out", 10, group = "g")))
        assertEquals(FlowKind.TRANSFER, classifyFlow(tx("transfer_in", 10, group = "g")))
        assertEquals(FlowKind.TRANSFER, classifyFlow(tx("expense", 10, group = "g")))
        assertEquals(FlowKind.UNKNOWN, classifyFlow(tx("adjustment", 10)))
    }

    @Test fun kindsMapToIncomeAndExpenseAccordingToDebtPolicy() {
        assertTrue(FlowKind.INCOME.countsAsIncome)
        assertTrue(FlowKind.DEBT_RECEIVED.countsAsIncome)
        assertTrue(FlowKind.EXPENSE.countsAsExpense)
        assertTrue(FlowKind.DEBT_PAID.countsAsExpense)
        assertFalse(FlowKind.SAVED.countsAsExpense)
        assertFalse(FlowKind.WITHDRAWN.countsAsIncome)
        assertFalse(FlowKind.TRANSFER.countsAsIncome)
        assertFalse(FlowKind.TRANSFER.countsAsExpense)
    }

    @Test fun monthlySummarySeparatesSavingsFromExpenses() {
        val list = listOf(
            tx("income", 10_000_000, CategoryIds.GAJI),
            tx("expense", 2_000_000, CategoryIds.MAKAN),
            tx("expense", 3_000_000, CategoryIds.INVESTASI, inv = "i1"),
            tx("income", 500_000, CategoryIds.INVESTASI, inv = "i1"),
            tx("expense", 10_000, CategoryIds.ADMIN_BANK, fee = "i1"),
            tx("transfer_out", 700_000, group = "g"),
            tx("transfer_in", 700_000, group = "g")
        )
        val s = list.summarizeFlow()
        assertEquals(10_000_000L, s.income)
        assertEquals(2_010_000L, s.expense)
        assertEquals(3_000_000L, s.saved)
        assertEquals(500_000L, s.withdrawn)
        assertEquals(2_500_000L, s.savedNet)
        assertEquals(7_990_000L, s.net)
        assertEquals(79.9, s.savingsRate!!, 0.0001)
        assertEquals(30.0, s.savedShareOfIncome!!, 0.0001)
        assertTrue(s.hasSavingsActivity)
    }

    @Test fun debtFlowsCountAsOrdinaryAndAreAlsoReportedSeparately() {
        val list = listOf(
            tx("income", 1_000, CategoryIds.GAJI),
            tx("expense", 300, CategoryIds.UTANG, debt = "d1"),
            tx("income", 200, CategoryIds.UTANG, debt = "d2")
        )
        val s = list.summarizeFlow()
        assertEquals(1_200L, s.income)
        assertEquals(300L, s.expense)
        assertEquals(200L, s.debtReceived)
        assertEquals(300L, s.debtPaid)
    }

    @Test fun savingsRateIsNullWithoutIncomeAndNegativeOnDeficit() {
        assertNull(listOf(tx("expense", 100, CategoryIds.MAKAN)).summarizeFlow().savingsRate)
        val deficit = listOf(tx("income", 100, CategoryIds.GAJI), tx("expense", 150, CategoryIds.MAKAN)).summarizeFlow()
        assertEquals(-50.0, deficit.savingsRate!!, 0.0001)
    }

    @Test fun savingOnlyMonthIsNotADeficit() {
        val s = listOf(
            tx("income", 1_000, CategoryIds.GAJI),
            tx("expense", 1_000, CategoryIds.INVESTASI, inv = "i1")
        ).summarizeFlow()
        assertEquals(0L, s.expense)
        assertEquals(100.0, s.savingsRate!!, 0.0001)
    }

    @Test fun rangeIsStartInclusiveEndExclusive() {
        val list = listOf(
            tx("expense", 1, date = 99),
            tx("expense", 10, date = 100),
            tx("expense", 100, date = 199),
            tx("expense", 1_000, date = 200)
        )
        assertEquals(110L, list.summarizeFlow(100, 200).expense)
        assertEquals(1_111L, list.summarizeFlow().expense)
        assertNotNull(list.summarizeFlow(null, 100))
        assertEquals(1L, list.summarizeFlow(null, 100).expense)
    }
}
