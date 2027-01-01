package com.example.iranplatereader.app.ui.export

import com.example.iranplatereader.app.ui.batch.DuplicateAuditStore
import com.example.iranplatereader.app.ui.batch.DuplicateKey
import com.example.iranplatereader.core.export.ZipDuplicateDecisionRow
import com.example.iranplatereader.core.export.ExportHistoryBudget

/** Read one SQLite cursor in audit sequence order. Pair numbers are allocated only
 * for comparisons involving the selection; no unselected record ID enters the report. */
internal fun DuplicateAuditStore.selectedExportHistory(
    selected: Set<String>, budget: ExportHistoryBudget = ExportHistoryBudget(),
    checkCancelled: () -> Unit = {},
): Map<String, List<ZipDuplicateDecisionRow>> {
    val output = mutableMapOf<String, MutableList<ZipDuplicateDecisionRow>>()
    val numbers = mutableMapOf<DuplicateKey, Int>()
    readableDatabase.rawQuery("SELECT first_id,second_id,action,decided_ms FROM decisions ORDER BY sequence", null)
        .use { cursor ->
            while (cursor.moveToNext()) {
                checkCancelled()
                val key = DuplicateKey(cursor.getString(0), cursor.getString(1))
                val endpoints = listOf(key.first, key.second).filter { it in selected }
                if (endpoints.isEmpty()) continue
                // Reserve before allocating a pair number or retaining an event.
                budget.reserveDecisionRows(endpoints.size.toLong())
                val number = numbers.getOrPut(key) { numbers.size + 1 }
                val row = ZipDuplicateDecisionRow(number, cursor.getString(2), cursor.getLong(3))
                for (id in endpoints) output.getOrPut(id) { mutableListOf() }.add(row)
            }
        }
    return output
}
