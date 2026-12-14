package com.cookbookanything.core.domain

import com.cookbookanything.core.domain.cooking.PrepAhead
import com.cookbookanything.core.domain.cooking.prepAhead
import com.cookbookanything.core.domain.cooking.prepReminderAt
import java.time.LocalDateTime
import java.time.ZoneId
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class PrepAheadTest {
    @Test
    fun `overnight in either language means the evening before`() {
        assertEquals(PrepAhead("Soak the beans overnight.", null), prepAhead(listOf("Soak the beans overnight. Drain them.")))
        assertNull(prepAhead(listOf("Μουλιάζουμε τα φασόλια από το προηγούμενο βράδυ"))!!.hoursBefore)
        assertNull(prepAhead(listOf("Τα ρεβίθια τα βάζουμε αποβραδίς σε νερό"))!!.hoursBefore)
    }

    @Test
    fun `a long wait counts and a short one does not`() {
        assertEquals(4, prepAhead(listOf("Marinate the chicken for 4 hours"))!!.hoursBefore)
        assertEquals(3, prepAhead(listOf("Αφήνουμε στο ψυγείο 3-4 ώρες"))!!.hoursBefore)
        assertNull(prepAhead(listOf("Let the dough rest for 1 hour", "Bake for 2 hours")))
    }

    @Test
    fun `the earliest start wins and plain recipes ask for nothing`() {
        val lines = listOf("200 g butter at room temperature", "Chill the dough for 2 hours", "Soak the raisins overnight")
        assertEquals("Soak the raisins overnight", prepAhead(lines)!!.line)
        assertEquals(1, prepAhead(lines.take(1))!!.hoursBefore)
        assertNull(prepAhead(listOf("2 eggs", "Fry for 5 minutes")))
    }

    @Test
    fun `the reminder comes the evening before or the hours before`() {
        val zone = ZoneId.of("Europe/Athens")
        fun at(day: Int, hour: Int) = LocalDateTime.of(2026, 12, day, hour, 0).atZone(zone).toInstant().toEpochMilli()
        assertEquals(at(14, 19), prepReminderAt(at(15, 13), PrepAhead("", null), zone))
        assertEquals(at(15, 9), prepReminderAt(at(15, 13), PrepAhead("", 4), zone))
    }
}
