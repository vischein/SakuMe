package com.sakume.personalfinance.data

import androidx.sqlite.db.SimpleSQLiteQuery

data class CategoryTotal(
    val categoryId: String,
    val total: Long,
    val n: Int
)

data class AccountTotal(
    val accountId: String,
    val total: Long
)

data class BucketTotal(
    val bucket: Int,
    val total: Long
)

object AnalyticsSql {
    fun bucketTotals(
        kinds: List<String>,
        startMillis: Long,
        endMillis: Long,
        bucketStarts: List<Long>
    ): SimpleSQLiteQuery {
        val args = ArrayList<Any>()
        val bucket = if (bucketStarts.size <= 1) {
            "0"
        } else {
            buildString {
                append("CASE")
                for (i in bucketStarts.lastIndex downTo 1) {
                    append(" WHEN dateMillis >= ? THEN ").append(i)
                    args.add(bucketStarts[i])
                }
                append(" ELSE 0 END")
            }
        }
        args.add(startMillis)
        args.add(endMillis)
        args.addAll(kinds)
        val marks = List(kinds.size) { "?" }.joinToString(",")
        val sql = "SELECT $bucket AS bucket, SUM(amount) AS total FROM transactions " +
            "WHERE dateMillis >= ? AND dateMillis < ? AND (${FlowSql.KIND}) IN ($marks) GROUP BY bucket"
        return SimpleSQLiteQuery(sql, args.toTypedArray())
    }
}
