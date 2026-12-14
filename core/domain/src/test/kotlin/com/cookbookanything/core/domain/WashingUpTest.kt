package com.cookbookanything.core.domain

import com.cookbookanything.core.domain.cooking.Tool
import com.cookbookanything.core.domain.cooking.washingUp
import com.cookbookanything.core.domain.model.RecipeSummary
import com.cookbookanything.core.domain.sort.RecipeSort
import com.cookbookanything.core.domain.sort.sortedBy
import kotlin.test.Test
import kotlin.test.assertEquals

class WashingUpTest {
    @Test
    fun `named and implied tools count once each, in the order they are used`() {
        val steps = listOf(
            "Chop the onions and fry them in a large frying pan.",
            "Boil the pasta in a saucepan, then drain.",
            "Grate the cheese into a bowl. Mix in another bowl.",
            "Tip everything into a baking dish and bake.",
        )
        assertEquals(
            listOf(Tool.BOARD, Tool.PAN, Tool.POT, Tool.COLANDER, Tool.GRATER, Tool.BOWL, Tool.BAKING_DISH),
            washingUp(steps),
        )
    }

    @Test
    fun `greek steps are read without accents`() {
        val steps = listOf("Ψιλοκόβουμε το κρεμμύδι και το τσιγαρίζουμε.", "Βράζουμε τα μακαρόνια και τα σουρώνουμε.", "Στρώνουμε σε ταψί.")
        assertEquals(listOf(Tool.BOARD, Tool.PAN, Tool.POT, Tool.COLANDER, Tool.BAKING_TRAY), washingUp(steps))
    }

    @Test
    fun `a sheet pan is a tray and a casserole dish is a dish`() {
        assertEquals(listOf(Tool.BAKING_TRAY), washingUp(listOf("Spread on a sheet pan.")))
        assertEquals(listOf(Tool.BAKING_DISH), washingUp(listOf("Butter a casserole dish.")))
        assertEquals(emptyList(), washingUp(listOf("Serve with bread.")))
    }

    @Test
    fun `least washing-up first, unknown last`() {
        val recipes = listOf(
            RecipeSummary("1", "a", null, null, washingUp = 4),
            RecipeSummary("2", "b", null, null, washingUp = 0),
            RecipeSummary("3", "c", null, null, washingUp = 1),
        )
        assertEquals(listOf("3", "1", "2"), recipes.sortedBy(RecipeSort.LEAST_WASHING_UP).map { it.id })
    }
}
