package com.cookbookanything.app.feature.shopping

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.cookbookanything.app.data.shopping.AislePreferences
import com.cookbookanything.app.data.shopping.OutOfStock
import com.cookbookanything.app.data.text.RecipeTranslator
import com.cookbookanything.core.domain.shopping.OneAway
import com.cookbookanything.core.domain.shopping.oneAway
import com.cookbookanything.core.domain.repository.RecipeRepository
import com.cookbookanything.core.domain.repository.ScheduleRepository
import com.cookbookanything.core.domain.shopping.Aisle
import com.cookbookanything.core.domain.shopping.MergedShoppingItem
import com.cookbookanything.core.domain.shopping.merged
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.LocalDate
import java.time.ZoneId
import javax.inject.Inject
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** The shopping list for a shop abroad: being translated, translated (each line with its original), or not possible. */
sealed interface Abroad {
    data object Translating : Abroad
    data class Ready(val lines: List<Pair<String, String>>) : Abroad
    data object Failed : Abroad
}

@HiltViewModel
class ShoppingListViewModel @Inject constructor(
    scheduleRepository: ScheduleRepository,
    private val recipeRepository: RecipeRepository,
    private val aislePreferences: AislePreferences,
    private val outOfStock: OutOfStock,
    private val translator: RecipeTranslator,
) : ViewModel() {

    val languages: List<String> get() = translator.languages

    /** The list in another language, while that screen is open. */
    val abroad = MutableStateFlow<Abroad?>(null)

    fun translate(lines: List<String>, languageTag: String) {
        abroad.value = Abroad.Translating
        viewModelScope.launch {
            val translated = translator.translateLines(lines, languageTag)
            // Closed meanwhile: the answer is not wanted any more.
            if (abroad.value != null) abroad.value = if (translated == null) Abroad.Failed else Abroad.Ready(translated.zip(lines))
        }
    }

    fun closeAbroad() {
        abroad.value = null
    }

    /** What the kitchen ran out of, name by product key: on the list whatever is planned. */
    val out: StateFlow<Map<String, String>> = outOfStock.items

    /** Recipes that lack just one of those things. */
    val oneAway: StateFlow<List<OneAway>> = combine(recipeRepository.observeSummaries(), outOfStock.items) { recipes, out -> recipes.oneAway(out) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    /** Bought, so no longer out. */
    fun restock(productKey: String) = outOfStock.restock(productKey)

    /** Only the next seven days, or everything planned. */
    val thisWeek = MutableStateFlow(false)

    /** Null while loading. Counted from the start of today, so tonight's dinner stays on the list. */
    @OptIn(ExperimentalCoroutinesApi::class)
    val items: StateFlow<List<MergedShoppingItem>?> = combine(
        thisWeek.flatMapLatest { week ->
            val today = LocalDate.now().atStartOfDay(ZoneId.systemDefault())
            scheduleRepository.observeShoppingList(
                from = today.toInstant().toEpochMilli(),
                to = if (week) today.plusDays(7).toInstant().toEpochMilli() else Long.MAX_VALUE,
            )
        },
        aislePreferences.overrides,
    ) { items, overrides -> items.merged { overrides[it] } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    fun setThisWeek(value: Boolean) {
        thisWeek.value = value
    }

    /** Remembered for the product, so it lands in that aisle on every later list. */
    fun moveToAisle(productKey: String, aisle: Aisle) = aislePreferences.set(productKey, aisle)

    // The same tick as on the recipe page: "I have this ingredient", for every recipe that needs it.
    fun setChecked(ingredientIds: List<String>, checked: Boolean) {
        viewModelScope.launch { ingredientIds.forEach { recipeRepository.setIngredientChecked(it, checked) } }
    }
}
