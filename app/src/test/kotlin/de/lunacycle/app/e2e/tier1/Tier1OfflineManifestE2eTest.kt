package de.lunacycle.app.e2e.tier1

import android.Manifest
import android.content.Context
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import androidx.test.core.app.ApplicationProvider
import de.lunacycle.app.e2e.harness.RepoRootResolver
import javax.xml.parsers.DocumentBuilderFactory
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.w3c.dom.Element

/**
 * T1-SEC-01 (F46): Verifies zero-network offline architecture in source manifest,
 * backup exclusion XML rules, Gradle dependencies, and merged Robolectric APK manifest.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class Tier1OfflineManifestE2eTest {

    @Test
    fun sourceManifestStripsNetworkPermissionsAndDisablesCloudBackup() {
        val manifestFile = RepoRootResolver.file("app/src/main/AndroidManifest.xml")
        assertTrue("Expected AndroidManifest.xml at ${manifestFile.absolutePath}", manifestFile.isFile)

        val doc = DocumentBuilderFactory.newInstance().apply {
            isNamespaceAware = true
        }.newDocumentBuilder().parse(manifestFile)

        val permissionNodes = doc.getElementsByTagName("uses-permission")
        val permissionsByName = mutableMapOf<String, String>()
        for (i in 0 until permissionNodes.length) {
            val el = permissionNodes.item(i) as Element
            val name = el.getAttributeNS(ANDROID_NS, "name")
            val toolsNode = el.getAttributeNS(TOOLS_NS, "node")
            permissionsByName[name] = toolsNode
        }

        assertEquals(
            "INTERNET permission must be explicitly stripped with tools:node=\"remove\"",
            "remove",
            permissionsByName[Manifest.permission.INTERNET],
        )
        assertEquals(
            "ACCESS_NETWORK_STATE permission must be explicitly stripped with tools:node=\"remove\"",
            "remove",
            permissionsByName[Manifest.permission.ACCESS_NETWORK_STATE],
        )
        assertTrue(
            "POST_NOTIFICATIONS permission must be declared for local reminders (F45)",
            permissionsByName.containsKey(Manifest.permission.POST_NOTIFICATIONS) &&
                permissionsByName[Manifest.permission.POST_NOTIFICATIONS] != "remove",
        )

        val appElement = doc.getElementsByTagName("application").item(0) as? Element
        assertNotNull("Expected <application> element in AndroidManifest.xml", appElement)
        appElement!!
        assertEquals("false", appElement.getAttributeNS(ANDROID_NS, "allowBackup"))
        assertEquals("@xml/data_extraction_rules", appElement.getAttributeNS(ANDROID_NS, "dataExtractionRules"))
        assertEquals("@xml/backup_rules", appElement.getAttributeNS(ANDROID_NS, "fullBackupContent"))
    }

    @Test
    fun backupRulesXmlExcludeAllSensitiveStorageDomains() {
        val expectedDomains = setOf("root", "file", "database", "sharedpref")

        val backupRulesFile = RepoRootResolver.file("app/src/main/res/xml/backup_rules.xml")
        assertTrue("Expected backup_rules.xml", backupRulesFile.isFile)
        val backupDoc = DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(backupRulesFile)
        val backupExcludes = collectExcludeDomains(backupDoc.documentElement)
        assertEquals(
            "backup_rules.xml must exclude root, file, database, sharedpref with path='.'",
            expectedDomains,
            backupExcludes,
        )

        val extractionRulesFile = RepoRootResolver.file("app/src/main/res/xml/data_extraction_rules.xml")
        assertTrue("Expected data_extraction_rules.xml", extractionRulesFile.isFile)
        val extractionDoc = DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(extractionRulesFile)
        val cloudBackup = extractionDoc.getElementsByTagName("cloud-backup").item(0) as? Element
        val deviceTransfer = extractionDoc.getElementsByTagName("device-transfer").item(0) as? Element
        assertNotNull("Expected <cloud-backup> section", cloudBackup)
        assertNotNull("Expected <device-transfer> section", deviceTransfer)
        assertEquals(expectedDomains, collectExcludeDomains(cloudBackup!!))
        assertEquals(expectedDomains, collectExcludeDomains(deviceTransfer!!))
    }

    @Test
    fun versionCatalogAndBuildFilesContainZeroNetworkingLibraries() {
        val forbiddenNetworkTokens = listOf(
            "okhttp",
            "retrofit",
            "ktor",
            "volley",
            "cronet",
            "fuel",
            "httpclient",
        )

        val dependencyFiles = listOf(
            "gradle/libs.versions.toml",
            "app/build.gradle.kts",
            "core/domain/build.gradle.kts",
            "core/data/build.gradle.kts",
        )

        dependencyFiles.forEach { relPath ->
            val file = RepoRootResolver.file(relPath)
            assertTrue("Expected $relPath to exist", file.isFile)
            val contentLower = file.readText().lowercase()
            forbiddenNetworkTokens.forEach { forbidden ->
                assertFalse(
                    "Found forbidden networking dependency '$forbidden' in $relPath",
                    contentLower.contains(forbidden),
                )
            }
        }
    }

    @Test
    fun mergedRobolectricManifestContainsNoInternetPermissionAndDisablesAllowBackup() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val packageInfo = context.packageManager.getPackageInfo(
            context.packageName,
            PackageManager.PackageInfoFlags.of(PackageManager.GET_PERMISSIONS.toLong()),
        )

        val requestedPermissions = packageInfo.requestedPermissions?.toSet().orEmpty()
        assertFalse(
            "Merged manifest must NOT declare INTERNET permission",
            requestedPermissions.contains(Manifest.permission.INTERNET),
        )
        assertFalse(
            "Merged manifest must NOT declare ACCESS_NETWORK_STATE permission",
            requestedPermissions.contains(Manifest.permission.ACCESS_NETWORK_STATE),
        )
        assertTrue(
            "Merged manifest must retain POST_NOTIFICATIONS permission",
            requestedPermissions.contains(Manifest.permission.POST_NOTIFICATIONS),
        )

        val appInfo = packageInfo.applicationInfo
        assertNotNull("Expected ApplicationInfo on merged PackageInfo", appInfo)
        assertEquals(
            "Merged ApplicationInfo must have FLAG_ALLOW_BACKUP == 0",
            0,
            appInfo!!.flags and ApplicationInfo.FLAG_ALLOW_BACKUP,
        )
    }

    private fun collectExcludeDomains(parent: Element): Set<String> {
        val nodes = parent.getElementsByTagName("exclude")
        val domains = mutableSetOf<String>()
        for (i in 0 until nodes.length) {
            val el = nodes.item(i) as Element
            if (el.getAttribute("path") == ".") {
                domains += el.getAttribute("domain")
            }
        }
        return domains
    }

    companion object {
        private const val ANDROID_NS = "http://schemas.android.com/apk/res/android"
        private const val TOOLS_NS = "http://schemas.android.com/tools"
    }
}
