package com.sakume.personalfinance.data

import java.text.NumberFormat
import java.util.Locale

object MoneyFormat {
    private val indonesia = Locale("id", "ID")

    private val currencyFormat = object : ThreadLocal<NumberFormat>() {
        override fun initialValue(): NumberFormat =
            NumberFormat.getCurrencyInstance(indonesia).apply { maximumFractionDigits = 0 }
    }

    private val plainFormat = object : ThreadLocal<NumberFormat>() {
        override fun initialValue(): NumberFormat = NumberFormat.getInstance(indonesia)
    }

    fun currency(value: Long): String = currencyFormat.get()!!.format(value)

    fun plain(value: Long): String = plainFormat.get()!!.format(value)
}
