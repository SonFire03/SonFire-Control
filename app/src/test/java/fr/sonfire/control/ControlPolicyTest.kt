package fr.sonfire.control

import org.junit.Assert.*
import org.junit.Test

class ControlPolicyTest {
    @Test fun onlyLoopbackUnprivilegedPortRangeIsAccepted() {
        assertEquals(18765, ControlPolicy.port(18765))
        listOf(-1, 0, 80, 65536).forEach { value -> assertThrows(IllegalArgumentException::class.java) { ControlPolicy.port(value) } }
    }
    @Test fun tokensCannotInjectHeadersOrShellArguments() {
        assertEquals("a".repeat(43), ControlPolicy.token("a".repeat(43)))
        listOf("", "short", "a".repeat(43) + "\r\nInjected: yes", "a".repeat(43) + ";whoami").forEach { value ->
            assertThrows(IllegalArgumentException::class.java) { ControlPolicy.token(value) }
        }
    }
    @Test fun volumeAndShortcutsStayWithinAllowlist() {
        assertEquals(0, ControlPolicy.volume(0)); assertEquals(100, ControlPolicy.volume(100))
        listOf(-1, 101).forEach { value -> assertThrows(IllegalArgumentException::class.java) { ControlPolicy.volume(value) } }
        listOf("browser", "terminal", "github", "youtube").forEach { assertEquals(it, ControlPolicy.app(it)) }
        listOf("/bin/sh", "browser --private", "calculator;whoami").forEach { value -> assertThrows(IllegalArgumentException::class.java) { ControlPolicy.app(value) } }
    }
}
