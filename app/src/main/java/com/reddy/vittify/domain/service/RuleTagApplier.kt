package com.reddy.vittify.domain.service

import com.reddy.vittify.data.database.entity.TagType
import com.reddy.vittify.data.repository.TagRepository
import com.reddy.vittify.domain.model.rule.ActionType
import com.reddy.vittify.domain.model.rule.RuleApplication
import com.reddy.vittify.domain.model.rule.TransactionField
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Applies `ADD_TAG` and `REMOVE_TAG` modifications produced by [RuleEngine]
 * after a transaction has a persisted database ID.
 */
@Singleton
class RuleTagApplier @Inject constructor(
    private val tagRepository: TagRepository
) {
    suspend fun applyTagModifications(
        transactionId: Long,
        applications: List<RuleApplication>,
        ownerIdOverride: String? = null
    ) {
        if (transactionId <= 0L || applications.isEmpty()) return
        val mods = applications.flatMap { it.fieldsModified }
            .filter { it.actionType == ActionType.ADD_TAG || it.actionType == ActionType.REMOVE_TAG }
        if (mods.isEmpty()) return

        val addIds = mutableSetOf<Long>()
        val removeIds = mutableSetOf<Long>()

        for (mod in mods) {
            val rawName = mod.newValue?.trim().orEmpty()
            if (rawName.isEmpty()) continue
            val tagType = if (mod.field == TransactionField.PERSON) TagType.PERSON else TagType.TAG
            when (mod.actionType) {
                ActionType.ADD_TAG -> {
                    val tag = tagRepository.getOrCreateTag(
                        name = rawName,
                        type = tagType,
                        ownerIdOverride = ownerIdOverride
                    )
                    if (tag != null) {
                        addIds.add(tag.id)
                        removeIds.remove(tag.id)
                    }
                }
                ActionType.REMOVE_TAG -> {
                    val normalized = com.reddy.vittify.data.database.entity.TagEntity.normalize(rawName)
                    val matches = tagRepository.getAllTagsSync()
                        .filter { it.type == tagType && it.normalizedName == normalized }
                    matches.forEach {
                        removeIds.add(it.id)
                        addIds.remove(it.id)
                    }
                }
                else -> Unit
            }
        }
        if (addIds.isNotEmpty() || removeIds.isNotEmpty()) {
            tagRepository.addTagsById(transactionId, addIds, removeIds)
        }
    }
}
