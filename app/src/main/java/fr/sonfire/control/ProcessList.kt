package fr.sonfire.control

import java.util.Locale

internal enum class ProcessSort { CPU, MEMORY }
internal object ProcessList {
    fun select(items: List<PcProcess>, query: String, sort: ProcessSort): List<PcProcess> {
        val text = query.trim().lowercase(Locale.ROOT)
        val filtered = items.filter { text in it.name.lowercase(Locale.ROOT) || text in it.pid.toString() }
        return when (sort) {
            ProcessSort.CPU -> filtered.sortedWith(compareByDescending<PcProcess> { it.cpu ?: -1.0 }.thenByDescending { it.rss }.thenBy { it.pid })
            ProcessSort.MEMORY -> filtered.sortedWith(compareByDescending<PcProcess> { it.rss }.thenBy { it.pid })
        }
    }
}
