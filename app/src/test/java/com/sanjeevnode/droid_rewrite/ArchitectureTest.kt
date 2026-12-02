package com.sanjeevnode.droid_rewrite

import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * Enforces the clean-architecture dependency rule inside the single module:
 * domain depends on nothing (no Android, no data, no presentation); data and presentation depend on
 * domain; presentation never reaches into data directly (it gets dependencies from di).
 */
class ArchitectureTest {
    private val root = listOf("src/main/java/com/sanjeevnode/droid_rewrite", "app/src/main/java/com/sanjeevnode/droid_rewrite")
        .map(::File).first { it.isDirectory }

    private fun importsOf(layer: String): List<Pair<String, String>> =
        File(root, layer).walkTopDown().filter { it.extension == "kt" }.flatMap { file ->
            file.readLines().filter { it.startsWith("import ") }.map { file.relativeTo(root).path to it.removePrefix("import ").trim() }
        }.toList()

    private fun assertNoImports(layer: String, forbidden: List<String>) {
        val violations = importsOf(layer).filter { (_, imp) -> forbidden.any { imp.startsWith(it) } }
        assertTrue(
            "Layer '$layer' must not import ${forbidden.joinToString()}:\n" + violations.joinToString("\n") { "  ${it.first}: ${it.second}" },
            violations.isEmpty(),
        )
    }

    @Test
    fun domainIsPureKotlin() = assertNoImports(
        "domain",
        listOf("android.", "androidx.", "org.json", "java.net", "com.sanjeevnode.droid_rewrite.data", "com.sanjeevnode.droid_rewrite.presentation", "com.sanjeevnode.droid_rewrite.di"),
    )

    @Test
    fun dataDoesNotKnowPresentation() = assertNoImports(
        "data",
        listOf("com.sanjeevnode.droid_rewrite.presentation", "androidx.compose"),
    )

    @Test
    fun presentationDoesNotReachIntoData() = assertNoImports(
        "presentation",
        listOf("com.sanjeevnode.droid_rewrite.data", "org.json", "java.net", "javax.crypto", "java.security"),
    )
}
