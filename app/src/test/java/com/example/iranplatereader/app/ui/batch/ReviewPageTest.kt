package com.example.iranplatereader.app.ui.batch

import org.junit.Assert.assertEquals
import org.junit.Test

class ReviewPageTest {
    @Test fun longBatchRowsStayReachableInOrderWithoutDuplicates() {
        val all = (1..251).toList()
        assertEquals(6, reviewPage(all, 0).count)
        assertEquals(all, (0 until 6).flatMap { reviewPage(all, it).records })
        assertEquals(listOf(251), reviewPage(all, Int.MAX_VALUE).records)
        assertEquals((1..50).toList(), reviewPage(all, -5).records)
    }

    @Test fun emptyOrExactlyFullPageHasNoPhantomNextPage() {
        assertEquals(ReviewPage(0, 1, emptyList<Int>()), reviewPage(emptyList<Int>(), 7))
        assertEquals(1, reviewPage((1..50).toList(), 0).count)
    }
}
