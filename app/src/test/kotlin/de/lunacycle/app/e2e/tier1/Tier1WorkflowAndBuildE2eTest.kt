package de.lunacycle.app.e2e.tier1

import de.lunacycle.app.e2e.harness.RepoRootResolver
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * T1-DOC-04, T1-DOC-05, T2-DOC-03, T2-DOC-05 (F62, F63):
 * Verifies CI/release GitHub Actions workflow, pinned Gradle wrapper,
 * Google Maven Central mirror ordering, and ProGuard keep rules.
 */
class Tier1WorkflowAndBuildE2eTest {

    @Test
    fun ciWorkflowDefinesRequiredTriggersPermissionsJdk21AndGradleGates() {
        val workflowFile = RepoRootResolver.file(".github/workflows/android-ci-release.yml")
        assertTrue("Expected .github/workflows/android-ci-release.yml", workflowFile.isFile)
        val yaml = workflowFile.readText()

        assertTrue("Workflow must trigger on push", yaml.contains("push:"))
        assertTrue("Workflow must trigger on main branch", yaml.contains("- main"))
        assertTrue("Workflow must trigger on v* tags", yaml.contains("'v*'") || yaml.contains("\"v*\""))
        assertTrue("Workflow must trigger on pull_request", yaml.contains("pull_request:"))
        assertTrue("Workflow must trigger on workflow_dispatch", yaml.contains("workflow_dispatch:"))
        assertTrue("Workflow must grant contents: write for releases", yaml.contains("contents: write"))

        assertTrue("Workflow must use actions/setup-java@v4", yaml.contains("actions/setup-java@v4"))
        assertTrue("Workflow must configure temurin distribution", yaml.contains("temurin"))
        assertTrue("Workflow must configure JDK 21", yaml.contains("java-version: '21'") || yaml.contains("java-version: \"21\""))

        assertTrue(
            "Workflow must run canonical Gradle test + lint + assembleDebug pipeline",
            yaml.contains(
                "./gradlew :core:domain:test :core:data:testDebugUnitTest :app:testDebugUnitTest lintDebug assembleDebug",
            ),
        )
        assertTrue("Workflow must upload artifacts via actions/upload-artifact@v4", yaml.contains("actions/upload-artifact@v4"))
    }

    @Test
    fun ciWorkflowConfiguresReleaseSigningFallbackApkChecksumAndVerification() {
        val workflowFile = RepoRootResolver.file(".github/workflows/android-ci-release.yml")
        assertTrue("Expected .github/workflows/android-ci-release.yml", workflowFile.isFile)
        val yaml = workflowFile.readText()

        listOf(
            "ANDROID_KEYSTORE_BASE64",
            "KEYSTORE_PASSWORD",
            "KEY_ALIAS",
            "KEY_PASSWORD",
            "app/build/outputs/apk/debug/app-debug.apk",
            "softprops/action-gh-release@v2",
            "LunaCycle.apk",
            "LunaCycle.apk.sha256",
            "aapt2",
            "apksigner",
        ).forEach { requiredToken ->
            assertTrue(
                "Release workflow missing required token '$requiredToken'",
                yaml.contains(requiredToken),
            )
        }
    }

    @Test
    fun gradleWrapperAndSettingsPinVersionAndPrioritizeGoogleMavenMirror() {
        val wrapperPropsFile = RepoRootResolver.file("gradle/wrapper/gradle-wrapper.properties")
        assertTrue("Expected gradle-wrapper.properties", wrapperPropsFile.isFile)
        val wrapperProps = wrapperPropsFile.readText()
        assertTrue(
            "Gradle wrapper must pin gradle-8.14.3-bin.zip",
            wrapperProps.contains("gradle-8.14.3-bin.zip"),
        )
        assertTrue(
            "Gradle wrapper must verify distributionSha256Sum",
            wrapperProps.contains("distributionSha256Sum="),
        )

        val settingsFile = RepoRootResolver.file("settings.gradle.kts")
        assertTrue("Expected settings.gradle.kts", settingsFile.isFile)
        val settingsText = settingsFile.readText()

        val mirrorUrl = "maven-central.storage-download.googleapis.com/maven2/"
        val pluginMgmtBlock = settingsText.substringAfter("pluginManagement").substringBefore("dependencyResolutionManagement")
        val depMgmtBlock = settingsText.substringAfter("dependencyResolutionManagement")

        val pluginMirrorIdx = pluginMgmtBlock.indexOf(mirrorUrl)
        val pluginCentralIdx = pluginMgmtBlock.indexOf("mavenCentral()")
        val pluginPortalIdx = pluginMgmtBlock.indexOf("gradlePluginPortal()")
        assertTrue("pluginManagement must declare Google Maven Central mirror", pluginMirrorIdx >= 0)
        assertTrue("pluginManagement mirror must precede mavenCentral()", pluginCentralIdx > pluginMirrorIdx)
        assertTrue("pluginManagement mirror must precede gradlePluginPortal()", pluginPortalIdx > pluginMirrorIdx)

        val depMirrorIdx = depMgmtBlock.indexOf(mirrorUrl)
        val depCentralIdx = depMgmtBlock.indexOf("mavenCentral()")
        assertTrue("dependencyResolutionManagement must declare Google Maven Central mirror", depMirrorIdx >= 0)
        assertTrue("dependencyResolutionManagement mirror must precede mavenCentral()", depCentralIdx > depMirrorIdx)

        assertTrue("settings.gradle.kts must include :core:domain", settingsText.contains("\":core:domain\""))
        assertTrue("settings.gradle.kts must include :core:data", settingsText.contains("\":core:data\""))
        assertTrue("settings.gradle.kts must include :app", settingsText.contains("\":app\""))
    }

    @Test
    fun proguardRulesProtectSerializationRoomDatabaseAndListenableWorkers() {
        val proguardFile = RepoRootResolver.file("app/proguard-rules.pro")
        assertTrue("Expected app/proguard-rules.pro", proguardFile.isFile)
        val rules = proguardFile.readText()

        assertTrue("ProGuard must keep kotlinx.serialization annotations/serializers", rules.contains("kotlinx.serialization"))
        assertTrue("ProGuard must keep **\$\$serializer classes", rules.contains("\$\$serializer"))
        assertTrue("ProGuard must keep RoomDatabase subclasses", rules.contains("androidx.room.RoomDatabase"))
        assertTrue("ProGuard must keep WorkManager ListenableWorker constructors", rules.contains("androidx.work.ListenableWorker"))

        val appBuildText = RepoRootResolver.file("app/build.gradle.kts").readText()
        assertTrue("Release build must enable minification", appBuildText.contains("isMinifyEnabled = true"))
        assertTrue("Release build must reference proguard-rules.pro", appBuildText.contains("\"proguard-rules.pro\""))
    }
}
