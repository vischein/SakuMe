package com.sakume.personalfinance.ui

import com.sakume.personalfinance.data.AccountEntity
import com.sakume.personalfinance.data.CategoryIds
import com.sakume.personalfinance.data.TransactionEntity

fun buildDisplayTransactions(
    transactions: List<TransactionEntity>,
    accounts: List<AccountEntity>
): List<TransactionEntity> {
    val result = ArrayList<TransactionEntity>(transactions.size)
    val handledGroups = HashSet<String>()
    val byGroup = transactions
        .filter { it.transferGroupId != null }
        .groupBy { it.transferGroupId!! }
    val accountsById = HashMap<String, AccountEntity>(accounts.size * 2)
    accounts.forEach { accountsById.putIfAbsent(it.id, it) }

    transactions
        .sortedByDescending { it.dateMillis }
        .forEach { item ->
            val group = item.transferGroupId

            if (group == null) {
                result += item
                return@forEach
            }

            if (!handledGroups.add(group)) return@forEach

            val pair = byGroup.getValue(group)
            val out = pair.firstOrNull { it.type == "transfer_out" } ?: item
            val input = pair.firstOrNull { it.type == "transfer_in" }

            val fromName = accountsById[out.accountId]?.name ?: "Rekening"

            val toName = input?.accountId?.let { accountsById[it]?.name } ?: "Rekening"

            val toCash = input?.accountId?.let { accountsById[it] }?.let(::isCashAccount) == true
            val fromCash = accountsById[out.accountId]?.let(::isCashAccount) == true

            val isCashOut =
                out.note.contains("tarik tunai", ignoreCase = true) ||
                    toCash ||
                    toName.equals("Cash", ignoreCase = true) ||
                    toName.contains("Dompet Tunai", ignoreCase = true)

            val isCashIn =
                out.note.contains("setor tunai", ignoreCase = true) ||
                    fromCash ||
                    fromName.equals("Cash", ignoreCase = true) ||
                    fromName.contains("Dompet Tunai", ignoreCase = true)

            val display = when {
                isCashOut -> {
                    out.copy(
                        type = "expense",
                        category = "Tarik tunai",
                        note = "Tarik tunai",
                        categoryId = CategoryIds.TUNAI
                    )
                }

                isCashIn -> {
                    (input ?: item).copy(
                        type = "income",
                        category = "Setor tunai",
                        note = "Setor tunai",
                        categoryId = CategoryIds.TUNAI
                    )
                }

                else -> {
                    out.copy(
                        category = "$fromName → $toName",
                        note = "Transfer"
                    )
                }
            }

            result += display
        }

    return result
}

fun transactionAccountLabel(
    transaction: TransactionEntity,
    accounts: List<AccountEntity>
): String {
    if (transaction.note == "Transfer") {
        return transaction.category
    }

    return accounts
        .firstOrNull { it.id == transaction.accountId }
        ?.let { account ->
            if (
                account.name.contains("tunai", ignoreCase = true) ||
                account.name.equals("Cash", ignoreCase = true)
            ) {
                "Cash"
            } else {
                account.name
            }
        }
        ?: "Rekening"
}
