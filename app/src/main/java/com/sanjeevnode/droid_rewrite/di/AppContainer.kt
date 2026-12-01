package com.sanjeevnode.droid_rewrite.di

import android.content.Context

/**
 * Builds and holds the app's single instances: data sources, repositories and use cases.
 * Wired up once the data layer exists.
 */
class AppContainer(context: Context) {
    private val appContext = context.applicationContext
}
