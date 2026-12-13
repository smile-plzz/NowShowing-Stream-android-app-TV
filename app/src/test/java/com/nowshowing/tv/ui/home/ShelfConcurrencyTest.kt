package com.nowshowing.tv.ui.home

import kotlinx.coroutines.delay
import kotlinx.coroutines.test.currentTime
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

class ShelfConcurrencyTest {
    @Test fun shelvesFinishInAboutTheSlowestTimeNotTheSum() = runTest {
        val done = mutableListOf<Int>()
        runShelvesConcurrently(
            { delay(1000); done += 1 },
            { delay(400); done += 2 },
            { delay(700); done += 3 },
            { delay(250); done += 4 }
        )
        assertEquals(1000L, currentTime)
        assertEquals(listOf(4, 2, 3, 1), done)
    }
}
