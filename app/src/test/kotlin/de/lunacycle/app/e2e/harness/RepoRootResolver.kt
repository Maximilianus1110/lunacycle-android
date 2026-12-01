package de.lunacycle.app.e2e.harness

import java.io.File

internal object RepoRootResolver {
    fun resolve(): File {
        var current: File? = File(System.getProperty("user.dir") ?: ".").canonicalFile
        while (current != null) {
            if (File(current, "settings.gradle.kts").isFile) {
                return current
            }
            current = current.parentFile
        }
        error(
            "Unable to locate repository root containing settings.gradle.kts from user.dir=${
                System.getProperty("user.dir")
            }"
        )
    }

    fun file(relativePath: String): File = File(resolve(), relativePath)
}
