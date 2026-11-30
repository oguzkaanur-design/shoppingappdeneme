package com.shoppingapp.feature.pantry

import com.shoppingapp.data.model.PantryRow
import java.time.ZoneId

/** "Önce bunu kullan" bölümleri; sıra aciliyet sırasıdır. */
internal enum class UseFirstBucket {
    EXPIRED,
    SOON,
    LATER,
    UNDATED
}

internal data class UseFirstGroup(
    val bucket: UseFirstBucket,
    val entries: List<PantryRowUi>
)

/**
 * Yalnızca kiler satırındaki gerçek [PantryRow.expiryDate] alanını kullanır.
 * Tarih yoksa [UseFirstBucket.UNDATED] grubuna alır; hiçbir tarih tahmin edilmez.
 */
internal object UseFirstPlanner {

    fun groups(
        rows: List<PantryRow>,
        nowMillis: Long = System.currentTimeMillis(),
        zone: ZoneId = ZoneId.systemDefault()
    ): List<UseFirstGroup> {
        if (rows.isEmpty()) return emptyList()

        val entries = rows.map { row ->
            PantryRowUi(
                row = row,
                status = PantrySummary.evaluate(row, nowMillis, zone)
            )
        }

        return UseFirstBucket.values().mapNotNull { bucket ->
            val matching = entries.filter { bucketOf(it.status) == bucket }
            if (matching.isEmpty()) return@mapNotNull null
            UseFirstGroup(
                bucket = bucket,
                entries = matching.sortedWith(
                    if (bucket == UseFirstBucket.UNDATED) {
                        compareBy { it.row.name.lowercase() }
                    } else {
                        // Tarihli gruplarda en eski tarih önce gelir.
                        compareBy(
                            { it.row.expiryDate ?: Long.MAX_VALUE },
                            { it.row.name.lowercase() }
                        )
                    }
                )
            )
        }
    }

    private fun bucketOf(status: PantryStatus): UseFirstBucket = when (status.expiryLevel) {
        ExpiryLevel.EXPIRED -> UseFirstBucket.EXPIRED
        ExpiryLevel.SOON -> UseFirstBucket.SOON
        ExpiryLevel.LATER -> UseFirstBucket.LATER
        ExpiryLevel.NONE -> UseFirstBucket.UNDATED
    }
}
