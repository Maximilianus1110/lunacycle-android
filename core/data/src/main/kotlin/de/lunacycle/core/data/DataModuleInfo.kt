package de.lunacycle.core.data

import de.lunacycle.core.domain.model.CycleDefaults

/**
 * Baseline linkage marker verifying :core:data depends on :core:domain.
 */
object DataModuleInfo {
    const val DEFAULT_CYCLE_LENGTH_DAYS: Int = CycleDefaults.DEFAULT_CYCLE_LENGTH_DAYS
}
