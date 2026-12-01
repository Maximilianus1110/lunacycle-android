package de.lunacycle.app.navigation

import kotlinx.serialization.Serializable

sealed interface AppRoute {
    @Serializable
    data object Onboarding : AppRoute

    @Serializable
    data object Today : AppRoute

    @Serializable
    data object Calendar : AppRoute

    @Serializable
    data object Insights : AppRoute

    @Serializable
    data object History : AppRoute

    @Serializable
    data object Settings : AppRoute

    @Serializable
    data object Knowledge : AppRoute
}
