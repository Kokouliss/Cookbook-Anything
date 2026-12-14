package com.cookbookanything.core.domain.cooking

import com.cookbookanything.core.domain.ingredients.parseIngredient

private val number = Regex("""(?<![\p{L}\d.,/])(?:\d+(?:[.,/]\d+)?|[½¼¾⅓⅔])(?:\s*[-–]\s*\d+(?:[.,]\d+)?)?""")
private val degrees = Regex("""^\s*(?:[°º˚]\s*[CFcf]?\b|degrees?\b|βαθμ\p{L}*)""")
private val wordAfter = Regex("""^\s*(\p{L}[\p{L}.]*)""")
private val clauseEnd = Regex("""[,.;:(]|\s(?:until|then|μέχρι|μεχρι|ώσπου|ωσπου)\s""", RegexOption.IGNORE_CASE)
private val whitespace = Regex("""\s+""")

/** How much of a step without numbers is kept: enough to know which step it is. */
private const val MAX_WORDS = 5

/**
 * A step for the cook who knows the dish: its first word and its numbers, "Bake · 180°C · 40 minutes".
 * Each number keeps the word it counts ("2 eggs", "100 g sugar"). A step without numbers keeps its
 * opening words. Nothing is rewritten: every piece is cut from [text] as the cook wrote it.
 */
fun shortStep(text: String): String {
    val step = text.trim()
    val facts = number.findAll(step).map { match ->
        val rest = step.substring(match.range.last + 1)
        degrees.find(rest)?.let { return@map match.value + it.value.trim().let { unit -> if (unit.first().isLetter()) " $unit" else unit } }
        // The ingredient reader knows which words are units, so "100 g sugar" keeps its sugar.
        val parsed = parseIngredient(step.substring(match.range.first))
        val counted = wordAfter.find(if (parsed.unitText != null) step.substring(match.range.first + parsed.measureEnd) else rest)?.groupValues?.get(1)
        listOfNotNull(match.value, parsed.unitText, counted?.trimEnd('.')).joinToString(" ")
    }.toList()
    if (facts.isEmpty()) {
        val clause = step.substring(0, clauseEnd.find(step)?.range?.first ?: step.length).trim()
        val words = clause.split(whitespace)
        val kept = words.take(MAX_WORDS).joinToString(" ")
        return if (kept.length < step.trimEnd('.').length) "$kept…" else kept
    }
    val verb = step.split(whitespace).first().trimEnd(',', '.', ':')
    return (listOfNotNull(verb.takeIf { it.first().isLetter() }) + facts).joinToString(" · ")
}
