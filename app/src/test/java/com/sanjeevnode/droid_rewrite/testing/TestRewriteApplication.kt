package com.sanjeevnode.droid_rewrite.testing

import androidx.test.core.app.ApplicationProvider
import com.sanjeevnode.droid_rewrite.RewriteApplication
import com.sanjeevnode.droid_rewrite.di.AppContainer

/**
 * The app under Robolectric for activity tests, on a [FakeAppContainer]: use it with
 * `@Config(application = TestRewriteApplication::class)` and set up [fakes] before launching an activity.
 */
class TestRewriteApplication : RewriteApplication() {
    override fun createContainer(): AppContainer = FakeAppContainer()

    /** The container's fakes. */
    val fakes: FakeAppContainer get() = container as FakeAppContainer

    companion object {
        /** The running test application's fakes. */
        val fakes: FakeAppContainer get() = ApplicationProvider.getApplicationContext<TestRewriteApplication>().fakes
    }
}
