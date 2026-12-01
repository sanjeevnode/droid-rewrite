package com.sanjeevnode.droid_rewrite.domain.model

import org.junit.Assert.assertEquals
import org.junit.Test

class AppSettingsTest {
    @Test
    fun anApprovedAppMovesToTheEndAndTheOldestDropOutPastTheLimit() {
        val full = AppSettings(autoReplaceApps = (1..AppSettings.MAX_AUTO_REPLACE_APPS).map { "app$it" }.toSet())

        val again = full.withAutoReplaceApp("app1")
        assertEquals("app1", again.autoReplaceApps.last())
        assertEquals(AppSettings.MAX_AUTO_REPLACE_APPS, again.autoReplaceApps.size)

        val added = full.withAutoReplaceApp("new")
        assertEquals("new", added.autoReplaceApps.last())
        assertEquals("app2", added.autoReplaceApps.first())
        assertEquals(AppSettings.MAX_AUTO_REPLACE_APPS, added.autoReplaceApps.size)
    }
}
