package com.cookbookanything.core.domain.cooking

import com.cookbookanything.core.domain.search.searchKey
import java.time.Instant
import java.time.LocalTime
import java.time.ZoneId

/**
 * Something a recipe wants done long before the cooking starts: [line] is the sentence that says so,
 * [hoursBefore] how long ahead, or null for "the evening before".
 */
data class PrepAhead(val line: String, val hoursBefore: Int?)

// Matched on text without accents or capitals (searchKey), so one spelling of each Greek word is enough.
private val overnight = Regex(
    """overnight|(?:night|day|evening) (?:before|ahead)|previous (?:night|evening|day)|""" +
        """αποβραδισ|απο βραδισ|απο το βραδυ|προηγουμενο βραδυ|προηγουμενη (?:μερα|νυχτα)|ολη (?:τη|την) νυχτα|ολονυχτισ|μια μερα πριν|μια νυχτα""",
)
private val waiting = Regex(
    """soak|marinat|chill|refrigerat|fridge|\brest|\brise|proof|\bprove|brine|freez|thaw|defrost|""" +
        """μουλια|μαριν|ψυγειο|ξεκουρα|φουσκω|ξεπαγ|αποψυ|καταψυ|ξαρμυρ|στραγγ""",
)
private val hours = Regex("""(\d+)(?:\s*(?:-|–|to|εωσ|ωσ)\s*\d+)?\s*(?:hours?|hrs?|h\b|ωρεσ|ωρα)""")
private val roomTemperature = Regex("""room temperature|θερμοκρασια δωματιου""")
private val sentenceEnd = Regex("""(?<=[.!;·])\s+|\n""")

/** Shorter waits are part of the cooking itself; the planned time already covers them. */
private const val MIN_HOURS = 2

/** How long butter or eggs need out of the fridge. */
private const val ROOM_TEMPERATURE_HOURS = 1

/**
 * The longest head start the recipe asks for, or null when it can be cooked from cold: "soak the
 * beans overnight", "marinate for 4 hours", "butter at room temperature". Reads the ingredient and
 * step lines in Greek and English; when several lines ask, the one that must start earliest wins.
 */
fun prepAhead(lines: List<String>): PrepAhead? = lines
    .flatMap { it.split(sentenceEnd) }
    .mapNotNull { sentence ->
        val key = sentence.searchKey()
        val waitHours = hours.find(key)?.groupValues?.get(1)?.toIntOrNull()
        when {
            overnight.containsMatchIn(key) -> PrepAhead(sentence.trim(), null)
            waitHours != null && waitHours >= MIN_HOURS && waiting.containsMatchIn(key) -> PrepAhead(sentence.trim(), waitHours)
            roomTemperature.containsMatchIn(key) -> PrepAhead(sentence.trim(), ROOM_TEMPERATURE_HOURS)
            else -> null
        }
    }
    // The evening before counts as the longest wait of all.
    .maxByOrNull { it.hoursBefore ?: Int.MAX_VALUE }

/** The evening before, at an hour when the cook is home and the shops are still open. */
private val EVENING = LocalTime.of(19, 0)

/** When to remind the cook of [prep] for cooking that starts at [cookAt]: epoch milliseconds. */
fun prepReminderAt(cookAt: Long, prep: PrepAhead, zone: ZoneId): Long {
    val hoursBefore = prep.hoursBefore
        ?: return Instant.ofEpochMilli(cookAt).atZone(zone).toLocalDate().minusDays(1).atTime(EVENING).atZone(zone).toInstant().toEpochMilli()
    return cookAt - hoursBefore * 3_600_000L
}
