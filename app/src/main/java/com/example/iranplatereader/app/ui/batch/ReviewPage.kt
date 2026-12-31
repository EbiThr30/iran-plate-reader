package com.example.iranplatereader.app.ui.batch

internal data class ReviewPage<T>(val index: Int, val count: Int, val records: List<T>)

internal fun <T> reviewPage(records: List<T>, requested: Int, pageSize: Int = 50): ReviewPage<T> {
    require(pageSize > 0)
    val count = 1 + records.lastIndex.coerceAtLeast(0) / pageSize
    val page = requested.coerceIn(0, count - 1)
    val start = page * pageSize
    return ReviewPage(page, count, records.subList(start, start + minOf(pageSize, records.size - start)))
}
