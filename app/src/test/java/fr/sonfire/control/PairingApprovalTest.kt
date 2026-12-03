package fr.sonfire.control

import org.junit.Assert.*
import org.junit.Test

class PairingApprovalTest {
    @Test fun noApprovalWithoutAnOffer() {
        assertNull(PairingApproval<String>().accept())
    }

    @Test fun laterOfferCannotReplaceThePrompt() {
        val gate = PairingApproval<String>()
        assertTrue(gate.offer("first"))
        assertFalse(gate.offer("second"))
        assertEquals("first", gate.accept())
        assertNull(gate.accept())
    }

    @Test fun rejectionDoesNotApproveAnything() {
        val gate = PairingApproval<String>()
        gate.offer("rejected")
        gate.reject()
        assertNull(gate.accept())
        assertTrue(gate.offer("next"))
        assertEquals("next", gate.accept())
    }
}
