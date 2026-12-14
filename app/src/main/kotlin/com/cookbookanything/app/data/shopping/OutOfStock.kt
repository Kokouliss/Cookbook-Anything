package com.cookbookanything.app.data.shopping

import android.content.Context
import androidx.core.content.edit
import com.cookbookanything.core.domain.ingredients.parseIngredient
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * What the kitchen has run out of: the product's name as the cook saw it, by product key. Only what
 * is missing is written down, never what is there, so there is no pantry to keep up to date.
 */
// shortcut: kept in preferences like the aisles, so a backup file does not carry it; move it into the database if cooks miss it after a restore
@Singleton
class OutOfStock @Inject constructor(@ApplicationContext context: Context) {
    private val preferences = context.getSharedPreferences("out_of_stock", Context.MODE_PRIVATE)
    private val state = MutableStateFlow(load())
    val items: StateFlow<Map<String, String>> = state.asStateFlow()

    /** [ingredientLine] is a whole line such as "2 eggs"; the amount is dropped. */
    fun setOut(ingredientLine: String, out: Boolean) {
        val parsed = parseIngredient(ingredientLine)
        val key = parsed.productKey.ifEmpty { return }
        preferences.edit { if (out) putString(key, parsed.product) else remove(key) }
        state.value = load()
    }

    /** The product is in the house again. */
    fun restock(productKey: String) {
        preferences.edit { remove(productKey) }
        state.value = load()
    }

    private fun load(): Map<String, String> = preferences.all.mapNotNull { (key, value) -> (value as? String)?.let { key to it } }.toMap()
}
