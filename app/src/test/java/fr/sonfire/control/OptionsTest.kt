package fr.sonfire.control

import org.junit.Assert.*
import org.junit.Test

class OptionsTest {
    @Test fun screenStaysOnWheneverRequestedRegardlessOfPageOrConnection() {
        assertTrue(ControlPolicy.keepScreenOn(true))
        assertFalse(ControlPolicy.keepScreenOn(false))
    }
    @Test fun processAndMediaParametersCannotBecomeFreeCommands() {
        ControlPolicy.process(42, 123L)
        assertThrows(IllegalArgumentException::class.java) { ControlPolicy.process(1, 123L) }
        assertThrows(IllegalArgumentException::class.java) { ControlPolicy.process(42, 0L) }
        assertEquals("fixture.instance42", ControlPolicy.player("fixture.instance42"))
        listOf("vlc,all", "--all-players", "a;whoami", "").forEach { value ->
            assertThrows(IllegalArgumentException::class.java) { ControlPolicy.player(value) }
        }
        assertThrows(IllegalArgumentException::class.java) { ControlPolicy.stream(1, "invalid") }
    }
    @Test fun searchMatchesNamesAndPidsAndSortingUsesRealCounters() {
        val a = PcProcess(42, "Firefox", 100, 2000, 5.0, true)
        val b = PcProcess(43, "Editor", 101, 5000, 1.0, true)
        assertEquals(listOf(a), ProcessList.select(listOf(a, b), "FIRE", ProcessSort.CPU))
        assertEquals(listOf(b), ProcessList.select(listOf(a, b), "43", ProcessSort.CPU))
        assertEquals(listOf(a, b), ProcessList.select(listOf(b, a), "", ProcessSort.CPU))
        assertEquals(listOf(b, a), ProcessList.select(listOf(a, b), "", ProcessSort.MEMORY))
    }
}
