package com.ba.core.logger

/**
 * Framework-agnostic logging abstraction.
 *
 * Lives in the core module so it can be referenced by both the domain layer
 * (pure JVM) and the data layer without pulling in any Android dependencies.
 *
 * The concrete implementation backed by the Android Log API is provided by
 * the data module and bound via Hilt.
 */
interface AppLogger {
    fun d(tag: String, message: String)
    fun i(tag: String, message: String)
    fun w(tag: String, message: String, throwable: Throwable? = null)
    fun e(tag: String, message: String, throwable: Throwable? = null)
}


