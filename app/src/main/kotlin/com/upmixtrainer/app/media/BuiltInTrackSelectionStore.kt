package com.upmixtrainer.app.media

import android.content.Context
import com.upmixtrainer.media.BuiltInSignalProvider
import com.upmixtrainer.media.MaterialReference

/** Persists which of the generated tracks are included in the training pool. */
class BuiltInTrackSelectionStore(context: Context) {

    private val preferences =
        context.getSharedPreferences("built_in_track_selection", Context.MODE_PRIVATE)

    fun selected(): List<MaterialReference> {
        val selectedIds = preferences.getStringSet(KEY, null)?.toSet()
        return BuiltInSignalProvider.SIGNALS.filter {
            selectedIds == null || it.externalId in selectedIds
        }
    }

    fun setSelected(reference: MaterialReference, selected: Boolean) {
        require(reference.providerId == BuiltInSignalProvider.PROVIDER_ID) {
            "Not a built-in track: ${reference.externalId}"
        }
        require(BuiltInSignalProvider.SIGNALS.any { it.externalId == reference.externalId }) {
            "Unknown built-in track: ${reference.externalId}"
        }

        val selectedIds = preferences.getStringSet(KEY, null)?.toMutableSet()
            ?: BuiltInSignalProvider.SIGNALS.mapTo(mutableSetOf()) { it.externalId }
        if (selected) selectedIds += reference.externalId else selectedIds -= reference.externalId
        preferences.edit().putStringSet(KEY, selectedIds).apply()
    }

    private companion object {
        const val KEY = "selected_ids"
    }
}
