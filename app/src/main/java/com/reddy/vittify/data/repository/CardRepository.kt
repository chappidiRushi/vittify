package com.reddy.vittify.data.repository

import com.reddy.vittify.data.database.dao.CardDao
import com.reddy.vittify.data.database.entity.CardEntity
import com.reddy.vittify.data.database.entity.CardType
import kotlinx.coroutines.flow.Flow
import java.math.BigDecimal
import java.time.LocalDateTime
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class CardRepository @Inject constructor(
    private val cardDao: CardDao,
    private val p2pPreferences: dagger.Lazy<com.reddy.vittify.data.sync.P2pSyncPreferencesRepository>? = null,
    private val syncChangeTracker: dagger.Lazy<com.reddy.vittify.data.sync.SyncChangeTracker>? = null
) {
    
    suspend fun insertCard(card: CardEntity): Long {
        val owner = if (card.ownerId.isBlank()) p2pPreferences?.get()?.getDeviceId() ?: "" else card.ownerId
        val toInsert = card.copy(ownerId = owner)
        val id = cardDao.insertCard(toInsert)
        val stamped = if (toInsert.id == 0L) toInsert.copy(id = id) else toInsert
        syncChangeTracker?.get()?.trackCard(stamped, com.reddy.vittify.data.sync.model.SyncChangeEntity.OP_INSERT)
        return id
    }
    
    suspend fun updateCard(card: CardEntity) {
        val updated = card.copy(updatedAt = LocalDateTime.now())
        cardDao.updateCard(updated)
        syncChangeTracker?.get()?.trackCard(updated, com.reddy.vittify.data.sync.model.SyncChangeEntity.OP_UPDATE)
    }
    
    suspend fun deleteCard(card: CardEntity) {
        cardDao.deleteCard(card)
        syncChangeTracker?.get()?.trackCard(card, com.reddy.vittify.data.sync.model.SyncChangeEntity.OP_DELETE)
    }
    
    suspend fun deleteCard(cardId: Long) {
        val card = cardDao.getCardById(cardId)
        if (card != null) {
            deleteCard(card)
        }
    }
    
    private fun isLocalOwner(ownerId: String): Boolean {
        val prefs = p2pPreferences?.get() ?: return ownerId.isBlank()
        return com.reddy.vittify.data.sync.model.isLocalOwnerRecord(
            ownerId = ownerId,
            myDeviceId = prefs.getDeviceId(),
            partnerDeviceId = prefs.getPartnerUserId()
        )
    }

    suspend fun getCard(bankName: String, cardLast4: String): CardEntity? {
        return getCardForLocalOwner(bankName, cardLast4)
    }

    suspend fun getCardForLocalOwner(bankName: String, cardLast4: String): CardEntity? {
        val myOwnerId = p2pPreferences?.get()?.getDeviceId() ?: ""
        val candidate = if (myOwnerId.isNotBlank()) {
            cardDao.getCardForOwner(bankName, cardLast4, myOwnerId)
        } else {
            cardDao.getCard(bankName, cardLast4)
        }
        return candidate?.takeIf { isLocalOwner(it.ownerId) }
    }
    
    suspend fun getCardById(cardId: Long): CardEntity? {
        return cardDao.getCardById(cardId)
    }
    
    suspend fun findCard(cardLast4: String): CardEntity? {
        // Return first matching local card (in case of multiple banks with same last4)
        val cards = cardDao.getCardsByLast4(cardLast4)
        return cards.firstOrNull { isLocalOwner(it.ownerId) }
            ?: cards.firstOrNull()
    }

    suspend fun findCardForLocalOwner(cardLast4: String): CardEntity? {
        return cardDao.getCardsByLast4(cardLast4).firstOrNull { isLocalOwner(it.ownerId) }
    }
    
    suspend fun findOrCreateCard(
        cardLast4: String,
        bankName: String,
        isCredit: Boolean = false
    ): CardEntity {
        val myOwnerId = p2pPreferences?.get()?.getDeviceId() ?: ""
        val existingCard = getCardForLocalOwner(bankName, cardLast4)
        if (existingCard != null) {
            return existingCard
        }

        // Create new card
        val newCard = CardEntity(
            cardLast4 = cardLast4,
            cardType = if (isCredit) CardType.CREDIT else CardType.DEBIT,
            bankName = bankName,
            accountLast4 = null, // Never self-reference - cards start unlinked
            ownerId = myOwnerId
        )
        
        val id = cardDao.insertCard(newCard)
        val stamped = newCard.copy(id = id)
        syncChangeTracker?.get()?.trackCard(stamped, com.reddy.vittify.data.sync.model.SyncChangeEntity.OP_INSERT)
        return stamped
    }
    
    suspend fun getCardsForAccount(accountLast4: String): List<CardEntity> {
        return cardDao.getCardsForAccount(accountLast4)
    }
    
    fun getCardsForAccountFlow(accountLast4: String): Flow<List<CardEntity>> {
        return cardDao.getCardsForAccountFlow(accountLast4)
    }
    
    suspend fun getOrphanedDebitCards(): List<CardEntity> {
        return cardDao.getOrphanedCards(CardType.DEBIT)
    }
    
    suspend fun getOrphanedCreditCards(): List<CardEntity> {
        return cardDao.getOrphanedCards(CardType.CREDIT)
    }
    
    fun getAllActiveCards(): Flow<List<CardEntity>> {
        return cardDao.getAllActiveCards()
    }
    
    fun getAllCards(): Flow<List<CardEntity>> {
        return cardDao.getAllCards()
    }
    
    suspend fun linkCardToAccount(cardId: Long, accountLast4: String?) {
        val now = LocalDateTime.now()
        cardDao.linkCardToAccount(cardId, accountLast4, now)
        cardDao.getCardById(cardId)?.let { updated ->
            syncChangeTracker?.get()?.trackCard(updated, com.reddy.vittify.data.sync.model.SyncChangeEntity.OP_UPDATE)
        }
    }

    suspend fun linkCardToAccount(cardId: Long, accountId: String?, accountLast4: String?) {
        val now = LocalDateTime.now()
        cardDao.linkCardToAccountById(cardId, accountId, accountLast4, now)
        cardDao.getCardById(cardId)?.let { updated ->
            syncChangeTracker?.get()?.trackCard(updated, com.reddy.vittify.data.sync.model.SyncChangeEntity.OP_UPDATE)
        }
    }

    suspend fun getCardsForAccountById(accountId: String): List<CardEntity> {
        return cardDao.getCardsForAccountById(accountId)
    }
    
    suspend fun unlinkCard(cardId: Long) {
        val now = LocalDateTime.now()
        cardDao.linkCardToAccountById(cardId, null, null, now)
        cardDao.getCardById(cardId)?.let { updated ->
            syncChangeTracker?.get()?.trackCard(updated, com.reddy.vittify.data.sync.model.SyncChangeEntity.OP_UPDATE)
        }
    }
    
    suspend fun setCardActive(cardId: Long, isActive: Boolean) {
        val now = LocalDateTime.now()
        cardDao.setCardActive(cardId, isActive, now)
        cardDao.getCardById(cardId)?.let { updated ->
            syncChangeTracker?.get()?.trackCard(updated, com.reddy.vittify.data.sync.model.SyncChangeEntity.OP_UPDATE)
        }
    }
    
    suspend fun getCardCount(): Int {
        return cardDao.getCardCount()
    }
    
    suspend fun getCardCountByType(cardType: CardType): Int {
        return cardDao.getCardCountByType(cardType)
    }
    
    suspend fun getBankCards(bankName: String, cardType: CardType): List<CardEntity> {
        return cardDao.getBankCards(bankName, cardType)
    }
    
    /**
     * Determines the target account for a transaction based on card type.
     * For debit cards, returns the linked account.
     * For credit cards or orphaned cards, returns the card's own number.
     */
    suspend fun getTargetAccount(cardLast4: String, bankName: String): String {
        val card = getCard(bankName, cardLast4)
        
        return when {
            card == null -> cardLast4 // Unknown card, use as-is
            card.cardType == CardType.DEBIT && card.accountLast4 != null -> card.accountLast4
            else -> cardLast4 // Credit card or orphaned debit card
        }
    }
    
    /**
     * Updates the last known balance for a card from a transaction.
     * This is used to track balance for unlinked cards.
     */
    suspend fun updateCardBalance(
        cardId: Long,
        balance: BigDecimal?,
        source: String?,
        date: LocalDateTime = LocalDateTime.now()
    ) {
        val card = cardDao.getCardById(cardId)
        android.util.Log.d("CardRepository", """
            Updating balance for card $cardId:
            - Card found: ${card != null}
            - New balance: $balance
            - Previous balance: ${card?.lastBalance}
        """.trimIndent())
        
        if (card != null) {
            val updatedCard = card.copy(
                lastBalance = balance,
                lastBalanceSource = source?.take(200),  // Limit source length
                lastBalanceDate = date,
                updatedAt = LocalDateTime.now()
            )
            cardDao.updateCard(updatedCard)
            syncChangeTracker?.get()?.trackCard(updatedCard, com.reddy.vittify.data.sync.model.SyncChangeEntity.OP_UPDATE)
            android.util.Log.d("CardRepository", "Card balance updated successfully")
        } else {
            android.util.Log.e("CardRepository", "Card not found for ID: $cardId")
        }
    }

    suspend fun deleteSampleCards() {
        cardDao.deleteSampleCards()
    }

    suspend fun deleteAllCards() {
        cardDao.deleteAllCards()
    }

    suspend fun deleteAllLocalCards() {
        val myId = p2pPreferences?.get()?.getDeviceId() ?: ""
        val partnerId = p2pPreferences?.get()?.getPartnerUserId().orEmpty()
        cardDao.deleteAllCardsForOwner(myId, partnerId)
    }
}