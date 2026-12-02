package com.sanjeevnode.droid_rewrite.presentation.about

import androidx.annotation.RawRes
import androidx.annotation.StringRes
import com.sanjeevnode.droid_rewrite.R

/** A licence whose full text ships with the app (res/raw). */
enum class LicenseText(@param:StringRes val nameRes: Int, @param:RawRes val textRes: Int) {
    APACHE_2_0(R.string.about_license_apache, R.raw.license_apache_2_0),
    OFL_1_1(R.string.about_license_ofl, R.raw.license_ofl_1_1),
}

/** A runtime dependency or bundled asset: its name, Maven group or file, project page and licence. */
data class OpenSourceProject(
    @param:StringRes val nameRes: Int,
    val artifact: String,
    val url: String,
    val license: LicenseText,
)

/** Everything Rewrite ships that someone else made. Keep it in step with the app's dependencies and assets. */
object OpenSourceProjects {
    private const val ANDROIDX_RELEASES = "https://developer.android.com/jetpack/androidx/releases"

    val all: List<OpenSourceProject> = listOf(
        OpenSourceProject(R.string.about_lib_core, "androidx.core", "$ANDROIDX_RELEASES/core", LicenseText.APACHE_2_0),
        OpenSourceProject(R.string.about_lib_activity, "androidx.activity", "$ANDROIDX_RELEASES/activity", LicenseText.APACHE_2_0),
        OpenSourceProject(R.string.about_lib_lifecycle, "androidx.lifecycle", "$ANDROIDX_RELEASES/lifecycle", LicenseText.APACHE_2_0),
        OpenSourceProject(R.string.about_lib_navigation, "androidx.navigation", "$ANDROIDX_RELEASES/navigation", LicenseText.APACHE_2_0),
        OpenSourceProject(R.string.about_lib_datastore, "androidx.datastore", "$ANDROIDX_RELEASES/datastore", LicenseText.APACHE_2_0),
        OpenSourceProject(R.string.about_lib_compose, "androidx.compose", "$ANDROIDX_RELEASES/compose", LicenseText.APACHE_2_0),
        OpenSourceProject(R.string.about_lib_kotlin, "org.jetbrains.kotlin", "https://github.com/JetBrains/kotlin", LicenseText.APACHE_2_0),
        OpenSourceProject(
            R.string.about_lib_coroutines,
            "org.jetbrains.kotlinx",
            "https://github.com/Kotlin/kotlinx.coroutines",
            LicenseText.APACHE_2_0,
        ),
        OpenSourceProject(
            R.string.about_lib_reorderable,
            "sh.calvin.reorderable",
            "https://github.com/Calvin-LL/Reorderable",
            LicenseText.APACHE_2_0,
        ),
        OpenSourceProject(R.string.about_lib_manrope, "res/font/manrope.ttf", "https://github.com/sharanda/manrope", LicenseText.OFL_1_1),
        OpenSourceProject(
            R.string.about_lib_symbols,
            "res/drawable/ic_*",
            "https://github.com/google/material-design-icons",
            LicenseText.APACHE_2_0,
        ),
    )
}

/** Splits a licence text into paragraphs (separated by blank lines), each trimmed. */
internal fun paragraphsOf(text: String): List<String> =
    text.replace("\r\n", "\n").split(Regex("\n[ \t]*\n")).map { it.trim() }.filter { it.isNotEmpty() }
