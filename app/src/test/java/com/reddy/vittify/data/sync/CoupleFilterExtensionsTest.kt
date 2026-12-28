package com.reddy.vittify.data.sync

import com.reddy.vittify.data.sync.model.filterByViewMode
import org.junit.Assert.assertEquals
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
    fun disabledCoupleTrackingReturnsAllItems() {
        val result = sample.filterByViewMode(
            viewMode = ViewMode.PARTNER,
            coupleTrackingEnabled = false,
            myDeviceId = "dev-me",
            partnerDeviceId = "dev-partner",
            ownerIdSelector = { it.ownerId }
        )
        assertEquals(sample.map { it.label }, result.map { it.label })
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
