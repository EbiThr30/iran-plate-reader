package com.example.iranplatereader.app.ui.export

import com.example.iranplatereader.app.ui.batch.DuplicateAuditStore
import com.example.iranplatereader.app.ui.batch.DuplicateKey
import com.example.iranplatereader.core.export.ZipDuplicateDecisionRow

/** Read one SQLite cursor in audit sequence order. Pair numbers are allocated only
 * for comparisons involving the selection; no unselected record ID enters the report. */
internal fun DuplicateAuditStore.selectedExportHistory(selected: Set<String>): Map<String, List<ZipDuplicateDecisionRow>> {
    val output = mutableMapOf<String, MutableList<ZipDuplicateDecisionRow>>()
    val numbers = mutableMapOf<DuplicateKey, Int>()
    readableDatabase.rawQuery("SELECT first_id,second_id,action,decided_ms FROM decisions ORDER BY sequence", null)
        .use { cursor ->
            while (cursor.moveToNext()) {
                val key = DuplicateKey(cursor.getString(0), cursor.getString(1))
                if (key.first !in selected && key.second !in selected) continue
                val number = numbers.getOrPut(key) { numbers.size + 1 }
                val row = ZipDuplicateDecisionRow(number, cursor.getString(2), cursor.getLong(3))
                for (id in listOf(key.first, key.second)) {
                    if (id in selected) output.getOrPut(id) { mutableListOf() }.add(row)
                }
            }
        }
    return output
}
