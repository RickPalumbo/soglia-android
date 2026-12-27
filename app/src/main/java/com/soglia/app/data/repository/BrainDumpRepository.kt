package com.soglia.app.data.repository

import com.soglia.app.core.model.BrainDumpNote
import com.soglia.app.core.time.ClockProvider
import com.soglia.app.data.local.db.BrainDumpDao
import com.soglia.app.data.local.db.BrainDumpEntity
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class BrainDumpRepository @Inject constructor(
    private val brainDumpDao: BrainDumpDao,
    private val clockProvider: ClockProvider
) {
    val notesFlow: Flow<List<BrainDumpNote>> = brainDumpDao.observeAll().map { list ->
        list.map { it.toDomain() }
    }

    val unresolvedCountFlow: Flow<Int> = brainDumpDao.observeUnresolvedCount()

    suspend fun addNote(
        content: String,
        sourcePackage: String? = null,
        reasonTag: String? = null
    ): Long {
        val trimmed = content.trim()
        if (trimmed.isEmpty()) return 0L
        return brainDumpDao.insert(
            BrainDumpEntity(
                content = trimmed,
                sourcePackage = sourcePackage,
                reasonTag = reasonTag,
                createdAtEpochMs = clockProvider.nowEpochMs(),
                isResolved = false
            )
        )
    }

    suspend fun setResolved(id: Long, resolved: Boolean) = brainDumpDao.setResolved(id, resolved)

    suspend fun deleteNote(id: Long) = brainDumpDao.deleteById(id)
}
