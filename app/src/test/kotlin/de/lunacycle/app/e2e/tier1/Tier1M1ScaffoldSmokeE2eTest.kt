package de.lunacycle.app.e2e.tier1

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import de.lunacycle.app.LunaCycleApp
import de.lunacycle.app.MainActivity
import de.lunacycle.app.e2e.harness.M1E2eTestRule
import de.lunacycle.app.ui.test.TestTags
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.double
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Rule
import org.junit.Test
import org.junit.rules.RuleChain
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * M1 smoke E2E tests verifying [MainActivity] with [M1E2eTestRule] + [FakeClockProvider],
 * bilingual German/English rendering, high fontScale legibility, and E2E test fixture loading.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "de-rDE")
class Tier1M1ScaffoldSmokeE2eTest {

    private val m1Rule = M1E2eTestRule(initialDate = LocalDate.of(2026, 5, 15))
    private val composeRule = createAndroidComposeRule<MainActivity>()

    @get:Rule
    val ruleChain: RuleChain = RuleChain
        .outerRule(m1Rule)
        .around(composeRule)

    @Test
    fun germanDefaultLaunchUsesFakeClockProviderAndDisplaysGermanM1Scaffold() {
        assertSame(m1Rule.dependencies, LunaCycleApp.appDependenciesOverride)

        composeRule.onNodeWithTag(TestTags.M1_SCAFFOLD_ROOT).assertIsDisplayed()
        composeRule.onNodeWithTag(TestTags.M1_APP_TITLE)
            .assertIsDisplayed()
            .assertTextEquals("LunaCycle")
        composeRule.onNodeWithTag(TestTags.M1_OFFLINE_BADGE)
            .assertIsDisplayed()
            .assertTextEquals("100 % Offline • Keine Internet-Berechtigung")
        composeRule.onNodeWithTag(TestTags.M1_TODAY_DATE_LABEL)
            .assertIsDisplayed()
            .assertTextEquals("Heute: 2026-05-15")
    }

    @Test
    @Config(sdk = [35], qualifiers = "en-rUS")
    fun englishLocaleLaunchDisplaysEnglishM1ScaffoldAndFakeClockDate() {
        composeRule.onNodeWithTag(TestTags.M1_SCAFFOLD_ROOT).assertIsDisplayed()
        composeRule.onNodeWithTag(TestTags.M1_APP_TITLE)
            .assertIsDisplayed()
            .assertTextEquals("LunaCycle")
        composeRule.onNodeWithTag(TestTags.M1_OFFLINE_BADGE)
            .assertIsDisplayed()
            .assertTextEquals("100% Offline • No Internet Permission")
        composeRule.onNodeWithTag(TestTags.M1_TODAY_DATE_LABEL)
            .assertIsDisplayed()
            .assertTextEquals("Today: 2026-05-15")
    }

    @Test
    @Config(sdk = [35], qualifiers = "de-rDE", fontScale = 1.5f)
    fun largeFontScaleRendersAllM1ScaffoldNodesWithNonZeroBounds() {
        listOf(
            TestTags.M1_SCAFFOLD_ROOT,
            TestTags.M1_APP_TITLE,
            TestTags.M1_OFFLINE_BADGE,
            TestTags.M1_TODAY_DATE_LABEL,
        ).forEach { tag ->
            val node = composeRule.onNodeWithTag(tag)
            node.assertIsDisplayed()
            val bounds = node.fetchSemanticsNode().boundsInRoot
            assertTrue("Expected positive width for $tag at fontScale=1.5", bounds.width > 0f)
            assertTrue("Expected positive height for $tag at fontScale=1.5", bounds.height > 0f)
        }

        composeRule.onNodeWithTag(TestTags.M1_TODAY_DATE_LABEL)
            .assertTextEquals("Heute: 2026-05-15")
    }

    @Test
    fun fakeClockProviderMaintainsSynchronizedDateAndInstantAcrossDstAndTimezones() {
        val clock = m1Rule.clockProvider
        assertEquals(LocalDate.of(2026, 5, 15), clock.today())
        assertEquals(ZoneId.of("Europe/Berlin"), clock.zoneId)

        // EU spring-forward DST transition: 2026-03-29 is a 23h day in Europe/Berlin
        clock.setToday(LocalDate.of(2026, 3, 28), LocalTime.of(10, 0))
        assertEquals(LocalDate.of(2026, 3, 28), clock.today())
        clock.advanceDays(2)
        assertEquals(LocalDate.of(2026, 3, 30), clock.today())

        // Exact duration advance
        val before = clock.nowInstant()
        clock.advance(Duration.ofHours(24))
        assertEquals(before.plus(Duration.ofHours(24)), clock.nowInstant())
        assertEquals(LocalDate.of(2026, 3, 31), clock.today())

        // Timezone travel keeps instant fixed while deriving local calendar date from zoneId
        clock.instant = Instant.parse("2026-05-15T02:00:00Z")
        clock.setZoneId(ZoneId.of("Europe/Berlin"))
        assertEquals(LocalDate.of(2026, 5, 15), clock.today())
        clock.setZoneId(ZoneId.of("America/New_York"))
        assertEquals(LocalDate.of(2026, 5, 14), clock.today())
        assertEquals(Instant.parse("2026-05-15T02:00:00Z"), clock.nowInstant())
    }

    @Test
    fun allM1StaticFixturesAreLoadableFromClasspathAndMatchContract() {
        val loader = checkNotNull(javaClass.classLoader) { "Expected non-null ClassLoader" }

        // 1. corrupted_backup.json
        val corrupted = loader.readResourceText("e2e/corrupted_backup.json")
        assertTrue(corrupted.isNotBlank())
        try {
            Json.parseToJsonElement(corrupted)
            fail("Expected corrupted_backup.json to fail JSON parsing")
        } catch (_: Exception) {
            // Expected malformed JSON
        }

        // 2. non_json_payload.txt
        val nonJson = loader.readResourceText("e2e/non_json_payload.txt").trim()
        assertEquals("<html>not a backup</html>", nonJson)

        // 3. legacy_unsupported_schema.json
        val legacyJson = Json.parseToJsonElement(loader.readResourceText("e2e/legacy_unsupported_schema.json")).jsonObject
        assertEquals(99, legacyJson.getValue("schemaVersion").jsonPrimitive.int)

        // 4. wrong_types_backup.json
        val wrongTypesJson = Json.parseToJsonElement(loader.readResourceText("e2e/wrong_types_backup.json")).jsonObject
        val firstEpisode = wrongTypesJson.getValue("episodes").jsonArray[0].jsonObject
        val startDate = LocalDate.parse(firstEpisode.getValue("startDate").jsonPrimitive.content)
        val endDate = LocalDate.parse(firstEpisode.getValue("endDate").jsonPrimitive.content)
        assertTrue("Expected endDate < startDate in wrong_types_backup.json", endDate.isBefore(startDate))
        val secondEpisode = wrongTypesJson.getValue("episodes").jsonArray[1].jsonObject
        assertEquals("2099-01-01", secondEpisode.getValue("startDate").jsonPrimitive.content)
        val dailyLog = wrongTypesJson.getValue("dailyLogs").jsonArray[0].jsonObject
        assertEquals(99.9, dailyLog.getValue("bbtCelsius").jsonPrimitive.double, 0.001)

        // 5. expected_doctor_export_de.csv (UTF-8 BOM + German row)
        val csvBytes = loader.readResourceBytes("e2e/expected_doctor_export_de.csv")
        assertTrue("CSV fixture must be at least 3 bytes for UTF-8 BOM", csvBytes.size >= 3)
        assertEquals(0xEF.toByte(), csvBytes[0])
        assertEquals(0xBB.toByte(), csvBytes[1])
        assertEquals(0xBF.toByte(), csvBytes[2])
        val csvText = csvBytes.decodeToString()
        assertTrue(csvText.contains("Datum;Zyklustag;Phase;Blutung"))
        assertTrue(csvText.contains("Krämpfe, Müdigkeit"))
    }

    private fun ClassLoader.readResourceBytes(path: String): ByteArray {
        val stream = getResourceAsStream(path)
        assertNotNull("Missing test resource: $path", stream)
        return stream!!.use { it.readBytes() }
    }

    private fun ClassLoader.readResourceText(path: String): String =
        readResourceBytes(path).decodeToString()
}
