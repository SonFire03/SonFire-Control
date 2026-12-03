package fr.sonfire.control

/** Holds the exact offer shown to the user. Later requests cannot replace it. */
internal class PairingApproval<T : Any> {
    private var pending: T? = null

    fun offer(candidate: T): Boolean {
        if (pending != null) return false
        pending = candidate
        return true
    }

    fun accept(): T? = pending.also { pending = null }
    fun reject() { pending = null }
}
