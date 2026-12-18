package com.upmixtrainer.media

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
    fun trainingBlockedReason(reference: MaterialReference): String? {
        val provider = byId[reference.providerId] ?: return "This track is no longer available."
        return when (provider.capability) {
            MaterialCapability.FULL_DSP -> null
            MaterialCapability.BROWSE_ONLY ->
                "${provider.displayName} plays audio inside its own app and does not give other " +
                    "apps access to the audio stream, so it cannot be processed for A/B training. " +
                    "Use it to find a track, then train on a local copy you own."
        }
    }
}
