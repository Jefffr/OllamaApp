package org.canalweb.ollamaapp.ui.tabs

import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner

class TabViewModelStoreOwner : ViewModelStoreOwner {
    override val viewModelStore = ViewModelStore()
    fun clear() = viewModelStore.clear()
}
