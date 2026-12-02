package com.sanjeevnode.droid_rewrite

import android.app.Application
import com.sanjeevnode.droid_rewrite.di.AppContainer
import com.sanjeevnode.droid_rewrite.di.DefaultAppContainer

/** Holds the app's [container], built once per process by [createContainer]. */
open class RewriteApplication : Application() {
    /** Manual dependency container (no DI framework). */
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = createContainer()
    }

    /** Builds the container. Tests override it to run the app on in-memory fakes, without the Android Keystore. */
    protected open fun createContainer(): AppContainer = DefaultAppContainer(this)
}
