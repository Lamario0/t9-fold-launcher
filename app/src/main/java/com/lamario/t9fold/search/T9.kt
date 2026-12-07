package com.lamario.t9fold.search

import java.text.Normalizer

enum class SearchMode(val label: String) {
    /** Tap a key repeatedly to cycle J, K, L, then "any of JKL"; matches the start of the name. */
    MULTI_TAP("Multi-tap"),

    /** Classic predictive T9: one tap per letter, matches the start of any word in the name. */
    T9_WORDS("T9 words"),
}

object T9 {
    val KEY_LETTERS: Map<Char, String> = mapOf(
        '2' to "abc", '3' to "def", '4' to "ghi", '5' to "jkl",
        '6' to "mno", '7' to "pqrs", '8' to "tuv", '9' to "wxyz",
    )

    private val LETTER_TO_DIGIT: Map<Char, Char> = buildMap {
        for ((digit, letters) in KEY_LETTERS) for (c in letters) put(c, digit)
    }
    private val COMBINING_MARKS = Regex("\\p{Mn}+")
    private val NON_ALPHANUMERIC = Regex("[^\\p{L}\\p{N}]+")
    private val CAMEL_HUMP = Regex("(?<=\\p{Ll})(?=\\p{Lu})")

    /** "YouTube Music" -> [you, tube, music]; accents are dropped so "Café" matches 2-2-3-3. */
    fun words(label: String): List<String> {
        val plain = COMBINING_MARKS.replace(Normalizer.normalize(label, Normalizer.Form.NFD), "")
        return plain.split(NON_ALPHANUMERIC)
            .flatMap { it.split(CAMEL_HUMP) }
            .map { it.lowercase() }
            .filter { it.isNotEmpty() }
    }

    /** Maps letters to their key digit; digits stay themselves, anything else maps to '1'. */
    fun digitsOf(text: String): String = buildString {
        for (c in text) append(digitOf(c))
    }

    fun digitOf(c: Char): Char = LETTER_TO_DIGIT[c] ?: if (c in '0'..'9') c else '1'
}

/**
 * One position in the query: which key, and how many times it was tapped. A [literal] is a letter
 * typed on a QWERTY keyboard, which matches only itself.
 */
data class KeySlot(val key: Char, val taps: Int = 1, val literal: Char? = null) {
    val letters: String get() = T9.KEY_LETTERS[key].orEmpty()

    /** Index into [letters]; `letters.length` means "any letter on this key". */
    private val choice: Int get() = if (letters.isEmpty()) 0 else (taps - 1) % (letters.length + 1)

    val isWildcard: Boolean get() = literal == null && (letters.isEmpty() || choice == letters.length)

    /** Multi-tap matching: the letter the taps landed on (or any letter on the key, for the wildcard). */
    fun matches(c: Char): Boolean = when {
        literal != null -> c == literal
        isWildcard -> c in letters
        else -> c == letters[choice]
    }

    /** T9-words matching: any letter on the key, or exactly the typed letter. */
    fun matchesKey(c: Char): Boolean = if (literal != null) c == literal else T9.digitOf(c) == key

    /** What the LCD shows for this slot: "K", or "JKL" for the wildcard. */
    val label: String get() = when {
        literal != null -> literal.uppercase()
        isWildcard -> letters.uppercase()
        else -> letters[choice].uppercase()
    }

    companion object {
        fun typed(letter: Char) = KeySlot(T9.digitOf(letter.lowercaseChar()), literal = letter.lowercaseChar())
    }
}

data class SearchInput(
    val slots: List<KeySlot> = emptyList(),
    val lastPressAt: Long = 0L,
    /** True while another tap of the same key would still cycle the last slot. */
    val composing: Boolean = false,
) {
    val isEmpty: Boolean get() = slots.isEmpty()
    val digits: String get() = slots.joinToString("") { it.key.toString() }

    fun press(key: Char, now: Long, multiTap: Boolean, timeoutMs: Long = MULTI_TAP_TIMEOUT_MS): SearchInput {
        val last = slots.lastOrNull()
        val cycles = multiTap && composing && last != null && last.key == key && now - lastPressAt <= timeoutMs
        return if (cycles) {
            copy(slots = slots.dropLast(1) + last!!.copy(taps = last.taps + 1), lastPressAt = now)
        } else {
            copy(slots = slots + KeySlot(key), lastPressAt = now, composing = multiTap)
        }
    }

    /** A letter from a QWERTY keyboard: no cycling, it's simply the next letter. */
    fun type(letter: Char): SearchInput = copy(slots = slots + KeySlot.typed(letter), composing = false)

    fun commit(): SearchInput = copy(composing = false)

    fun backspace(): SearchInput = copy(slots = slots.dropLast(1), composing = false)

    companion object {
        const val MULTI_TAP_TIMEOUT_MS = 1000L
    }
}

class SearchIndex<T>(items: List<T>, label: (T) -> String) {
    private class Entry<T>(val item: T, val sortKey: String, val words: List<String>) {
        val compact = words.joinToString("")
    }

    private val entries = items.map { item ->
        val name = label(item)
        Entry(item, name.lowercase(), T9.words(name))
    }

    fun search(input: SearchInput, mode: SearchMode): List<T> = when (mode) {
        SearchMode.MULTI_TAP -> multiTap(input.slots)
        SearchMode.T9_WORDS -> t9Words(input.slots)
    }

    /** Names whose first letters match the tapped letters, in the order the items were given. */
    fun multiTap(slots: List<KeySlot>): List<T> {
        if (slots.isEmpty()) return emptyList()
        return entries.filter { e ->
            e.compact.length >= slots.size && slots.indices.all { slots[it].matches(e.compact[it]) }
        }.map { it.item }
    }

    /** Names where the whole name, or any word in it, starts with the key sequence. */
    fun t9Words(digits: String): List<T> = t9Words(digits.map { KeySlot(it) })

    fun t9Words(slots: List<KeySlot>): List<T> {
        if (slots.isEmpty()) return emptyList()
        fun startsWith(text: String) = text.length >= slots.size && slots.indices.all { slots[it].matchesKey(text[it]) }
        return entries.mapNotNull { e ->
            val rank = when {
                startsWith(e.compact) -> 0
                e.words.any(::startsWith) -> 1
                else -> return@mapNotNull null
            }
            rank to e
        }.sortedWith(compareBy({ it.first }, { it.second.sortKey })).map { it.second.item }
    }
}

/**
 * Old-phone text entry, used to name folders: tap a key repeatedly to cycle its letters, then
 * pause or press another key to move on. The first letter of each word is capitalised.
 */
data class MultiTapText(
    val text: String = "",
    val lastKey: Char? = null,
    val lastPressAt: Long = 0L,
    val composing: Boolean = false,
) {
    fun press(key: Char, now: Long, timeoutMs: Long = SearchInput.MULTI_TAP_TIMEOUT_MS): MultiTapText {
        val chars = KEY_CHARS[key] ?: return this
        val cycles = composing && key == lastKey && now - lastPressAt <= timeoutMs && text.isNotEmpty()
        if (cycles) {
            val before = text.dropLast(1)
            val next = chars[(chars.indexOf(text.last().lowercaseChar()) + 1) % chars.length]
            return copy(text = before + cased(before, next), lastPressAt = now)
        }
        if (text.length >= MAX_LENGTH) return this
        return copy(text = text + cased(text, chars[0]), lastKey = key, lastPressAt = now, composing = true)
    }

    /** A character from a QWERTY keyboard, added as-is (still capitalised at the start of a word). */
    fun type(c: Char): MultiTapText =
        if (text.length >= MAX_LENGTH) this else copy(text = text + cased(text, c.lowercaseChar()), composing = false)

    fun commit(): MultiTapText = copy(composing = false)

    fun backspace(): MultiTapText = copy(text = text.dropLast(1), composing = false)

    private fun cased(before: String, c: Char) = if (before.isEmpty() || before.last() == ' ') c.uppercaseChar() else c

    companion object {
        const val MAX_LENGTH = 20
        private val KEY_CHARS: Map<Char, String> =
            T9.KEY_LETTERS.mapValues { (digit, letters) -> letters + digit } + mapOf('1' to ".-'&1", '0' to " 0")
    }
}
