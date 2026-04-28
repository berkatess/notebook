package com.ba.data.logger

import android.util.Log
import com.ba.core.logger.AppLogger
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Android-backed [AppLogger] implementation.
 *
 * This is the only class in the project that calls android.util.Log directly.
 * All other layers depend on [AppLogger] and remain framework-agnostic.
 */
@Singleton
class AndroidAppLogger @Inject constructor() : AppLogger {

    override fun d(tag: String, message: String) { Log.d(tag, message) }

    override fun i(tag: String, message: String) { Log.i(tag, message) }

    override fun w(tag: String, message: String, throwable: Throwable?) {
        if (throwable != null) Log.w(tag, message, throwable) else Log.w(tag, message)
    }

    override fun e(tag: String, message: String, throwable: Throwable?) {
        if (throwable != null) Log.e(tag, message, throwable) else Log.e(tag, message)
    }
}
