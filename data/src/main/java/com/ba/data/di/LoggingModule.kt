package com.ba.data.di

import com.ba.core.logger.AppLogger
import com.ba.data.logger.AndroidAppLogger
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

/**
 * Provides the [AppLogger] binding for the entire application.
 *
 * [AndroidAppLogger] is the sole implementation and is the only class that
 * calls [android.util.Log] directly. All other layers (domain, data) receive
 * [AppLogger] via injection and remain framework-agnostic.
 */
@Module
@InstallIn(SingletonComponent::class)
abstract class LoggingModule {

    @Binds
    @Singleton
    abstract fun bindAppLogger(impl: AndroidAppLogger): AppLogger
}


