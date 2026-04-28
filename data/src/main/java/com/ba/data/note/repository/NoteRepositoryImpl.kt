package com.ba.data.note.repository

import com.ba.core.coroutines.DispatcherProvider
import com.ba.core.data.FetchStrategy
import com.ba.core.network.NetworkMonitor
import com.ba.core.result.Result
import com.ba.core.sync.NoteSyncScheduler
import com.ba.data.note.local.NoteLocalDataSource
import com.ba.data.note.mapper.toDomain
import com.ba.data.note.mapper.toEntity
import com.ba.data.note.mapper.toRemoteDto
import com.ba.data.note.remote.NoteRemoteDataSource
import com.ba.data.sync.SyncState
import com.ba.domain.auth.repository.AuthRepository
import com.ba.domain.error.NoteError
import com.ba.domain.note.model.Note
import com.ba.domain.note.repository.NoteRepository
import com.ba.domain.session.model.Session
import com.ba.domain.session.repository.SessionRepository
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.launch
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

@OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
@Singleton
class NoteRepositoryImpl @Inject constructor(
    private val remote: NoteRemoteDataSource,
    private val local: NoteLocalDataSource,
    private val dispatchers: DispatcherProvider,
    private val noteSyncScheduler: NoteSyncScheduler,
    private val authRepository: AuthRepository,
    private val networkMonitor: NetworkMonitor,
    private val sessionRepository: SessionRepository
) : NoteRepository {

    /** Current ownerId derived from session (null = guest). */
    private fun currentOwnerId(): String? = when (val s = sessionRepository.currentSession()) {
        is Session.User -> s.uid
        Session.Guest -> null
    }

    private fun signedInUserIdOrNull(): String? = authRepository.currentUserIdOrNull()

    // ------------------------------------------------------------------
    // getNotes – session-aware
    // ------------------------------------------------------------------

    override fun getNotes(strategy: FetchStrategy): Flow<Result<List<Note>>> {
        return sessionRepository.session.flatMapLatest { session ->
            val ownerId = when (session) {
                is Session.User -> session.uid
                Session.Guest -> null
            }
            val uid = if (session is Session.User) session.uid else null

            // Local-only mode: remote strategies fall back to cached local behavior.
            if (uid == null && strategy in setOf(FetchStrategy.FRESH, FetchStrategy.FALLBACK, FetchStrategy.SYNCED)) {
                return@flatMapLatest getNotesCached(ownerId)
            }

            when (strategy) {
                FetchStrategy.FAST     -> getNotesFast(ownerId, uid)
                FetchStrategy.CACHED   -> getNotesCached(ownerId)
                FetchStrategy.FRESH    -> getNotesFresh(uid, ownerId, saveToLocal = true)
                FetchStrategy.FALLBACK -> getNotesFallback(ownerId, uid, saveToLocal = true)
                FetchStrategy.SYNCED   -> getNotesSynced(ownerId, uid)
            }
        }
    }

    // ------------------------------------------------------------------
    // getNotesByCategory – session-aware
    // ------------------------------------------------------------------

    override fun getNotesByCategory(
        categoryId: String,
        strategy: FetchStrategy
    ): Flow<Result<List<Note>>> {
        return sessionRepository.session.flatMapLatest { session ->
            val ownerId = when (session) {
                is Session.User -> session.uid
                Session.Guest -> null
            }
            val uid = if (session is Session.User) session.uid else null

            if (uid == null && strategy in setOf(FetchStrategy.FRESH, FetchStrategy.FALLBACK, FetchStrategy.SYNCED)) {
                return@flatMapLatest getNotesByCategoryCached(ownerId, categoryId)
            }

            when (strategy) {
                FetchStrategy.FAST     -> getNotesByCategoryFast(ownerId, uid, categoryId)
                FetchStrategy.CACHED   -> getNotesByCategoryCached(ownerId, categoryId)
                FetchStrategy.FRESH    -> getNotesByCategoryFresh(uid, ownerId, categoryId, saveToLocal = true)
                FetchStrategy.FALLBACK -> getNotesByCategoryFallback(ownerId, uid, categoryId, saveToLocal = true)
                FetchStrategy.SYNCED   -> getNotesByCategorySynced(ownerId, uid, categoryId)
            }
        }
    }

    // ------------------------------------------------------------------
    // getNoteById
    // ------------------------------------------------------------------

    override fun getNoteById(id: String): Flow<Result<Note>> = channelFlow {
        send(Result.Loading)

        val localJob = launch(dispatchers.io) {
            local.observeNoteById(id).collect { entity ->
                if (entity == null) {
                    send(Result.Error(error = NoteError.NoteNotFound))
                } else {
                    send(Result.Success(entity.toDomain()))
                }
            }
        }

        val remoteJob = launch(dispatchers.io) {
            val uid = signedInUserIdOrNull() ?: return@launch
            if (!networkMonitor.isOnlineNow()) return@launch

            runCatching {
                remote.observeNoteById(uid, id).collect { remoteResult ->
                    val pair = remoteResult ?: return@collect
                    val (docId, dto) = pair

                    val current = local.getNoteById(docId)
                    if (current?.syncState == SyncState.PENDING ||
                        current?.syncState == SyncState.PENDING_DELETE
                    ) {
                        return@collect
                    }

                    val domain = dto.toDomain(docId)
                    local.saveNote(domain.toEntity(ownerId = uid, syncState = SyncState.SYNCED))
                }
            }
        }

        awaitClose {
            localJob.cancel()
            remoteJob.cancel()
        }
    }.flowOn(dispatchers.io)

    // ------------------------------------------------------------------
    // Create / Update / Delete
    // ------------------------------------------------------------------

    override suspend fun createNote(note: Note): Result<Note> {
        val id = note.id.ifBlank { UUID.randomUUID().toString() }
        val toSave = note.copy(id = id)
        val ownerId = currentOwnerId()

        return try {
            local.saveNote(toSave.toEntity(ownerId = ownerId, syncState = SyncState.PENDING))

            if (networkMonitor.isOnlineNow()) {
                val uid = authRepository.currentNonAnonymousUserIdOrNull()
                if (uid != null) {
                    runCatching {
                        remote.updateNote(uid, toSave.id, toSave.toRemoteDto())
                        local.markAsSynced(toSave.id)
                    }.getOrElse {
                        noteSyncScheduler.schedule()
                    }
                } else {
                    noteSyncScheduler.schedule()
                }
            } else {
                noteSyncScheduler.schedule()
            }

            Result.Success(toSave)
        } catch (e: Exception) {
            Result.Error(error = NoteError.SaveNoteLocalFailed, throwable = e)
        }
    }

    override suspend fun updateNote(note: Note): Result<Note> {
        if (note.id.isBlank()) return Result.Error(error = NoteError.EmptyNoteId)
        val ownerId = currentOwnerId()

        return try {
            local.updateNote(note.toEntity(ownerId = ownerId, syncState = SyncState.PENDING))

            if (networkMonitor.isOnlineNow()) {
                val uid = authRepository.currentNonAnonymousUserIdOrNull()
                if (uid != null) {
                    runCatching {
                        remote.updateNote(uid, note.id, note.toRemoteDto())
                        local.markAsSynced(note.id)
                    }.getOrElse {
                        noteSyncScheduler.schedule()
                    }
                } else {
                    noteSyncScheduler.schedule()
                }
            } else {
                noteSyncScheduler.schedule()
            }

            Result.Success(note)
        } catch (e: Exception) {
            Result.Error(error = NoteError.UpdateNoteFailed, throwable = e)
        }
    }

    override suspend fun deleteNote(id: String): Result<Unit> {
        return try {
            val uid = authRepository.currentNonAnonymousUserIdOrNull()

            if (uid == null) {
                local.hardDelete(id)
                return Result.Success(Unit)
            }

            local.markDeleted(id)

            if (networkMonitor.isOnlineNow()) {
                runCatching {
                    remote.deleteNote(uid, id)
                    local.hardDelete(id)
                }.getOrElse {
                    noteSyncScheduler.schedule()
                }
            } else {
                noteSyncScheduler.schedule()
            }

            Result.Success(Unit)
        } catch (e: Exception) {
            Result.Error(error = NoteError.DeleteNoteFailed, throwable = e)
        }
    }

    // ------------------------------------------------------------------
    // Misc
    // ------------------------------------------------------------------

    override suspend fun hasAnyNotesLocally(): Boolean = local.hasAnyNotes()

    override suspend fun refreshNotes(): Result<Unit> {
        return try {
            val uid = signedInUserIdOrNull() ?: return Result.Success(Unit)
            if (!networkMonitor.isOnlineNow()) return Result.Success(Unit)

            val domainNotes = fetchNotesRemoteOnce(uid)
            cacheRemoteNotesAsSynced(domainNotes, uid)

            Result.Success(Unit)
        } catch (e: Exception) {
            Result.Error(error = NoteError.RefreshNotesFailed, throwable = e)
        }
    }

    // ------------------------------------------------------------------
    // Strategy implementations — getNotes
    // ------------------------------------------------------------------

    private fun getNotesFast(ownerId: String?, uid: String?): Flow<Result<List<Note>>> = channelFlow {
        send(Result.Loading)

        val localJob = launch(dispatchers.io) {
            getNotesLocal(ownerId).collect { notes ->
                send(Result.Success(notes))
            }
        }

        val remoteJob = launch(dispatchers.io) {
            if (uid == null) return@launch
            if (!networkMonitor.isOnlineNow()) return@launch

            runCatching {
                val domainNotes = fetchNotesRemoteOnce(uid)
                cacheRemoteNotesAsSynced(domainNotes, uid)
            }
        }

        awaitClose {
            localJob.cancel()
            remoteJob.cancel()
        }
    }.flowOn(dispatchers.io)

    private fun getNotesCached(ownerId: String?): Flow<Result<List<Note>>> =
        getNotesLocal(ownerId)
            .map<List<Note>, Result<List<Note>>> { notes -> Result.Success(notes) }
            .onStart { emit(Result.Loading) }
            .catch { e -> emit(Result.Error(error = NoteError.LoadNotesLocalFailed, throwable = e)) }
            .flowOn(dispatchers.io)

    private fun getNotesFresh(uid: String?, ownerId: String?, saveToLocal: Boolean): Flow<Result<List<Note>>> = flow {
        if (uid == null) {
            emit(Result.Error(error = NoteError.SignInRequiredForRemoteFetch))
            return@flow
        }

        emitAll(
            getNotesRemote(uid)
                .map<List<Note>, Result<List<Note>>> { domain ->
                    if (saveToLocal) runCatching { cacheRemoteNotesAsSynced(domain, uid) }
                    Result.Success(domain)
                }
                .onStart { emit(Result.Loading) }
        )
    }.catch { e ->
        emit(Result.Error(error = NoteError.LoadNotesRemoteFailed, throwable = e))
    }.flowOn(dispatchers.io)

    private fun getNotesFallback(ownerId: String?, uid: String?, saveToLocal: Boolean): Flow<Result<List<Note>>> = channelFlow {
        send(Result.Loading)

        val remoteOk = if (uid != null && networkMonitor.isOnlineNow()) {
            runCatching {
                getNotesRemote(uid).collect { domain ->
                    if (saveToLocal) runCatching { cacheRemoteNotesAsSynced(domain, uid) }
                    send(Result.Success(domain))
                }
            }.isSuccess
        } else {
            false
        }

        if (!remoteOk) {
            getNotesLocal(ownerId).collect { notes ->
                send(Result.Success(notes))
            }
        }
    }.catch { e ->
        emit(Result.Error(error = NoteError.LoadNotesFallbackFailed, throwable = e))
    }.flowOn(dispatchers.io)

    private fun getNotesSynced(ownerId: String?, uid: String?): Flow<Result<List<Note>>> = flow {
        emit(Result.Loading)

        if (uid == null) {
            emitAll(getNotesCached(ownerId))
            return@flow
        }

        if (!networkMonitor.isOnlineNow()) {
            emit(Result.Error(error = NoteError.NoInternetConnection))
            return@flow
        }

        val domainNotes = fetchNotesRemoteOnce(uid)
        cacheRemoteNotesAsSynced(domainNotes, uid)

        emit(Result.Success(domainNotes))
    }.catch { e ->
        emit(Result.Error(error = NoteError.SyncNotesFailed, throwable = e))
    }.flowOn(dispatchers.io)

    // ------------------------------------------------------------------
    // Strategy implementations — getNotesByCategory
    // ------------------------------------------------------------------

    private fun getNotesByCategoryFast(
        ownerId: String?, uid: String?, categoryId: String
    ): Flow<Result<List<Note>>> = channelFlow {
        send(Result.Loading)

        val localJob = launch(dispatchers.io) {
            getNotesLocalByCategory(ownerId, categoryId).collect {
                send(Result.Success(it))
            }
        }

        val remoteJob = launch(dispatchers.io) {
            if (uid == null) return@launch
            if (!networkMonitor.isOnlineNow()) return@launch

            runCatching {
                val notes = fetchNotesRemoteByCategoryOnce(uid, categoryId)
                cacheRemoteNotesAsSynced(notes, uid)
            }
        }

        awaitClose {
            localJob.cancel()
            remoteJob.cancel()
        }
    }

    private fun getNotesByCategoryCached(ownerId: String?, categoryId: String): Flow<Result<List<Note>>> =
        getNotesLocalByCategory(ownerId, categoryId)
            .map<List<Note>, Result<List<Note>>> { Result.Success(it) }
            .onStart { emit(Result.Loading) }
            .catch { e -> emit(Result.Error(error = NoteError.LoadNotesLocalFailed, throwable = e)) }
            .flowOn(dispatchers.io)

    private fun getNotesByCategoryFresh(
        uid: String?, ownerId: String?, categoryId: String, saveToLocal: Boolean
    ): Flow<Result<List<Note>>> = flow {
        if (uid == null) {
            emit(Result.Error(error = NoteError.SignInRequiredForRemoteFetch))
            return@flow
        }

        emitAll(
            getNotesRemoteByCategory(uid, categoryId)
                .map<List<Note>, Result<List<Note>>> { domain ->
                    if (saveToLocal) runCatching { cacheRemoteNotesAsSynced(domain, uid) }
                    Result.Success(domain)
                }
                .onStart { emit(Result.Loading) }
        )
    }.catch { e ->
        emit(Result.Error(error = NoteError.LoadNotesRemoteFailed, throwable = e))
    }.flowOn(dispatchers.io)

    private fun getNotesByCategoryFallback(
        ownerId: String?, uid: String?, categoryId: String, saveToLocal: Boolean
    ): Flow<Result<List<Note>>> = channelFlow {
        send(Result.Loading)

        val remoteOk = if (uid != null && networkMonitor.isOnlineNow()) {
            runCatching {
                getNotesRemoteByCategory(uid, categoryId).collect { domain ->
                    if (saveToLocal) runCatching { cacheRemoteNotesAsSynced(domain, uid) }
                    send(Result.Success(domain))
                }
            }.isSuccess
        } else {
            false
        }

        if (!remoteOk) {
            getNotesLocalByCategory(ownerId, categoryId).collect { notes ->
                send(Result.Success(notes))
            }
        }
    }.catch { e ->
        emit(Result.Error(error = NoteError.LoadNotesFallbackFailed, throwable = e))
    }.flowOn(dispatchers.io)

    private fun getNotesByCategorySynced(
        ownerId: String?, uid: String?, categoryId: String
    ): Flow<Result<List<Note>>> = flow {
        emit(Result.Loading)

        if (uid == null) {
            emitAll(getNotesByCategoryCached(ownerId, categoryId))
            return@flow
        }

        if (!networkMonitor.isOnlineNow()) {
            emit(Result.Error(error = NoteError.NoInternetConnection))
            return@flow
        }

        val domainNotes = fetchNotesRemoteByCategoryOnce(uid, categoryId)
        cacheRemoteNotesAsSynced(domainNotes, uid)

        emit(Result.Success(domainNotes))
    }.catch { e ->
        emit(Result.Error(error = NoteError.SyncNotesFailed, throwable = e))
    }.flowOn(dispatchers.io)

    // ------------------------------------------------------------------
    // Single Source of Truth helpers
    // ------------------------------------------------------------------

    private fun getNotesLocal(ownerId: String?): Flow<List<Note>> =
        local.observeNotesByOwner(ownerId)
            .map { entities -> entities.map { it.toDomain() } }

    private fun getNotesLocalByCategory(ownerId: String?, categoryId: String): Flow<List<Note>> =
        local.observeNotesByOwnerAndCategory(ownerId, categoryId)
            .map { entities -> entities.map { it.toDomain() } }

    private fun getNotesRemote(uid: String): Flow<List<Note>> = flow {
        emitAll(
            remote.getNotes(uid)
                .map { pairs -> pairs.map { (id, dto) -> dto.toDomain(id) } }
        )
    }

    private suspend fun fetchNotesRemoteOnce(uid: String): List<Note> {
        return remote.fetchNotesOnce(uid).map { (id, dto) -> dto.toDomain(id) }
    }

    private fun getNotesRemoteByCategory(uid: String, categoryId: String): Flow<List<Note>> = flow {
        emitAll(
            remote.observeNotesByCategory(uid, categoryId)
                .map { pairs -> pairs.map { (id, dto) -> dto.toDomain(id) } }
        )
    }

    private suspend fun fetchNotesRemoteByCategoryOnce(
        uid: String,
        categoryId: String
    ): List<Note> {
        return remote.fetchNotesByCategoryOnce(uid, categoryId)
            .map { (id, dto) -> dto.toDomain(id) }
    }

    /**
     * Writes remote data into local cache as SYNCED.
     * Pending local changes (PENDING / PENDING_DELETE) are never overwritten.
     */
    private suspend fun cacheRemoteNotesAsSynced(notes: List<Note>, uid: String) {
        val pendingIds = local.getPendingNotes()
            .mapTo(mutableSetOf()) { it.id }
            .apply { addAll(local.getPendingDeletes().map { it.id }) }

        val toUpsert = notes
            .filterNot { it.id in pendingIds }
            .map { it.toEntity(ownerId = uid, syncState = SyncState.SYNCED) }

        if (toUpsert.isNotEmpty()) {
            local.saveNotes(toUpsert)
        }
    }
}
