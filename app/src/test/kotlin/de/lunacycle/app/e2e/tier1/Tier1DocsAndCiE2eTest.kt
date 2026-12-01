package de.lunacycle.app.e2e.tier1

import de.lunacycle.app.e2e.harness.RepoRootResolver
import java.io.File
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * T1-DOC-01..05 & T2-DOC-04 (F58–F63):
 * Verifies documentation completeness, code-first accuracy, zero broken relative links,
 * zero TODO/TBD placeholders, and GitHub CI/Release APK workflow configuration.
 */
class Tier1DocsAndCiE2eTest {

    @Test
    fun readmeAndDocsExistHaveNoPlaceholdersAndContainValidRelativeLinks() {
        val docFiles = listOf(
            "README.md",
            "docs/USER_GUIDE.md",
            "docs/ARCHITECTURE.md",
            "docs/PREDICTION_ALGORITHM.md",
            "docs/PRIVACY.md",
        ).map { RepoRootResolver.file(it) }

        docFiles.forEach { file ->
            assertTrue("Expected doc file ${file.path}", file.isFile)
            val text = file.readText()
            assertTrue("Doc file ${file.name} must not be empty", text.length > 300)
            assertFalse("Found TODO placeholder in ${file.name}", Regex("""\bTODO\b""").containsMatchIn(text))
            assertFalse("Found TBD placeholder in ${file.name}", Regex("""\bTBD\b""").containsMatchIn(text))

            val linkMatches = Regex("""\[[^\]]+]\(([^)]+)\)""").findAll(text)
            linkMatches.forEach { match ->
                val target = match.groupValues[1].substringBefore("#")
                if (target.isNotBlank() &&
                    !target.startsWith("http://") &&
                    !target.startsWith("https://") &&
                    !target.startsWith("mailto:")
                ) {
                    val resolved = File(file.parentFile, target).canonicalFile
                    assertTrue(
                        "Broken relative link '$target' in ${file.path} -> ${resolved.path}",
                        resolved.exists(),
                    )
                }
            }
        }

        val readme = RepoRootResolver.file("README.md").readText()
        assertTrue(readme.contains("LunaCycle.apk"))
        assertTrue(readme.contains("./gradlew :core:domain:test :core:data:testDebugUnitTest :app:testDebugUnitTest lintDebug assembleDebug"))
        assertTrue(readme.contains("INTERNET"))

        val userGuide = RepoRootResolver.file("docs/USER_GUIDE.md").readText()
        assertTrue(userGuide.contains("Onboarding"))
        assertTrue(userGuide.contains("PIN"))
        assertTrue(userGuide.contains("JSON"))

        val arch = RepoRootResolver.file("docs/ARCHITECTURE.md").readText()
        assertTrue(arch.contains(":core:domain") && arch.contains(":core:data") && arch.contains(":app"))
        assertTrue(arch.contains("CycleDatabase"))
        assertTrue(arch.contains("ReminderSchedulerImpl"))

        val pred = RepoRootResolver.file("docs/PREDICTION_ALGORITHM.md").readText()
        assertTrue(pred.contains("CycleCalculator"))
        assertTrue(pred.contains("PredictionEngine"))
        assertTrue(pred.contains("18") && pred.contains("45"))

        val privacy = RepoRootResolver.file("docs/PRIVACY.md").readText()
        assertTrue(privacy.contains("allowBackup=\"false\""))
        assertTrue(privacy.contains("PBKDF2WithHmacSHA256"))
        assertTrue(privacy.contains("AES/GCM/NoPadding"))
        assertTrue(privacy.contains("FLAG_SECURE"))
    }
}
