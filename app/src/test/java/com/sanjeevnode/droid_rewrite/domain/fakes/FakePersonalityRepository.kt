package com.sanjeevnode.droid_rewrite.domain.fakes

import com.sanjeevnode.droid_rewrite.domain.model.DefaultPersonalities
import com.sanjeevnode.droid_rewrite.domain.model.Personality
import com.sanjeevnode.droid_rewrite.domain.repository.PersonalityRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update

/** In-memory [PersonalityRepository] with the same rules as the real one. */
class FakePersonalityRepository(initial: List<Personality> = DefaultPersonalities.initial) : PersonalityRepository {
    private val state = MutableStateFlow(initial)
    private var copies = 0

    override val personalities: StateFlow<List<Personality>> = state

    override suspend fun get(id: String): Personality? = state.value.firstOrNull { it.id == id }

    override suspend fun upsert(personality: Personality) = state.update { list ->
        if (list.any { it.id == personality.id }) list.map { if (it.id == personality.id) personality else it } else list + personality
    }

    override suspend fun duplicate(id: String): Personality? {
        val original = get(id) ?: return null
        val copy = original.copy(id = "$id-copy-${++copies}", name = "${original.name} copy", builtIn = false)
        state.update { list ->
            val index = list.indexOfFirst { it.id == id }
            list.toMutableList().apply { add(index + 1, copy) }
        }
        return copy
    }

    override suspend fun delete(id: String): Boolean {
        val target = get(id) ?: return false
        if (target.builtIn) return false
        state.update { list -> list.filterNot { it.id == id } }
        return true
    }

    override suspend fun reorder(orderedIds: List<String>) = state.update { list ->
        val byId = list.associateBy { it.id }
        val ordered = orderedIds.mapNotNull { byId[it] }
        ordered + list.filterNot { it in ordered }
    }

    override suspend fun resetBuiltIn() = state.update { list ->
        list.map { if (it.id == DefaultPersonalities.PLAIN_ENGLISH_ID) DefaultPersonalities.plainEnglish else it }
    }

    /** Replaces the whole list, for tests that need an unusual state. */
    fun replaceAll(list: List<Personality>) {
        state.value = list
    }
}
