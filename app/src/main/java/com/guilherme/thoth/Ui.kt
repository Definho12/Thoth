@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)

package com.guilherme.thoth

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.animateIntOffsetAsState
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.documentfile.provider.DocumentFile
import com.google.mlkit.vision.documentscanner.GmsDocumentScannerOptions
import com.google.mlkit.vision.documentscanner.GmsDocumentScanning
import com.google.mlkit.vision.documentscanner.GmsDocumentScanningResult
import com.guilherme.thoth.core.Detect
import com.guilherme.thoth.core.Order
import com.guilherme.thoth.core.Quad
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.hypot
import kotlin.math.roundToInt

// ==================================================================== look

object C {
    val bg = Color(0xFF121315)
    val surface = Color(0xFF1C1E21)
    val raised = Color(0xFF26292D)
    val line = Color(0xFF2C2F34)
    val text = Color(0xFFE8E6E1)
    val dim = Color(0xFF9A9DA3)
    val accent = Color(0xFF86B7E8)
    val onAccent = Color(0xFF0B1A28)
    val banner = Color(0xFF1B2A38)
    val warn = Color(0xFFF0A28F)
    val orange = Color(0xFFF0A86E)
}

@Composable
fun ThothTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = darkColorScheme(
            primary = C.accent, onPrimary = C.onAccent, background = C.bg, surface = C.surface,
            onBackground = C.text, onSurface = C.text, surfaceContainerHigh = C.surface, surfaceContainerLow = C.surface,
        ),
        content = content,
    )
}

/** Small line icons (24×24 paths), so the app needs no icon library. */
object Ic {
    const val scan = "M4 8V5a1 1 0 0 1 1-1h3M16 4h3a1 1 0 0 1 1 1v3M20 16v3a1 1 0 0 1-1 1h-3M8 20H5a1 1 0 0 1-1-1v-3M4 12h16"
    const val gallery = "M5 4h14a2 2 0 0 1 2 2v12a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2V6a2 2 0 0 1 2-2zM9 8a2 2 0 1 0 0 4a2 2 0 1 0 0-4zM21 17l-5-5-9 8"
    const val close = "M6 6l12 12M18 6L6 18"
    const val back = "M15 5l-7 7 7 7"
    const val share = "M12 3v12M7 8l5-5 5 5M5 14v5a1 1 0 0 0 1 1h12a1 1 0 0 0 1-1v-5"
    const val trash = "M4 7h16M9 7V4h6v3M6 7l1 13h10l1-13"
    const val more = "M12 4.5v.01M12 12v.01M12 19.5v.01"
    const val plus = "M12 5v14M5 12h14"
    const val crop = "M6 2v14a2 2 0 0 0 2 2h14M2 6h14a2 2 0 0 1 2 2v14"
    const val look = "M12 4a8 8 0 1 0 0 16a8 8 0 1 0 0-16zM12 4v16"
    const val pdf = "M14 3H6a1 1 0 0 0-1 1v16a1 1 0 0 0 1 1h12a1 1 0 0 0 1-1V8zM14 3v5h5"
    const val rotate = "M20 12a8 8 0 1 1-3-6.3M20 4v5h-5"
    const val full = "M4 8V4h4M16 4h4v4M20 16v4h-4M8 20H4v-4"
    const val auto = "M12 3v3M12 18v3M3 12h3M18 12h3M6 6l2 2M16 16l2 2M6 18l2-2M16 8l2-2"
    const val order = "M7 4v16M7 20l-3-3M7 20l3-3M17 20V4M17 4l-3 3M17 4l3 3"
    const val check = "M5 12l5 5 9-10"
    const val left = "M15 5l-7 7 7 7"
    const val right = "M9 5l7 7-7 7"
}

@Composable
private fun icon(path: String): Painter {
    val v = remember(path) {
        ImageVector.Builder(defaultWidth = 24.dp, defaultHeight = 24.dp, viewportWidth = 24f, viewportHeight = 24f)
            .addPath(
                pathData = PathParser().parsePathString(path).toNodes(),
                stroke = androidx.compose.ui.graphics.SolidColor(Color.White), strokeLineWidth = 2f,
                strokeLineCap = androidx.compose.ui.graphics.StrokeCap.Round, strokeLineJoin = androidx.compose.ui.graphics.StrokeJoin.Round,
            ).build()
    }
    return rememberVectorPainter(v)
}

@Composable
private fun Icon(path: String, tint: Color = C.text, size: Dp = 22.dp) {
    androidx.compose.foundation.Image(icon(path), null, Modifier.size(size), colorFilter = androidx.compose.ui.graphics.ColorFilter.tint(tint))
}

@Composable
private fun IconBtn(path: String, label: String, tint: Color = C.text, onClick: () -> Unit) {
    Box(
        Modifier.size(44.dp).clip(CircleShape).clickable(onClickLabel = label, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) { Icon(path, tint) }
}

@Composable
private fun ToolBtn(path: String, label: String, modifier: Modifier, primary: Boolean = false, tint: Color = C.text, onClick: () -> Unit) {
    Column(
        modifier.height(62.dp).clip(RoundedCornerShape(14.dp)).background(if (primary) C.accent else C.surface).clickable(onClick = onClick),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center,
    ) {
        Icon(path, if (primary) C.onAccent else tint, 21.dp)
        Spacer(Modifier.height(5.dp))
        Text(label, color = if (primary) C.onAccent else tint, fontSize = 12.sp, fontWeight = if (primary) FontWeight.Bold else FontWeight.Normal)
    }
}

@Composable
private fun Toast(text: String?, modifier: Modifier = Modifier) {
    if (text == null) return
    Box(modifier.padding(12.dp).clip(RoundedCornerShape(12.dp)).background(C.raised).padding(horizontal = 16.dp, vertical = 10.dp)) {
        Text(text, color = C.text, fontSize = 13.sp)
    }
}

// ==================================================================== getting pictures in

private fun Context.activity(): ComponentActivity? = when (this) {
    is ComponentActivity -> this
    is ContextWrapper -> baseContext.activity()
    else -> null
}

/** Ways to add pages. fromGallery = the photos need cutting out (the scanner already does it). */
class Adders(val scan: () -> Unit, val photos: () -> Unit, val folder: () -> Unit)

@Composable
private fun rememberAdders(onPages: (List<Uri>, fromGallery: Boolean) -> Unit, onMessage: (String) -> Unit): Adders {
    val ctx = LocalContext.current
    val gallery = rememberLauncherForActivityResult(ActivityResultContracts.PickMultipleVisualMedia()) { uris ->
        if (uris.isNotEmpty()) onPages(uris, true)
    }
    val folder = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { tree ->
        if (tree != null) {
            val files = DocumentFile.fromTreeUri(ctx, tree)?.listFiles().orEmpty()
                .filter { it.isFile && it.type?.startsWith("image/") == true && it.name != null }
                .sortedWith(compareBy(naturalOrder) { it.name!! })
            if (files.isEmpty()) onMessage("Não achei fotos nessa pasta.") else onPages(files.map { it.uri }, true)
        }
    }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.StartIntentSenderForResult()) { res ->
        if (res.resultCode == Activity.RESULT_OK) {
            val uris = GmsDocumentScanningResult.fromActivityResultIntent(res.data)?.pages?.map { it.imageUri }.orEmpty()
            if (uris.isNotEmpty()) onPages(uris, false)
        }
    }
    val scanner = remember {
        GmsDocumentScanning.getClient(
            GmsDocumentScannerOptions.Builder()
                .setGalleryImportAllowed(true)
                .setResultFormats(GmsDocumentScannerOptions.RESULT_FORMAT_JPEG)
                // basic mode: finds the sheet, cuts and squares it; no "whitening" filter that erases faint ink
                .setScannerMode(GmsDocumentScannerOptions.SCANNER_MODE_BASE)
                .build()
        )
    }
    val pickPhotos = { gallery.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }
    return Adders(
        scan = {
            val act = ctx.activity()
            if (act == null) pickPhotos() else scanner.getStartScanIntent(act)
                .addOnSuccessListener { launcher.launch(IntentSenderRequest.Builder(it).build()) }
                .addOnFailureListener { onMessage("A câmera de scanner não abriu. Escolha as fotos da galeria."); pickPhotos() }
        },
        photos = pickPhotos,
        folder = { folder.launch(null) },
    )
}

/** "foto 2" before "foto 10". */
val naturalOrder: Comparator<String> = Comparator { a, b ->
    val ra = Regex("\\d+|\\D+").findAll(a.lowercase()).map { it.value }.toList()
    val rb = Regex("\\d+|\\D+").findAll(b.lowercase()).map { it.value }.toList()
    for (i in 0 until minOf(ra.size, rb.size)) {
        val x = ra[i]; val y = rb[i]
        val c = if (x[0].isDigit() && y[0].isDigit()) x.toBigInteger().compareTo(y.toBigInteger()) else x.compareTo(y)
        if (c != 0) return@Comparator c
    }
    ra.size - rb.size
}

@Composable
private fun AddSheet(adders: Adders, onDismiss: () -> Unit) {
    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = C.surface, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Column(Modifier.padding(horizontal = 20.dp).padding(bottom = 28.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            SheetRow(Ic.scan, "Escanear com a câmera", "Acha a folha e tira a foto sozinho") { onDismiss(); adders.scan() }
            SheetRow(Ic.gallery, "Escolher fotos da galeria", "O Thoth recorta cada folha") { onDismiss(); adders.photos() }
            SheetRow(Ic.gallery, "Importar uma pasta inteira", "Em ordem de nome: foto 2 antes de foto 10") { onDismiss(); adders.folder() }
        }
    }
}

@Composable
private fun SheetRow(path: String, title: String, sub: String, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).clickable(onClick = onClick).padding(vertical = 12.dp, horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(44.dp).clip(RoundedCornerShape(12.dp)).background(C.raised), contentAlignment = Alignment.Center) { Icon(path) }
        Spacer(Modifier.width(14.dp))
        Column {
            Text(title, color = C.text, fontSize = 16.sp, fontWeight = FontWeight.Medium)
            Text(sub, color = C.dim, fontSize = 13.sp)
        }
    }
}

// ==================================================================== app

private sealed interface Screen {
    data object Home : Screen
    data class Doc(val id: String) : Screen
    data class View(val id: String, val index: Int) : Screen
    data class Crop(val id: String, val index: Int) : Screen
}

@Composable
fun ThothApp() {
    val ctx = LocalContext.current
    val store = remember { Store(ctx) }
    val scope = rememberCoroutineScope()
    var scans by remember { mutableStateOf(store.all()) }
    var screen by remember { mutableStateOf<Screen>(Screen.Home) }
    var toast by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(toast) { if (toast != null) { delay(3200); toast = null } }

    fun scanOf(id: String) = scans.firstOrNull { it.id == id }
    fun update(s: Scan) {
        scans = scans.map { if (it.id == s.id) s else it }
        scope.launch(Dispatchers.IO) { store.save(s) }
    }

    /** New photos into a document; gallery photos get their sheet found and cut out. */
    fun addPages(target: Scan?, uris: List<Uri>, fromGallery: Boolean) {
        busy = if (fromGallery) "Recortando as folhas…" else "Guardando as páginas…"
        scope.launch {
            val s = withContext(Dispatchers.IO) {
                val base = target ?: store.create(store.nextName())
                var pages = store.copyIn(base, uris)
                if (fromGallery) pages = pages.map { p -> p.copy(crop = Photos.findPage(store, base, p)) }
                base.copy(pages = base.pages + pages).also { store.save(it) }
            }
            scans = store.all(); busy = null
            screen = Screen.Doc(s.id)
            if (fromGallery) toast = "Confira o recorte de cada página em Recortar"
        }
    }

    Box(Modifier.fillMaxSize().background(C.bg).systemBarsPadding()) {
        when (val sc = screen) {
            Screen.Home -> HomeScreen(
                scans = scans, store = store,
                onOpen = { screen = Screen.Doc(it.id) },
                onAdd = { uris, g -> addPages(null, uris, g) },
                onDelete = { ids ->
                    scope.launch {
                        withContext(Dispatchers.IO) { store.delete(ids) }
                        scans = store.all()
                        toast = if (ids.size == 1) "Documento excluído" else "${ids.size} documentos excluídos"
                    }
                },
                onShare = { ids -> scope.launch { sharePdfs(ctx, store, scans.filter { it.id in ids }) { busy = it } ; busy = null } },
                onMessage = { toast = it },
            )
            is Screen.Doc -> {
                val s = scanOf(sc.id)
                if (s == null) screen = Screen.Home else {
                    BackHandler { screen = Screen.Home }
                    DocScreen(
                        scan = s, store = store, onUpdate = ::update,
                        onBack = { screen = Screen.Home },
                        onOpenPage = { screen = Screen.View(s.id, it) },
                        onCrop = { screen = Screen.Crop(s.id, it) },
                        onAdd = { uris, g -> addPages(s, uris, g) },
                        onDeleteDoc = {
                            scope.launch { withContext(Dispatchers.IO) { store.delete(listOf(s.id)) }; scans = store.all(); screen = Screen.Home; toast = "Documento excluído" }
                        },
                        onMessage = { toast = it },
                    )
                }
            }
            is Screen.View -> {
                val s = scanOf(sc.id)
                if (s == null || s.pages.isEmpty()) screen = if (s == null) Screen.Home else Screen.Doc(s.id) else {
                    BackHandler { screen = Screen.Doc(s.id) }
                    ViewScreen(
                        scan = s, store = store, start = sc.index.coerceIn(0, s.pages.size - 1), onUpdate = ::update,
                        onBack = { screen = Screen.Doc(s.id) },
                        onCrop = { screen = Screen.Crop(s.id, it) },
                    )
                }
            }
            is Screen.Crop -> {
                val s = scanOf(sc.id)
                if (s == null || s.pages.isEmpty()) screen = if (s == null) Screen.Home else Screen.Doc(s.id) else {
                    BackHandler { screen = Screen.Doc(s.id) }
                    CropScreen(
                        scan = s, store = store, index = sc.index.coerceIn(0, s.pages.size - 1), onUpdate = ::update,
                        onIndex = { screen = Screen.Crop(s.id, it) },
                        onDone = { screen = Screen.Doc(s.id) },
                    )
                }
            }
        }
        busy?.let {
            Box(Modifier.fillMaxSize().background(Color(0xAA000000)).clickable(enabled = true) {}, contentAlignment = Alignment.Center) {
                Column(Modifier.clip(RoundedCornerShape(16.dp)).background(C.raised).padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    CircularProgressIndicator(color = C.accent, strokeWidth = 3.dp, modifier = Modifier.size(32.dp))
                    Spacer(Modifier.height(14.dp))
                    Text(it, color = C.text, fontSize = 14.sp)
                }
            }
        }
        Toast(toast, Modifier.align(Alignment.BottomCenter).padding(bottom = 90.dp))
    }
}

private suspend fun sharePdfs(ctx: Context, store: Store, docs: List<Scan>, status: (String) -> Unit) {
    try {
        val uris = withContext(Dispatchers.Default) {
            docs.mapIndexed { i, s ->
                Photos.exportPdf(ctx, store, s, s.look, Photos.Size.NORMAL) { n -> status("PDF ${i + 1} de ${docs.size} · página $n de ${s.pages.size}") }
            }
        }
        val send = if (uris.size == 1) Intent(Intent.ACTION_SEND).setType("application/pdf").putExtra(Intent.EXTRA_STREAM, uris[0])
        else Intent(Intent.ACTION_SEND_MULTIPLE).setType("application/pdf").putParcelableArrayListExtra(Intent.EXTRA_STREAM, ArrayList(uris))
        ctx.startActivity(Intent.createChooser(send.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION), "Enviar PDF"))
    } catch (e: Throwable) {
        status("Não consegui gerar o PDF"); delay(1500)
    }
}

// ==================================================================== thumbnails

@Composable
private fun PageImage(store: Store, scan: Scan, p: Page, side: Int, modifier: Modifier, scale: ContentScale = ContentScale.Fit, look: Look = scan.look) {
    val bmp by produceState<Bitmap?>(null, scan.id, p.key, scan.flatten, look, side) {
        value = withContext(Dispatchers.Default) { runCatching { Photos.shown(store, scan, p, side, look) }.getOrNull() }
    }
    Box(modifier, contentAlignment = Alignment.Center) {
        val b = bmp
        if (b != null) Image(b.asImageBitmap(), null, Modifier.fillMaxSize(), contentScale = scale)
        else CircularProgressIndicator(color = C.accent, strokeWidth = 2.dp, modifier = Modifier.size(18.dp))
    }
}

// ==================================================================== home

@Composable
private fun HomeScreen(
    scans: List<Scan>, store: Store, onOpen: (Scan) -> Unit, onAdd: (List<Uri>, Boolean) -> Unit,
    onDelete: (Set<String>) -> Unit, onShare: (Set<String>) -> Unit, onMessage: (String) -> Unit,
) {
    val adders = rememberAdders(onAdd, onMessage)
    var selected by remember { mutableStateOf(setOf<String>()) }
    var adding by remember { mutableStateOf(false) }
    var confirm by remember { mutableStateOf(false) }
    val selecting = selected.isNotEmpty()
    if (selecting) BackHandler { selected = emptySet() }

    Column(Modifier.fillMaxSize()) {
        if (selecting) {
            Row(Modifier.fillMaxWidth().background(C.surface).padding(horizontal = 8.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                IconBtn(Ic.close, "Cancelar seleção") { selected = emptySet() }
                Text(if (selected.size == 1) "1 selecionado" else "${selected.size} selecionados", color = C.text, fontSize = 18.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f).padding(start = 6.dp))
                IconBtn(Ic.share, "Compartilhar PDF") { onShare(selected); selected = emptySet() }
                IconBtn(Ic.trash, "Excluir", tint = C.warn) { confirm = true }
            }
        } else {
            Column(Modifier.padding(start = 20.dp, end = 20.dp, top = 24.dp, bottom = 12.dp)) {
                Text("Documentos", color = C.text, fontSize = 28.sp, fontWeight = FontWeight.Bold)
                if (scans.isNotEmpty()) Text("Segure um documento para selecionar", color = C.dim, fontSize = 13.sp, modifier = Modifier.padding(top = 2.dp))
            }
        }
        if (scans.isEmpty()) {
            Column(Modifier.weight(1f).fillMaxWidth().padding(32.dp), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
                Text("Nenhum documento ainda", color = C.text, fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(8.dp))
                Text("Toque em Escanear e fotografe as páginas. No fim, gere um PDF.", color = C.dim, fontSize = 14.sp, textAlign = TextAlign.Center)
            }
        } else {
            LazyVerticalGrid(
                columns = GridCells.Fixed(2), modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(14.dp), verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                items(scans, key = { it.id }) { s ->
                    val on = s.id in selected
                    Column(
                        Modifier.combinedClickable(
                            onClick = { if (selecting) selected = if (on) selected - s.id else selected + s.id else onOpen(s) },
                            onLongClick = { selected = selected + s.id },
                        ),
                    ) {
                        Box(
                            Modifier.fillMaxWidth().height(140.dp).clip(RoundedCornerShape(14.dp)).background(C.surface)
                                .border(2.dp, if (on) C.accent else Color.Transparent, RoundedCornerShape(14.dp)),
                            contentAlignment = Alignment.Center,
                        ) {
                            val first = s.pages.firstOrNull()
                            if (first != null) PageImage(store, s, first, Photos.THUMB, Modifier.padding(10.dp).fillMaxSize().clip(RoundedCornerShape(4.dp)))
                            Box(Modifier.align(Alignment.BottomEnd).padding(8.dp).clip(RoundedCornerShape(10.dp)).background(C.bg).padding(horizontal = 7.dp, vertical = 2.dp)) {
                                Text("${s.pages.size}", color = C.text, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                            }
                            if (on) Box(Modifier.align(Alignment.TopStart).padding(8.dp).size(24.dp).clip(CircleShape).background(C.accent), contentAlignment = Alignment.Center) {
                                Icon(Ic.check, C.onAccent, 14.dp)
                            }
                        }
                        Text(s.name, color = C.text, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 8.dp, start = 2.dp))
                        Text(
                            SimpleDateFormat("dd/MM", Locale("pt", "BR")).format(Date(s.created)) + " · " + (if (s.pages.size == 1) "1 pág" else "${s.pages.size} págs"),
                            color = C.dim, fontSize = 12.sp, modifier = Modifier.padding(start = 2.dp),
                        )
                    }
                }
            }
        }
        if (!selecting) Row(Modifier.padding(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 20.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(
                Modifier.weight(1f).height(58.dp).clip(RoundedCornerShape(16.dp)).background(C.accent).clickable { adders.scan() },
                horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Ic.scan, C.onAccent)
                Spacer(Modifier.width(10.dp))
                Text("Escanear", color = C.onAccent, fontSize = 17.sp, fontWeight = FontWeight.Bold)
            }
            Box(
                Modifier.size(58.dp).clip(RoundedCornerShape(16.dp)).background(C.surface).border(1.dp, C.line, RoundedCornerShape(16.dp))
                    .clickable(onClickLabel = "Importar fotos") { adding = true },
                contentAlignment = Alignment.Center,
            ) { Icon(Ic.gallery) }
        }
    }
    if (adding) AddSheet(adders) { adding = false }
    if (confirm) {
        val n = selected.size
        AlertDialog(
            onDismissRequest = { confirm = false },
            title = { Text(if (n == 1) "Excluir 1 documento?" else "Excluir $n documentos?") },
            text = { Text("Saem do Thoth. PDFs já salvos e as fotos da galeria continuam onde estão.") },
            confirmButton = { TextButton(onClick = { confirm = false; onDelete(selected); selected = emptySet() }) { Text("Excluir", color = C.warn) } },
            dismissButton = { TextButton(onClick = { confirm = false }) { Text("Cancelar", color = C.text) } },
            containerColor = C.raised,
        )
    }
}

// ==================================================================== one document

@Composable
private fun DocScreen(
    scan: Scan, store: Store, onUpdate: (Scan) -> Unit, onBack: () -> Unit, onOpenPage: (Int) -> Unit, onCrop: (Int) -> Unit,
    onAdd: (List<Uri>, Boolean) -> Unit, onDeleteDoc: () -> Unit, onMessage: (String) -> Unit,
) {
    val adders = rememberAdders(onAdd, onMessage)
    var adding by remember { mutableStateOf(false) }
    var menu by remember { mutableStateOf(false) }
    var renaming by remember { mutableStateOf(false) }
    var deleting by remember { mutableStateOf(false) }
    var lookSheet by remember { mutableStateOf(false) }
    var pdfSheet by remember { mutableStateOf(false) }

    // order suggested by the ficha numbers (read in the background)
    var suggestion by remember { mutableStateOf<List<Int>?>(null) }
    var hidden by remember { mutableStateOf(false) }
    val orderKey = scan.pages.joinToString("|") { it.key }
    LaunchedEffect(orderKey) {
        suggestion = null
        if (scan.pages.size < 2) return@LaunchedEffect
        val tags = withContext(Dispatchers.Default) { scan.pages.map { runCatching { Photos.ficha(store, scan, it) }.getOrNull() } }
        suggestion = Order.suggest(tags)
    }

    Column(Modifier.fillMaxSize()) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            IconBtn(Ic.back, "Voltar", onClick = onBack)
            Column(Modifier.weight(1f).clickable(onClickLabel = "Renomear") { renaming = true }.padding(horizontal = 4.dp, vertical = 4.dp)) {
                Text(scan.name, color = C.text, fontSize = 18.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text((if (scan.pages.size == 1) "1 página" else "${scan.pages.size} páginas") + " · ${scan.look.label}", color = C.dim, fontSize = 12.sp)
            }
            Box {
                IconBtn(Ic.more, "Mais opções") { menu = true }
                DropdownMenu(expanded = menu, onDismissRequest = { menu = false }, containerColor = C.raised) {
                    DropdownMenuItem(text = { Text("Renomear") }, onClick = { menu = false; renaming = true })
                    DropdownMenuItem(
                        text = { Text(if (scan.flatten) "Desentortar páginas: ligado" else "Desentortar páginas: desligado") },
                        onClick = { menu = false; onUpdate(scan.copy(flatten = !scan.flatten)) },
                    )
                    DropdownMenuItem(text = { Text("Excluir documento", color = C.warn) }, onClick = { menu = false; deleting = true })
                }
            }
        }
        val sug = suggestion
        if (sug != null && !hidden) {
            Row(
                Modifier.padding(horizontal = 16.dp, vertical = 4.dp).fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(C.banner).padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Ic.order, C.accent)
                Spacer(Modifier.width(10.dp))
                Text("As páginas parecem fora de ordem pelos números das fichas.", color = Color(0xFFD6E6F6), fontSize = 13.sp, modifier = Modifier.weight(1f))
                Spacer(Modifier.width(8.dp))
                Box(Modifier.clip(RoundedCornerShape(10.dp)).background(C.accent).clickable {
                    onUpdate(scan.copy(pages = sug.map { scan.pages[it] })); onMessage("Páginas arrumadas pela numeração das fichas")
                }.padding(horizontal = 14.dp, vertical = 8.dp)) { Text("Arrumar", color = C.onAccent, fontSize = 14.sp, fontWeight = FontWeight.Bold) }
                Spacer(Modifier.width(2.dp))
                IconBtn(Ic.close, "Ignorar", tint = C.dim) { hidden = true }
            }
        }
        if (scan.pages.isEmpty()) {
            Column(Modifier.weight(1f).fillMaxWidth(), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
                Text("Sem páginas. Toque em Adicionar.", color = C.dim, fontSize = 14.sp)
            }
        } else {
            PageGrid(scan, store, Modifier.weight(1f), onOpen = onOpenPage, onMove = { from, to ->
                val l = scan.pages.toMutableList(); val p = l.removeAt(from); l.add(to, p); onUpdate(scan.copy(pages = l))
            })
            Text("Segure e arraste para mudar a ordem · toque para abrir", color = C.dim, fontSize = 12.sp, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().padding(top = 6.dp))
        }
        Row(Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 10.dp, bottom = 18.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ToolBtn(Ic.plus, "Adicionar", Modifier.weight(1f)) { adding = true }
            ToolBtn(Ic.crop, "Recortar", Modifier.weight(1f)) { if (scan.pages.isNotEmpty()) onCrop(0) }
            ToolBtn(Ic.look, "Visual", Modifier.weight(1f)) { if (scan.pages.isNotEmpty()) lookSheet = true }
            ToolBtn(Ic.pdf, "PDF", Modifier.weight(1f), primary = true) { if (scan.pages.isNotEmpty()) pdfSheet = true }
        }
    }
    if (adding) AddSheet(adders) { adding = false }
    if (renaming) RenameDialog(scan.name, onDone = { n -> renaming = false; if (!n.isNullOrBlank()) onUpdate(scan.copy(name = n.trim())) })
    if (deleting) AlertDialog(
        onDismissRequest = { deleting = false },
        title = { Text("Excluir este documento?") },
        text = { Text("Sai do Thoth. PDFs já salvos e as fotos da galeria continuam onde estão.") },
        confirmButton = { TextButton(onClick = { deleting = false; onDeleteDoc() }) { Text("Excluir", color = C.warn) } },
        dismissButton = { TextButton(onClick = { deleting = false }) { Text("Cancelar", color = C.text) } },
        containerColor = C.raised,
    )
    if (lookSheet) LookSheet(scan, store, onPick = { onUpdate(scan.copy(look = it)); lookSheet = false }, onDismiss = { lookSheet = false })
    if (pdfSheet) PdfSheet(scan, store, onLook = { onUpdate(scan.copy(look = it)) }, onDismiss = { pdfSheet = false }, onMessage = onMessage)
}

/** Grid of pages; hold and drag one to move it. */
@Composable
private fun PageGrid(scan: Scan, store: Store, modifier: Modifier, onOpen: (Int) -> Unit, onMove: (Int, Int) -> Unit) {
    val scroll = rememberScrollState()
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current
    val order = remember(scan.pages) { mutableStateListOf<Page>().apply { addAll(scan.pages) } }
    var dragging by remember { mutableStateOf<String?>(null) }
    var dragStart by remember { mutableIntStateOf(-1) }
    var drag by remember { mutableStateOf(Offset.Zero) }
    var viewport by remember { mutableStateOf(IntSize.Zero) }

    BoxWithConstraints(modifier.fillMaxWidth().onSizeChanged { viewport = it }.verticalScroll(scroll, enabled = dragging == null)) {
        val gap = with(density) { 12.dp.toPx() }
        val pad = with(density) { 16.dp.toPx() }
        val labelH = with(density) { 22.dp.toPx() }
        val cw = (with(density) { maxWidth.toPx() } - pad * 2 - gap * 2) / 3f
        val ch = cw * 1.3f
        val rowH = ch + labelH + gap
        val rows = (order.size + 2) / 3
        fun base(i: Int) = Offset(pad + (i % 3) * (cw + gap), gap / 2 + (i / 3) * rowH)
        Box(Modifier.fillMaxWidth().height(with(density) { (rows * rowH + gap).toDp() })) {
            order.forEachIndexed { i, p ->
                val isDrag = p.file == dragging
                val target = base(i)
                val anim by animateIntOffsetAsState(IntOffset(target.x.roundToInt(), target.y.roundToInt()), label = "page")
                val pos = if (isDrag) IntOffset((target.x + drag.x).roundToInt(), (target.y + drag.y).roundToInt()) else anim
                Column(
                    Modifier.offset { pos }.width(with(density) { cw.toDp() })
                        .graphicsLayer { if (isDrag) { scaleX = 1.06f; scaleY = 1.06f; shadowElevation = 16f } }
                        .pointerInput(p.file) { detectTapGestures(onTap = { onOpen(order.indexOf(p)) }) }
                        .pointerInput(p.file) {
                            detectDragGesturesAfterLongPress(
                                onDragStart = { dragging = p.file; dragStart = order.indexOf(p); drag = Offset.Zero },
                                onDrag = { change, amount ->
                                    change.consume()
                                    drag += amount
                                    val cur = order.indexOf(p)
                                    val c = base(cur) + drag + Offset(cw / 2, ch / 2)
                                    val col = ((c.x - pad) / (cw + gap)).toInt().coerceIn(0, 2)
                                    val row = ((c.y) / rowH).toInt().coerceAtLeast(0)
                                    val to = (row * 3 + col).coerceIn(0, order.size - 1)
                                    if (to != cur) {
                                        val before = base(cur); order.removeAt(cur); order.add(to, p)
                                        drag += before - base(to)
                                    }
                                    // scroll when the page is held near the top or bottom edge
                                    val yOnScreen = base(order.indexOf(p)).y + drag.y - scroll.value
                                    if (yOnScreen > viewport.height - ch * 0.8f) scope.launch { val d = scroll.scrollBy(18f); drag += Offset(0f, d) }
                                    else if (yOnScreen < ch * 0.1f) scope.launch { val d = scroll.scrollBy(-18f); drag += Offset(0f, d) }
                                },
                                onDragEnd = {
                                    val end = order.indexOf(p); val from = dragStart
                                    dragging = null; drag = Offset.Zero
                                    if (from >= 0 && end != from) onMove(from, end)
                                },
                                onDragCancel = { dragging = null; drag = Offset.Zero; order.clear(); order.addAll(scan.pages) },
                            )
                        },
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    PageImage(
                        store, scan, p, Photos.THUMB,
                        Modifier.fillMaxWidth().height(with(density) { ch.toDp() }).clip(RoundedCornerShape(8.dp)).background(C.surface)
                            .border(2.dp, if (isDrag) C.accent else Color.Transparent, RoundedCornerShape(8.dp)),
                        scale = ContentScale.Crop,
                    )
                    Text("${i + 1}", color = C.dim, fontSize = 12.sp, fontWeight = FontWeight.Medium, modifier = Modifier.padding(top = 4.dp))
                }
            }
        }
    }
}

@Composable
private fun RenameDialog(name: String, onDone: (String?) -> Unit) {
    var text by remember { mutableStateOf(name) }
    AlertDialog(
        onDismissRequest = { onDone(null) },
        title = { Text("Nome do documento") },
        text = {
            OutlinedTextField(
                value = text, onValueChange = { text = it }, singleLine = true,
                colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = C.accent, cursorColor = C.accent),
            )
        },
        confirmButton = { TextButton(onClick = { onDone(text) }) { Text("Salvar", color = C.accent) } },
        dismissButton = { TextButton(onClick = { onDone(null) }) { Text("Cancelar", color = C.text) } },
        containerColor = C.raised,
    )
}

// ==================================================================== look and PDF

@Composable
private fun LookChoices(scan: Scan, store: Store, chosen: Look, onPick: (Look) -> Unit) {
    val first = scan.pages.first()
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Look.entries.forEach { l ->
            Column(
                Modifier.weight(1f).clip(RoundedCornerShape(12.dp)).background(C.bg)
                    .border(2.dp, if (l == chosen) C.accent else C.line, RoundedCornerShape(12.dp)).clickable { onPick(l) }.padding(8.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                PageImage(store, scan, first, 420, Modifier.fillMaxWidth().aspectRatio(1f).clip(RoundedCornerShape(6.dp)), scale = ContentScale.Crop, look = l)
                Text(l.label, color = C.text, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center, modifier = Modifier.padding(top = 8.dp))
            }
        }
    }
}

@Composable
private fun LookSheet(scan: Scan, store: Store, onPick: (Look) -> Unit, onDismiss: () -> Unit) {
    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = C.surface, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Column(Modifier.padding(horizontal = 20.dp).padding(bottom = 28.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Text("Visual das páginas", color = C.text, fontSize = 20.sp, fontWeight = FontWeight.Bold)
            LookChoices(scan, store, scan.look, onPick)
            Text(
                "\"Recuperar tinta\" deixa legível o que está apagado e tira as manchas amarelas, sem branquear o papel a ponto de sumir com a tinta fraca. Vale para todas as páginas.",
                color = C.dim, fontSize = 12.sp, lineHeight = 17.sp,
            )
        }
    }
}

@Composable
private fun PdfSheet(scan: Scan, store: Store, onLook: (Look) -> Unit, onDismiss: () -> Unit, onMessage: (String) -> Unit) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var look by remember { mutableStateOf(scan.look) }
    var size by remember { mutableStateOf(Photos.Size.NORMAL) }
    var progress by remember { mutableStateOf<String?>(null) }
    fun go(share: Boolean) {
        if (progress != null) return
        if (look != scan.look) onLook(look)
        val s = scan.copy(look = look)
        progress = "Preparando…"
        scope.launch {
            try {
                val uri = withContext(Dispatchers.Default) {
                    Photos.exportPdf(ctx, store, s, look, size) { n -> scope.launch { progress = "Página $n de ${s.pages.size}…" } }
                }
                progress = null; onDismiss()
                if (share) {
                    val send = Intent(Intent.ACTION_SEND).setType("application/pdf").putExtra(Intent.EXTRA_STREAM, uri).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    ctx.startActivity(Intent.createChooser(send, "Enviar PDF"))
                } else {
                    onMessage("Salvo em Downloads/Thoth")
                    try { ctx.startActivity(Intent(Intent.ACTION_VIEW).setDataAndType(uri, "application/pdf").addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)) }
                    catch (e: ActivityNotFoundException) { }
                }
            } catch (e: Throwable) {
                progress = null; onMessage("Não consegui gerar o PDF: ${e.message ?: e.javaClass.simpleName}")
            }
        }
    }
    ModalBottomSheet(onDismissRequest = { if (progress == null) onDismiss() }, containerColor = C.surface, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Column(Modifier.padding(horizontal = 20.dp).padding(bottom = 28.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            Text("Gerar PDF", color = C.text, fontSize = 20.sp, fontWeight = FontWeight.Bold)
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Visual das páginas", color = C.dim, fontSize = 13.sp, fontWeight = FontWeight.Medium)
                LookChoices(scan, store, look) { look = it }
            }
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Tamanho do arquivo", color = C.dim, fontSize = 13.sp, fontWeight = FontWeight.Medium)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Photos.Size.entries.forEach { s ->
                        val per = if (s == Photos.Size.NORMAL) 0.4f else 0.9f
                        Column(
                            Modifier.weight(1f).height(56.dp).clip(RoundedCornerShape(12.dp)).background(C.bg)
                                .border(2.dp, if (s == size) C.accent else C.line, RoundedCornerShape(12.dp)).clickable { size = s },
                            horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center,
                        ) {
                            Text(s.label, color = C.text, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                            Text("cerca de ${maxOf(1, (scan.pages.size * per).roundToInt())} MB", color = C.dim, fontSize = 11.sp)
                        }
                    }
                }
            }
            val p = progress
            if (p != null) Row(Modifier.fillMaxWidth().height(54.dp), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
                CircularProgressIndicator(color = C.accent, strokeWidth = 2.dp, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(12.dp)); Text(p, color = C.text, fontSize = 14.sp)
            } else Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Box(Modifier.weight(1f).height(54.dp).clip(RoundedCornerShape(14.dp)).border(1.dp, C.line, RoundedCornerShape(14.dp)).clickable { go(false) }, contentAlignment = Alignment.Center) {
                    Text("Salvar", color = C.text, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                }
                Box(Modifier.weight(1.4f).height(54.dp).clip(RoundedCornerShape(14.dp)).background(C.accent).clickable { go(true) }, contentAlignment = Alignment.Center) {
                    Text("Compartilhar", color = C.onAccent, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

// ==================================================================== one page, full screen

@Composable
private fun ViewScreen(scan: Scan, store: Store, start: Int, onUpdate: (Scan) -> Unit, onBack: () -> Unit, onCrop: (Int) -> Unit) {
    val pager = rememberPagerState(initialPage = start) { scan.pages.size }
    var holdOriginal by remember { mutableStateOf(false) }
    var confirm by remember { mutableStateOf(false) }
    val cur = pager.currentPage.coerceIn(0, scan.pages.size - 1)
    Column(Modifier.fillMaxSize().background(Color(0xFF0B0C0D))) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            IconBtn(Ic.back, "Voltar", onClick = onBack)
            Text("Página ${cur + 1} de ${scan.pages.size}", color = C.text, fontSize = 17.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f), textAlign = TextAlign.Center)
            Spacer(Modifier.width(44.dp))
        }
        HorizontalPager(state = pager, modifier = Modifier.weight(1f).fillMaxWidth(), beyondViewportPageCount = 1) { i ->
            val p = scan.pages[i]
            var scale by remember { mutableFloatStateOf(1f) }
            var offset by remember { mutableStateOf(Offset.Zero) }
            Box(
                Modifier.fillMaxSize().clipToBounds()
                    .pointerInput(Unit) {
                        detectTransformGestures { _, pan, zoom, _ ->
                            scale = (scale * zoom).coerceIn(1f, 6f); offset = if (scale == 1f) Offset.Zero else offset + pan
                        }
                    }
                    .pointerInput(Unit) { detectTapGestures(onDoubleTap = { if (scale > 1f) { scale = 1f; offset = Offset.Zero } else scale = 2.5f }) },
            ) {
                Box(Modifier.fillMaxSize().padding(12.dp).graphicsLayer { scaleX = scale; scaleY = scale; translationX = offset.x; translationY = offset.y }) {
                    PageImage(store, scan, p, Photos.PREVIEW, Modifier.fillMaxSize(), look = if (holdOriginal && i == cur) Look.ORIGINAL else scan.look)
                }
            }
        }
        Box(Modifier.fillMaxWidth().padding(vertical = 6.dp), contentAlignment = Alignment.Center) {
            Box(
                Modifier.clip(RoundedCornerShape(50)).background(if (holdOriginal) C.accent else C.surface)
                    .pointerInput(Unit) { detectTapGestures(onPress = { holdOriginal = true; tryAwaitRelease(); holdOriginal = false }) }
                    .padding(horizontal = 16.dp, vertical = 8.dp),
            ) { Text("Segure para ver sem o visual", color = if (holdOriginal) C.onAccent else C.text, fontSize = 13.sp) }
        }
        Row(Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 18.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ToolBtn(Ic.crop, "Recortar", Modifier.weight(1f)) { onCrop(cur) }
            ToolBtn(Ic.rotate, "Girar", Modifier.weight(1f)) {
                val l = scan.pages.toMutableList(); val p = l[cur]
                l[cur] = p.copy(rotation = (p.rotation + 90) % 360, crop = p.crop?.let { rotateQuad(it) }); onUpdate(scan.copy(pages = l))
            }
            ToolBtn(Ic.trash, "Excluir", Modifier.weight(1f), tint = C.warn) { confirm = true }
        }
    }
    if (confirm) AlertDialog(
        onDismissRequest = { confirm = false },
        title = { Text("Excluir a página ${cur + 1}?") },
        text = { Text("Sai só deste documento. A foto da galeria e PDFs já salvos continuam.") },
        confirmButton = {
            TextButton(onClick = {
                confirm = false
                val l = scan.pages.toMutableList(); l.removeAt(cur); onUpdate(scan.copy(pages = l))
                if (l.isEmpty()) onBack()
            }) { Text("Excluir", color = C.warn) }
        },
        dismissButton = { TextButton(onClick = { confirm = false }) { Text("Cancelar", color = C.text) } },
        containerColor = C.raised,
    )
}

/** The crop follows the photo when it turns 90° clockwise. */
private fun rotateQuad(q: Quad): Quad {
    // point (x, y) → (1 - y, x); corners shift so top-left stays first
    val pts = (0..3).map { i -> (1f - q.y(i)) to q.x(i) }
    val order = listOf(3, 0, 1, 2)
    return Quad(order.flatMap { listOf(pts[it].first, pts[it].second) })
}

// ==================================================================== crop

@Composable
private fun CropScreen(scan: Scan, store: Store, index: Int, onUpdate: (Scan) -> Unit, onIndex: (Int) -> Unit, onDone: () -> Unit) {
    val scope = rememberCoroutineScope()
    val page = scan.pages[index]
    val photo by produceState<Bitmap?>(null, page.file, page.rotation) {
        value = withContext(Dispatchers.IO) { runCatching { Photos.load(store.pageFile(scan, page), page.rotation, 1400) }.getOrNull() }
    }
    var quad by remember(page.file, page.rotation) { mutableStateOf(page.crop ?: Quad.FULL) }
    var finding by remember { mutableStateOf(false) }
    var confirm by remember { mutableStateOf(false) }
    var box by remember { mutableStateOf(IntSize.Zero) }

    fun save(next: (() -> Unit)? = null) {
        val l = scan.pages.toMutableList()
        l[index] = page.copy(crop = if (Detect.isWhole(quad)) null else quad)
        onUpdate(scan.copy(pages = l)); next?.invoke()
    }

    Column(Modifier.fillMaxSize().background(Color(0xFF0B0C0D))) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            IconBtn(Ic.close, "Cancelar", onClick = onDone)
            IconBtn(Ic.left, "Página anterior", tint = if (index > 0) C.text else C.line) { if (index > 0) save { onIndex(index - 1) } }
            Text("Página ${index + 1} de ${scan.pages.size}", color = C.text, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f), textAlign = TextAlign.Center)
            IconBtn(Ic.right, "Próxima página", tint = if (index < scan.pages.size - 1) C.text else C.line) { if (index < scan.pages.size - 1) save { onIndex(index + 1) } }
            Box(Modifier.clip(RoundedCornerShape(12.dp)).background(C.accent).clickable { save(onDone) }.padding(horizontal = 16.dp, vertical = 9.dp)) {
                Text("Pronto", color = C.onAccent, fontSize = 15.sp, fontWeight = FontWeight.Bold)
            }
        }
        Box(Modifier.weight(1f).fillMaxWidth().padding(14.dp).onSizeChanged { box = it }, contentAlignment = Alignment.Center) {
            val b = photo
            if (b == null) CircularProgressIndicator(color = C.accent, strokeWidth = 2.dp, modifier = Modifier.size(24.dp))
            else {
                // where the photo sits inside the box (fitted)
                val s = minOf(box.width / b.width.toFloat(), box.height / b.height.toFloat())
                val iw = b.width * s; val ih = b.height * s
                val ox = (box.width - iw) / 2; val oy = (box.height - ih) / 2
                Image(b.asImageBitmap(), null, Modifier.fillMaxSize(), contentScale = ContentScale.Fit)
                var dragIdx by remember { mutableIntStateOf(-1) }
                androidx.compose.foundation.Canvas(
                    Modifier.fillMaxSize().pointerInput(b, box) {
                        detectDragGestures(
                            onDragStart = { pt ->
                                dragIdx = (0..3).minByOrNull { i -> hypot(pt.x - (ox + quad.x(i) * iw), pt.y - (oy + quad.y(i) * ih)) }
                                    ?.takeIf { i -> hypot(pt.x - (ox + quad.x(i) * iw), pt.y - (oy + quad.y(i) * ih)) < 140f } ?: -1
                            },
                            onDrag = { change, amount ->
                                if (dragIdx >= 0) {
                                    change.consume()
                                    val l = quad.pts.toMutableList()
                                    l[dragIdx * 2] = (l[dragIdx * 2] + amount.x / iw).coerceIn(0f, 1f)
                                    l[dragIdx * 2 + 1] = (l[dragIdx * 2 + 1] + amount.y / ih).coerceIn(0f, 1f)
                                    val nq = Quad(l); if (Detect.convex(nq)) quad = nq
                                }
                            },
                            onDragEnd = { dragIdx = -1 },
                        )
                    },
                ) {
                    val pts = (0..3).map { Offset(ox + quad.x(it) * iw, oy + quad.y(it) * ih) }
                    val path = Path().apply { moveTo(pts[0].x, pts[0].y); for (i in 1..3) lineTo(pts[i].x, pts[i].y); close() }
                    drawPath(path, Color(0x2286B7E8))
                    drawPath(path, C.accent, style = Stroke(width = 5f))
                    pts.forEachIndexed { i, pt ->
                        drawCircle(Color(0xFF121315), radius = 30f, center = pt)
                        drawCircle(C.accent, radius = 30f, center = pt, style = Stroke(width = 7f))
                        if (i == dragIdx) drawCircle(C.accent.copy(alpha = 0.35f), radius = 60f, center = pt)
                    }
                }
            }
            if (finding) Box(Modifier.align(Alignment.TopCenter).clip(RoundedCornerShape(10.dp)).background(C.raised).padding(horizontal = 14.dp, vertical = 8.dp)) {
                Text("Procurando a folha…", color = C.text, fontSize = 13.sp)
            }
        }
        Text("Arraste as bolinhas até os cantos da folha. A página sai reta e sem a mesa em volta.", color = C.dim, fontSize = 12.sp, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp))
        Row(Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 10.dp, bottom = 18.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ToolBtn(Ic.auto, "Automático", Modifier.weight(1f)) {
                finding = true
                scope.launch {
                    val q = withContext(Dispatchers.Default) { Photos.findPage(store, scan, page) }
                    finding = false
                    if (q != null) quad = q
                }
            }
            ToolBtn(Ic.full, "Página toda", Modifier.weight(1f)) { quad = Quad.FULL }
            ToolBtn(Ic.rotate, "Girar", Modifier.weight(1f)) {
                val l = scan.pages.toMutableList()
                l[index] = page.copy(rotation = (page.rotation + 90) % 360, crop = (if (Detect.isWhole(quad)) null else quad)?.let { rotateQuad(it) })
                onUpdate(scan.copy(pages = l))
            }
            ToolBtn(Ic.trash, "Excluir", Modifier.weight(1f), tint = C.warn) { confirm = true }
        }
    }
    if (confirm) AlertDialog(
        onDismissRequest = { confirm = false },
        title = { Text("Excluir a página ${index + 1}?") },
        text = { Text("Sai só deste documento. A foto da galeria e PDFs já salvos continuam.") },
        confirmButton = {
            TextButton(onClick = {
                confirm = false
                val l = scan.pages.toMutableList(); l.removeAt(index); onUpdate(scan.copy(pages = l))
                if (l.isEmpty()) onDone() else onIndex(index.coerceAtMost(l.size - 1))
            }) { Text("Excluir", color = C.warn) }
        },
        dismissButton = { TextButton(onClick = { confirm = false }) { Text("Cancelar", color = C.text) } },
        containerColor = C.raised,
    )
}
