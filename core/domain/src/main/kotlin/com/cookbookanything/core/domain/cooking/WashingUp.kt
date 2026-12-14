package com.cookbookanything.core.domain.cooking

import com.cookbookanything.core.domain.search.searchKey

/** Something to wash afterwards. The order here is the order the words are looked for, see [washingUp]. */
enum class Tool(internal val words: Regex) {
    // Named dishes first, so "casserole dish" is not also a pot and "sheet pan" not also a frying pan.
    BAKING_DISH(Regex("""baking dish|oven dish|casserole dish|ovenproof dish|gratin dish|pyrex|ramekin|πυρεξ|πυριμαχ""")),
    BAKING_TRAY(Regex("""baking sheet|baking tray|sheet pan|roasting (?:tin|pan|tray)|\btrays?\b|ταψι|λαμαρινα""")),
    CAKE_TIN(Regex("""(?:cake|loaf|muffin|tart|pie) (?:tin|pan|dish)|springform|bundt|φορμα|φορμακ|ταρτιερα""")),
    POT(Regex("""saucepan|\bpots?\b|casserole|dutch oven|\bboil|simmer|κατσαρολ|χυτρα|γαστρα|βραζ|βρασ|σιγοβρα""")),
    PAN(Regex("""skillet|\bpans?\b|\bwok\b|\bfry|saute|τηγαν|σοταρ|τσιγαρ|γουοκ""")),
    BOWL(Regex("""bowl|μπολ|λεκαν""")),
    BLENDER(Regex("""blender|food processor|\bblend|blitz|puree|μπλεντερ|μουλτι|πολυκοφτ|πολτοποι|αλεθ""")),
    MIXER(Regex("""mixer|μιξερ""")),
    WHISK(Regex("""whisk|αυγοδαρτ|συρμα""")),
    GRATER(Regex("""\bgrate|\bzest|τριφτ|τριβ|τριψ|ξυν""")),
    COLANDER(Regex("""colander|sieve|\bsift|\bstrain|\bdrain|σουρων|σουρωτ|στραγγ|κοσκιν""")),
    BOARD(Regex("""\bchop|\bslice|\bdice|\bmince|\bcut\b|cutting board|κοβ|κοψ|ψιλοκο|τεμαχ""")),
    ROLLING_PIN(Regex("""rolling pin|roll (?:it |the \p{L}+ )?out|πλαστη|πλαστρ""")),
}

/**
 * What cooking the recipe will leave in the sink, read off its [steps]: a tool that is named ("in a
 * large bowl") or implied by what is done ("grate the cheese", "τσιγαρίζουμε"). Each kind counts once,
 * in the order the steps reach for it. A guess from the words, so a recipe that never says where the
 * onions are fried owes one pan less than the real sink.
 */
fun washingUp(steps: List<String>): List<Tool> {
    var text = steps.joinToString("\n").searchKey()
    return Tool.entries.mapNotNull { tool ->
        val first = tool.words.find(text)?.range?.first ?: return@mapNotNull null
        // Used up, so a later, looser tool does not claim the same words.
        text = tool.words.replace(text) { " ".repeat(it.value.length) }
        tool to first
    }.sortedBy { it.second }.map { it.first }
}
