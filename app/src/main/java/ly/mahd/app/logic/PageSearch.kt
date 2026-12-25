package ly.mahd.app.logic

/** What kind of page a search result opens: it chooses the mark beside it. */
enum class PageKind { EMERGENCY, WEEK, VACCINE, SKILL, GROWTH, FOOD, MOTHER, PAGE }

/** Something that can be found: a [title], the sentences under it, and the [route] that opens it. */
class SearchEntry(val title: String, val lines: List<String>, val route: String, val kind: PageKind, /** Of the same rank, the smaller comes first. */ val order: Int = 0)

/** An [entry] that was found, and the sentence that has the words, with where they stand in it ([marks]). */
class SearchHit(val entry: SearchEntry, val sentence: String?, val marks: List<IntRange>)

/**
 * Finds words in the notebook, offline. Arabic is written many ways, so words are compared without vowel marks and with
 * one shape for أ إ آ, for ى ي and for ة ه, and "الحرارة", "بالحرارة" and "حرارته" are all the word حرارة. Words that
 * mean the same are found by one another ([SAME]).
 */
object PageSearch {
    private const val LIMIT = 14

    /** At most this many results of one kind (the weeks and exercises repeat the same words). */
    private val MOST = mapOf(PageKind.WEEK to 3, PageKind.VACCINE to 3, PageKind.SKILL to 3, PageKind.FOOD to 6)

    /** Words for the same thing: written Arabic, and what is said in Libya. */
    private val SAME = listOf(
        listOf("حرارة", "حمى", "سخونة", "سخانة"),
        listOf("سعال", "كحة"),
        listOf("قيء", "ترجيع", "استفراغ", "تقيؤ"),
        listOf("تطعيم", "لقاح", "تلقيح"),
        listOf("نزيف", "نزف"),
        listOf("بطيخ", "دلاع"),
        listOf("قيصرية", "عملية"),
        listOf("قطة", "قطوس"),
        listOf("طوارئ", "خطر"),
    ).map { group -> group.map(::plain) }

    private val WORD = Regex("[\\p{L}\\p{M}\\p{Nd}ـ]+")
    private val SENTENCE = Regex("(?<=[.؛؟!])\\s+")

    /** The endings a word may have and still be the same word: حرارته, أسنانها, تمرات. */
    private val ENDINGS = setOf("", "ه", "ها", "ته", "تها", "تك", "ك", "كم", "هم", "نا", "ا", "ات", "ي")
    private val JOINED = listOf("وبال", "وال", "فال", "بال", "كال", "ولل", "لل", "ال", "و", "ف", "ب", "ل", "ك")

    /** A word without vowel marks, in one spelling. */
    fun plain(word: String): String = buildString {
        for (c in word) {
            when (c) {
                in '\u064B'..'\u065F', '\u0670', 'ـ', 'ء' -> {}
                'أ', 'إ', 'آ', 'ٱ' -> append('ا')
                'ى', 'ئ' -> append('ي')
                'ؤ' -> append('و')
                'ة' -> append('ه')
                else -> append(c)
            }
        }
    }

    /** The word as it stands, and without the letters that may be joined to its front. */
    private fun forms(plain: String): List<String> =
        listOf(plain) + JOINED.filter { plain.startsWith(it) && plain.length - it.length >= 2 }.map { plain.removePrefix(it) }

    /** What is looked for: each word asked for, with the words that mean the same. */
    private class Wanted(word: String) {
        private val asked = plain(word).let { if (it.startsWith("ال") && it.length > 4) it.removePrefix("ال") else it }
        private val stems: List<String> = (listOf(asked) + SAME.filter { group -> group.any { it == asked } }.flatten())
            .distinct()
            // حرارة and حرارته: the ending changes, the word is the same.
            .map { if (it.length >= 4 && it.endsWith('ه')) it.dropLast(1) else it }

        /** A short word is too often the beginning of another one (تمر, تمرين). */
        val short = asked.length <= 3

        /** 2 = this very word, 1 = the beginning of a longer one, 0 = not it. */
        fun match(word: String): Int = forms(plain(word)).maxOf { form ->
            stems.maxOf { stem ->
                when {
                    !form.startsWith(stem) -> 0
                    form.removePrefix(stem) in ENDINGS -> 2
                    else -> 1
                }
            }
        }
    }

    /** Where each word of [text] stands that matches one of [wanted], and how well each one was matched (0..2). */
    private fun look(text: String, wanted: List<Wanted>): Pair<List<IntRange>, IntArray> {
        val best = IntArray(wanted.size)
        val marks = WORD.findAll(text).filter { m ->
            val found = wanted.map { it.match(m.value) }
            found.forEachIndexed { i, how -> best[i] = maxOf(best[i], how) }
            found.any { it > 0 }
        }.map { it.range }.toList()
        return marks to best
    }

    private class Ranked(val hit: SearchHit, val rank: Int, val exact: Boolean)

    /** The pages that have all the words of [query], the best first. */
    fun find(entries: List<SearchEntry>, query: String): List<SearchHit> {
        val wanted = WORD.findAll(query).map { it.value }.filter { plain(it).length >= 2 }.map(::Wanted).toList()
        if (wanted.isEmpty()) return emptyList()
        val found = entries.mapNotNull { rank(it, wanted) }
        // With a short word, longer words that only begin like it are left out once the word itself was found.
        val kept = if (wanted.any { it.short } && found.any { it.exact }) found.filter { it.exact } else found
        val counts = HashMap<PageKind, Int>()
        return kept
            .sortedWith(compareByDescending<Ranked> { it.rank }.thenBy { it.hit.entry.order })
            .filter { r -> counts.merge(r.hit.entry.kind, 1, Int::plus)!! <= (MOST[r.hit.entry.kind] ?: LIMIT) }
            .take(LIMIT)
            .map { it.hit }
    }

    private fun rank(entry: SearchEntry, wanted: List<Wanted>): Ranked? {
        val title = look(entry.title, wanted).second
        val sentences = entry.lines.flatMap { it.split(SENTENCE) }.filter { it.isNotBlank() }
            .map { Triple(it.trim(), look(it.trim(), wanted).first, look(it, wanted).second) }
        val everywhere = wanted.indices.map { i -> maxOf(title[i], sentences.maxOfOrNull { it.third[i] } ?: 0) }
        if (everywhere.any { it == 0 }) return null
        val sentence = sentences.filter { it.second.isNotEmpty() }.maxByOrNull { it.third.sum() }
        val rank = title.sum() * 30 + (sentence?.third?.sum() ?: 0) * 10 + if (entry.kind == PageKind.EMERGENCY) 25 else 0
        return Ranked(SearchHit(entry, sentence?.first ?: sentences.firstOrNull()?.first, sentence?.second.orEmpty()), rank, everywhere.all { it == 2 })
    }
}
