package androidx.lifecycle

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob

/** Stands in for the class of the same name in Android. */
abstract class ViewModel(internal val scope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)) {
    protected open fun onCleared() = Unit
}

val ViewModel.viewModelScope: CoroutineScope get() = scope
