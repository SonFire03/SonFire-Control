package fr.sonfire.control
import org.junit.Assert.*
import org.junit.Test

class MonitorRulesTest {
    @Test fun convertsLargeRatesWithoutOverflow() {
        assertEquals(8.0, MonitorRules.networkRate(1_000_000, true), .0001)
        assertEquals(1.0, MonitorRules.networkRate(1_000_000, false), .0001)
        assertTrue(MonitorRules.networkRate(Long.MAX_VALUE, true) > 0)
    }
    @Test fun alertsOnlyForKnownValidMeasures() {
        assertFalse(MonitorRules.hot(null, 85))
        assertFalse(MonitorRules.hot(Double.NaN, 85))
        assertTrue(MonitorRules.hot(85.0, 85))
        assertFalse(MonitorRules.low(null, 100, 10))
        assertFalse(MonitorRules.low(0, 0, 10))
        assertFalse(MonitorRules.low(200, 100, 10))
        assertTrue(MonitorRules.low(10, 100, 10))
        assertFalse(MonitorRules.low(11, 100, 10))
    }
}
