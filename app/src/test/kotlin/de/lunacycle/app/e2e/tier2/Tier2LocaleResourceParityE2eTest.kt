package de.lunacycle.app.e2e.tier2

import androidx.appcompat.app.AppCompatActivity
import de.lunacycle.app.MainActivity
import de.lunacycle.app.e2e.harness.RepoRootResolver
import de.lunacycle.app.ui.test.TestTags
import java.io.File
import java.lang.reflect.Modifier
import javax.xml.parsers.DocumentBuilderFactory
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.w3c.dom.Element

/**
 * T1-LOC-01 (structural), T2-LOC-02, E21 (F53):
 * Verifies 100% DE/EN string resource parity, placeholder integrity, locale config,
 * AppCompatActivity inheritance, and TestTags semantic contract invariants.
 */
class Tier2LocaleResourceParityE2eTest {

    @Test
    fun stringResourcesHaveFullTranslatableKeyParityNonEmptyValuesAndMatchingPlaceholders() {
        val defaultStrings = parseStringResources(RepoRootResolver.file("app/src/main/res/values/strings.xml"))
        val germanStrings = parseStringResources(RepoRootResolver.file("app/src/main/res/values-de/strings.xml"))
        val englishStrings = parseStringResources(RepoRootResolver.file("app/src/main/res/values-en/strings.xml"))

        assertTrue("values/strings.xml must contain non-empty entries", defaultStrings.isNotEmpty())
        val appName = defaultStrings["app_name"]
        assertTrue("app_name must exist and be translatable='false'", appName != null && !appName.translatable)

        val translatableDefault = defaultStrings.filterValues { it.translatable }
        assertTrue("Must have translatable string keys", translatableDefault.isNotEmpty())

        assertEquals(
            "values-de/strings.xml keys must exactly match translatable values/strings.xml keys",
            translatableDefault.keys,
            germanStrings.keys,
        )
        assertEquals(
            "values-en/strings.xml keys must exactly match translatable values/strings.xml keys",
            translatableDefault.keys,
            englishStrings.keys,
        )

        defaultStrings.forEach { (key, entry) ->
            assertTrue("Empty string value in values/strings.xml for '$key'", entry.value.isNotBlank())
        }
        germanStrings.forEach { (key, entry) ->
            assertTrue("Empty string value in values-de/strings.xml for '$key'", entry.value.isNotBlank())
        }
        englishStrings.forEach { (key, entry) ->
            assertTrue("Empty string value in values-en/strings.xml for '$key'", entry.value.isNotBlank())
        }

        translatableDefault.forEach { (key, baseEntry) ->
            val basePlaceholders = extractPlaceholders(baseEntry.value)
            val dePlaceholders = extractPlaceholders(germanStrings.getValue(key).value)
            val enPlaceholders = extractPlaceholders(englishStrings.getValue(key).value)
            assertEquals(
                "Format placeholders mismatch in values-de for key '$key'",
                basePlaceholders,
                dePlaceholders,
            )
            assertEquals(
                "Format placeholders mismatch in values-en for key '$key'",
                basePlaceholders,
                enPlaceholders,
            )
        }
    }

    @Test
    fun resourcesPropertiesAndAppGradleDeclareGermanAndEnglishLocaleConfig() {
        val resPropsFile = RepoRootResolver.file("app/src/main/res/resources.properties")
        assertTrue("Expected app/src/main/res/resources.properties", resPropsFile.isFile)
        val resPropsText = resPropsFile.readText()
        assertTrue(
            "resources.properties must declare unqualifiedResLocale=en",
            resPropsText.lines().any { it.trim() == "unqualifiedResLocale=en" },
        )

        val appBuildText = RepoRootResolver.file("app/build.gradle.kts").readText()
        assertTrue("app/build.gradle.kts must enable generateLocaleConfig = true", appBuildText.contains("generateLocaleConfig = true"))
        assertTrue("app/build.gradle.kts must filter locales 'en' and 'de'", appBuildText.contains("\"en\"") && appBuildText.contains("\"de\""))
    }

    @Test
    fun mainActivityExtendsAppCompatActivityForLegacyPerAppLocaleSupport() {
        assertTrue(
            "MainActivity must extend AppCompatActivity for AppCompatDelegate.setApplicationLocales() compatibility (E21)",
            AppCompatActivity::class.java.isAssignableFrom(MainActivity::class.java),
        )
    }

    @Test
    fun testTagsContainAllMandatoryConstantsWithUniqueNonEmptyValues() {
        val mandatoryConstants = listOf(
            "ONBOARDING_DISCLAIMER_CHECK",
            "ONBOARDING_FINISH_BTN",
            "NAV_TODAY",
            "NAV_CALENDAR",
            "NAV_INSIGHTS",
            "NAV_SETTINGS",
            "TODAY_CYCLE_DAY",
            "TODAY_QUICK_PERIOD_BTN",
            "CALENDAR_GRID",
            "CALENDAR_DAY_PREFIX",
            "CALENDAR_TODAY_BTN",
            "DAILY_LOG_SAVE_BTN",
            "SETTINGS_LANGUAGE_SELECT",
            "LOCK_PIN_INPUT",
        )

        val stringFields = TestTags::class.java.declaredFields
            .filter { Modifier.isStatic(it.modifiers) && it.type == String::class.java }
            .associate { field ->
                field.isAccessible = true
                field.name to (field.get(null) as String)
            }

        mandatoryConstants.forEach { constantName ->
            val value = stringFields[constantName]
            assertTrue("Missing mandatory TestTags constant: $constantName", !value.isNullOrBlank())
        }

        stringFields.forEach { (name, value) ->
            assertFalse("TestTags.$name must not be blank", value.isBlank())
            assertEquals("TestTags.$name must not have leading/trailing whitespace", value.trim(), value)
        }

        val duplicateValues = stringFields.entries
            .groupBy({ it.value }, { it.key })
            .filterValues { it.size > 1 }
        assertTrue("Duplicate TestTags values detected: $duplicateValues", duplicateValues.isEmpty())
    }

    private data class StringEntry(
        val value: String,
        val translatable: Boolean,
    )

    private fun parseStringResources(file: File): Map<String, StringEntry> {
        assertTrue("Expected strings file at ${file.absolutePath}", file.isFile)
        val doc = DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(file)
        val nodes = doc.getElementsByTagName("string")
        val result = linkedMapOf<String, StringEntry>()
        for (i in 0 until nodes.length) {
            val el = nodes.item(i) as Element
            val name = el.getAttribute("name")
            assertTrue("Found <string> without name in ${file.name}", name.isNotBlank())
            assertFalse("Duplicate <string name=\"$name\"> in ${file.name}", result.containsKey(name))
            val translatableAttr = el.getAttribute("translatable")
            val translatable = translatableAttr != "false"
            result[name] = StringEntry(
                value = el.textContent ?: "",
                translatable = translatable,
            )
        }
        return result
    }

    private fun extractPlaceholders(text: String): List<String> =
        PLACEHOLDER_REGEX.findAll(text).map { it.value }.sorted().toList()

    companion object {
        private val PLACEHOLDER_REGEX = Regex("""%(?:\d+\$)?[-#+ 0,(]*\d*(?:\.\d+)?[a-zA-Z]""")
    }
}
