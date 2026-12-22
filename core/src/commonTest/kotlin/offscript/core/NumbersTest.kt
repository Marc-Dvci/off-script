package offscript.core

import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.ln
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

class NumbersTest {
    @Test
    fun exp_matches_the_library() {
        for (i in -300..300) {
            val x = i / 10.0
            assertTrue(abs(Numbers.exp(x) / exp(x) - 1) < 1e-12, "exp($x)")
        }
        assertEquals(0.0, Numbers.exp(-800.0))
    }

    @Test
    fun ln_matches_the_library() {
        for (x in listOf(1e-9, .001, .1, .3333, .5, .75, 1.0, 1.5, 2.0, 10.0, 12345.678)) {
            assertTrue(abs(Numbers.ln(x) - ln(x)) < 1e-12, "ln($x)")
        }
        assertFailsWith<IllegalArgumentException> { Numbers.ln(0.0) }
    }

    @Test
    fun dice_are_fair_and_repeatable() {
        val dice = Dice(12)
        val counts = IntArray(3)
        repeat(30_000) { counts[dice.nextInt(3)]++ }
        assertTrue(counts.all { it in 9_600..10_400 })
        assertEquals(List(5) { Dice(9).nextDouble() }.toSet().size, 1)
    }

    @Test
    fun dice_stay_inside_their_range() {
        val dice = Dice(-1)
        repeat(20_000) { assertTrue(dice.nextDouble() in 0.0..<1.0) }
    }
}
