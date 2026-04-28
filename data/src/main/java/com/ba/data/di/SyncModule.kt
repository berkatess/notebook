package com.ba.data.di

import com.ba.core.sync.CategorySyncScheduler
import com.ba.core.sync.NoteSyncScheduler
import com.ba.data.category.sync.CategorySyncSchedulerImpl
import com.ba.data.note.sync.NoteSyncSchedulerImpl
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
abstract class SyncModule {

    @Binds
    @Singleton
    abstract fun bindNoteSyncScheduler(
        impl: NoteSyncSchedulerImpl
    ): NoteSyncScheduler

    @Binds
    @Singleton
    abstract fun bindCategorySyncScheduler(
        impl: CategorySyncSchedulerImpl
    ): CategorySyncScheduler
}
