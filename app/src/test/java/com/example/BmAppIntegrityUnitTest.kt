package com.example

import com.example.security.AssetIntegrityChecker
import com.example.security.IntegrityResult
import com.example.ui.model.BmSection
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class BmAppIntegrityUnitTest {

    private fun resolveAppFile(relativePath: String): File {
        val fromAppModule = File(relativePath)
        if (fromAppModule.exists()) return fromAppModule
        return File("app", relativePath)
    }

    @Test
    fun `strings xml defines non blank BM Financial Intelligence app name`() {
        val stringsFile = resolveAppFile("src/main/res/values/strings.xml")
        assertTrue("Expected strings.xml at ${stringsFile.path}", stringsFile.exists())
        val content = stringsFile.readText(Charsets.UTF_8)
        val match = Regex("""<string\s+name="app_name">([^<]+)</string>""").find(content)
        assertNotNull("Expected app_name resource entry", match)
        val appName = match!!.groupValues[1].trim()
        assertEquals("BM Financial Intelligence", appName)
    }

    @Test
    fun `bundled index html matches index html sha256 verbatim`() {
        val htmlFile = resolveAppFile("src/main/assets/www/index.html")
        val shaFile = resolveAppFile("src/main/assets/www/index.html.sha256")
        assertTrue("Expected index.html at ${htmlFile.path}", htmlFile.exists())
        assertTrue("Expected index.html.sha256 at ${shaFile.path}", shaFile.exists())

        val result = AssetIntegrityChecker.verify(
            actualBytes = htmlFile.readBytes(),
            expectedHashRaw = shaFile.readText(Charsets.UTF_8)
        )
        assertTrue("Expected SHA-256 verification to succeed: $result", result is IntegrityResult.Verified)
    }

    @Test
    fun `engine page routing resolves core sections accurately`() {
        val dashboardMatch = BmSection.fromEnginePage("dashboard")
        assertNotNull(dashboardMatch)
        assertEquals(BmSection.STATEMENTS, dashboardMatch!!.first)

        val trialBalanceMatch = BmSection.fromEnginePage("trialbalance")
        assertNotNull(trialBalanceMatch)
        assertEquals(BmSection.TRIAL_BALANCE, trialBalanceMatch!!.first)

        val ratiosMatch = BmSection.fromEnginePage("ratios")
        assertNotNull(ratiosMatch)
        assertEquals(BmSection.RATIOS, ratiosMatch!!.first)

        val reportsMatch = BmSection.fromEnginePage("reports")
        assertNotNull(reportsMatch)
        assertEquals(BmSection.REPORTS, reportsMatch!!.first)
    }
}
