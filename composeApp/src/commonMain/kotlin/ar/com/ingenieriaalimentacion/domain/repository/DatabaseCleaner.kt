package ar.com.ingenieriaalimentacion.domain.repository

/** Removes reusable caches and, on explicit sign-out, the departing account's queued work. */
interface DatabaseCleaner {
    suspend fun clearCaches()
    suspend fun clearForSignOut(ownerId: String)

    /**
     * Assigns queued rows written before queue ownership existed (null owner) to [ownerId].
     * Only called when restoring a session stored by an app version that predates ownership.
     */
    suspend fun adoptUnownedQueues(ownerId: String)
}

class DatabaseCleanupException(cause: Throwable) : Exception("Unable to clear local data", cause)
