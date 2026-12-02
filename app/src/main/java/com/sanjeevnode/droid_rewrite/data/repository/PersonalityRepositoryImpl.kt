package com.sanjeevnode.droid_rewrite.data.repository

import androidx.datastore.core.DataStore
import com.sanjeevnode.droid_rewrite.domain.model.DefaultPersonalities
import com.sanjeevnode.droid_rewrite.domain.model.Personality
import com.sanjeevnode.droid_rewrite.domain.repository.PersonalityRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import java.util.UUID

/**
 * [PersonalityRepository] backed by the encrypted personalities store, whose default value is
 * [DefaultPersonalities.initial] (that is the first-run seed).
 *
 * Invariants applied to every read and write: ids are unique (first wins), only
 * [DefaultPersonalities.PLAIN_ENGLISH_ID] is built in, and the built-in always exists (put first if missing).
 */
class PersonalityRepositoryImpl(
    private val store: DataStore<List<Personality>>,
    private val newId: () -> String = { UUID.randomUUID().toString() },
) : PersonalityRepository {

    override val personalities: Flow<List<Personality>> = store.data.map(::normalized)

    override suspend fun get(id: String): Personality? = personalities.first().firstOrNull { it.id == id }

    override suspend fun upsert(personality: Personality) {
        val item = personality.withBuiltInFlag()
        edit { list ->
            val index = list.indexOfFirst { it.id == item.id }
            if (index >= 0) list.replaceAt(index, item) else list + item
        }
    }

    override suspend fun duplicate(id: String): Personality? {
        var copy: Personality? = null
        edit { list ->
            val index = list.indexOfFirst { it.id == id }
            if (index < 0) {
                list
            } else {
                val original = list[index]
                val created = original.copy(id = newId(), name = "${original.name}$COPY_SUFFIX", builtIn = false)
                copy = created
                list.toMutableList().apply { add(index + 1, created) }
            }
        }
        return copy
    }

    override suspend fun delete(id: String): Boolean {
        if (id == DefaultPersonalities.PLAIN_ENGLISH_ID) return false
        var removed = false
        edit { list ->
            list.filterNot { it.id == id }.also { removed = it.size != list.size }
        }
        return removed
    }

    override suspend fun reorder(orderedIds: List<String>) {
        edit { list ->
            val byId = list.associateBy { it.id }
            val ordered = orderedIds.distinct().mapNotNull { byId[it] }
            val placed = ordered.mapTo(HashSet()) { it.id }
            ordered + list.filterNot { it.id in placed }
        }
    }

    /** Restores the built-in's name, icon, prompt and overrides, keeping its position in the list. */
    override suspend fun resetBuiltIn() {
        edit { list ->
            list.map { if (it.id == DefaultPersonalities.PLAIN_ENGLISH_ID) DefaultPersonalities.plainEnglish else it }
        }
    }

    private suspend fun edit(transform: (List<Personality>) -> List<Personality>) {
        store.updateData { stored -> normalized(transform(normalized(stored))) }
    }

    private companion object {
        const val COPY_SUFFIX = " copy"

        fun normalized(list: List<Personality>): List<Personality> {
            val unique = list.distinctBy { it.id }.map { it.withBuiltInFlag() }
            return if (unique.any { it.builtIn }) unique else listOf(DefaultPersonalities.plainEnglish) + unique
        }

        fun Personality.withBuiltInFlag(): Personality {
            val isBuiltIn = id == DefaultPersonalities.PLAIN_ENGLISH_ID
            return if (builtIn == isBuiltIn) this else copy(builtIn = isBuiltIn)
        }

        fun <T> List<T>.replaceAt(index: Int, item: T): List<T> = toMutableList().apply { set(index, item) }
    }
}
