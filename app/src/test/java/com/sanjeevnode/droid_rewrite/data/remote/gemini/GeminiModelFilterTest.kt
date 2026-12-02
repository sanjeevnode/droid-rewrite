package com.sanjeevnode.droid_rewrite.data.remote.gemini

import org.junit.Assert.assertEquals
import org.junit.Test

class GeminiModelFilterTest {
    private val generate = listOf("generateContent", "countTokens", "createCachedContent", "batchGenerateContent")

    private fun model(id: String, methods: List<String> = generate) = GeminiModelInfo("models/$id", methods)

    @Test
    fun keepsGeminiAndGemmaTextModelsWithoutPrefixAndSorted() {
        val result = GeminiModelFilter.filter(
            listOf(
                model("gemini-2.5-pro"),
                model("gemma-3-27b-it"),
                model("gemini-2.5-flash"),
                model("gemini-flash-lite-latest"),
                model("gemini-3-flash-preview"),
            ),
        )
        assertEquals(
            listOf("gemini-2.5-flash", "gemini-2.5-pro", "gemini-3-flash-preview", "gemini-flash-lite-latest", "gemma-3-27b-it"),
            result,
        )
    }

    @Test
    fun dropsModelsWithoutGenerateContent() {
        val result = GeminiModelFilter.filter(
            listOf(
                model("gemini-embedding-001", listOf("embedContent", "countTextTokens")),
                model("gemini-2.5-flash-native-audio-latest", listOf("bidiGenerateContent")),
                model("gemini-2.5-flash", listOf("generateContent")),
            ),
        )
        assertEquals(listOf("gemini-2.5-flash"), result)
    }

    @Test
    fun dropsOtherFamilies() {
        val result = GeminiModelFilter.filter(
            listOf(
                model("imagen-4.0-generate-001"),
                model("veo-3.0-generate-001"),
                model("aqa"),
                model("learnlm-2.0-flash-experimental"),
                model("nano-banana-pro-preview"),
                model("gemini-2.5-flash"),
            ),
        )
        assertEquals(listOf("gemini-2.5-flash"), result)
    }

    @Test
    fun dropsSpeechImageTranscriptionRoboticsComputerUseAndCustomToolsVariants() {
        val result = GeminiModelFilter.filter(
            listOf(
                model("gemini-2.5-flash-preview-tts"),
                model("gemini-2.5-pro-preview-tts"),
                model("gemini-2.5-flash-image"),
                model("gemini-3-pro-image-preview"),
                model("gemini-2.0-flash-preview-image-generation"),
                model("gemini-banana-preview"),
                model("gemini-2.5-flash-transcribe"),
                model("gemini-robotics-er-1.5-preview"),
                model("gemini-2.5-computer-use-preview-10-2025"),
                model("gemini-3.1-pro-preview-customtools"),
                model("gemini-3.1-pro-preview"),
            ),
        )
        assertEquals(listOf("gemini-3.1-pro-preview"), result)
    }

    @Test
    fun removesDuplicates() {
        val result = GeminiModelFilter.filter(listOf(model("gemini-2.5-flash"), model("gemini-2.5-flash"), model("gemini-2.0-flash")))
        assertEquals(listOf("gemini-2.0-flash", "gemini-2.5-flash"), result)
    }

    @Test
    fun emptyInputGivesEmptyList() {
        assertEquals(emptyList<String>(), GeminiModelFilter.filter(emptyList()))
    }
}
