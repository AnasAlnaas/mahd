package ly.mahd.app.ui.screens

import android.Manifest
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.res.Resources
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import java.io.File
import java.io.InputStream
import java.time.LocalDate
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import ly.mahd.app.MahdApp
import ly.mahd.app.R
import ly.mahd.app.data.Photo
import ly.mahd.app.data.PhotoStore
import ly.mahd.app.data.Profile
import ly.mahd.app.logic.ChildAge
import ly.mahd.app.logic.MoonSky
import ly.mahd.app.logic.PhotoRules
import ly.mahd.app.ui.Navigator
import ly.mahd.app.ui.Routes
import ly.mahd.app.ui.components.BlankLine
import ly.mahd.app.ui.components.ButtonRow
import ly.mahd.app.ui.components.ConfirmSlip
import ly.mahd.app.ui.components.DatePickerPopup
import ly.mahd.app.ui.components.FadeInImage
import ly.mahd.app.ui.components.FrameBox
import ly.mahd.app.ui.components.LocalToday
import ly.mahd.app.ui.components.NotebookList
import ly.mahd.app.ui.components.NotebookPage
import ly.mahd.app.ui.components.NotebookScreen
import ly.mahd.app.ui.components.PaperCalendar
import ly.mahd.app.ui.components.PenButton
import ly.mahd.app.ui.components.Remark
import ly.mahd.app.ui.components.SectionTitle
import ly.mahd.app.ui.components.SmallMoon
import ly.mahd.app.ui.components.WideButton
import ly.mahd.app.ui.components.Written
import ly.mahd.app.ui.components.fold
import ly.mahd.app.ui.components.grown
import ly.mahd.app.ui.components.pressScale
import ly.mahd.app.ui.components.unfold
import ly.mahd.app.ui.components.wholeLines
import ly.mahd.app.ui.profileName
import ly.mahd.app.ui.theme.AppMotion
import ly.mahd.app.ui.theme.LocalNotebook
import ly.mahd.app.ui.theme.NotebookType
import ly.mahd.app.ui.theme.notebookColors
import ly.mahd.app.util.Format
import ly.mahd.app.util.ShareCard

/** How many pictures can be picked from the gallery at once. */
private const val MAX_PICK = 20

/** The child's age on the day of a photo, short enough for a label ("4 أشهر", "سنة و2 شهر"). */
private fun photoAge(res: Resources, birth: LocalDate, date: LocalDate): String =
    if (!date.isAfter(birth)) res.getString(R.string.photo_birth_day) else Format.shortAge(res, ChildAge.period(birth, date))

/**
 * One child's photo album: take a photo with the phone's camera or pick some from the gallery (neither needs a
 * permission), see them newest first with the child's age on each, compare two side by side, save copies to the
 * phone's gallery.
 */
@Composable
fun PhotosScreen(app: MahdApp, profile: Profile, nav: Navigator) {
    val context = LocalContext.current
    val res = context.resources
    val today = LocalToday.current
    val birth = profile.birthDate ?: return
    val scope = rememberCoroutineScope()
    val loaded by remember(profile.id) { app.repository.photos(profile.id) }.collectAsState(initial = null)
    var busy by remember { mutableStateOf(false) }

    // Copies pictures into the album. Runs in the app's scope, so leaving the screen does not lose half of them.
    // Camera photos are dated today; gallery photos by the date inside the picture (or today), between birth and today.
    fun add(sources: List<() -> InputStream?>, fromCamera: Boolean, afterwards: () -> Unit = {}) {
        if (sources.isEmpty()) return
        busy = true
        app.scope.launch {
            val imported = withContext(Dispatchers.IO) {
                sources.mapNotNull { open -> runCatching { app.photos.import(open) }.getOrNull() }.also { afterwards() }
            }
            val photos = imported.map { picture ->
                val taken = if (fromCamera) today else picture.dateTaken ?: today
                Photo(0, profile.id, PhotoRules.clampDate(taken, birth, today), picture.file)
            }
            val saved = photos.isEmpty() || runCatching { app.repository.addPhotos(photos) }.isSuccess
            if (!saved || imported.size < sources.size) showToast(context, R.string.photos_add_failed)
            busy = false
        }
    }

    val cameraFile = remember { File(context.cacheDir, "camera/photo.jpg") }
    val camera = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { taken ->
        if (taken) add(listOf { cameraFile.takeIf { it.exists() }?.inputStream() }, fromCamera = true) { cameraFile.delete() }
    }
    val gallery = rememberLauncherForActivityResult(ActivityResultContracts.PickMultipleVisualMedia(MAX_PICK)) { uris ->
        add(uris.map { uri -> { context.contentResolver.openInputStream(uri) } }, fromCamera = false)
    }

    val photos = loaded ?: return
    val export: () -> Unit = {
        scope.launch {
            val count = withContext(Dispatchers.IO) { runCatching { app.photos.exportToGallery(context, photos) }.getOrNull() }
            val message = if (count == null) res.getString(R.string.photos_export_failed)
            else res.getString(R.string.photos_exported, Format.photos(res, count))
            Toast.makeText(context, message, Toast.LENGTH_LONG).show()
        }
    }
    // Android 9 and older need the storage permission to put pictures in the gallery; newer phones don't.
    val storagePermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) export() else showToast(context, R.string.photos_export_failed)
    }

    val violet = LocalNotebook.current.violet
    NotebookList {
        item(key = "add") {
            Column {
                ButtonRow {
                    PenButton(
                        stringResource(R.string.photos_take),
                        enabled = !busy,
                        modifier = Modifier.weight(1f),
                        color = violet.text,
                        onClick = {
                            try {
                                cameraFile.parentFile?.mkdirs()
                                camera.launch(FileProvider.getUriForFile(context, "${context.packageName}.files", cameraFile))
                            } catch (e: ActivityNotFoundException) {
                                showToast(context, R.string.photos_no_camera)
                            }
                        },
                    )
                    PenButton(
                        stringResource(R.string.photos_pick),
                        filled = false,
                        enabled = !busy,
                        modifier = Modifier.weight(1f),
                        onClick = { gallery.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                    )
                }
                // The "adding" line and the compare button unfold in place instead of pushing the photos down at once.
                AnimatedVisibility(visible = busy, enter = unfold(), exit = fold()) {
                    Written(stringResource(R.string.photos_adding), style = NotebookType.entry)
                }
                AnimatedVisibility(visible = photos.size >= 2, enter = unfold(), exit = fold()) {
                    WideButton(stringResource(R.string.photos_compare), onClick = { nav.push(Routes.compare(null)) }, filled = false)
                }
            }
        }
        if (photos.isEmpty()) item(key = "empty") { Written(stringResource(R.string.photos_empty, profileName(profile))) }
        // New photos fade in and the others glide to make room; a deleted one fades away.
        items(photos.asReversed().chunked(2), key = { it.first().id }) { pair ->
            Row(
                Modifier
                    .animateItem(AppMotion.slowEffects(), AppMotion.defaultSpatial(), AppMotion.defaultEffects())
                    .wholeLines()
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 14.dp),
                horizontalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                pair.forEach { photo ->
                    val source = remember { MutableInteractionSource() }
                    PhotoPrint(
                        app.photos, photo, photoAge(res, birth, photo.date), minSidePx = 480,
                        Modifier.weight(1f).pressScale(source, pressedScale = 0.96f),
                        imageModifier = Modifier.aspectRatio(1f),
                        onClick = { nav.push(Routes.photo(photo.id)) },
                        source = source,
                    )
                }
                if (pair.size == 1) Spacer(Modifier.weight(1f))
            }
        }
        item(key = "note") {
            Column(Modifier.animateItem()) {
                BlankLine()
                Remark(stringResource(R.string.photos_private_note))
                if (photos.isNotEmpty()) {
                    WideButton(
                        stringResource(R.string.photos_export),
                        filled = false,
                        onClick = {
                            val needsPermission = Build.VERSION.SDK_INT < Build.VERSION_CODES.Q &&
                                ContextCompat.checkSelfPermission(context, Manifest.permission.WRITE_EXTERNAL_STORAGE) !=
                                PackageManager.PERMISSION_GRANTED
                            if (needsPermission) storagePermission.launch(Manifest.permission.WRITE_EXTERNAL_STORAGE) else export()
                        },
                    )
                }
            }
        }
    }
}

/**
 * A photo glued to the page: a print with a white border, and written under it the child's age beside the moon of that
 * night. [onClick] = it opens, so it has a pen line around it.
 */
@Composable
private fun PhotoPrint(
    store: PhotoStore,
    photo: Photo,
    label: String,
    minSidePx: Int,
    modifier: Modifier = Modifier,
    imageModifier: Modifier = Modifier,
    contentScale: ContentScale = ContentScale.Crop,
    onClick: (() -> Unit)? = null,
    source: MutableInteractionSource? = null,
) {
    val book = LocalNotebook.current
    Column(
        modifier
            .shadow(2.dp, PRINT_SHAPE)
            .background(PRINT_PAPER, PRINT_SHAPE)
            .clip(PRINT_SHAPE)
            .then(if (onClick != null) Modifier.border(1.3.dp, book.frame, PRINT_SHAPE).clickable(source, ripple(), onClick = onClick) else Modifier)
            .padding(7.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        PhotoImage(store, photo.file, minSidePx, Modifier.fillMaxWidth().then(imageModifier), contentScale)
        Row(
            Modifier.padding(top = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            SmallMoon(MoonSky.evening(photo.date), DAY_SUN, size = 24.dp, sky = true)
            Text(label, color = PRINT_INK, style = NotebookType.hint.grown(max = 1.2f), textAlign = TextAlign.Center)
        }
    }
}

/** Prints are white by day and by night, so what is written on them is always dark. */
private val PRINT_PAPER = Color(0xFFFDFCF9)
private val PRINT_INK = Color(0xFF2C2D31)
private val PRINT_SHAPE = RoundedCornerShape(3.dp)
private val DAY_SUN = notebookColors(dark = false, father = false).sun

/** A photo from the album, decoded off the main thread at about [minSidePx] (its shorter side). */
@Composable
fun PhotoImage(
    store: PhotoStore,
    file: String,
    minSidePx: Int,
    modifier: Modifier = Modifier,
    contentScale: ContentScale = ContentScale.Crop,
) {
    val bitmap by produceState<ImageBitmap?>(null, file, minSidePx) {
        value = withContext(Dispatchers.IO) { store.load(file, minSidePx)?.asImageBitmap() }
    }
    // The picture fades in over its placeholder once it has loaded.
    Box(modifier.background(Color(0xFFE6E5E0))) {
        FadeInImage(bitmap, contentDescription = null, modifier = Modifier.fillMaxSize(), contentScale = contentScale)
    }
}

/** Wraps the photo so "still loading" (null state) and "deleted" (null photo) can be told apart. */
private class LoadedPhoto(val photo: Photo?)

/** One photo, large, with its date, the child's age and weight then; change the date, share, compare, delete. */
@Composable
fun PhotoScreen(app: MahdApp, profile: Profile, photoId: Long, nav: Navigator) {
    val context = LocalContext.current
    val res = context.resources
    val today = LocalToday.current
    val scope = rememberCoroutineScope()
    val birth = profile.birthDate ?: return
    val state by remember(photoId) { app.repository.photo(photoId).map { LoadedPhoto(it) } }.collectAsState(initial = null)
    val growth by remember(profile.id) { app.repository.growth(profile.id) }.collectAsState(initial = emptyList())
    var changingDate by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }

    val loaded = state ?: return
    val photo = loaded.photo
    if (photo == null) {
        LaunchedEffect(Unit) { nav.back() } // deleted
        return
    }

    NotebookScreen(photoAge(res, birth, photo.date), onBack = nav::back) {
        NotebookPage {
            PhotoPrint(
                app.photos, photo, Format.date(photo.date), minSidePx = 1080,
                Modifier.wholeLines().padding(horizontal = 16.dp, vertical = 8.dp),
                imageModifier = Modifier.height(400.dp),
                contentScale = ContentScale.Fit,
            )
            PhotoRules.weightNear(growth, photo.date)?.let { kg -> Written(stringResource(R.string.photo_weight, Format.decimal(kg, 2))) }
            BlankLine()
            WideButton(
                stringResource(R.string.photo_compare_with),
                onClick = { nav.push(Routes.compare(photo.id)) },
                color = LocalNotebook.current.violet.text,
            )
            ButtonRow {
                PenButton(
                    stringResource(R.string.photo_share),
                    onClick = { scope.launch { runOrToast(context, R.string.share_failed) { sharePhoto(context, app.photos.file(photo.file)) } } },
                    Modifier.weight(1f),
                    filled = false,
                )
                PenButton(stringResource(R.string.photo_change_date), onClick = { changingDate = true }, Modifier.weight(1f), filled = false)
            }
            WideButton(stringResource(R.string.action_delete), onClick = { confirmDelete = true }, filled = false, color = LocalNotebook.current.red)
        }
    }

    if (changingDate) {
        PaperCalendar(LocalNotebook.current.violet) {
            DatePickerPopup(
                initial = photo.date,
                min = birth,
                max = today,
                onDismiss = { changingDate = false },
                onPick = { date -> scope.launch { app.repository.setPhotoDate(photo.id, date) } },
            )
        }
    }
    if (confirmDelete) {
        ConfirmSlip(
            title = stringResource(R.string.photo_delete_title),
            text = stringResource(R.string.photo_delete_text),
            confirmLabel = stringResource(R.string.action_delete),
            destructive = true,
            onConfirm = {
                // The app's scope: the screen closes as soon as the row is gone, the file is deleted after.
                app.scope.launch {
                    val file = runCatching { app.repository.deletePhoto(photo.id) }.getOrNull()
                    if (file != null) withContext(Dispatchers.IO) { app.photos.delete(file) }
                }
            },
            onDismiss = { confirmDelete = false },
        )
    }
}

private fun sharePhoto(context: Context, file: File) {
    val uri = FileProvider.getUriForFile(context, "${context.packageName}.files", file)
    val send = Intent(Intent.ACTION_SEND)
        .setType("image/jpeg")
        .putExtra(Intent.EXTRA_STREAM, uri)
        .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    context.startActivity(Intent.createChooser(send, context.getString(R.string.photo_share_chooser)))
}

/**
 * Two photos side by side, the older one first (on the right in Arabic), each with the child's age, the date and
 * the weight measured around then. The mother picks each photo from a strip below; the pair can be shared as one
 * picture.
 */
@Composable
fun CompareScreen(app: MahdApp, profile: Profile, firstId: Long?, onBack: () -> Unit) {
    val context = LocalContext.current
    val res = context.resources
    val birth = profile.birthDate ?: return
    val photos by remember(profile.id) { app.repository.photos(profile.id) }.collectAsState(initial = null)
    val growth by remember(profile.id) { app.repository.growth(profile.id) }.collectAsState(initial = null)
    var chosenFirst by rememberSaveable { mutableStateOf<Long?>(null) }
    var chosenSecond by rememberSaveable { mutableStateOf<Long?>(null) }
    val scope = rememberCoroutineScope()
    val name = profileName(profile)
    val footer = stringResource(R.string.share_card_footer)

    NotebookScreen(stringResource(R.string.compare_title), onBack) {
        val list = photos ?: return@NotebookScreen
        val entries = growth ?: return@NotebookScreen
        val defaults = PhotoRules.defaultPair(list.map { it.id }, firstId)
        if (defaults == null) {
            NotebookPage { Written(stringResource(R.string.compare_need_two)) }
            return@NotebookScreen
        }
        val first = list.firstOrNull { it.id == chosenFirst } ?: list.first { it.id == defaults.first }
        val second = list.firstOrNull { it.id == chosenSecond } ?: list.first { it.id == defaults.second }
        val (older, newer) = listOf(first, second).sortedBy { it.date }.let { it[0] to it[1] }
        fun label(photo: Photo): String = listOfNotNull(
            photoAge(res, birth, photo.date),
            Format.date(photo.date),
            PhotoRules.weightNear(entries, photo.date)?.let { res.getString(R.string.tile_weight_value, Format.decimal(it, 2)) },
        ).joinToString("\n")

        NotebookPage {
            // In a right-to-left row the first print is on the right: the older photo, then the newer one.
            Row(
                Modifier.wholeLines().fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                listOf(older, newer).forEach { PhotoPrint(app.photos, it, label(it), 600, Modifier.weight(1f), Modifier.aspectRatio(3f / 4f)) }
            }
            WideButton(
                stringResource(R.string.compare_share),
                color = LocalNotebook.current.violet.text,
                onClick = {
                    scope.launch {
                        runOrToast(context, R.string.share_failed) {
                            val card = withContext(Dispatchers.Default) {
                                val olderBitmap = requireNotNull(app.photos.load(older.file, 900))
                                val newerBitmap = requireNotNull(app.photos.load(newer.file, 900))
                                ShareCard.renderComparison(
                                    context,
                                    ShareCard.Comparison(
                                        title = res.getString(
                                            R.string.compare_card_title, name,
                                            photoAge(res, birth, older.date), photoAge(res, birth, newer.date),
                                        ),
                                        older = olderBitmap, olderLabel = label(older),
                                        newer = newerBitmap, newerLabel = label(newer),
                                        footer = footer,
                                    ),
                                )
                            }
                            ShareCard.share(context, card, res.getString(R.string.compare_share), "atwar-comparison.png")
                        }
                    }
                },
            )
            PhotoStrip(app.photos, list, stringResource(R.string.compare_first), selected = first.id) { chosenFirst = it }
            PhotoStrip(app.photos, list, stringResource(R.string.compare_second), selected = second.id) { chosenSecond = it }
        }
    }
}

/** A row of small photos to choose one from, in a frame; the chosen one has a thick violet line around it. */
@Composable
private fun PhotoStrip(store: PhotoStore, photos: List<Photo>, title: String, selected: Long, onSelect: (Long) -> Unit) {
    val violet = LocalNotebook.current.violet
    SectionTitle(title, pencil = violet)
    FrameBox(Modifier.wholeLines()) {
        LazyRow(Modifier.fillMaxWidth().padding(vertical = 12.dp), contentPadding = PaddingValues(horizontal = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(photos, key = { it.id }) { photo ->
                val chosen = photo.id == selected
                PhotoImage(
                    store, photo.file, minSidePx = 200,
                    modifier = Modifier
                        .size(76.dp)
                        .clip(PRINT_SHAPE)
                        .border(if (chosen) 4.dp else 1.dp, if (chosen) violet.stroke else LocalNotebook.current.frame, PRINT_SHAPE)
                        .selectable(chosen, role = Role.RadioButton) { onSelect(photo.id) }
                        .semantics { contentDescription = Format.date(photo.date) },
                )
            }
        }
    }
}
