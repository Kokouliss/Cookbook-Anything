package com.cookbookanything.core.domain

import com.cookbookanything.core.domain.cooking.shortStep
import kotlin.test.Test
import kotlin.test.assertEquals

class ShortStepTest {
    @Test
    fun `a step keeps its first word and its numbers`() {
        assertEquals("Bake · 180°C · 40 minutes", shortStep("Bake at 180°C for 40 minutes, until golden."))
        assertEquals("Whisk · 2 eggs · 100 g sugar", shortStep("Whisk the 2 eggs with 100 g sugar until pale."))
        assertEquals("Rest · 10 min", shortStep("Rest for 10 min."))
    }

    @Test
    fun `greek steps and ranges`() {
        assertEquals("Ψήνουμε · 180 βαθμούς · 35-40 λεπτά", shortStep("Ψήνουμε στους 180 βαθμούς για 35-40 λεπτά."))
        assertEquals("Προσθέτουμε · 2 κ.σ. ελαιόλαδο", shortStep("Προσθέτουμε 2 κ.σ. ελαιόλαδο και ανακατεύουμε."))
    }

    @Test
    fun `a step that opens with where it happens keeps enough to reach its verb`() {
        assertEquals(
            "Σε μια κατσαρόλα σοτάρουμε · 2 κουταλιές ελαιόλαδο · 5 λεπτά",
            shortStep("Σε μια κατσαρόλα σοτάρουμε το κρεμμύδι με 2 κουταλιές ελαιόλαδο για 5 λεπτά."),
        )
        assertEquals("In a pan fry · 3 minutes", shortStep("In a pan fry the onions for 3 minutes."))
    }

    @Test
    fun `a step without numbers keeps its opening words`() {
        assertEquals("Fold in the flour", shortStep("Fold in the flour."))
        assertEquals("Stir the sauce…", shortStep("Stir the sauce until it coats the back of a spoon."))
        assertEquals("Chop the onions and the…", shortStep("Chop the onions and the garlic as finely as you can"))
    }
}
