package ly.mahd.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** The app speaks to Muslim families: no foreign or unfitting expressions (the owner's request, 2026-12-24). */
class WordingTest {

    /** What must not come back, and what to write instead. */
    private val replaced = mapOf(
        "باي" to "مع السلامة",
        "بيك بو" to "لعبة الاختباء",
        "برافو" to "ما شاء الله",
        "مبروك" to "مبارك",
        "رمضان كريم" to "رمضان مبارك",
        "أغاني" to "أناشيد",
        "أغنية" to "أنشودة",
        "الأغنيات" to "الأناشيد",
        "غنّي" to "أنشدي",
        "غنِّ" to "أنشد",
        "الغناء" to "الإنشاد",
        "موسيقى" to "الأناشيد",
        "الرقص" to "القفز",
        "خشخاش" to "بذرة تين",
        "عيد ميلاد" to "عمر الطفل",
        // عيد is for the two Eids only.
        "عيد العمال" to "يوم العمال",
        "عيد الاستقلال" to "يوم الاستقلال",
        "عيد الأم" to "",
        "كريسماس" to "",
        "بابا نويل" to "",
        "حظ سعيد" to "بالتوفيق",
        "لحسن الحظ" to "الحمد لله",
        "الطبيعة الأم" to "",
    )

    @Test
    fun noUnfittingWordsInTheContentOrTheStrings() {
        val files = File("src/main/assets/content").listFiles().orEmpty().toList() +
            listOf("strings.xml", "strings_father.xml").map { File("src/main/res/values/$it") }
        assertTrue(files.size > 5)
        // Whole words only, with the prefixes Arabic joins to a word.
        val found = files.flatMap { file ->
            val text = file.readText()
            replaced.keys.filter { Regex("(?<![\\p{L}\\p{M}])[وفبكل]?${Regex.escape(it)}(?![\\p{L}\\p{M}])").containsMatchIn(text) }
                .map { "${file.name}: \"$it\" → \"${replaced[it]}\"" }
        }
        assertEquals(emptyList<String>(), found)
    }
}
