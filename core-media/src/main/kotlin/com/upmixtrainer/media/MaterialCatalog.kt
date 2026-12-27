package com.upmixtrainer.media

import com.upmixtrainer.language.Words

/**
 * Aggregates the available providers and answers the one question the training
 * UI cares about: can I run a scored exercise on this track?
 */
class MaterialCatalog(providers: List<MaterialProvider>) {

    private val byId: Map<String, MaterialProvider> = providers.associateBy { it.id }

    val providers: List<MaterialProvider> = providers

    /** Providers whose material can be processed, i.e. usable in Test mode. */
    val trainableProviders: List<MaterialProvider> =
        providers.filter { it.capability == MaterialCapability.FULL_DSP }

    fun provider(id: String): MaterialProvider =
        byId[id] ?: throw IllegalArgumentException("Unknown material provider: $id")

    fun canTrainOn(reference: MaterialReference): Boolean =
        byId[reference.providerId]?.capability == MaterialCapability.FULL_DSP

    /**
     * Explains, in user-facing terms, why a reference cannot be trained on.
     * Returns null when it can.
     */
    fun trainingBlockedReason(reference: MaterialReference): Words? {
        val provider = byId[reference.providerId] ?: return Words("This track is no longer available.", "Diesen Titel gibt es nicht mehr.")
        return when (provider.capability) {
            MaterialCapability.FULL_DSP -> null
            MaterialCapability.BROWSE_ONLY ->
                Words(
                    "${provider.displayName.en} plays music only inside its own app. Other apps cannot change that sound, " +
                        "so you cannot train with it. Use a copy of the song that you own.",
                    "${provider.displayName.de} spielt Musik nur in der eigenen App. Andere Apps können diesen Klang nicht " +
                        "verändern, darum kannst du damit nicht trainieren. Nimm eine Kopie des Lieds, die dir gehört.",
                )
        }
    }
}
