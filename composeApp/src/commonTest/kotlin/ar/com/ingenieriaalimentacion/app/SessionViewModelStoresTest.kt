package ar.com.ingenieriaalimentacion.app

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.CreationExtras
import kotlin.reflect.KClass
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertNotSame
import kotlin.test.assertSame
import kotlin.test.assertTrue

class SessionViewModelStoresTest {
    private class Probe : ViewModel() {
        var cleared = false
        override fun onCleared() {
            cleared = true
        }
    }

    private val factory = object : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: KClass<T>, extras: CreationExtras): T = Probe() as T
    }

    private fun probeIn(stores: SessionViewModelStores, key: Any): Probe =
        ViewModelProvider.create(stores.storeFor(key), factory)[Probe::class]

    @Test
    fun sameGraphKeyKeepsViewModelsAcrossRecreation() {
        val stores = SessionViewModelStores()
        val first = probeIn(stores, "graph-1")
        // Activity recreation recomposes the same graph and asks for the same key again.
        assertSame(first, probeIn(stores, "graph-1"))
        assertFalse(first.cleared)
    }

    @Test
    fun newGraphKeyClearsThePreviousSessionsViewModels() {
        val stores = SessionViewModelStores()
        val first = probeIn(stores, "graph-1")
        val second = probeIn(stores, "graph-2")
        assertNotSame(first, second)
        assertTrue(first.cleared)
        stores.clear()
        assertTrue(second.cleared)
    }
}
