package com.cookbookanything.app.feature.calendar

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.cookbookanything.core.domain.cooking.MealStep
import com.cookbookanything.core.domain.cooking.mealPlan
import com.cookbookanything.core.domain.model.asMade
import com.cookbookanything.core.domain.repository.RecipeRepository
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** The dishes of one sitting as a single list of steps, counted back from when the meal is served. */
@HiltViewModel(assistedFactory = MealViewModel.Factory::class)
class MealViewModel @AssistedInject constructor(
    @Assisted recipeIds: List<String>,
    private val recipeRepository: RecipeRepository,
) : ViewModel() {

    // Null until the recipes are read. Ticks are the recipes' own, so the list follows them live.
    val steps: StateFlow<List<MealStep>?> =
        combine(recipeIds.map(recipeRepository::observeRecipe)) { recipes -> mealPlan(recipes.filterNotNull().map { it.asMade() }) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    fun setStepDone(stepId: String, done: Boolean) {
        viewModelScope.launch { recipeRepository.setStepDone(stepId, done) }
    }

    @AssistedFactory
    interface Factory {
        fun create(recipeIds: List<String>): MealViewModel
    }
}
