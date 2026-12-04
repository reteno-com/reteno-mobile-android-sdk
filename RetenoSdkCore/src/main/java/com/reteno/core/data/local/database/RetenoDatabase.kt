package com.reteno.core.data.local.database

import android.content.ContentValues
import android.database.Cursor

internal interface DatabaseTransactions {

    fun transaction(table: String, change: () -> Unit)
}

internal interface RetenoDatabase : DatabaseTransactions {

    fun query(
        table: String, columns: Array<String>, selection: String? = null,
        selectionArgs: Array<String>? = null, groupBy: String? = null, having: String? = null,
        orderBy: String? = null, limit: String? = null
    ): Cursor

    fun rawQuery(rawQuery: String, selectionArgs: Array<out String>? = null): Cursor

    fun insert(table: String, nullColumnHack: String? = null, contentValues: ContentValues): Long

    fun insertMultiple(
        table: String,
        nullColumnHack: String? = null,
        contentValues: List<ContentValues>
    ): List<Long>

    fun delete(table: String, whereClause: String? = null, whereArgs: Array<String?>? = null): Int

    fun getRowCount(tableName: String, whereClause: String? = null, whereArgs: Array<String?>? = null): Long

    /**
     * Call this method each time you remove any record from Event table (Child table)
     */
    fun cleanUnlinkedEvents()

    /**
     * Call this method each time you remove any record from RecomEvent table (Child table)
     */
    fun cleanUnlinkedRecomVariantIds()
}