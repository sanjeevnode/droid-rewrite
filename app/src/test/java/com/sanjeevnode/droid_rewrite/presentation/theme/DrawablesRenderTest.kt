package com.sanjeevnode.droid_rewrite.presentation.theme

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.core.content.ContextCompat
import androidx.test.core.app.ApplicationProvider
import com.sanjeevnode.droid_rewrite.R
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.GraphicsMode

/**
 * Every drawable in the app draws something. A vector whose path is written for another viewport (for example a
 * 24-unit path in a 960-unit icon) compiles and loads but draws nothing, so only drawing it catches the mistake.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class DrawablesRenderTest {
    private val context: Context = ApplicationProvider.getApplicationContext()

    @Test
    fun everyDrawableDrawsVisiblePixels() {
        val drawables = R.drawable::class.java.fields.map { it.name to it.getInt(null) }
        assertTrue("found the app's drawables", drawables.size > 10)
        val blank = drawables.filter { (_, id) -> !drawsSomething(id) }.map { it.first }
        assertTrue("These drawables draw nothing: $blank", blank.isEmpty())
    }

    private fun drawsSomething(id: Int): Boolean {
        val drawable = ContextCompat.getDrawable(context, id) ?: return false
        val bitmap = Bitmap.createBitmap(SIZE, SIZE, Bitmap.Config.ARGB_8888)
        drawable.setBounds(0, 0, SIZE, SIZE)
        drawable.draw(Canvas(bitmap))
        val pixels = IntArray(SIZE * SIZE)
        bitmap.getPixels(pixels, 0, SIZE, 0, 0, SIZE, SIZE)
        return pixels.any { (it ushr ALPHA_SHIFT) != 0 }
    }

    private companion object {
        const val SIZE = 96
        const val ALPHA_SHIFT = 24
    }
}
