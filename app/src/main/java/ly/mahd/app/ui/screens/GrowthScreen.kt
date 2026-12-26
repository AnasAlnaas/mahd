package ly.mahd.app.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.Crossfade
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import java.time.LocalDate
import kotlin.math.ceil
import kotlin.math.roundToInt
import kotlinx.coroutines.launch
import ly.mahd.app.MahdApp
import ly.mahd.app.R
import ly.mahd.app.content.GrowthIndicator
import ly.mahd.app.data.GrowthEntry
import ly.mahd.app.data.Profile
import ly.mahd.app.logic.ChildAge
import ly.mahd.app.logic.GrowthMath
import ly.mahd.app.logic.MoonSky
import ly.mahd.app.ui.components.BlankLine
import ly.mahd.app.ui.components.ConfirmSlip
import ly.mahd.app.ui.components.DateEntry
import ly.mahd.app.ui.components.LocalToday
import ly.mahd.app.ui.components.MarginEntry
import ly.mahd.app.ui.components.NotebookList
import ly.mahd.app.ui.components.PaperSlip
import ly.mahd.app.ui.components.PenButton
import ly.mahd.app.ui.components.PenChoice
import ly.mahd.app.ui.components.PenField
import ly.mahd.app.ui.components.PenIconButton
import ly.mahd.app.ui.components.RollingText
import ly.mahd.app.ui.components.SectionTitle
import ly.mahd.app.ui.components.SmallMoon
import ly.mahd.app.ui.components.WideButton
import ly.mahd.app.ui.components.Written
import ly.mahd.app.ui.components.fadeAndResize
import ly.mahd.app.ui.components.grown
import ly.mahd.app.ui.components.lineHeight
import ly.mahd.app.ui.components.wholeLines
import ly.mahd.app.ui.components.writingSpace
import ly.mahd.app.ui.theme.AppMotion
import ly.mahd.app.ui.theme.LocalNotebook
import ly.mahd.app.ui.theme.LocalStatusColors
import ly.mahd.app.ui.theme.NotebookType
import ly.mahd.app.util.Format

/** Weight, length and head size on WHO charts, with a plain-language reading. */
@Composable
fun GrowthScreen(app: MahdApp, profile: Profile) {
    val today = LocalToday.current
    val birth = profile.birthDate ?: return
    val sex = profile.sex
    val loaded by remember(profile.id) { app.repository.growth(profile.id) }.collectAsState(initial = null)
    var indicatorCode by rememberSaveable { mutableStateOf(GrowthIndicator.WEIGHT.code) }
    val indicator = GrowthIndicator.entries.first { it.code == indicatorCode }
    var adding by rememberSaveable { mutableStateOf(false) }
    var deleting by remember { mutableStateOf<GrowthEntry?>(null) }
    val scope = rememberCoroutineScope()

    val ageNow = ChildAge.referenceMonths(birth, profile.weeksAtBirth, today)
    // Show at least the first year; then round up to the next half-year, max 5 years.
    val allMax = (ceil((ageNow + 2) / 6) * 6).toInt().coerceIn(12, 60)
    // "Recent months" zooms in on the last ~6 months so small changes are easier to see.
    var recentOnly by rememberSaveable { mutableStateOf(false) }
    // Null until the database answers, so "no measurements yet" does not flash before the real list.
    val entries = loaded ?: return
    val canZoom = allMax > 12
    val zoomed = recentOnly && canZoom
    val minMonth = if (zoomed) (ageNow - 5).toInt().coerceAtLeast(0) else 0
    val maxMonth = if (zoomed) maxOf(minMonth + 6, ceil(ageNow + 1).toInt()).coerceAtMost(60).coerceAtLeast(minMonth + 1) else allMax

    fun valueOf(e: GrowthEntry, of: GrowthIndicator = indicator): Double? = when (of) {
        GrowthIndicator.WEIGHT -> e.weightKg
        GrowthIndicator.LENGTH -> e.lengthCm
        GrowthIndicator.HEAD -> e.headCm
    }

    // WHO standards describe term babies, so measurements taken before a premature baby's original
    // due date (negative corrected age) are listed but not drawn or classified.
    fun beforeTerm(e: GrowthEntry) = ChildAge.isBeforeCorrectedTerm(birth, profile.weeksAtBirth, e.date)

    fun pointsOf(of: GrowthIndicator) = entries.mapNotNull { e ->
        if (beforeTerm(e)) null
        else valueOf(e, of)?.let { ChildAge.referenceMonths(birth, profile.weeksAtBirth, e.date) to it }
    }

    /** The latest value of [of], how it reads on the WHO chart, and how it moved since the measurement before. */
    @Composable
    fun LatestReading(of: GrowthIndicator) {
        val childSex = sex ?: return
        val latest = entries.lastOrNull { valueOf(it, of) != null } ?: return
        val value = valueOf(latest, of) ?: return
        val months = ChildAge.referenceMonths(birth, profile.weeksAtBirth, latest.date)
        val latestBeforeTerm = beforeTerm(latest)
        val lms = if (latestBeforeTerm) null else app.content.growth.lms(of, childSex.whoCode, months)
        val book = LocalNotebook.current
        Column {
            // A new measurement rolls the number to its value.
            RollingText(
                "${Format.decimal(value, 2)} ${stringResource(indicatorUnit(of))}",
                Modifier.height(lineHeight(2)).writingSpace().semantics { heading() },
                color = book.ink,
                style = NotebookType.heading.grown(),
            )
            if (lms != null) {
                val (text, color) = bandTextAndColor(GrowthMath.band(lms.zScore(value)))
                Written(text, style = NotebookType.hand, color = color)
            }
            Written(stringResource(R.string.latest_measurement_on, Format.date(latest.date)), style = NotebookType.small)
            if (latestBeforeTerm) {
                Written(stringResource(R.string.growth_preterm_note))
            } else if (lms != null) {
                val z = lms.zScore(value)
                val pct = GrowthMath.percentile(z).roundToInt().coerceIn(1, 99)
                val notes = buildList {
                    add(stringResource(R.string.percentile_plain, pct.toString()))
                    // Compare with the measurement before this one (same indicator, both on the WHO charts).
                    val usable = entries.filter { valueOf(it, of) != null && !beforeTerm(it) }
                    val before = usable.getOrNull(usable.size - 2)
                    val beforeValue = before?.let { valueOf(it, of) }
                    if (before != null && beforeValue != null && usable.last() == latest) {
                        val beforeLms = app.content.growth.lms(of, childSex.whoCode, ChildAge.referenceMonths(birth, profile.weeksAtBirth, before.date))
                        if (beforeLms != null) {
                            add(
                                stringResource(
                                    when (GrowthMath.trend(beforeLms.zScore(beforeValue), z)) {
                                        GrowthMath.Trend.UP -> R.string.trend_up
                                        GrowthMath.Trend.STEADY -> R.string.trend_steady
                                        GrowthMath.Trend.DOWN -> R.string.trend_down
                                    },
                                ),
                            )
                        }
                    }
                    if (GrowthMath.band(z) != GrowthMath.Band.NORMAL) add(stringResource(R.string.growth_see_doctor))
                }
                notes.forEach { Written(it) }
            } else {
                Written(stringResource(R.string.growth_out_of_range))
            }
        }
    }

    val teal = LocalNotebook.current.teal
    NotebookList {
        item(key = "indicator") {
            PenChoice(
                options = GrowthIndicator.entries.map { stringResource(indicatorLabel(it)) },
                selected = GrowthIndicator.entries.indexOf(indicator),
                onSelect = { indicatorCode = GrowthIndicator.entries[it].code },
                pencil = teal,
            )
        }
        if (sex != null && entries.any { valueOf(it) != null }) {
            item(key = "latest") {
                // Weight, length and head each have their own reading; a new one fades in when another is chosen.
                AnimatedContent(indicator, Modifier.animateItem(), transitionSpec = { fadeAndResize() }, label = "latest") { LatestReading(it) }
            }
        }
        item(key = "add") {
            WideButton(
                stringResource(R.string.add_measurement),
                onClick = { adding = true },
                Modifier.animateItem(),
                color = teal.text,
                icon = R.drawable.ic_add,
            )
        }
        item(key = "chart") {
            Column(Modifier.animateItem()) {
                BlankLine()
                Crossfade(targetState = indicator, animationSpec = AppMotion.slowEffects(), label = "chart-title") {
                    SectionTitle(stringResource(indicatorTitle(it)), pencil = teal, blankBefore = false)
                }
                if (sex == null) {
                    Written(stringResource(R.string.growth_need_sex))
                } else {
                    if (canZoom) {
                        PenChoice(
                            options = listOf(stringResource(R.string.chart_range_all), stringResource(R.string.chart_range_recent)),
                            selected = if (recentOnly) 1 else 0,
                            onSelect = { recentOnly = it == 1 },
                            pencil = teal,
                        )
                    }
                    // Another measure cross-fades to its own chart; the range (all / recent months) glides inside it.
                    Crossfade(indicator, Modifier.wholeLines(), animationSpec = AppMotion.slowEffects(), label = "chart") { shownIndicator ->
                        GrowthChart(
                            standards = app.content.growth,
                            indicator = shownIndicator,
                            sexCode = sex.whoCode,
                            points = pointsOf(shownIndicator),
                            minMonth = minMonth,
                            maxMonth = maxMonth,
                            valueLabel = { Format.decimal(it, if (shownIndicator == GrowthIndicator.WEIGHT) 2 else 1) },
                        )
                    }
                    Written(stringResource(R.string.chart_axis_hint, stringResource(indicatorUnit(indicator))), style = NotebookType.small)
                    Written(stringResource(R.string.chart_legend), style = NotebookType.small)
                    if (ChildAge.usesCorrectedAge(birth, profile.weeksAtBirth, today)) {
                        Written(stringResource(R.string.chart_corrected_note), style = NotebookType.small)
                    }
                }
            }
        }
        item(key = "history") {
            Column(Modifier.animateItem()) {
                SectionTitle(stringResource(R.string.measurements_history), pencil = teal)
                if (entries.isEmpty()) Written(stringResource(R.string.growth_empty))
            }
        }
        // A new measurement fades in at the top and the others glide down; a deleted one fades away.
        items(entries.asReversed(), key = { it.id }) { e ->
            MeasurementRow(
                e,
                Modifier.animateItem(AppMotion.slowEffects(), AppMotion.defaultSpatial(), AppMotion.defaultEffects()),
                onDelete = { deleting = e },
            )
        }
    }

    if (adding) {
        AddMeasurementSlip(
            birth = birth,
            today = today,
            onDismiss = { adding = false },
            onSave = { entry ->
                scope.launch { app.repository.addGrowth(entry.copy(profileId = profile.id)) }
                adding = false
            },
        )
    }
    deleting?.let { e ->
        ConfirmSlip(
            title = stringResource(R.string.delete_measurement_title),
            text = Format.date(e.date),
            confirmLabel = stringResource(R.string.action_delete),
            destructive = true,
            onConfirm = { scope.launch { app.repository.deleteGrowth(e.id) } },
            onDismiss = { deleting = null },
        )
    }
}

/** The reading of a WHO band in plain words, in green, amber or red. */
@Composable
private fun bandTextAndColor(band: GrowthMath.Band): Pair<String, Color> {
    val status = LocalStatusColors.current
    val red = LocalNotebook.current.red
    return when (band) {
        GrowthMath.Band.NORMAL -> stringResource(R.string.growth_band_normal) to status.good
        GrowthMath.Band.LOW -> stringResource(R.string.growth_band_low) to status.attention
        GrowthMath.Band.HIGH -> stringResource(R.string.growth_band_high) to status.attention
        GrowthMath.Band.VERY_LOW -> stringResource(R.string.growth_band_very_low) to red
        GrowthMath.Band.VERY_HIGH -> stringResource(R.string.growth_band_very_high) to red
    }
}

/** "الوزن 8.2 كغ · الطول 68 سم" */
@Composable
internal fun measuresText(e: GrowthEntry): String = buildList {
    e.weightKg?.let { add(stringResource(R.string.value_weight, Format.decimal(it, 2))) }
    e.lengthCm?.let { add(stringResource(R.string.value_length, Format.decimal(it))) }
    e.headCm?.let { add(stringResource(R.string.value_head, Format.decimal(it))) }
}.joinToString(" · ")

/** One measurement on the lines, with that night's moon beside it and a framed bin to delete it. */
@Composable
private fun MeasurementRow(e: GrowthEntry, modifier: Modifier, onDelete: () -> Unit) {
    Row(modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        MarginEntry(Modifier.weight(1f), mark = { SmallMoon(MoonSky.evening(e.date), LocalNotebook.current.teal, sky = true) }) {
            Written(Format.date(e.date), style = NotebookType.entry)
            Written(measuresText(e))
        }
        PenIconButton(R.drawable.ic_delete, stringResource(R.string.action_delete), onDelete, Modifier.padding(end = 10.dp))
    }
}

/** What a child can weigh (kg) and measure (cm): anything else is a slip of the finger. */
internal val WEIGHTS = 0.5..40.0
internal val LENGTHS = 30.0..130.0
internal val HEADS = 25.0..60.0

/** Accepts "3.5", "3,5", Arabic digits "٣٫٥" — whatever the keyboard gives. */
fun parseNumber(text: String): Double? {
    val normalized = buildString {
        text.trim().forEach { c ->
            when (c) {
                in '٠'..'٩' -> append('0' + (c - '٠'))
                in '۰'..'۹' -> append('0' + (c - '۰'))
                ',', '٫', '،' -> append('.')
                else -> append(c)
            }
        }
    }
    return normalized.toDoubleOrNull()
}

@Composable
private fun AddMeasurementSlip(
    birth: LocalDate,
    today: LocalDate,
    onDismiss: () -> Unit,
    onSave: (GrowthEntry) -> Unit,
) {
    // Kept as text so it survives screen rotation.
    var dateText by rememberSaveable { mutableStateOf(today.toString()) }
    val date = LocalDate.parse(dateText)
    var weight by rememberSaveable { mutableStateOf("") }
    var length by rememberSaveable { mutableStateOf("") }
    var head by rememberSaveable { mutableStateOf("") }

    val w = parseNumber(weight)
    val l = parseNumber(length)
    val h = parseNumber(head)
    val weightOk = weight.isBlank() || (w != null && w in WEIGHTS)
    val lengthOk = length.isBlank() || (l != null && l in LENGTHS)
    val headOk = head.isBlank() || (h != null && h in HEADS)
    val anyValue = w != null || l != null || h != null
    val valid = weightOk && lengthOk && headOk && anyValue

    PaperSlip(
        stringResource(R.string.add_measurement),
        onDismiss,
        buttons = {
            PenButton(
                stringResource(R.string.action_save),
                enabled = valid,
                color = LocalNotebook.current.teal.text,
                modifier = Modifier.weight(1f),
                onClick = {
                    onSave(
                        GrowthEntry(
                            id = 0,
                            profileId = 0,
                            date = date,
                            weightKg = if (weight.isBlank()) null else w,
                            lengthCm = if (length.isBlank()) null else l,
                            headCm = if (head.isBlank()) null else h,
                        ),
                    )
                },
            )
            PenButton(stringResource(R.string.action_cancel), onDismiss, Modifier.weight(1f), filled = false)
        },
    ) {
        Written(stringResource(R.string.measurement_hint), style = NotebookType.small)
        DateEntry(stringResource(R.string.measurement_date), date, birth, today, { dateText = it.toString() })
        NumberField(weight, { weight = it }, stringResource(R.string.weight_label), weightOk)
        NumberField(length, { length = it }, stringResource(R.string.length_label), lengthOk)
        NumberField(head, { head = it }, stringResource(R.string.head_label), headOk)
    }
}

@Composable
internal fun NumberField(value: String, onValue: (String) -> Unit, label: String, ok: Boolean) = PenField(
    label,
    value,
    { onValue(it.take(6)) },
    problem = if (ok) null else stringResource(R.string.value_out_of_range),
    keyboard = KeyboardOptions(keyboardType = KeyboardType.Decimal),
)

private fun indicatorLabel(i: GrowthIndicator) = when (i) {
    GrowthIndicator.WEIGHT -> R.string.indicator_weight
    GrowthIndicator.LENGTH -> R.string.indicator_length
    GrowthIndicator.HEAD -> R.string.indicator_head
}

private fun indicatorTitle(i: GrowthIndicator) = when (i) {
    GrowthIndicator.WEIGHT -> R.string.chart_title_weight
    GrowthIndicator.LENGTH -> R.string.chart_title_length
    GrowthIndicator.HEAD -> R.string.chart_title_head
}

private fun indicatorUnit(i: GrowthIndicator) = when (i) {
    GrowthIndicator.WEIGHT -> R.string.unit_kg
    else -> R.string.unit_cm
}
