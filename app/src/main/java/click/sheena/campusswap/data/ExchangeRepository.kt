package click.sheena.campusswap.data

import androidx.room.withTransaction
import click.sheena.campusswap.model.Exchange
import click.sheena.campusswap.model.ExchangeStatus
import click.sheena.campusswap.model.ItemStatus

object ExchangeRepository {
    suspend fun getById(id: String): Exchange? = CampusSwapDatabase.ready().exchanges().getById(id)

    suspend fun getForProposal(proposalId: String): Exchange? =
        CampusSwapDatabase.ready().exchanges().getForProposal(proposalId)

    suspend fun confirm(exchangeId: String, userId: String): Boolean {
        val database = CampusSwapDatabase.ready()
        return database.withTransaction {
            val exchange = database.exchanges().getById(exchangeId) ?: return@withTransaction false
            val conversation = database.conversations().getById(exchange.conversationId) ?: return@withTransaction false
            if (exchange.status != ExchangeStatus.AWAITING_HANDOVER ||
                userId !in listOf(conversation.userLowId, conversation.userHighId)) return@withTransaction false
            val now = System.currentTimeMillis()
            val updated = when (userId) {
                conversation.userLowId -> exchange.copy(lowConfirmedAt = exchange.lowConfirmedAt ?: now, updatedAt = now)
                else -> exchange.copy(highConfirmedAt = exchange.highConfirmedAt ?: now, updatedAt = now)
            }
            if (updated.lowConfirmedAt != null && updated.highConfirmedAt != null) {
                val ids = database.proposalItems().getForProposal(exchange.proposalId).map { it.itemId }
                val items = database.items().getByIds(ids)
                if (ids.isEmpty() || items.size != ids.size || items.any { it.status != ItemStatus.RESERVED }) return@withTransaction false
                database.items().updateStatus(ids, ItemStatus.EXCHANGED, now)
                database.exchanges().update(updated.copy(status = ExchangeStatus.COMPLETED))
            } else {
                database.exchanges().update(updated)
            }
            true
        }
    }

    suspend fun cancel(exchangeId: String, userId: String): Boolean {
        val database = CampusSwapDatabase.ready()
        return database.withTransaction {
            val exchange = database.exchanges().getById(exchangeId) ?: return@withTransaction false
            val conversation = database.conversations().getById(exchange.conversationId) ?: return@withTransaction false
            if (exchange.status != ExchangeStatus.AWAITING_HANDOVER || exchange.lowConfirmedAt != null ||
                exchange.highConfirmedAt != null || userId !in listOf(conversation.userLowId, conversation.userHighId)) return@withTransaction false
            val ids = database.proposalItems().getForProposal(exchange.proposalId).map { it.itemId }
            val items = database.items().getByIds(ids)
            if (ids.isEmpty() || items.size != ids.size || items.any { it.status != ItemStatus.RESERVED }) return@withTransaction false
            val now = System.currentTimeMillis()
            database.items().updateStatus(ids, ItemStatus.AVAILABLE, now)
            database.exchanges().update(exchange.copy(status = ExchangeStatus.CANCELLED, updatedAt = now))
            true
        }
    }
}
