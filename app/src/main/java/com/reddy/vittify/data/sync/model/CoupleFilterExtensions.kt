package com.reddy.vittify.data.sync.model

import com.reddy.vittify.data.sync.P2pSyncPreferencesRepository
import com.reddy.vittify.data.sync.ViewMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine

data class CoupleViewState(
    val viewMode: ViewMode = ViewMode.PERSONAL,
    val coupleEnabled: Boolean = false,
    val partnerName: String? = null,
    val partnerDeviceId: String? = null
)

val P2pSyncPreferencesRepository.coupleViewState: Flow<CoupleViewState>
    get() = combine(
        activeViewModeFlow,
        coupleTrackingEnabledFlow,
        partnerNameFlow,
        partnerUserIdFlow
    ) { mode, enabled, partnerName, partnerUserId ->
        CoupleViewState(mode, enabled, partnerName, partnerUserId)
    }

/**
 * Filter a list of items based on active Couple ViewMode.
 *
 * - PERSONAL (Me): only items belonging to the local user (or unowned/legacy items, or != partnerDeviceId)
 * - PARTNER (Partner): only items belonging to the partner (ownerId == partnerDeviceId or ownerId != myDeviceId)
 * - COMBINED (Both): all items
 * - When couple tracking is disabled: all items
 */
fun <T> List<T>.filterByViewMode(
    viewMode: ViewMode,
    coupleTrackingEnabled: Boolean,
    myDeviceId: String,
    partnerDeviceId: String? = null,
    ownerIdSelector: (T) -> String
): List<T> {
    if (!coupleTrackingEnabled) {
        return filter { ownerId ->
            isLocalOwnerRecord(
                ownerId = ownerIdSelector(ownerId),
                myDeviceId = myDeviceId,
                partnerDeviceId = partnerDeviceId
            )
        }
    }
    return when (viewMode) {
        ViewMode.PERSONAL -> filter {
            isLocalOwnerRecord(
                ownerId = ownerIdSelector(it),
                myDeviceId = myDeviceId,
                partnerDeviceId = partnerDeviceId
            )
        }
        ViewMode.PARTNER -> filter {
            isPartnerOwnerRecord(
                ownerId = ownerIdSelector(it),
                myDeviceId = myDeviceId,
                partnerDeviceId = partnerDeviceId
            )
        }
        ViewMode.COMBINED -> this
    }
}

/**
 * Returns true if [ownerId] belongs to the local user (blank, matches [myDeviceId],
 * or does not match an explicitly known [partnerDeviceId]).
 */
fun isLocalOwnerRecord(
    ownerId: String,
    myDeviceId: String,
    partnerDeviceId: String? = null
): Boolean {
    if (ownerId.isBlank()) return true
    if (!partnerDeviceId.isNullOrBlank()) {
        return ownerId != partnerDeviceId
    }
    return ownerId == myDeviceId
}

/**
 * Strictly returns true only when [ownerId] belongs to the local user and never matches
 * an unknown remote device when [partnerDeviceId] is null/unpaired.
 */
fun isStrictLocalOwner(
    ownerId: String,
    myDeviceId: String,
    partnerDeviceId: String? = null
): Boolean {
    if (ownerId.isBlank()) return true
    if (ownerId == myDeviceId) return true
    if (!partnerDeviceId.isNullOrBlank() && ownerId == partnerDeviceId) return false
    return false
}

/**
 * Returns true if [ownerId] belongs to the paired partner device.
 */
fun isPartnerOwnerRecord(
    ownerId: String,
    myDeviceId: String,
    partnerDeviceId: String? = null
): Boolean {
    if (ownerId.isBlank()) return false
    if (!partnerDeviceId.isNullOrBlank()) {
        return ownerId == partnerDeviceId
    }
    return ownerId != myDeviceId
}

/**
 * Resolves the effective ownerId of a transaction or child record consistently across all screens:
 * 1. Explicit linked accountId owner (when present in [accountOwnerById])
 * 2. Non-blank [recordOwnerId] on the transaction itself
 * 3. Unambiguous last4 account owner match from [unambiguousLast4Owner]
 * 4. Fallback to [fallbackOwnerId] (typically local deviceId)
 */
fun resolveRecordOwnerId(
    recordOwnerId: String,
    accountId: String?,
    accountLast4: String?,
    accountOwnerById: Map<String, String>,
    unambiguousLast4Owner: Map<String, String> = emptyMap(),
    fallbackOwnerId: String = ""
): String {
    val explicitAccountOwner = accountId?.takeIf { it.isNotBlank() }?.let { accountOwnerById[it] }
    if (!explicitAccountOwner.isNullOrBlank()) return explicitAccountOwner
    if (recordOwnerId.isNotBlank()) return recordOwnerId
    val last4Owner = accountLast4?.takeIf { it.isNotBlank() }?.let { unambiguousLast4Owner[it] }
    if (!last4Owner.isNullOrBlank()) return last4Owner
    return fallbackOwnerId
}

/**
 * Checks whether the current device may edit a record owned by [recordOwnerId].
 */
fun canEditOwnerRecord(
    recordOwnerId: String,
    myDeviceId: String,
    partnerDeviceId: String?,
    partnerAllowsEditData: Boolean
): Boolean {
    if (isLocalOwnerRecord(recordOwnerId, myDeviceId, partnerDeviceId)) return true
    return partnerAllowsEditData
}

/**
 * Checks whether the current device may delete a record owned by [recordOwnerId].
 */
fun canDeleteOwnerRecord(
    recordOwnerId: String,
    myDeviceId: String,
    partnerDeviceId: String?,
    partnerAllowsDeleteData: Boolean
): Boolean {
    if (isLocalOwnerRecord(recordOwnerId, myDeviceId, partnerDeviceId)) return true
    return partnerAllowsDeleteData
}
