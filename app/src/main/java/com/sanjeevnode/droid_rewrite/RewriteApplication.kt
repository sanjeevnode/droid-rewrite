package com.sanjeevnode.droid_rewrite

import android.app.Application
import com.sanjeevnode.droid_rewrite.di.AppContainer

class RewriteApplication : Application() {
    /** Manual dependency container (no DI framework). */
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
    }
}
