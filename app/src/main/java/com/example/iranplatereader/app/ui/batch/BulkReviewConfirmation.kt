package com.example.iranplatereader.app.ui.batch

/** UI confirmation is for the exact selection and field values the operator saw.
 * The repository separately checks the displayed record snapshots on every write. */
internal data class BulkReviewChange(
    val ids: Set<String>,
    val changeViolation: Boolean,
    val violationId: String?,
    val changeAddress: Boolean,
    val address: String,
) {
    fun authorizes(current: BulkReviewChange): Boolean =
        ids.isNotEmpty() && (changeViolation || changeAddress) && this == current
}
