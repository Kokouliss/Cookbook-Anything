package com.cookbookanything.core.domain

import com.cookbookanything.core.domain.cooking.mealPlan
import com.cookbookanything.core.domain.cooking.meals
import com.cookbookanything.core.domain.model.MealSlot
import com.cookbookanything.core.domain.model.Recipe
import com.cookbookanything.core.domain.model.ScheduledRecipe
import com.cookbookanything.core.domain.model.Step
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class MealPlanTest {
    private fun dish(title: String, vararg steps: String) = Recipe(
        id = title,
        title = title,
        steps = steps.mapIndexed { index, text -> Step(id = "$title$index", text = text) },
        createdAt = 0,
        updatedAt = 0,
    )

    @Test
    fun `while one dish bakes the cook makes the other, and both are ready together`() {
        val plan = mealPlan(
            listOf(
                dish("Moussaka", "Layer the dish", "Bake at 180°C for 60 minutes"),
                dish("Salad", "Chop the tomatoes", "Fry the bread for 5 minutes"),
            ),
        )

        assertEquals(listOf("Layer the dish", "Bake at 180°C for 60 minutes", "Chop the tomatoes", "Fry the bread for 5 minutes"), plan.map { it.text })
        // Minutes before serving: the bake goes in 62 before (2 to start it, 60 by itself), the salad fills the last 10.
        assertEquals(listOf(67, 62, 10, 5), plan.map { it.startsBefore })
        assertEquals(listOf(0, 60, 0, 0), plan.map { it.unattended })
        // The moussaka is in the oven and there is nothing to do for 50 minutes.
        assertEquals(listOf(0, 0, 50, 0), plan.map { it.freeBefore })
        assertNull(plan[1].ovenClash)
    }

    @Test
    fun `two dishes that want the oven at different heats at once are flagged`() {
        val plan = mealPlan(
            listOf(
                dish("Lamb", "Roast at 220°C for 40 minutes"),
                dish("Potatoes", "Ψήνουμε στους 180 βαθμούς για 50 λεπτά"),
                dish("Pie", "Bake at 220°C for 30 minutes"),
            ),
        )

        assertEquals("Potatoes", plan.first { it.recipeId == "Lamb" }.ovenClash)
        assertEquals("Lamb", plan.first { it.recipeId == "Potatoes" }.ovenClash)
        // The same heat as the lamb, so they can share; only the potatoes are in its way.
        assertEquals("Potatoes", plan.first { it.recipeId == "Pie" }.ovenClash)
    }

    @Test
    fun `recipes planned for the same meal or close together are one sitting`() {
        fun planned(id: String, hour: Int, minute: Int = 0, slot: MealSlot? = null) =
            ScheduledRecipe(id = id, recipeId = id, recipeTitle = id, scheduledAt = (hour * 60 + minute) * 60_000L, slot = slot)

        val meals = listOf(
            planned("soup", 20, slot = MealSlot.DINNER),
            planned("eggs", 8, slot = MealSlot.BREAKFAST),
            planned("roast", 20, slot = MealSlot.DINNER),
            planned("pie", 13),
            planned("salad", 13, 30),
            planned("cake", 16),
        ).meals()

        assertEquals(listOf(listOf("eggs"), listOf("pie", "salad"), listOf("cake"), listOf("soup", "roast")), meals.map { meal -> meal.map { it.id } })
    }
}
