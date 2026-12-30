package com.focusdrive.app.research

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.ln

class ResearchCoreTest {
    private val rt = listOf(400.0, 450.0, 500.0, 550.0, 1200.0)

    @Test fun rtDescriptives() {
        assertEquals(620.0, ResearchMetrics.mean(rt)!!, 1e-9)
        assertEquals(500.0, ResearchMetrics.median(rt)!!, 1e-9)
        assertEquals(329.0136775, ResearchMetrics.sd(rt)!!, 1e-6)   // sample SD (n-1)
        assertEquals(0.5306672, ResearchMetrics.cv(rt)!!, 1e-6)
        assertNull(ResearchMetrics.sd(listOf(1.0)))
    }

    @Test fun dPrimeIsNotClampedAtOnePercent() {
        val (d, c) = ResearchMetrics.dPrimeAndC(18, 20, 0, 100)!!
        assertEquals(3.759029, d, 1e-4)   // a 0.01 clamp would give 3.506
        assertEquals(0.699754, c, 1e-4)
        assertNull(ResearchMetrics.dPrimeAndC(1, 0, 0, 10))
    }

    @Test fun exGaussianRecoversKnownParameters() {
        val g = java.util.Random(1)
        val xs = List(20000) { 400.0 + 40.0 * g.nextGaussian() - 150.0 * ln(1.0 - g.nextDouble()) }
        val e = ResearchMetrics.exGaussian(xs)
        assertNotNull(e)
        assertEquals(150.0, e!!.tau, 25.0); assertEquals(400.0, e.mu, 25.0); assertEquals(40.0, e.sigma, 20.0)
        assertNull(ResearchMetrics.exGaussian(xs.take(10)))
    }

    @Test fun vigilanceDecrementSlope() {
        assertEquals(-0.5, ResearchMetrics.blockSlope(listOf(1.0, 0.5, 0.0))!!, 1e-9)
        assertNull(ResearchMetrics.blockSlope(listOf(0.9, null)))
    }

    @Test fun staircaseRulesAndLock() {
        val s = Staircase(2.0)
        assertEquals(2.1, s.update(0.9, 0.05), 1e-9)
        assertEquals(2.1, s.update(0.95, 0.40), 1e-9)   // guessing/sweeping does not raise difficulty
        assertEquals(2.0, s.update(0.5, 0.5), 1e-9)
        assertEquals(1.0, Staircase(1.0).update(0.1, 0.9), 1e-9)
        assertEquals(10.0, Staircase(10.0).update(1.0, 0.0), 1e-9)
        assertEquals(3.0, Staircase(3.0, lockedLevel = 3.0).update(1.0, 0.0), 1e-9)
    }

    @Test fun logIsMonotonicAndSeedReproducible() {
        var t = 0L
        val log = SessionLog { t += 1_000_000; t }
        log.log(EventType.SPAWN, 1, "target"); log.log(EventType.CONTACT, 1, "target", rtMs = 5.0)
        assertTrue(log.events[1].tNs > log.events[0].tNs)
        val a = seededRandom(42); val b = seededRandom(42)
        repeat(100) { assertEquals(a.nextDouble(), b.nextDouble(), 0.0) }
    }
}
