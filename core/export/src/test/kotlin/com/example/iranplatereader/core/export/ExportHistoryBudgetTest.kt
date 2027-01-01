package com.example.iranplatereader.core.export

import org.junit.Assert.*
import org.junit.Test

class ExportHistoryBudgetTest {
    @Test fun exactLimitCombinesObservationsAndBothSelectedDecisionEndpoints() {
        val cost = 2 * ExportHistoryBudget.OBSERVATION_ROW_COST +
            20 * ExportHistoryBudget.TEXT_EXPANSION_COST +
            3 * ExportHistoryBudget.DECISION_ROW_COST +
            10 * ExportHistoryBudget.TEXT_EXPANSION_COST
        val budget = ExportHistoryBudget(cost)
        budget.reserveObservations(2, 20)
        budget.reserveDecisionRows(3) // e.g. one both-selected and one single-selected event.
        budget.reserveLegacyText(10)
        assertThrows(ExportHistoryTooLargeException::class.java) { budget.reserveDecisionRows(1) }
        assertThrows(ExportHistoryTooLargeException::class.java) { budget.reserveLegacyText(1) }
        budget.reserveObservations(0, 0)
    }

    @Test fun rowAndTextOverflowsRefuseWithoutWrappingOrConsumingBudget() {
        val budget = ExportHistoryBudget(ExportHistoryBudget.OBSERVATION_ROW_COST)
        assertThrows(ExportHistoryTooLargeException::class.java) { budget.reserveObservations(Long.MAX_VALUE, 0) }
        assertThrows(ExportHistoryTooLargeException::class.java) { budget.reserveObservations(0, Long.MAX_VALUE) }
        assertThrows(ExportHistoryTooLargeException::class.java) { budget.reserveDecisionRows(Long.MAX_VALUE) }
        assertThrows(IllegalArgumentException::class.java) { budget.reserveObservations(-1, 0) }
        budget.reserveObservations(1, 0)
        assertThrows(ExportHistoryTooLargeException::class.java) { budget.reserveObservations(1, 0) }
    }

    @Test fun ordinaryLargeSelectionsAndLongHistoriesFitDefaultBudget() {
        assertEquals(StagedFileExport.MAX_STAGE_BYTES / 2, ExportHistoryBudget.MAX_HISTORY_COST)
        val budget = ExportHistoryBudget()
        // 301 separately selected records, 300 extra observations on one track,
        // and thousands more normal rows. This preflight isn't a small record cap.
        repeat(301) { budget.reserveObservations(1, 200) }
        budget.reserveObservations(300, 300 * 200L)
        budget.reserveObservations(8_000, 8_000 * 200L)
        budget.reserveDecisionRows(2_000)
    }
}
