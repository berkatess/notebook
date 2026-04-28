package com.ba.data.di

import com.ba.domain.note.repository.NoteRepository
import com.ba.domain.category.repository.CategoryRepository
import com.ba.data.note.repository.NoteRepositoryImpl
import com.ba.data.category.repository.CategoryRepositoryImpl
import com.ba.domain.auth.repository.AuthRepository
import com.ba.data.auth.AuthRepositoryImpl
import com.ba.data.auth.GoogleAuthRepositoryImpl
import com.ba.data.auth.LocalDataCleanupRepositoryImpl
import com.ba.data.auth.RemoteDataCleanupRepositoryImpl
import com.ba.data.session.SessionRepositoryImpl
import com.ba.data.session.GuestDataMigrationRepositoryImpl
import com.ba.data.session.LocalSessionDataCleanupRepositoryImpl
import com.ba.domain.auth.repository.GoogleAuthRepository
import com.ba.domain.auth.repository.LocalDataCleanupRepository
import com.ba.domain.auth.repository.RemoteDataCleanupRepository
import com.ba.domain.session.repository.SessionRepository
import com.ba.domain.session.repository.GuestDataMigrationRepository
import com.ba.domain.session.repository.LocalSessionDataCleanupRepository
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
abstract class RepositoryModule {

    @Binds
    @Singleton
    abstract fun bindNoteRepository(
        impl: NoteRepositoryImpl
    ): NoteRepository

    @Binds
    @Singleton
    abstract fun bindCategoryRepository(
        impl: CategoryRepositoryImpl
    ): CategoryRepository

    @Binds
    @Singleton
    abstract fun bindAuthRepository(
        impl: AuthRepositoryImpl
    ): AuthRepository

    @Binds
    @Singleton
    abstract fun bindGoogleAuthRepository(
        impl: GoogleAuthRepositoryImpl
    ): GoogleAuthRepository

    @Binds
    @Singleton
    abstract fun bindLocalDataCleanupRepository(
        impl: LocalDataCleanupRepositoryImpl
    ): LocalDataCleanupRepository

    @Binds
    @Singleton
    abstract fun bindSessionRepository(
        impl: SessionRepositoryImpl
    ): SessionRepository

    @Binds
    @Singleton
    abstract fun bindGuestDataMigrationRepository(
        impl: GuestDataMigrationRepositoryImpl
    ): GuestDataMigrationRepository

    @Binds
    @Singleton
    abstract fun bindLocalSessionDataCleanupRepository(
        impl: LocalSessionDataCleanupRepositoryImpl
    ): LocalSessionDataCleanupRepository

    @Binds
    @Singleton
    abstract fun bindRemoteDataCleanupRepository(
        impl: RemoteDataCleanupRepositoryImpl
    ): RemoteDataCleanupRepository

}
