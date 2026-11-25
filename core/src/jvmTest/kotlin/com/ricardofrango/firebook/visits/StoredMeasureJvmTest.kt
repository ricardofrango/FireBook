package com.ricardofrango.firebook.visits

import java.math.BigDecimal
import java.math.RoundingMode
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals

/** The shared rounding gives what the server computed with BigDecimal before it moved to core. */
class StoredMeasureJvmTest {

    private fun bigDecimal(value: Double) = BigDecimal.valueOf(value).setScale(2, RoundingMode.HALF_UP).toDouble()

    @Test
    fun matchesBigDecimalHalfUp() {
        val random = Random(42)
        val samples = buildList {
            addAll(listOf(0.0, -0.0, 0.005, 0.015, 0.125, 1.005, 2.675, 9.995, 99.995, -0.005, -2.675, 1e-4, 1e7, 1.2345678e7, 1e21, 123456.785))
            repeat(20_000) { add(random.nextInt(-100_000, 100_000) / 1000.0) }
            repeat(20_000) { add(random.nextDouble(-1e9, 1e9)) }
            repeat(5_000) { add(random.nextDouble(-1.0, 1.0)) }
        }
        samples.forEach { assertEquals(bigDecimal(it), storedMeasure(it), "for $it") }
    }
}
