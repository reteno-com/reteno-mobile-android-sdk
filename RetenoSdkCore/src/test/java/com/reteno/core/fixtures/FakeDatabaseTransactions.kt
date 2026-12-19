package com.reteno.core.fixtures

import com.reteno.core.data.local.database.DatabaseTransactions

internal class FakeDatabaseTransactions : DatabaseTransactions {

    var isOpen = false
        private set

    val tables = mutableListOf<String>()

    override fun transaction(table: String, change: () -> Unit) {
        tables += table
        isOpen = true
        try {
            change()
        } finally {
            isOpen = false
        }
    }
}
