package ar.com.ingenieriaalimentacion.app

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelStore

/**
 * Owns the [ViewModelStore] of the current session graph. Each session graph gets its own store
 * so an account's screen state never leaks into the next one. The store lives here, in the
 * Activity-scoped store, and not in the composition, so it survives Activity recreation
 * (rotation, locale, font scale). It is cleared only when the graph key changes, the session
 * leaves the graph (Initializing/Closing), or the Activity finishes.
 */
class SessionViewModelStores : ViewModel() {
    private var currentKey: Any? = null
    private var current: ViewModelStore? = null

    fun storeFor(key: Any): ViewModelStore {
        current?.takeIf { currentKey == key }?.let { return it }
        current?.clear()
        return ViewModelStore().also {
            current = it
            currentKey = key
        }
    }

    fun clear() {
        current?.clear()
        current = null
        currentKey = null
    }

    override fun onCleared() = clear()
}
