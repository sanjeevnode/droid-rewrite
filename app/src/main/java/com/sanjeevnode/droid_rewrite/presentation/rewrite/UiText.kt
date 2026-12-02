package com.sanjeevnode.droid_rewrite.presentation.rewrite

import android.content.res.Resources
import androidx.annotation.PluralsRes
import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource

/**
 * Copy chosen by the ViewModel and resolved by the UI, so the ViewModel never needs a Context.
 * [args] are format arguments (provider names, numbers): never user text and never an API key.
 */
@Immutable
sealed interface UiText {
    val args: List<Any>

    /** A string resource. */
    data class Res(@param:StringRes val id: Int, override val args: List<Any> = emptyList()) : UiText

    /** A plurals resource chosen by [count]. */
    data class Plural(@param:PluralsRes val id: Int, val count: Int, override val args: List<Any> = emptyList()) : UiText

    /** The text for the current configuration. */
    @Composable
    fun resolve(): String = when (this) {
        is Res -> stringResource(id, *args.toTypedArray())
        is Plural -> pluralStringResource(id, count, *args.toTypedArray())
    }

    /** The text for [resources] (tests and non-Compose callers). */
    fun resolve(resources: Resources): String = when (this) {
        is Res -> resources.getString(id, *args.toTypedArray())
        is Plural -> resources.getQuantityString(id, count, *args.toTypedArray())
    }
}
