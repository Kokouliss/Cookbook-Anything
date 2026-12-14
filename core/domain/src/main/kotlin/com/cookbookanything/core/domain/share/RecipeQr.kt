package com.cookbookanything.core.domain.share

import com.cookbookanything.core.domain.model.Recipe
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel
import com.google.zxing.qrcode.encoder.Encoder
import java.io.ByteArrayOutputStream
import java.util.zip.Deflater
import java.util.zip.Inflater
import kotlinx.serialization.json.Json

/**
 * The whole recipe (words only, no photos) inside the square code printed on its page, so a sheet of
 * paper can be scanned back into the app years later, with no link that could die in between.
 *
 * The text is the shared-recipe JSON, deflated, then written in base 45: the 45 characters a QR code
 * stores most cheaply, the same packing the EU vaccination certificates used.
 */
object RecipeQr {
    // The format's own version: a later one gets a new prefix, and this reader ignores it.
    private const val PREFIX = "CBA1:"
    private const val ALPHABET = "0123456789ABCDEFGHIJKLMNOPQRSTUVWXYZ $%*+-./:"

    // shortcut: one code only, a recipe too long for a code of this density is printed without one;
    // split it over two codes if long recipes turn out to matter
    private const val MAX_VERSION = 32

    // A code from outside the app is unpacked up to this size and no further.
    private const val MAX_JSON_BYTES = 64 * 1024

    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = false
        explicitNulls = false
    }

    fun payload(recipe: Recipe): String {
        val shared = recipe.toShared().let { it.copy(photos = emptyList(), steps = it.steps.map { step -> step.copy(photos = emptyList()) }) }
        val text = json.encodeToString(SharedRecipe.serializer(), shared).toByteArray()
        val deflater = Deflater(Deflater.BEST_COMPRESSION, true)
        deflater.setInput(text)
        deflater.finish()
        val packed = ByteArrayOutputStream()
        val buffer = ByteArray(1024)
        while (!deflater.finished()) packed.write(buffer, 0, deflater.deflate(buffer))
        deflater.end()
        return PREFIX + base45(packed.toByteArray())
    }

    /** The recipe in a scanned code, or null when the code is not one of ours. */
    fun read(text: String): SharedRecipe? = runCatching {
        if (!text.startsWith(PREFIX)) return null
        val inflater = Inflater(true)
        inflater.setInput(fromBase45(text.removePrefix(PREFIX)))
        val unpacked = ByteArrayOutputStream()
        val buffer = ByteArray(1024)
        while (!inflater.finished() && unpacked.size() <= MAX_JSON_BYTES) {
            val read = inflater.inflate(buffer)
            if (read == 0 && (inflater.needsInput() || inflater.needsDictionary())) break
            unpacked.write(buffer, 0, read)
        }
        val whole = inflater.finished()
        inflater.end()
        if (!whole) return null
        json.decodeFromString(SharedRecipe.serializer(), unpacked.toString(Charsets.UTF_8.name()))
            .takeIf { it.formatVersion in 1..RecipeShareCodec.FORMAT_VERSION && it.title.isNotBlank() }
    }.getOrNull()

    /** The code as rows of dark and light squares, without a margin; null when the recipe does not fit one code. */
    fun modules(recipe: Recipe): Array<BooleanArray>? = runCatching {
        val code = Encoder.encode(payload(recipe), ErrorCorrectionLevel.L)
        if (code.version.versionNumber > MAX_VERSION) return null
        val matrix = code.matrix
        Array(matrix.height) { y -> BooleanArray(matrix.width) { x -> matrix.get(x, y).toInt() == 1 } }
    }.getOrNull()

    // Two bytes become three characters, a last odd byte becomes two (RFC 9285).
    private fun base45(bytes: ByteArray): String = buildString {
        var i = 0
        while (i < bytes.size) {
            val pair = i + 1 < bytes.size
            var value = if (pair) (bytes[i].toInt() and 0xFF) * 256 + (bytes[i + 1].toInt() and 0xFF) else bytes[i].toInt() and 0xFF
            repeat(if (pair) 3 else 2) {
                append(ALPHABET[value % 45])
                value /= 45
            }
            i += 2
        }
    }

    private fun fromBase45(text: String): ByteArray {
        val out = ByteArrayOutputStream()
        text.chunked(3).forEach { chunk ->
            require(chunk.length >= 2)
            var value = 0
            chunk.reversed().forEach { char ->
                val digit = ALPHABET.indexOf(char)
                require(digit >= 0)
                value = value * 45 + digit
            }
            if (chunk.length == 3) {
                require(value <= 0xFFFF)
                out.write(value shr 8)
            } else {
                require(value <= 0xFF)
            }
            out.write(value and 0xFF)
        }
        return out.toByteArray()
    }
}
