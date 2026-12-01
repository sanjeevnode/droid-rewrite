package com.sanjeevnode.droid_rewrite.presentation.components

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.sanjeevnode.droid_rewrite.R
import com.sanjeevnode.droid_rewrite.domain.model.DefaultPersonalities
import com.sanjeevnode.droid_rewrite.domain.model.PersonalityIcons
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class PersonalityIconResTest {
    private val context: Context = ApplicationProvider.getApplicationContext()

    @Test
    fun everyIconKeyMapsToItsOwnDrawable() {
        PersonalityIcons.ALL.forEach { key ->
            val name = context.resources.getResourceEntryName(personalityIconRes(key))
            assertEquals("Icon key '$key'", "ic_$key", name)
        }
    }

    @Test
    fun everyIconKeyHasADistinctDrawable() {
        val drawables = PersonalityIcons.ALL.map(::personalityIconRes)
        assertEquals(PersonalityIcons.ALL.size, drawables.toSet().size)
    }

    @Test
    fun unknownKeyFallsBackToTheDefaultIcon() {
        assertEquals(R.drawable.ic_article, personalityIconRes("not_an_icon"))
        assertEquals(personalityIconRes(PersonalityIcons.DEFAULT), personalityIconRes(""))
    }

    @Test
    fun shippedPersonalitiesUseKnownIcons() {
        DefaultPersonalities.initial.forEach { assertTrue(it.name, it.icon in PersonalityIcons.ALL) }
    }
}
