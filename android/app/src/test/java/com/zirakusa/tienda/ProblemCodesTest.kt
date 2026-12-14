package com.zirakusa.tienda

import com.zirakusa.tienda.data.Problem
import org.junit.Assert.assertEquals
import org.junit.Test

class ProblemCodesTest {
    @Test fun everyProblemHasItsOwnCode() {
        val codes = Problem.entries.map { it.code }
        assertEquals(Problem.entries.size, codes.toSet().size)
        assertEquals(listOf(1301, 1302, 1303, 1304, 1305, 1306, 1307, 1308, 1309, 1310, 1311), codes)
    }

    @Test fun networkAndMissingApkAreDifferentCodes() {
        assertEquals(1301, Problem.NETWORK.code)
        assertEquals(1309, Problem.NOT_FOUND.code)
    }
}
