package com.ba.data.category.repository

import com.ba.core.coroutines.DispatcherProvider
import com.ba.core.data.FetchStrategy
import com.ba.core.network.NetworkMonitor
import com.ba.core.result.Result
import com.ba.core.sync.CategorySyncScheduler
import com.ba.data.category.local.CategoryLocalDataSource
import com.ba.data.category.mapper.toDomain
import com.ba.data.category.mapper.toEntity
import com.ba.data.category.remote.CategoryRemoteDataSource
import com.ba.data.sync.SyncState
import com.ba.domain.auth.repository.AuthRepository
import com.ba.domain.category.model.Category
import com.ba.domain.category.repository.CategoryRepository
import com.ba.domain.error.CategoryError
import com.ba.domain.session.model.Session
import com.ba.domain.session.repository.SessionRepository
import com.google.firebase.firestore.FirebaseFirestoreException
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
import kotlinx.coroutines.withContext
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

@OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
@Singleton
class CategoryRepositoryImpl @Inject constructor(
    private val local: CategoryLocalDataSource,
    private val remote: CategoryRemoteDataSource,
    private val dispatchers: DispatcherProvider,
    private val categorySyncScheduler: CategorySyncScheduler,
    private val authRepository: AuthRepository,
    private val networkMonitor: NetworkMonitor,
    private val sessionRepository: SessionRepository
) : CategoryRepository {

    /** Current ownerId derived from session (null = guest). */
    private fun currentOwnerId(): String? = when (val s = sessionRepository.currentSession()) {
        is Session.User -> s.uid
        Session.Guest -> null
    }

    private fun signedInUserIdOrNull(): String? = authRepository.currentUserIdOrNull()

    // ------------------------------------------------------------------
    // observeCategories – session-aware
    // ------------------------------------------------------------------

    override fun observeCategories(strategy: FetchStrategy): Flow<Result<List<Category>>> {
        return sessionRepository.session.flatMapLatest { session ->
            val ownerId = when (session) {
                is Session.User -> session.uid
                Session.Guest -> null
            }
            val uid = if (session is Session.User) session.uid else null

            if (uid == null && strategy in setOf(FetchStrategy.FRESH, FetchStrategy.FALLBACK, FetchStrategy.SYNCED)) {
                return@flatMapLatest observeCategoriesCached(ownerId)
            }

            when (strategy) {
                FetchStrategy.FAST     -> observeCategoriesFast(ownerId, uid)
                FetchStrategy.CACHED   -> observeCategoriesCached(ownerId)
                FetchStrategy.FRESH    -> observeCategoriesFresh(uid, ownerId, saveToLocal = true)
                FetchStrategy.FALLBACK -> observeCategoriesFallback(ownerId, uid, saveToLocal = true)
                FetchStrategy.SYNCED   -> observeCategoriesSynced(ownerId, uid)
            }
        }
    }

    // ------------------------------------------------------------------
    // Refresh / Get single / Get list (one-shot)
    // ------------------------------------------------------------------

    override suspend fun refreshCategories(): Result<Unit> = withContext(dispatchers.io) {
        runCatching {
            val uid = signedInUserIdOrNull() ?: return@runCatching
            if (!networkMonitor.isOnlineNow()) return@runCatching

            val remoteDomain = fetchCategoriesRemoteOnce(uid)
            cacheRemoteCategoriesAsSynced(remoteDomain, uid)
        }.fold(
            onSuccess = { Result.Success(Unit) },
            onFailure = { e -> Result.Error(error = CategoryError.RefreshFailed, throwable = e) }
        )
    }

    override suspend fun getCategoryById(id: String): Result<Category> =
        withContext(dispatchers.io) {
            try {
                val localEntity = local.getCategoryById(id)
                if (localEntity != null) {
                    return@withContext Result.Success(localEntity.toDomain())
                }

                val uid = signedInUserIdOrNull()
                if (uid == null || !networkMonitor.isOnlineNow()) {
                    return@withContext Result.Error(error = CategoryError.NotFoundLocal)
                }

                val remotePair = remote.getCategoryById(uid, id)
                    ?: return@withContext Result.Error(error = CategoryError.NotFound)

                val (docId, dto) = remotePair
                val domain = dto.toDomain(docId)

                val pendingIds = local.getPendingCreates()
                    .mapTo(mutableSetOf()) { it.id }
                    .apply { addAll(local.getPendingDeletes().map { it.id }) }

                if (docId in pendingIds) {
                    return@withContext Result.Success(domain)
                }

                local.saveCategory(domain.toEntity(ownerId = uid, syncState = SyncState.SYNCED))
                Result.Success(domain)
            } catch (e: Exception) {
                val localEntity = local.getCategoryById(id)
                if (localEntity != null) Result.Success(localEntity.toDomain())
                else Result.Error(error = CategoryError.LoadFailedSingle, throwable = e)
            }
        }

    override suspend fun getCategories(): Result<List<Category>> = withContext(dispatchers.io) {
        try {
            val uid = signedInUserIdOrNull()
            val ownerId = currentOwnerId()

            if (uid != null && networkMonitor.isOnlineNow()) {
                val remoteDomain = fetchCategoriesRemoteOnce(uid)
                cacheRemoteCategoriesAsSynced(remoteDomain, uid)
                return@withContext Result.Success(remoteDomain)
            }

            Result.Success(getCategoriesLocalOnce(ownerId))
        } catch (e: Exception) {
            val ownerId = currentOwnerId()
            val localDomain = getCategoriesLocalOnce(ownerId)
            if (localDomain.isNotEmpty()) Result.Success(localDomain)
            else Result.Error(error = CategoryError.LoadFailedList, throwable = e)
        }
    }

    // ------------------------------------------------------------------
    // Create / Update / Delete
    // ------------------------------------------------------------------

    override suspend fun createCategory(
        name: String,
        imageUrl: String?,
        colorHex: String?,
        order: Int
    ): Result<Category> = withContext(dispatchers.io) {
        try {
            val ownerId = currentOwnerId()
            val category = Category(
                id = UUID.randomUUID().toString(),
                name = name,
                imageUrl = imageUrl,
                colorHex = colorHex,
                order = order
            )

            local.saveCategory(category.toEntity(ownerId = ownerId, syncState = SyncState.PENDING))
            categorySyncScheduler.schedule()

            Result.Success(category)
        } catch (e: Exception) {
            Result.Error(error = CategoryError.CreateFailed, throwable = e)
        }
    }

    override suspend fun updateCategory(
        id: String,
        name: String,
        imageUrl: String?,
        colorHex: String?,
        order: Int
    ): Result<Category> = withContext(dispatchers.io) {
        try {
            val ownerId = currentOwnerId()
            val category = Category(
                id = id,
                name = name,
                imageUrl = imageUrl,
                colorHex = colorHex,
                order = order
            )

            local.saveCategory(category.toEntity(ownerId = ownerId, syncState = SyncState.PENDING))
            categorySyncScheduler.schedule()

            Result.Success(category)
        } catch (e: Exception) {
            Result.Error(error = CategoryError.UpdateFailed, throwable = e)
        }
    }

    override suspend fun deleteCategory(id: String): Result<Unit> = withContext(dispatchers.io) {
        try {
            val uid = authRepository.currentNonAnonymousUserIdOrNull()

            if (uid == null) {
                local.hardDelete(id)
                return@withContext Result.Success(Unit)
            }

            local.markDeleted(id)
            categorySyncScheduler.schedule()

            Result.Success(Unit)
        } catch (e: Exception) {
            Result.Error(error = CategoryError.DeleteFailed, throwable = e)
        }
    }

    // ------------------------------------------------------------------
    // Single Source of Truth helpers
    // ------------------------------------------------------------------

    private fun getCategoriesLocal(ownerId: String?): Flow<List<Category>> =
        local.observeCategoriesByOwner(ownerId)
            .map { entities -> entities.map { it.toDomain() } }

    private suspend fun getCategoriesLocalOnce(ownerId: String?): List<Category> =
        local.getCategoriesByOwner(ownerId).map { it.toDomain() }

    private fun getCategoriesRemote(uid: String): Flow<List<Category>> = flow {
        emitAll(
            remote.observeCategories(uid)
                .map { pairs -> pairs.map { (id, dto) -> dto.toDomain(id) } }
        )
    }

    private suspend fun fetchCategoriesRemoteOnce(uid: String): List<Category> {
        return remote.fetchCategoriesOnce(uid)
            .map { (id, dto) -> dto.toDomain(id) }
    }

    private suspend fun cacheRemoteCategoriesAsSynced(categories: List<Category>, uid: String) {
        val pendingIds = local.getPendingCreates()
            .mapTo(mutableSetOf()) { it.id }
            .apply { addAll(local.getPendingDeletes().map { it.id }) }

        val toUpsert = categories
            .filterNot { it.id in pendingIds }
            .map { it.toEntity(ownerId = uid, syncState = SyncState.SYNCED) }

        if (toUpsert.isNotEmpty()) {
            local.saveCategories(toUpsert)
        }
    }

    // ------------------------------------------------------------------
    // Strategy implementations
    // ------------------------------------------------------------------

    private fun observeCategoriesCached(ownerId: String?): Flow<Result<List<Category>>> =
        getCategoriesLocal(ownerId)
            .map<List<Category>, Result<List<Category>>> { Result.Success(it) }
            .onStart { emit(Result.Loading) }
            .catch { e -> emit(Result.Error(error = CategoryError.LoadLocalFailed, throwable = e)) }
            .flowOn(dispatchers.io)

    private fun observeCategoriesFast(ownerId: String?, uid: String?): Flow<Result<List<Category>>> = channelFlow {
        send(Result.Loading)

        val localJob = launch(dispatchers.io) {
            getCategoriesLocal(ownerId).collect { domain ->
                send(Result.Success(domain))
            }
        }

        val remoteJob = launch(dispatchers.io) {
            if (uid == null) return@launch

            runCatching {
                if (!networkMonitor.isOnlineNow()) return@runCatching

                getCategoriesRemote(uid).collect { domain ->
                    cacheRemoteCategoriesAsSynced(domain, uid)
                }
            }.onFailure { e ->
                if (e !is FirebaseFirestoreException ||
                    e.code != FirebaseFirestoreException.Code.PERMISSION_DENIED
                ) {
                    send(Result.Error(error = CategoryError.ObserveRemoteFailed, throwable = e))
                }
            }
        }

        awaitClose {
            localJob.cancel()
            remoteJob.cancel()
        }
    }.flowOn(dispatchers.io)

    private fun observeCategoriesFresh(uid: String?, ownerId: String?, saveToLocal: Boolean): Flow<Result<List<Category>>> = flow {
        if (uid == null) {
            throw IllegalStateException("Sign-in required for remote fetch")
        }

        emitAll(
            getCategoriesRemote(uid)
                .map<List<Category>, Result<List<Category>>> { domain ->
                    if (saveToLocal) runCatching { cacheRemoteCategoriesAsSynced(domain, uid) }
                    Result.Success(domain)
                }
                .onStart { emit(Result.Loading) }
        )
    }.catch { e ->
        emit(Result.Error(error = CategoryError.LoadRemoteFailed, throwable = e))
    }.flowOn(dispatchers.io)

    private fun observeCategoriesFallback(ownerId: String?, uid: String?, saveToLocal: Boolean): Flow<Result<List<Category>>> =
        channelFlow {
            send(Result.Loading)

            val remoteOk = if (uid != null && networkMonitor.isOnlineNow()) {
                runCatching {
                    getCategoriesRemote(uid).collect { domain ->
                        if (saveToLocal) runCatching { cacheRemoteCategoriesAsSynced(domain, uid) }
                        send(Result.Success(domain))
                    }
                }.isSuccess
            } else {
                false
            }

            if (!remoteOk) {
                getCategoriesLocal(ownerId).collect { domain ->
                    send(Result.Success(domain))
                }
            }
        }.catch { e ->
            emit(Result.Error(error = CategoryError.LoadFallbackFailed, throwable = e))
        }.flowOn(dispatchers.io)

    private fun observeCategoriesSynced(ownerId: String?, uid: String?): Flow<Result<List<Category>>> = flow {
        emit(Result.Loading)

        if (uid != null && networkMonitor.isOnlineNow()) {
            val remoteDomain = fetchCategoriesRemoteOnce(uid)
            cacheRemoteCategoriesAsSynced(remoteDomain, uid)
        }

        getCategoriesLocal(ownerId).collect { domain ->
            emit(Result.Success(domain))
        }
    }.catch { e ->
        emit(Result.Error(error = CategoryError.SyncFailed, throwable = e))
    }.flowOn(dispatchers.io)
}
