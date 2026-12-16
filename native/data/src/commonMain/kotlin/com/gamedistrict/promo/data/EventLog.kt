package com.gamedistrict.promo.data

import com.gamedistrict.promo.domain.FileStore
import com.gamedistrict.promo.model.PromoEvent

/** Append-only durable event store (SRS FR-68; design §4). Call from the WorkQueue only. */
class EventLog(private val files: FileStore) {
    fun add(event: PromoEvent): Unit = TODO("S2")
    fun ack(eventId: String): Unit = TODO("S2")
    fun load(): List<PromoEvent> = TODO("S2")
}
