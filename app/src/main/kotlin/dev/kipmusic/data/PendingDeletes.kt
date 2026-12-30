package dev.kipmusic.data

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

const val UNDO_MS = 6_000L

/** Delete with undo. The record is hidden at once and really deleted after [undoMs]. */
class PendingDeletes(
    private val scope: CoroutineScope,
    private val undoMs: Long = UNDO_MS,
    private val remove: suspend (Long) -> Unit,
) {
    private val jobs = MutableStateFlow<Map<Long, Job>>(emptyMap())
    private val last = MutableStateFlow<Long?>(null)

    /** Records waiting to be deleted, not shown on screen. */
    val hidden: StateFlow<Map<Long, Job>> = jobs.asStateFlow()

    /** The last delete that can be undone. Stays when the screen changes. */
    val undoable: StateFlow<Long?> = last.asStateFlow()

    /** The records of the last delete. */
    private var group = emptyList<Long>()
    val together: Int get() = group.size

    fun delete(id: Long) = delete(listOf(id))

    fun delete(ids: List<Long>) {
        val fresh = ids.filter { it !in jobs.value }
        if (fresh.isEmpty()) return
        group = fresh
        fresh.forEach(::start)
        last.value = fresh.last()
    }

    private fun start(id: Long) {
        val job = scope.launch {
            delay(undoMs)
            remove(id)
            forget(id)
        }
        jobs.update { it + (id to job) }
    }

    /** Undoes all that was deleted together with [id]. */
    fun undoAll(id: Long) = (if (id in group) group else listOf(id)).forEach(::undo)

    fun undo(id: Long) {
        jobs.value[id]?.cancel()
        forget(id)
    }

    private fun forget(id: Long) {
        jobs.update { it - id }
        last.update { if (it == id) null else it }
    }
}
