package com.reddy.vittify.data.sync

import com.reddy.vittify.data.sync.model.canDeleteOwnerRecord
import com.reddy.vittify.data.sync.model.canEditOwnerRecord
import com.reddy.vittify.data.sync.model.filterByViewMode
import com.reddy.vittify.data.sync.model.isLocalOwnerRecord
import com.reddy.vittify.data.sync.model.isPartnerOwnerRecord
import com.reddy.vittify.data.sync.model.isStrictLocalOwner
import com.reddy.vittify.data.sync.model.resolveRecordOwnerId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CoupleFilterExtensionsTest {

    private data class OwnedItem(val label: String, val ownerId: String)

    private val sample = listOf(
        OwnedItem("legacy", ""),
        OwnedItem("mine", "dev-me"),
        OwnedItem("partner", "dev-partner"),
        OwnedItem("other", "dev-third")
    )

    @Test
    fun disabledCoupleTrackingStillExcludesKnownPartner() {
        val result = sample.filterByViewMode(
            viewMode = ViewMode.PARTNER,
            coupleTrackingEnabled = false,
            myDeviceId = "dev-me",
            partnerDeviceId = "dev-partner",
            ownerIdSelector = { it.ownerId }
        )
        assertEquals(listOf("legacy", "mine", "other"), result.map { it.label })
    }

    @Test
    fun resolveRecordOwnerIdPrefersExplicitAccountOverCollidingLast4() {
        val accountOwners = mapOf("acc-me" to "dev-me", "acc-partner" to "dev-partner")
        val unambiguousLast4 = mapOf("1111" to "dev-me")
        assertEquals(
            "dev-partner",
            resolveRecordOwnerId(
                recordOwnerId = "dev-me",
                accountId = "acc-partner",
                accountLast4 = "1111",
                accountOwnerById = accountOwners,
                unambiguousLast4Owner = unambiguousLast4,
                fallbackOwnerId = "dev-me"
            )
        )
        assertEquals(
            "dev-partner",
            resolveRecordOwnerId(
                recordOwnerId = "dev-partner",
                accountId = null,
                accountLast4 = "1111",
                accountOwnerById = accountOwners,
                unambiguousLast4Owner = unambiguousLast4,
                fallbackOwnerId = "dev-me"
            )
        )
        assertEquals(
            "dev-me",
            resolveRecordOwnerId(
                recordOwnerId = "",
                accountId = null,
                accountLast4 = "9999",
                accountOwnerById = accountOwners,
                unambiguousLast4Owner = unambiguousLast4,
                fallbackOwnerId = "dev-me"
            )
        )
    }

    @Test
    fun editAndDeletePermissionGuardsCheckOwnerAndPartnerFlags() {
        assertTrue(isLocalOwnerRecord("", "dev-me", "dev-partner"))
        assertTrue(isStrictLocalOwner("", "dev-me", "dev-partner"))
        assertFalse(isStrictLocalOwner("dev-third", "dev-me", null))
        assertTrue(isPartnerOwnerRecord("dev-partner", "dev-me", "dev-partner"))

        assertTrue(canEditOwnerRecord("dev-me", "dev-me", "dev-partner", partnerAllowsEditData = false))
        assertFalse(canEditOwnerRecord("dev-partner", "dev-me", "dev-partner", partnerAllowsEditData = false))
        assertTrue(canEditOwnerRecord("dev-partner", "dev-me", "dev-partner", partnerAllowsEditData = true))

        assertTrue(canDeleteOwnerRecord("dev-me", "dev-me", "dev-partner", partnerAllowsDeleteData = false))
        assertFalse(canDeleteOwnerRecord("dev-partner", "dev-me", "dev-partner", partnerAllowsDeleteData = false))
        assertTrue(canDeleteOwnerRecord("dev-partner", "dev-me", "dev-partner", partnerAllowsDeleteData = true))
    }

    @Test
    fun combinedViewReturnsAllItems() {
        val result = sample.filterByViewMode(
            viewMode = ViewMode.COMBINED,
            coupleTrackingEnabled = true,
            myDeviceId = "dev-me",
            partnerDeviceId = "dev-partner",
            ownerIdSelector = { it.ownerId }
        )
        assertEquals(sample.map { it.label }, result.map { it.label })
    }

    @Test
    fun personalViewExcludesKnownPartner() {
        val result = sample.filterByViewMode(
            viewMode = ViewMode.PERSONAL,
            coupleTrackingEnabled = true,
            myDeviceId = "dev-me",
            partnerDeviceId = "dev-partner",
            ownerIdSelector = { it.ownerId }
        )
        assertEquals(listOf("legacy", "mine", "other"), result.map { it.label })
    }

    @Test
    fun partnerViewWithPartnerIdMatchesOnlyPartner() {
        val result = sample.filterByViewMode(
            viewMode = ViewMode.PARTNER,
            coupleTrackingEnabled = true,
            myDeviceId = "dev-me",
            partnerDeviceId = "dev-partner",
            ownerIdSelector = { it.ownerId }
        )
        assertEquals(listOf("partner"), result.map { it.label })
    }

    @Test
    fun partnerViewWithoutPartnerIdMatchesAnyNonLocalNonBlankOwner() {
        val result = sample.filterByViewMode(
            viewMode = ViewMode.PARTNER,
            coupleTrackingEnabled = true,
            myDeviceId = "dev-me",
            partnerDeviceId = null,
            ownerIdSelector = { it.ownerId }
        )
        assertEquals(listOf("partner", "other"), result.map { it.label })
    }
}
