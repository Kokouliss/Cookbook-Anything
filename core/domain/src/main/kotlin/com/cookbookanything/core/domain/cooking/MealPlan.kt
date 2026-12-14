package com.cookbookanything.core.domain.cooking

import com.cookbookanything.core.domain.ingredients.isHeading
import com.cookbookanything.core.domain.model.Recipe
import com.cookbookanything.core.domain.model.ScheduledRecipe

/** One line of the single list a whole meal is cooked from. */
data class MealStep(
    val recipeId: String,
    val recipeTitle: String,
    val stepId: String,
    val text: String,
    val done: Boolean,
    /** Minutes before serving at which the cook starts this. */
    val startsBefore: Int,
    /** Minutes of the cook's hands. */
    val hands: Int,
    /** Minutes it then looks after itself (oven, pot, fridge); 0 when it needs the cook throughout. */
    val unattended: Int = 0,
    /** Minutes with nothing to do before this line. */
    val freeBefore: Int = 0,
    /** Another dish that wants the oven at a different heat while this one is in it. */
    val ovenClash: String? = null,
)

// A step that names no time is guessed at this many minutes.
private const val UNTIMED_MINUTES = 5

// shortcut: any step timed at this many minutes or more is taken to look after itself, which is wrong
// for "knead for 10 minutes"; add a list of hands-on verbs if plans come out too tight
private const val UNATTENDED_FROM = 10

// Putting a tray in the oven or a pot on the heat.
private const val START_MINUTES = 2

private val heat = Regex("""(\d{2,3})\s*(?:°|º|˚|degrees|βαθμ)""")

/**
 * Every step of [dishes] in one list, counted back from serving so that all of them are ready
 * together. There is one cook: steps that need hands never overlap, and while something bakes or
 * simmers by itself the cook gets on with another dish.
 */
fun mealPlan(dishes: List<Recipe>): List<MealStep> {
    // Planned backwards: time runs from serving towards the start, each dish's steps are taken last
    // first, and the cook always takes the step that can sit closest to serving.
    val waiting = dishes.map { dish -> dish to dish.steps.filterNot { isHeading(it.text) }.toMutableList() }.filter { it.second.isNotEmpty() }
    val dishFree = IntArray(waiting.size)
    var cookFree = 0
    val planned = mutableListOf<MealStep>()
    while (waiting.any { it.second.isNotEmpty() }) {
        var pick = -1
        var pickAt = 0
        waiting.forEachIndexed { index, (_, steps) ->
            val step = steps.lastOrNull() ?: return@forEachIndexed
            val at = maxOf(dishFree[index] + unattended(step.text), cookFree)
            if (pick < 0 || at < pickAt) {
                pick = index
                pickAt = at
            }
        }
        val (dish, steps) = waiting[pick]
        val step = steps.removeAt(steps.lastIndex)
        val hands = hands(step.text)
        cookFree = pickAt + hands
        dishFree[pick] = cookFree
        planned += MealStep(dish.id, dish.title, step.id, step.text, step.done, startsBefore = cookFree, hands = hands, unattended = unattended(step.text))
    }
    val inOrder = planned.sortedByDescending { it.startsBefore }
    return inOrder.mapIndexed { index, step ->
        val previous = inOrder.getOrNull(index - 1)
        step.copy(
            freeBefore = if (previous == null) 0 else previous.startsBefore - previous.hands - step.startsBefore,
            ovenClash = inOrder.firstOrNull { other -> other.recipeId != step.recipeId && clash(step, other) }?.recipeTitle,
        )
    }
}

private fun hands(text: String): Int {
    val timed = timerMinutes(text) ?: return UNTIMED_MINUTES
    return if (timed >= UNATTENDED_FROM) START_MINUTES else timed
}

private fun unattended(text: String): Int = timerMinutes(text)?.takeIf { it >= UNATTENDED_FROM } ?: 0

/** Both in the oven at different heats during the same minutes. */
private fun clash(a: MealStep, b: MealStep): Boolean {
    val heatA = heat.find(a.text)?.groupValues?.get(1) ?: return false
    val heatB = heat.find(b.text)?.groupValues?.get(1) ?: return false
    if (heatA == heatB || a.unattended == 0 || b.unattended == 0) return false
    // In minutes before serving: each is in the oven from the end of its hands until its unattended time is up.
    val aFrom = a.startsBefore - a.hands
    val bFrom = b.startsBefore - b.hands
    return aFrom > bFrom - b.unattended && bFrom > aFrom - a.unattended
}

// Planned this close together without a named meal, two recipes are one sitting.
private const val SAME_MEAL_MILLIS = 45 * 60 * 1000L

/** The planned recipes of one day grouped into sittings: the same meal (lunch, dinner) or times close together. */
fun List<ScheduledRecipe>.meals(): List<List<ScheduledRecipe>> {
    val meals = mutableListOf<MutableList<ScheduledRecipe>>()
    sortedBy { it.scheduledAt }.forEach { entry ->
        val last = meals.lastOrNull()?.last()
        val together = last != null &&
            (if (entry.slot != null || last.slot != null) entry.slot == last.slot else entry.scheduledAt - last.scheduledAt <= SAME_MEAL_MILLIS)
        if (together) meals.last() += entry else meals += mutableListOf(entry)
    }
    return meals
}
