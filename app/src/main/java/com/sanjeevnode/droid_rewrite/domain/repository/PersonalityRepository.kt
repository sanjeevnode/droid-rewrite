package com.sanjeevnode.droid_rewrite.domain.repository

import com.sanjeevnode.droid_rewrite.domain.model.Personality
import kotlinx.coroutines.flow.Flow

interface PersonalityRepository {
    /** All personalities in the user's order. Seeded with DefaultPersonalities.initial on first run. Never empty: the built-in always exists. */
    val personalities: Flow<List<Personality>>

    suspend fun get(id: String): Personality?

    /** Inserts a new personality at the end, or replaces the one with the same id in place. */
    suspend fun upsert(personality: Personality)

    /** Copies [id] with a new id and the name "<name> copy", inserted right after the original. Returns the copy. */
    suspend fun duplicate(id: String): Personality?

    /** Deletes [id]. The built-in personality cannot be deleted: returns false and changes nothing. */
    suspend fun delete(id: String): Boolean

    /** Applies a new order. Ids not in the list keep their relative order at the end. */
    suspend fun reorder(orderedIds: List<String>)

    /** Restores the built-in personality's name, icon, prompt and overrides. No-op for other ids. */
    suspend fun resetBuiltIn()
}
