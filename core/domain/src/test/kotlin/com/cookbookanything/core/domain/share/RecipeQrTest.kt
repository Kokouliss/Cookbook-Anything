package com.cookbookanything.core.domain.share

import com.cookbookanything.core.domain.model.Ingredient
import com.cookbookanything.core.domain.model.Recipe
import com.cookbookanything.core.domain.model.Step
import com.google.zxing.BinaryBitmap
import com.google.zxing.RGBLuminanceSource
import com.google.zxing.common.HybridBinarizer
import com.google.zxing.qrcode.QRCodeReader
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

class RecipeQrTest {
    private fun recipe(steps: Int) = Recipe(
        id = "r",
        title = "Γεμιστά της γιαγιάς",
        servings = 6,
        cookMinutes = 90,
        source = "https://example.com/gemista",
        photos = listOf("cover.jpg"),
        ingredients = listOf("6 ντομάτες", "4 πιπεριές", "1 φλιτζάνι ρύζι καρολίνα", "2 κρεμμύδια ψιλοκομμένα", "1/2 ματσάκι μαϊντανό", "150 ml ελαιόλαδο", "αλάτι, πιπέρι")
            .mapIndexed { index, text -> Ingredient(id = "i$index", text = text) },
        steps = List(steps) { index ->
            Step(id = "s$index", text = "Βήμα ${index + 1}: αδειάζουμε τις ντομάτες, σοτάρουμε το κρεμμύδι και ψήνουμε στους 180°C για 90 λεπτά.", photos = listOf("p$index.jpg"))
        },
        createdAt = 0,
        updatedAt = 0,
    )

    @Test
    fun `a printed code reads back as the same recipe, without its photos`() {
        val recipe = recipe(steps = 8)
        val modules = assertNotNull(RecipeQr.modules(recipe))

        // Painted the way the page paints it: dark squares on white with a margin, then read by a real QR reader.
        val scale = 4
        val margin = 4
        val side = (modules.size + 2 * margin) * scale
        val pixels = IntArray(side * side) { 0xFFFFFF }
        modules.forEachIndexed { y, row ->
            row.forEachIndexed { x, dark ->
                if (dark) {
                    for (dy in 0 until scale) for (dx in 0 until scale) {
                        pixels[((y + margin) * scale + dy) * side + (x + margin) * scale + dx] = 0
                    }
                }
            }
        }
        val scanned = QRCodeReader().decode(BinaryBitmap(HybridBinarizer(RGBLuminanceSource(side, side, pixels)))).text

        val read = assertNotNull(RecipeQr.read(scanned))
        val sent = recipe.toShared()
        assertEquals(sent.copy(photos = emptyList(), steps = sent.steps.map { it.copy(photos = emptyList()) }), read)
    }

    @Test
    fun `a recipe too long for one code gets none`() {
        // Every step differs, so the text does not squeeze down to nothing.
        val long = recipe(steps = 8).let { it.copy(steps = List(300) { index -> Step(id = "s$index", text = "Βήμα $index: ${index * 7919} γραμμάρια από το υλικό ${index * 104729}.") }) }
        assertNull(RecipeQr.modules(long))
    }

    @Test
    fun `any other code is not a recipe`() {
        assertNull(RecipeQr.read("https://example.com"))
        assertNull(RecipeQr.read("CBA1:NOT BASE 45!"))
        assertNull(RecipeQr.read("CBA1:"))
    }
}
