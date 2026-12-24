package ly.mahd.app.ui.screens

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.em
import ly.mahd.app.MahdApp
import ly.mahd.app.R
import ly.mahd.app.content.AdviceItem
import ly.mahd.app.content.AdviceKind
import ly.mahd.app.content.adviceFor
import ly.mahd.app.data.Profile
import ly.mahd.app.logic.AdviceRules
import ly.mahd.app.ui.components.BlankLine
import ly.mahd.app.ui.components.LocalParent
import ly.mahd.app.ui.components.LocalToday
import ly.mahd.app.ui.components.Remark
import ly.mahd.app.ui.components.SectionTitle
import ly.mahd.app.ui.components.Written
import ly.mahd.app.ui.theme.LocalNotebook
import ly.mahd.app.ui.theme.NotebookType

/** Today's item and why it was chosen (an occasion, season or family code; null for a year-round item). */
data class TodaysAdvice(val item: AdviceItem, val reason: String?)

/**
 * Today's verse, hadith or fact for this profile (a different one each day), chosen with the season, the occasion
 * and the whole [family] on the phone in mind; null when none fits.
 */
@Composable
fun rememberTodaysAdvice(app: MahdApp, profile: Profile, family: List<Profile>): TodaysAdvice? {
    val today = LocalToday.current
    val parent = LocalParent.current
    val hijriOffset by app.prefs.hijriOffset.collectAsState() // Ramadan and the Eids move with it
    return remember(profile, family, today, parent, hijriOffset) {
        AdviceRules.forDay(app.content.advice.items, profile, today, parent, family)?.let {
            TodaysAdvice(it, AdviceRules.reason(it, profile, today, family))
        }
    }
}

/** The label of an occasion, season or family situation code (see [AdviceRules.reason]). */
fun adviceReasonLabel(code: String?): Int? = when (code) {
    "ramadan" -> R.string.advice_reason_ramadan
    "ramadan_last_ten" -> R.string.advice_reason_ramadan_last_ten
    "eid_fitr" -> R.string.advice_reason_eid_fitr
    "dhul_hijjah_ten" -> R.string.advice_reason_dhul_hijjah_ten
    "arafah" -> R.string.advice_reason_arafah
    "eid_adha" -> R.string.advice_reason_eid_adha
    "celebration" -> R.string.advice_reason_celebration
    "winter" -> R.string.advice_reason_winter
    "spring" -> R.string.advice_reason_spring
    "summer" -> R.string.advice_reason_summer
    "autumn" -> R.string.advice_reason_autumn
    "siblings" -> R.string.advice_reason_siblings
    "expecting" -> R.string.advice_reason_expecting
    "twins" -> R.string.advice_reason_twins
    "preterm" -> R.string.advice_reason_preterm
    else -> null
}

/**
 * A verse, hadith or science fact with its exact source, then a short word for the mother, written on the page. A fact
 * is medical content, so it carries the draft line until a doctor has reviewed the facts file. The heading says why a
 * seasonal, occasion or family item is shown ("في الصيف", "رمضان مبارك").
 */
@Composable
fun AdviceEntry(advice: TodaysAdvice, factsReviewed: Boolean) {
    val item = advice.item
    val kind = stringResource(
        when (item.kind) {
            AdviceKind.QURAN -> R.string.advice_title_quran
            AdviceKind.HADITH -> R.string.advice_title_hadith
            AdviceKind.FACT -> R.string.advice_title_fact
        },
    )
    val reason = adviceReasonLabel(advice.reason)?.let { stringResource(it) }
    SectionTitle(withSalawat(if (reason != null) "$kind · $reason" else kind))
    Written(item.displayText, style = if (item.kind == AdviceKind.QURAN) NotebookType.verse else NotebookType.body)
    Written(item.source, style = NotebookType.small, color = LocalNotebook.current.ink)
    BlankLine()
    Written(item.adviceFor(LocalParent.current))
    if (item.kind == AdviceKind.FACT && !factsReviewed) Remark(stringResource(R.string.draft_notice))
}

/** The handwriting font has no ﷺ, so that one character is written in the printed one. */
private fun withSalawat(text: String): AnnotatedString = buildAnnotatedString {
    text.forEach { c -> if (c == 'ﷺ') withStyle(SpanStyle(fontFamily = NotebookType.body.fontFamily, fontSize = 0.75.em)) { append(c) } else append(c) }
}
