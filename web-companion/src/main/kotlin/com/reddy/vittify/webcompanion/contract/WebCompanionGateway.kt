package com.reddy.vittify.webcompanion.contract

/**
 * Port interface implemented by `:app` so `:web-companion` never touches Room DAOs
 * directly and all mutations pass through existing repositories & balance services.
 */
interface WebCompanionGateway {
    suspend fun getDeviceDisplayName(): String
    suspend fun getOverview(): CompanionOverviewDto
}
