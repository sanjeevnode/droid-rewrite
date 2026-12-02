package com.sanjeevnode.droid_rewrite.presentation.common

import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.sanjeevnode.droid_rewrite.RewriteApplication
import com.sanjeevnode.droid_rewrite.di.AppContainer

/** The app's dependency container, from any composable. */
@Composable
fun appContainer(): AppContainer = (LocalContext.current.applicationContext as RewriteApplication).container

/**
 * A ViewModel built from the [AppContainer]: `val vm = rewriteViewModel { HomeViewModel(it.settingsRepository) }`.
 * [key] separates instances of the same type (for example one editor per personality id).
 */
@Composable
inline fun <reified VM : ViewModel> rewriteViewModel(key: String? = null, crossinline create: (AppContainer) -> VM): VM {
    val container = appContainer()
    return viewModel(key = key, factory = viewModelFactory { initializer { create(container) } })
}
