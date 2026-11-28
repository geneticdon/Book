package com.genetic.book

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Environment
import android.os.ParcelFileDescriptor
import android.provider.OpenableColumns
import android.provider.Settings
import android.text.StaticLayout
import android.text.TextPaint
import android.view.GestureDetector
import android.view.MotionEvent
import android.view.View
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.*
import androidx.compose.runtime.snapshots.SnapshotStateList
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import java.net.URLDecoder
import java.util.zip.ZipInputStream
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

val Cream = Color(0xFFF3E6C8)
val Gold = Color(0xFFC98A3B)
val Muted = Color(0xFFB89B72)

data class BookItem(val title: String, val path: String, val type: String)

class Prefs {
    var effect by mutableStateOf("3D")
    var theme by mutableStateOf("Light")
    var dim by mutableFloatStateOf(0f)
    var fontSize by mutableIntStateOf(18)

    fun paperBg(): Color = when (theme) {
        "Sepia" -> Color(0xFFF0E0B8)
        "Night" -> Color(0xFF14110E)
        else -> Color(0xFFFAF6EC)
    }

    fun textColor(): Color = when (theme) {
        "Sepia" -> Color(0xFF4A3520)
        "Night" -> Color(0xFFD8CBB0)
        else -> Color(0xFF222222)
    }

    fun pdfFilter(): ColorFilter? = when (theme) {
        "Sepia" -> ColorFilter.colorMatrix(
            ColorMatrix(
                floatArrayOf(
                    0.393f, 0.769f, 0.189f, 0f, 0f,
                    0.349f, 0.686f, 0.168f, 0f, 0f,
                    0.272f, 0.534f, 0.131f, 0f, 0f,
                    0f, 0f, 0f, 1f, 0f
                )
            )
        )
        "Night" -> ColorFilter.colorMatrix(
            ColorMatrix(
                floatArrayOf(
                    -0.9f, 0f, 0f, 0f, 230f,
                    0f, -0.9f, 0f, 0f, 225f,
                    0f, 0f, -0.9f, 0f, 215f,
                    0f, 0f, 0f, 1f, 0f
                )
            )
        )
        else -> null
    }
}

class MainActivity : ComponentActivity() {
    private var resumeTick by mutableIntStateOf(0)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
        )
        setContent {
            MaterialTheme(colorScheme = darkColorScheme()) { App(resumeTick) }
        }
    }

    override fun onResume() {
        super.onResume()
        resumeTick++
    }
}

fun Modifier.glass(shape: Shape = RoundedCornerShape(22.dp)): Modifier = this
    .clip(shape)
    .background(Brush.linearGradient(listOf(Color(0x33FFFFFF), Color(0x0DFFFFFF))))
    .border(1.dp, Brush.linearGradient(listOf(Color(0x66FFFFFF), Color(0x11FFFFFF))), shape)

/* ---------- Storage ---------- */

fun fileName(context: Context, uri: Uri): String {
    var name = "Book"
    try {
        context.contentResolver.query(uri, null, null, null, null)?.use { c ->
            val i = c.getColumnIndex(OpenableColumns.DISPLAY_NAME)
            if (i >= 0 && c.moveToFirst()) name = c.getString(i)
        }
    } catch (_: Exception) {
    }
    return name
}

fun typeOf(name: String): String = when (name.substringAfterLast('.', "").lowercase()) {
    "pdf" -> "PDF"
    "epub" -> "EPUB"
    "cbz", "cbr" -> "Comic"
    "txt" -> "Text"
    else -> "Other"
}

fun copyIntoApp(context: Context, uri: Uri): BookItem? {
    return try {
        val name = fileName(context, uri)
        val dir = File(context.filesDir, "books")
        dir.mkdirs()
        val safe = name.replace('/', '_').replace('\\', '_')
        val dest = File(dir, "${System.currentTimeMillis()}_$safe")
        context.contentResolver.openInputStream(uri)?.use { input ->
            dest.outputStream().use { out -> input.copyTo(out) }
        } ?: return null
        BookItem(name, dest.absolutePath, typeOf(name))
    } catch (e: Throwable) {
        null
    }
}

fun saveBooks(c: Context, books: List<BookItem>) {
    c.getSharedPreferences("book", Context.MODE_PRIVATE).edit()
        .putString("list", books.joinToString("\n") { it.path + "\t" + it.title })
        .apply()
}

fun loadBooks(c: Context): List<BookItem> {
    val s = c.getSharedPreferences("book", Context.MODE_PRIVATE).getString("list", "") ?: ""
    return s.lines().filter { it.contains('\t') }.mapNotNull {
        val p = it.split('\t')
        if (File(p[0]).exists()) BookItem(p[1], p[0], typeOf(p[1])) else null
    }
}

fun loadHidden(c: Context): MutableSet<String> {
    val s = c.getSharedPreferences("hidden", Context.MODE_PRIVATE).getStringSet("set", emptySet())
    return HashSet(s ?: emptySet())
}

fun saveHidden(c: Context, set: Set<String>) {
    c.getSharedPreferences("hidden", Context.MODE_PRIVATE).edit()
        .putStringSet("set", HashSet(set)).apply()
}

fun hideBook(c: Context, b: BookItem) {
    val h = loadHidden(c)
    h.add(b.path)
    saveHidden(c, h)
    if (b.path.startsWith(c.filesDir.absolutePath)) File(b.path).delete()
}

fun savePos(c: Context, key: String, v: Int) {
    c.getSharedPreferences("pos", Context.MODE_PRIVATE).edit().putInt(key, v).apply()
}

fun loadPos(c: Context, key: String): Int =
    c.getSharedPreferences("pos", Context.MODE_PRIVATE).getInt(key, 0)

fun saveProgress(c: Context, path: String, f: Float) {
    c.getSharedPreferences("prog", Context.MODE_PRIVATE).edit()
        .putFloat(path, f.coerceIn(0f, 1f)).apply()
}

fun loadProgress(c: Context, path: String): Float =
    c.getSharedPreferences("prog", Context.MODE_PRIVATE).getFloat(path, 0f)

fun setLast(c: Context, path: String) {
    c.getSharedPreferences("app", Context.MODE_PRIVATE).edit().putString("last", path).apply()
}

fun getLast(c: Context): String? =
    c.getSharedPreferences("app", Context.MODE_PRIVATE).getString("last", null)

fun loadBookmarks(c: Context, key: String): List<Int> {
    val s = c.getSharedPreferences("bm", Context.MODE_PRIVATE).getString(key, "") ?: ""
    return s.split(",").mapNotNull { it.toIntOrNull() }
}

fun saveBookmarks(c: Context, key: String, list: List<Int>) {
    c.getSharedPreferences("bm", Context.MODE_PRIVATE).edit()
        .putString(key, list.joinToString(",")).apply()
}

fun hasStorageAccess(c: Context): Boolean =
    if (Build.VERSION.SDK_INT >= 30) Environment.isExternalStorageManager()
    else c.checkSelfPermission(Manifest.permission.READ_EXTERNAL_STORAGE) == PackageManager.PERMISSION_GRANTED

fun scanStorage(): List<File> {
    val root = Environment.getExternalStorageDirectory()
    val out = ArrayList<File>()
    fun walk(d: File, depth: Int) {
        if (depth > 8) return
        val list = d.listFiles() ?: return
        for (f in list) {
            val n = f.name
            if (n.startsWith(".")) continue
            if (f.isDirectory) {
                if (depth == 0 && n.equals("Android", true)) continue
                walk(f, depth + 1)
            } else {
                val ext = n.substringAfterLast('.', "").lowercase()
                if ((ext == "pdf" || ext == "epub" || ext == "cbz") && f.length() > 0) out.add(f)
            }
        }
    }
    walk(root, 0)
    return out
}

/* ---------- Covers ---------- */

val coverLock = Mutex()

fun pdfCover(path: String): Bitmap? {
    return try {
        val pfd = ParcelFileDescriptor.open(File(path), ParcelFileDescriptor.MODE_READ_ONLY)
        val r = PdfRenderer(pfd)
        try {
            if (r.pageCount == 0) {
                null
            } else {
                val p = r.openPage(0)
                try {
                    val w = 360
                    val h = (w.toFloat() * p.height / p.width).toInt()
                    val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
                    bmp.eraseColor(android.graphics.Color.WHITE)
                    p.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                    bmp
                } finally {
                    p.close()
                }
            }
        } finally {
            r.close()
            pfd.close()
        }
    } catch (e: Throwable) {
        null
    }
}

fun epubCover(path: String): Bitmap? {
    return try {
        var result: Bitmap? = null
        ZipInputStream(File(path).inputStream()).use { zip ->
            var e = zip.nextEntry
            while (e != null && result == null) {
                val l = e.name.lowercase()
                if (!e.isDirectory && l.contains("cover") &&
                    (l.endsWith(".jpg") || l.endsWith(".jpeg") || l.endsWith(".png"))
                ) {
                    val bytes = zip.readBytes()
                    val o = BitmapFactory.Options()
                    o.inJustDecodeBounds = true
                    BitmapFactory.decodeByteArray(bytes, 0, bytes.size, o)
                    var s = 1
                    while (o.outWidth / s > 800) s *= 2
                    val o2 = BitmapFactory.Options()
                    o2.inSampleSize = s
                    result = BitmapFactory.decodeByteArray(bytes, 0, bytes.size, o2)
                }
                e = zip.nextEntry
            }
        }
        result
    } catch (e: Throwable) {
        null
    }
}

fun loadCover(c: Context, b: BookItem): Bitmap? {
    val dir = File(c.cacheDir, "covers")
    dir.mkdirs()
    val f = File(b.path)
    val cf = File(dir, "${b.path.hashCode()}_${f.length()}_${f.lastModified()}.jpg")
    if (cf.exists()) {
        val cached = BitmapFactory.decodeFile(cf.absolutePath)
        if (cached != null) return cached
    }
    val bmp = when (b.type) {
        "PDF" -> pdfCover(b.path)
        "EPUB" -> epubCover(b.path)
        else -> null
    } ?: return null
    try {
        cf.outputStream().use { bmp.compress(Bitmap.CompressFormat.JPEG, 85, it) }
    } catch (_: Throwable) {
    }
    return bmp
}

@Composable
fun rememberCover(b: BookItem): State<Bitmap?> {
    val context = LocalContext.current
    return produceState<Bitmap?>(null, b.path) {
        value = withContext(Dispatchers.IO) { coverLock.withLock { loadCover(context, b) } }
    }
}

/* ---------- App ---------- */

@Composable
fun App(resumeTick: Int) {
    val context = LocalContext.current
    val prefs = remember { Prefs() }
    var showSplash by remember { mutableStateOf(true) }
    var reading by remember { mutableStateOf<BookItem?>(null) }
    val books = remember { mutableStateListOf<BookItem>().apply { addAll(loadBooks(context)) } }
    var access by remember { mutableStateOf(hasStorageAccess(context)) }
    var scanning by remember { mutableStateOf(false) }
    var scanTick by remember { mutableIntStateOf(0) }

    val permLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        scanTick++
    }

    LaunchedEffect(Unit) {
        delay(3000)
        showSplash = false
    }

    LaunchedEffect(resumeTick, scanTick) {
        access = hasStorageAccess(context)
        if (access) {
            scanning = true
            val found = withContext(Dispatchers.IO) {
                try { scanStorage() } catch (e: Throwable) { emptyList() }
            }
            val hidden = loadHidden(context)
            val have = books.map { it.path }.toHashSet()
            var changed = false
            found.forEach { f ->
                if (f.absolutePath !in hidden && f.absolutePath !in have) {
                    books.add(BookItem(f.name, f.absolutePath, typeOf(f.name)))
                    changed = true
                }
            }
            val gone = books.filter { !File(it.path).exists() }
            if (gone.isNotEmpty()) {
                books.removeAll(gone)
                changed = true
            }
            if (changed) {
                val sorted = books.sortedBy { it.title.lowercase() }
                books.clear()
                books.addAll(sorted)
                saveBooks(context, books)
            }
            scanning = false
        }
    }

    val requestAccess: () -> Unit = {
        if (Build.VERSION.SDK_INT >= 30) {
            try {
                context.startActivity(
                    Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION, Uri.parse("package:" + context.packageName))
                )
            } catch (e: Exception) {
                try {
                    context.startActivity(Intent(Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION))
                } catch (_: Exception) {
                }
            }
        } else {
            permLauncher.launch(Manifest.permission.READ_EXTERNAL_STORAGE)
        }
    }

    val r = reading
    if (showSplash) {
        Splash()
    } else if (r != null) {
        if (r.type == "PDF") PdfReader(r, prefs) { reading = null }
        else if (r.type == "EPUB") EpubReader(r, prefs) { reading = null }
        else TextReader(r, prefs) { reading = null }
    } else {
        Library(books, scanning, access, requestAccess) { b ->
            when (b.type) {
                "PDF", "EPUB", "Text" -> {
                    setLast(context, b.path)
                    reading = b
                }
                else -> Toast.makeText(context, "এই format-এর reader পরের ধাপে আসছে", Toast.LENGTH_SHORT).show()
            }
        }
    }
}

@Composable
fun VintageBook() {
    val t = rememberInfiniteTransition(label = "book")
    val flip by t.animateFloat(
        0f, -180f,
        infiniteRepeatable(tween(2400, easing = FastOutSlowInEasing), RepeatMode.Restart),
        label = "flip"
    )
    val bob by t.animateFloat(
        -6f, 6f,
        infiniteRepeatable(tween(2000, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "bob"
    )
    val pageShape = RoundedCornerShape(2.dp, 8.dp, 8.dp, 2.dp)
    Box(
        Modifier
            .size(200.dp, 260.dp)
            .graphicsLayer { translationY = bob * density }
    ) {
        Box(
            Modifier
                .fillMaxSize()
                .clip(RoundedCornerShape(6.dp, 14.dp, 14.dp, 6.dp))
                .background(Brush.verticalGradient(listOf(Color(0xFF6B3F1F), Color(0xFF3E2210))))
        )
        Box(
            Modifier
                .fillMaxSize()
                .padding(start = 12.dp, top = 9.dp, bottom = 9.dp, end = 9.dp)
                .background(Cream, pageShape)
                .drawBehind {
                    for (i in 1..9) {
                        val y = size.height * i / 10f
                        drawLine(
                            Color(0x33000000),
                            Offset(size.width * 0.14f, y),
                            Offset(size.width * 0.86f, y),
                            2f
                        )
                    }
                }
        )
        Box(
            Modifier
                .fillMaxSize()
                .padding(start = 12.dp, top = 9.dp, bottom = 9.dp, end = 9.dp)
                .graphicsLayer {
                    rotationY = flip
                    cameraDistance = 14f * density
                    transformOrigin = TransformOrigin(0f, 0.5f)
                }
                .background(Color(0xFFE6D2A6), pageShape)
        )
        Box(
            Modifier
                .width(14.dp)
                .fillMaxHeight()
                .background(Color(0xFF2B170B), RoundedCornerShape(6.dp, 0.dp, 0.dp, 6.dp))
        )
    }
}

@Composable
fun Splash() {
    Box(
        Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(Color(0xFF2A1B12), Color(0xFF0F0A07)))),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            VintageBook()
            Spacer(Modifier.height(36.dp))
            Text("Book", color = Cream, fontSize = 40.sp, fontFamily = FontFamily.Serif, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(6.dp))
            Text("তোমার বইয়ের জগৎ", color = Muted, fontSize = 15.sp)
        }
    }
}

/* ---------- Library ---------- */

@Composable
fun Library(
    books: SnapshotStateList<BookItem>,
    scanning: Boolean,
    access: Boolean,
    onRequestAccess: () -> Unit,
    onOpen: (BookItem) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val categories = listOf("All", "PDF", "EPUB", "Comic", "Text", "Other")
    var category by remember { mutableStateOf("All") }
    var query by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var toRemove by remember { mutableStateOf<BookItem?>(null) }
    val lastPath = remember { getLast(context) }
    val lastBook = books.firstOrNull { it.path == lastPath }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
        if (uris.isNotEmpty()) {
            scope.launch {
                busy = true
                val added = withContext(Dispatchers.IO) { uris.mapNotNull { copyIntoApp(context, it) } }
                added.forEach { nb ->
                    val dup = books.any { it.title == nb.title && File(it.path).length() == File(nb.path).length() }
                    if (dup) File(nb.path).delete() else books.add(nb)
                }
                saveBooks(context, books)
                busy = false
            }
        }
    }

    val shown = books.filter {
        (category == "All" || it.type == category) &&
                (query.isBlank() || it.title.contains(query.trim(), ignoreCase = true))
    }

    Box(
        Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(Color(0xFF2A1B12), Color(0xFF0F0A07))))
            .drawBehind {
                val c = Offset(size.width * 0.85f, size.height * 0.12f)
                drawCircle(
                    Brush.radialGradient(listOf(Color(0x55C98A3B), Color.Transparent), center = c, radius = size.width * 0.6f),
                    radius = size.width * 0.6f,
                    center = c
                )
            }
    ) {
        Column(
            Modifier
                .fillMaxSize()
                .systemBarsPadding()
                .padding(horizontal = 20.dp)
        ) {
            Spacer(Modifier.height(16.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("Book", color = Cream, fontSize = 38.sp, fontFamily = FontFamily.Serif, fontWeight = FontWeight.Bold)
                    Text(
                        if (busy) "বই যোগ হচ্ছে..." else if (scanning) "বই খোঁজা হচ্ছে..." else "আমার লাইব্রেরি · ${books.size} টি বই",
                        color = Muted, fontSize = 14.sp
                    )
                }
                Box(
                    Modifier
                        .glass(CircleShape)
                        .clickable { if (!busy) picker.launch(arrayOf("*/*")) }
                        .padding(horizontal = 20.dp, vertical = 10.dp)
                ) { Text("+", color = Cream, fontSize = 26.sp) }
            }
            Spacer(Modifier.height(14.dp))
            if (!access) {
                Box(
                    Modifier
                        .fillMaxWidth()
                        .glass()
                        .clickable(onClick = onRequestAccess)
                        .padding(16.dp)
                ) {
                    Text(
                        "ফোনের সব PDF আর EPUB নিজে নিজে যোগ করতে এখানে চাপো আর অনুমতি দাও",
                        color = Cream, fontSize = 14.sp
                    )
                }
                Spacer(Modifier.height(12.dp))
            }
            Row(
                Modifier
                    .fillMaxWidth()
                    .glass(RoundedCornerShape(50))
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("🔍", fontSize = 14.sp)
                Spacer(Modifier.width(10.dp))
                Box(Modifier.weight(1f)) {
                    if (query.isEmpty()) Text("বইয়ের নাম খুঁজুন...", color = Muted, fontSize = 14.sp)
                    BasicTextField(
                        value = query,
                        onValueChange = { query = it },
                        singleLine = true,
                        textStyle = TextStyle(color = Cream, fontSize = 14.sp),
                        cursorBrush = SolidColor(Gold),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                if (query.isNotEmpty()) {
                    Text(
                        "✕", color = Muted, fontSize = 14.sp,
                        modifier = Modifier.clickable { query = "" }.padding(start = 8.dp)
                    )
                }
            }
            Spacer(Modifier.height(12.dp))
            Row(
                Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                categories.forEach { c -> Chip(c, c == category) { category = c } }
            }
            Spacer(Modifier.height(16.dp))
            if (shown.isEmpty()) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text(
                        if (scanning) "বই খোঁজা হচ্ছে..."
                        else if (query.isNotBlank()) "কোনো বই পাওয়া যায়নি"
                        else "এখনো কোনো বই নেই।\nউপরের + চেপে বই যোগ করো।",
                        color = Muted, textAlign = TextAlign.Center, fontSize = 15.sp
                    )
                }
            } else {
                LazyVerticalGrid(
                    columns = GridCells.Fixed(2),
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                    contentPadding = PaddingValues(bottom = 24.dp)
                ) {
                    if (lastBook != null && category == "All" && query.isBlank()) {
                        item(span = { GridItemSpan(maxLineSpan) }) {
                            ContinueCard(lastBook) { onOpen(lastBook) }
                        }
                    }
                    items(shown, key = { it.path }) { b -> BookCard(b, { onOpen(b) }, { toRemove = b }) }
                }
            }
        }
    }

    val d = toRemove
    if (d != null) {
        AlertDialog(
            onDismissRequest = { toRemove = null },
            title = { Text("লাইব্রেরি থেকে সরাবে?") },
            text = { Text("${d.title}\n\nফোনের আসল ফাইল মুছবে না।") },
            confirmButton = {
                TextButton(onClick = {
                    hideBook(context, d)
                    books.remove(d)
                    saveBooks(context, books)
                    toRemove = null
                }) { Text("সরাও") }
            },
            dismissButton = { TextButton(onClick = { toRemove = null }) { Text("না") } }
        )
    }
}

@Composable
fun Chip(label: String, selected: Boolean, onClick: () -> Unit) {
    Box(
        Modifier
            .glass(RoundedCornerShape(50))
            .background(if (selected) Color(0x66C98A3B) else Color.Transparent)
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 8.dp)
    ) {
        Text(label, color = if (selected) Cream else Muted, fontSize = 13.sp)
    }
}

@Composable
fun ProgressBar(f: Float) {
    Box(
        Modifier
            .fillMaxWidth()
            .height(4.dp)
            .clip(RoundedCornerShape(2.dp))
            .background(Color(0x44FFFFFF))
    ) {
        Box(
            Modifier
                .fillMaxWidth(f.coerceIn(0f, 1f))
                .fillMaxHeight()
                .background(Gold)
        )
    }
}

@Composable
fun ContinueCard(b: BookItem, onClick: () -> Unit) {
    val context = LocalContext.current
    val cover by rememberCover(b)
    val prog = loadProgress(context, b.path)
    Row(
        Modifier
            .fillMaxWidth()
            .glass()
            .clickable(onClick = onClick)
            .padding(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            Modifier
                .width(54.dp)
                .height(76.dp)
                .clip(RoundedCornerShape(3.dp, 7.dp, 7.dp, 3.dp))
                .background(Color(0xFF6B3F1F))
        ) {
            val c = cover
            if (c != null) {
                Image(
                    bitmap = c.asImageBitmap(),
                    contentDescription = null,
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Crop
                )
            }
        }
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text("এখন পড়ছি", color = Gold, fontSize = 12.sp)
            Text(
                b.title.substringBeforeLast('.'), color = Cream, fontSize = 15.sp,
                maxLines = 2, overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.height(8.dp))
            ProgressBar(prog)
            Spacer(Modifier.height(4.dp))
            Text("${(prog * 100).toInt()}% পড়া হয়েছে", color = Muted, fontSize = 12.sp)
        }
    }
}

@Composable
fun BookCard(b: BookItem, onClick: () -> Unit, onRemove: () -> Unit) {
    val context = LocalContext.current
    val cover by rememberCover(b)
    val prog = loadProgress(context, b.path)
    val tint = when (b.type) {
        "PDF" -> Color(0xFFB5523B)
        "EPUB" -> Color(0xFF3B7A57)
        "Comic" -> Color(0xFF3B5FA8)
        "Text" -> Color(0xFF8A6D3B)
        else -> Color(0xFF6B5B7B)
    }
    Column(
        Modifier
            .glass()
            .padding(10.dp)
    ) {
        Box(
            Modifier
                .fillMaxWidth()
                .aspectRatio(0.7f)
                .clip(RoundedCornerShape(4.dp, 10.dp, 10.dp, 4.dp))
                .background(Brush.verticalGradient(listOf(tint, tint.copy(alpha = 0.6f))))
                .clickable(onClick = onClick)
        ) {
            val c = cover
            if (c != null) {
                Image(
                    bitmap = c.asImageBitmap(),
                    contentDescription = null,
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Crop
                )
            } else {
                Text(
                    b.type, color = Cream, fontSize = 22.sp, fontFamily = FontFamily.Serif,
                    fontWeight = FontWeight.Bold, modifier = Modifier.align(Alignment.Center)
                )
            }
            Box(
                Modifier
                    .width(12.dp)
                    .fillMaxHeight()
                    .background(Brush.horizontalGradient(listOf(Color(0x66000000), Color.Transparent)))
            )
            if (prog > 0.01f) {
                Box(
                    Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .padding(8.dp)
                ) { ProgressBar(prog) }
            }
            Box(
                Modifier
                    .align(Alignment.TopEnd)
                    .padding(6.dp)
                    .clip(CircleShape)
                    .background(Color(0x99000000))
                    .clickable(onClick = onRemove)
                    .padding(horizontal = 9.dp, vertical = 3.dp)
            ) { Text("✕", color = Cream, fontSize = 12.sp) }
        }
        Spacer(Modifier.height(8.dp))
        Text(
            b.title.substringBeforeLast('.'), color = Cream, fontSize = 13.sp,
            maxLines = 2, overflow = TextOverflow.Ellipsis
        )
    }
}

/* ---------- Reader frame ---------- */

@Composable
fun ReaderFrame(
    prefs: Prefs,
    counter: String,
    showFont: Boolean,
    onBack: () -> Unit,
    onPrev: () -> Unit,
    onNext: () -> Unit,
    progress: Float = 0f,
    onSeek: ((Float) -> Unit)? = null,
    bookmarks: List<Int>? = null,
    marked: Boolean = false,
    bookmarkLabel: (Int) -> String = { "" },
    onToggleBookmark: () -> Unit = {},
    onJumpBookmark: (Int) -> Unit = {},
    body: @Composable BoxScope.() -> Unit
) {
    var panel by remember { mutableStateOf(false) }
    var seek by remember { mutableStateOf<Float?>(null) }
    BackHandler { if (panel) panel = false else onBack() }

    Box(
        Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(Color(0xFF2A1B12), Color(0xFF0F0A07))))
    ) {
        Column(
            Modifier
                .fillMaxSize()
                .systemBarsPadding()
                .padding(12.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Chip("← ফিরে", false, onBack)
                Spacer(Modifier.weight(1f))
                Text(counter, color = Muted, fontSize = 13.sp)
                Spacer(Modifier.width(8.dp))
                if (bookmarks != null) {
                    Chip(if (marked) "★" else "☆", marked, onToggleBookmark)
                    Spacer(Modifier.width(8.dp))
                }
                Chip("⚙", panel) { panel = !panel }
            }
            Spacer(Modifier.height(10.dp))
            Box(
                Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(6.dp)),
                content = body
            )
            Spacer(Modifier.height(6.dp))
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier
                        .glass(RoundedCornerShape(50))
                        .clickable(onClick = onPrev)
                        .padding(horizontal = 22.dp, vertical = 6.dp)
                ) { Text("‹", color = Cream, fontSize = 24.sp) }
                if (onSeek != null) {
                    Slider(
                        value = (seek ?: progress).coerceIn(0f, 1f),
                        onValueChange = { seek = it },
                        onValueChangeFinished = {
                            seek?.let { onSeek(it) }
                            seek = null
                        },
                        modifier = Modifier
                            .weight(1f)
                            .padding(horizontal = 6.dp),
                        colors = SliderDefaults.colors(
                            thumbColor = Gold,
                            activeTrackColor = Gold,
                            inactiveTrackColor = Color(0x44FFFFFF)
                        )
                    )
                } else {
                    Spacer(Modifier.weight(1f))
                }
                Box(
                    Modifier
                        .glass(RoundedCornerShape(50))
                        .clickable(onClick = onNext)
                        .padding(horizontal = 22.dp, vertical = 6.dp)
                ) { Text("›", color = Cream, fontSize = 24.sp) }
            }
        }

        if (panel) {
            Column(
                Modifier
                    .align(Alignment.BottomCenter)
                    .padding(16.dp)
                    .background(Color(0xF01F150E), RoundedCornerShape(22.dp))
                    .glass()
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text("পাতা উল্টানো", color = Cream, fontSize = 14.sp)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Chip("3D ফ্লিপ", prefs.effect == "3D") { prefs.effect = "3D" }
                    Chip("স্লাইড", prefs.effect == "Slide") { prefs.effect = "Slide" }
                    Chip("নেই", prefs.effect == "None") { prefs.effect = "None" }
                }
                Text("থিম", color = Cream, fontSize = 14.sp)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Chip("Light", prefs.theme == "Light") { prefs.theme = "Light" }
                    Chip("Sepia", prefs.theme == "Sepia") { prefs.theme = "Sepia" }
                    Chip("Night", prefs.theme == "Night") { prefs.theme = "Night" }
                }
                Text("আলো কমাও", color = Cream, fontSize = 14.sp)
                Slider(
                    value = prefs.dim,
                    onValueChange = { prefs.dim = it },
                    valueRange = 0f..0.6f,
                    colors = SliderDefaults.colors(thumbColor = Gold, activeTrackColor = Gold)
                )
                if (showFont) {
                    Text("লেখার সাইজ: ${prefs.fontSize}", color = Cream, fontSize = 14.sp)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Chip("A-", false) { prefs.fontSize = max(12, prefs.fontSize - 2) }
                        Chip("A+", false) { prefs.fontSize = min(34, prefs.fontSize + 2) }
                    }
                }
                if (bookmarks != null && bookmarks.isNotEmpty()) {
                    Text("বুকমার্ক", color = Cream, fontSize = 14.sp)
                    Row(
                        Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        bookmarks.forEach { b ->
                            Chip("★ " + bookmarkLabel(b), false) {
                                onJumpBookmark(b)
                                panel = false
                            }
                        }
                    }
                }
            }
        }

        Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = prefs.dim)))
    }
}

/* ---------- Flip engine ---------- */

@Composable
fun Layer(bg: Color, rotY: Float = 0f, shade: Float = 0f, content: @Composable () -> Unit) {
    Box(
        Modifier
            .fillMaxSize()
            .graphicsLayer {
                rotationY = rotY
                cameraDistance = 14f * density
                transformOrigin = TransformOrigin(0f, 0.5f)
            }
            .background(bg)
    ) {
        content()
        Box(
            Modifier
                .width(16.dp)
                .fillMaxHeight()
                .background(Brush.horizontalGradient(listOf(Color(0x33000000), Color.Transparent)))
        )
        if (shade > 0f) {
            Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = shade.coerceIn(0f, 1f))))
        }
    }
}

@Composable
fun FlipBook(
    total: Int,
    effect: String,
    target: Int,
    onTarget: (Int) -> Unit,
    bg: Color,
    modifier: Modifier = Modifier,
    swipeEnabled: Boolean = true,
    page: @Composable (Int) -> Unit
) {
    val prog = remember { Animatable(0f) }
    var from by remember { mutableIntStateOf(target.coerceIn(0, max(0, total - 1))) }
    var to by remember { mutableIntStateOf(from) }
    var anim by remember { mutableStateOf(false) }

    LaunchedEffect(target) {
        if (target != from && target in 0 until total) {
            if (effect == "None") {
                from = target
                to = target
            } else {
                to = target
                anim = true
                prog.snapTo(0f)
                prog.animateTo(1f, tween(if (effect == "Slide") 380 else 750, easing = FastOutSlowInEasing))
                from = target
                anim = false
                prog.snapTo(0f)
            }
        }
    }

    Box(
        modifier.pointerInput(total, swipeEnabled) {
            var dx = 0f
            detectHorizontalDragGestures(
                onDragStart = { dx = 0f },
                onDragEnd = {
                    if (!anim && swipeEnabled) {
                        if (dx < -90f) onTarget(min(from + 1, total - 1))
                        else if (dx > 90f) onTarget(max(from - 1, 0))
                    }
                },
                onHorizontalDrag = { _, d -> dx += d }
            )
        }
    ) {
        if (!anim) {
            Layer(bg) { page(from) }
        } else {
            val p = prog.value
            val forward = to > from
            if (effect == "Slide") {
                val sign = if (forward) -1f else 1f
                Box(Modifier.fillMaxSize().graphicsLayer { translationX = size.width * sign * p }) {
                    Layer(bg) { page(from) }
                }
                Box(Modifier.fillMaxSize().graphicsLayer { translationX = -size.width * sign * (1f - p) }) {
                    Layer(bg) { page(to) }
                }
            } else {
                if (forward) {
                    Layer(bg, shade = 0.45f * (1f - p)) { page(to) }
                    Layer(bg, rotY = -90f * p, shade = 0.5f * p) { page(from) }
                } else {
                    Layer(bg, shade = 0.45f * p) { page(from) }
                    Layer(bg, rotY = -90f * (1f - p), shade = 0.5f * (1f - p)) { page(to) }
                }
            }
        }
    }
}

/* ---------- PDF ---------- */

val pdfLock = Mutex()

fun renderPage(r: PdfRenderer, i: Int, widthPx: Int): Bitmap {
    val p = r.openPage(i)
    try {
        val h = (widthPx.toFloat() * p.height / p.width).toInt()
        val bmp = Bitmap.createBitmap(widthPx, h, Bitmap.Config.ARGB_8888)
        bmp.eraseColor(android.graphics.Color.WHITE)
        p.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
        return bmp
    } finally {
        p.close()
    }
}

@Composable
fun PdfReader(book: BookItem, prefs: Prefs, onBack: () -> Unit) {
    val context = LocalContext.current
    val holder = remember(book.path) {
        try {
            val pfd = ParcelFileDescriptor.open(File(book.path), ParcelFileDescriptor.MODE_READ_ONLY)
            Pair(pfd, PdfRenderer(pfd))
        } catch (e: Exception) {
            null
        }
    }
    DisposableEffect(holder) {
        onDispose {
            try { holder?.second?.close() } catch (_: Exception) {}
            try { holder?.first?.close() } catch (_: Exception) {}
        }
    }

    val renderer = holder?.second
    val total = renderer?.pageCount ?: 0
    var target by remember { mutableIntStateOf(loadPos(context, book.path).coerceAtLeast(0)) }
    val cache = remember { mutableStateMapOf<Int, Bitmap>() }
    val widthPx = (context.resources.displayMetrics.widthPixels * 1.5f).toInt()
    var zoom by remember { mutableFloatStateOf(1f) }
    var offset by remember { mutableStateOf(Offset.Zero) }
    var bms by remember { mutableStateOf(loadBookmarks(context, book.path)) }

    LaunchedEffect(target) {
        zoom = 1f
        offset = Offset.Zero
        savePos(context, book.path, target)
        if (total > 0) saveProgress(context, book.path, (target + 1f) / total)
    }

    LaunchedEffect(target, renderer) {
        if (renderer != null) {
            for (i in listOf(target, target + 1, target - 1)) {
                if (i in 0 until total && cache[i] == null) {
                    val bmp = withContext(Dispatchers.IO) {
                        pdfLock.withLock {
                            try { renderPage(renderer, i, widthPx) } catch (e: Exception) { null }
                        }
                    }
                    if (bmp != null) cache[i] = bmp
                }
            }
            cache.keys.filter { abs(it - target) > 2 }.forEach { cache.remove(it) }
        }
    }

    val marked = target in bms

    ReaderFrame(
        prefs = prefs,
        counter = if (total > 0) "${target + 1} / $total" else "",
        showFont = false,
        onBack = onBack,
        onPrev = { target = max(0, target - 1) },
        onNext = { target = min(max(0, total - 1), target + 1) },
        progress = if (total > 1) target / (total - 1f) else 0f,
        onSeek = { f -> if (total > 0) target = (f * (total - 1)).roundToInt().coerceIn(0, total - 1) },
        bookmarks = bms,
        marked = marked,
        bookmarkLabel = { "পাতা ${it + 1}" },
        onToggleBookmark = {
            bms = if (marked) bms.filter { it != target } else (bms + target).sorted()
            saveBookmarks(context, book.path, bms)
        },
        onJumpBookmark = { target = it.coerceIn(0, max(0, total - 1)) }
    ) {
        if (renderer == null || total == 0) {
            Text("এই PDF খোলা গেল না", color = Muted, modifier = Modifier.align(Alignment.Center))
        } else {
            FlipBook(
                total, prefs.effect, target, { target = it }, prefs.paperBg(),
                Modifier.fillMaxSize(), swipeEnabled = zoom <= 1.01f
            ) { i ->
                val bmp = cache[i]
                Box(
                    Modifier
                        .fillMaxSize()
                        .pointerInput(Unit) {
                            detectTapGestures(onDoubleTap = {
                                if (zoom > 1.01f) {
                                    zoom = 1f
                                    offset = Offset.Zero
                                } else {
                                    zoom = 2.5f
                                }
                            })
                        }
                        .pointerInput(Unit) {
                            awaitEachGesture {
                                awaitFirstDown(requireUnconsumed = false)
                                do {
                                    val event = awaitPointerEvent()
                                    val pressed = event.changes.count { it.pressed }
                                    if (pressed >= 2 || zoom > 1.01f) {
                                        val zc = event.calculateZoom()
                                        val pan = event.calculatePan()
                                        val nz = (zoom * zc).coerceIn(1f, 5f)
                                        val mx = (nz - 1f) * size.width / 2f
                                        val my = (nz - 1f) * size.height / 2f
                                        zoom = nz
                                        offset = if (nz <= 1.01f) Offset.Zero
                                        else Offset(
                                            (offset.x + pan.x).coerceIn(-mx, mx),
                                            (offset.y + pan.y).coerceIn(-my, my)
                                        )
                                        event.changes.forEach { if (it.positionChanged()) it.consume() }
                                    }
                                } while (event.changes.any { it.pressed })
                            }
                        },
                    contentAlignment = Alignment.Center
                ) {
                    if (bmp != null) {
                        Image(
                            bitmap = bmp.asImageBitmap(),
                            contentDescription = null,
                            modifier = Modifier
                                .fillMaxSize()
                                .graphicsLayer(
                                    scaleX = zoom,
                                    scaleY = zoom,
                                    translationX = offset.x,
                                    translationY = offset.y
                                ),
                            contentScale = ContentScale.Fit,
                            colorFilter = prefs.pdfFilter()
                        )
                    } else {
                        Text("লোড হচ্ছে...", color = prefs.textColor())
                    }
                }
            }
        }
    }
}

/* ---------- EPUB (real formatting, via WebView) ---------- */

fun attr(tag: String, name: String): String? =
    Regex("\\b$name\\s*=\\s*[\"']([^\"']*)[\"']", RegexOption.IGNORE_CASE).find(tag)?.groupValues?.get(1)

fun prepareEpub(context: Context, file: File): List<File> {
    val dest = File(context.cacheDir, "epub/${file.absolutePath.hashCode()}_${file.length()}")
    val done = File(dest, ".done")
    if (!done.exists()) {
        dest.deleteRecursively()
        dest.mkdirs()
        val root = dest.canonicalPath + File.separator
        ZipInputStream(file.inputStream().buffered()).use { zip ->
            var e = zip.nextEntry
            while (e != null) {
                val out = File(dest, e.name)
                if (out.canonicalPath.startsWith(root)) {
                    if (e.isDirectory) {
                        out.mkdirs()
                    } else {
                        out.parentFile?.mkdirs()
                        out.outputStream().use { zip.copyTo(it) }
                    }
                }
                e = zip.nextEntry
            }
        }
        done.writeText("ok")
    }
    val cf = File(dest, "META-INF/container.xml")
    if (!cf.exists()) return emptyList()
    val container = cf.readText()
    val opfRel = Regex("full-path\\s*=\\s*\"([^\"]+)\"").find(container)?.groupValues?.get(1) ?: return emptyList()
    val opfFile = File(dest, URLDecoder.decode(opfRel, "UTF-8"))
    if (!opfFile.exists()) return emptyList()
    val opf = opfFile.readText()
    val baseDir = opfFile.parentFile ?: dest

    val manifest = HashMap<String, String>()
    Regex("<item\\s[^>]*>", RegexOption.IGNORE_CASE).findAll(opf).forEach { m ->
        val id = attr(m.value, "id")
        val href = attr(m.value, "href")
        if (id != null && href != null) manifest[id] = href
    }
    val spine = ArrayList<File>()
    Regex("<itemref\\s[^>]*>", RegexOption.IGNORE_CASE).findAll(opf).forEach { m ->
        val href = attr(m.value, "idref")?.let { manifest[it] }
        if (href != null) {
            val f = File(baseDir, URLDecoder.decode(href.substringBefore('#'), "UTF-8"))
            if (f.exists()) spine.add(f)
        }
    }
    return spine
}

class WvRef {
    var v: WebView? = null
}

const val LAYOUT_JS = """
(function(){
var W = window.innerWidth || 360, H = window.innerHeight || 640, P = 22;
var st = document.getElementById('bk-style');
if (!st) { st = document.createElement('style'); st.id = 'bk-style'; (document.head || document.documentElement).appendChild(st); }
var css = 'html{margin:0!important;padding:0!important;height:' + H + 'px!important;overflow:hidden!important;background:' + BG + '!important;}'
 + 'body{box-sizing:content-box!important;margin:0 0 0 ' + P + 'px!important;padding:' + P + 'px 0!important;height:' + (H - 2 * P) + 'px!important;width:' + (W - 2 * P) + 'px!important;max-width:none!important;column-width:' + (W - 2 * P) + 'px!important;column-gap:' + (2 * P) + 'px!important;column-fill:auto!important;background:transparent!important;line-height:1.55!important;overflow:visible!important;}'
 + 'img,svg,video{max-width:100%!important;max-height:' + (H - 2 * P - 8) + 'px!important;object-fit:contain;}'
 + 'h1,h2,h3{break-after:avoid;}';
if (THEMED) { css += 'body,body *{color:' + FG + '!important;background-color:transparent!important;}'; } else { css += 'body{color:' + FG + ';}'; }
st.textContent = css;
window.__bk = {
  W: W,
  go: function(i){ window.scrollTo(i * W, 0); },
  count: function(){ var el = document.scrollingElement || document.documentElement; return Math.max(1, Math.ceil((el.scrollWidth - 2) / W)); }
};
return 1;
})();
"""

@Composable
fun EpubReader(book: BookItem, prefs: Prefs, onBack: () -> Unit) {
    val context = LocalContext.current
    var spine by remember(book.path) { mutableStateOf<List<File>?>(null) }
    LaunchedEffect(book.path) {
        spine = withContext(Dispatchers.IO) {
            try { prepareEpub(context, File(book.path)) } catch (e: Throwable) { emptyList() }
        }
    }
    val sp = spine
    if (sp == null || sp.isEmpty()) {
        ReaderFrame(
            prefs = prefs,
            counter = "",
            showFont = false,
            onBack = onBack,
            onPrev = {},
            onNext = {}
        ) {
            Text(
                if (sp == null) "লোড হচ্ছে..." else "এই বইটা পড়া গেল না",
                color = Muted, modifier = Modifier.align(Alignment.Center)
            )
        }
    } else {
        EpubWebReader(book, sp, prefs, onBack)
    }
}

@SuppressLint("SetJavaScriptEnabled", "ClickableViewAccessibility")
@Composable
fun EpubWebReader(book: BookItem, spine: List<File>, prefs: Prefs, onBack: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val wvRef = remember { WvRef() }
    var chapter by remember { mutableIntStateOf(0) }
    var page by remember { mutableIntStateOf(0) }
    var pageCount by remember { mutableIntStateOf(1) }
    var loading by remember { mutableStateOf(true) }
    var busy by remember { mutableStateOf(false) }
    var pendingMode by remember { mutableStateOf("start") }
    var pendingFrac by remember { mutableFloatStateOf(0f) }
    var dir by remember { mutableFloatStateOf(-1f) }
    val fold = remember { Animatable(0f) }
    val key = "epub:" + book.path
    var bms by remember { mutableStateOf(loadBookmarks(context, key)) }

    fun cssHex(c: Color): String = String.format("#%06X", 0xFFFFFF and c.toArgb())
    fun zoomPct(): Int = (prefs.fontSize * 100f / 18f).toInt()
    fun curPos(): Int = chapter * 10000 + min(9999, page * 10000 / max(1, pageCount))

    fun evalCount(cb: (Int) -> Unit) {
        val w = wvRef.v ?: return
        w.evaluateJavascript("(window.__bk?window.__bk.count():1)") { r ->
            cb(r?.trim('"')?.toIntOrNull() ?: 1)
        }
    }

    fun gotoPage(p: Int) {
        page = p
        wvRef.v?.evaluateJavascript("if(window.__bk){window.__bk.go($p);}", null)
    }

    fun applyLayout(view: WebView, then: () -> Unit) {
        val themed = prefs.theme != "Light"
        val js = "var BG='" + cssHex(prefs.paperBg()) + "',FG='" + cssHex(prefs.textColor()) +
                "',THEMED=" + themed + ";" + LAYOUT_JS
        view.evaluateJavascript(js) { then() }
    }

    fun onLoaded(view: WebView) {
        applyLayout(view) {
            view.postDelayed({
                evalCount { n ->
                    pageCount = n
                    val p = when (pendingMode) {
                        "end" -> n - 1
                        "frac" -> (pendingFrac * n).toInt().coerceIn(0, n - 1)
                        else -> 0
                    }
                    gotoPage(p)
                    loading = false
                    view.postDelayed({
                        evalCount { n2 -> if (n2 > pageCount) pageCount = n2 }
                    }, 900)
                }
            }, 250)
        }
    }

    fun loadChapter(idx: Int, mode: String, frac: Float) {
        val w = wvRef.v ?: return
        val i = idx.coerceIn(0, spine.size - 1)
        chapter = i
        pendingMode = mode
        pendingFrac = frac
        loading = true
        val html = try {
            spine[i].readText()
        } catch (e: Throwable) {
            "<html><body>Error</body></html>"
        }
        w.loadDataWithBaseURL(Uri.fromFile(spine[i]).toString(), html, "text/html", "UTF-8", null)
    }

    fun turn(forward: Boolean) {
        if (busy || loading) return
        scope.launch {
            busy = true
            val canNext = page < pageCount - 1
            val canPrev = page > 0
            val ok = if (forward) canNext || chapter < spine.size - 1 else canPrev || chapter > 0
            if (ok) {
                dir = if (forward) -1f else 1f
                if (prefs.effect != "None") {
                    fold.animateTo(1f, tween(if (prefs.effect == "Slide") 150 else 230, easing = FastOutSlowInEasing))
                }
                if (forward) {
                    if (canNext) gotoPage(page + 1) else loadChapter(chapter + 1, "start", 0f)
                } else {
                    if (canPrev) gotoPage(page - 1) else loadChapter(chapter - 1, "end", 0f)
                }
                delay(80)
                var waited = 0
                while (loading && waited < 2500) {
                    delay(30)
                    waited += 30
                }
                if (prefs.effect != "None") {
                    fold.animateTo(0f, tween(if (prefs.effect == "Slide") 170 else 260, easing = FastOutSlowInEasing))
                }
            }
            busy = false
        }
    }

    fun seek(f: Float) {
        val total = spine.size
        val x = f.coerceIn(0f, 0.9999f) * total
        val ch = x.toInt().coerceIn(0, total - 1)
        loadChapter(ch, "frac", x - ch)
    }

    val turnRef = rememberUpdatedState<(Boolean) -> Unit>({ fwd -> turn(fwd) })
    val loadedRef = rememberUpdatedState<(WebView) -> Unit>({ v -> onLoaded(v) })

    DisposableEffect(Unit) {
        onDispose {
            try {
                wvRef.v?.stopLoading()
                wvRef.v?.destroy()
            } catch (_: Throwable) {
            }
            wvRef.v = null
        }
    }

    LaunchedEffect(Unit) {
        var tries = 0
        while (wvRef.v == null && tries < 100) {
            delay(20)
            tries++
        }
        val pos = loadPos(context, key)
        loadChapter((pos / 10000).coerceIn(0, spine.size - 1), "frac", (pos % 10000) / 10000f)
    }

    LaunchedEffect(prefs.theme, prefs.fontSize) {
        val w = wvRef.v
        if (w != null && !loading) {
            val frac = page.toFloat() / max(1, pageCount)
            w.settings.textZoom = zoomPct()
            w.setBackgroundColor(prefs.paperBg().toArgb())
            applyLayout(w) {
                w.postDelayed({
                    evalCount { n ->
                        pageCount = n
                        gotoPage((frac * n).toInt().coerceIn(0, n - 1))
                    }
                }, 250)
            }
        }
    }

    LaunchedEffect(chapter, page, pageCount, loading) {
        if (!loading) {
            savePos(context, key, curPos())
            saveProgress(context, book.path, (chapter + (page + 1f) / max(1, pageCount)) / spine.size)
        }
    }

    val overall = ((chapter + (page + 1f) / max(1, pageCount)) / spine.size).coerceIn(0f, 1f)
    val marked = bms.any { it / 10000 == chapter && (it % 10000) * pageCount / 10000 == page }

    ReaderFrame(
        prefs = prefs,
        counter = "${(overall * 100).toInt()}% · ${page + 1}/$pageCount",
        showFont = true,
        onBack = onBack,
        onPrev = { turn(false) },
        onNext = { turn(true) },
        progress = overall,
        onSeek = { f -> if (!busy) seek(f) },
        bookmarks = bms,
        marked = marked,
        bookmarkLabel = { "অধ্যায় ${it / 10000 + 1} · ${(it % 10000) / 100}%" },
        onToggleBookmark = {
            bms = if (marked) {
                bms.filter { !(it / 10000 == chapter && (it % 10000) * pageCount / 10000 == page) }
            } else {
                (bms + curPos()).sorted()
            }
            saveBookmarks(context, key, bms)
        },
        onJumpBookmark = { p -> loadChapter(p / 10000, "frac", (p % 10000) / 10000f) }
    ) {
        AndroidView(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    if (prefs.effect == "3D") {
                        rotationY = -80f * fold.value
                        cameraDistance = 14f * density
                        transformOrigin = TransformOrigin(0f, 0.5f)
                        alpha = 1f - 0.5f * fold.value
                    } else if (prefs.effect == "Slide") {
                        translationX = dir * size.width * 0.25f * fold.value
                        alpha = 1f - 0.9f * fold.value
                    }
                },
            factory = { ctx ->
                WebView(ctx).apply {
                    settings.javaScriptEnabled = true
                    settings.allowFileAccess = true
                    settings.setSupportZoom(false)
                    settings.builtInZoomControls = false
                    settings.textZoom = zoomPct()
                    isVerticalScrollBarEnabled = false
                    isHorizontalScrollBarEnabled = false
                    overScrollMode = View.OVER_SCROLL_NEVER
                    setBackgroundColor(prefs.paperBg().toArgb())
                    webViewClient = object : WebViewClient() {
                        override fun onPageFinished(view: WebView, url: String?) {
                            loadedRef.value(view)
                        }

                        override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean = true
                    }
                    val gd = GestureDetector(ctx, object : GestureDetector.SimpleOnGestureListener() {
                        override fun onDown(e: MotionEvent): Boolean = true

                        override fun onSingleTapUp(e: MotionEvent): Boolean {
                            val third = width / 3f
                            if (e.x < third) turnRef.value(false)
                            else if (e.x > 2 * third) turnRef.value(true)
                            return true
                        }

                        override fun onFling(e1: MotionEvent?, e2: MotionEvent, velocityX: Float, velocityY: Float): Boolean {
                            if (abs(velocityX) > abs(velocityY) && abs(velocityX) > 400f) {
                                turnRef.value(velocityX < 0f)
                                return true
                            }
                            return false
                        }
                    })
                    setOnTouchListener { _, ev ->
                        gd.onTouchEvent(ev)
                        true
                    }
                    wvRef.v = this
                }
            },
            update = { }
        )
        if (loading && !busy) {
            Text("লোড হচ্ছে...", color = prefs.textColor(), modifier = Modifier.align(Alignment.Center))
        }
    }
}

/* ---------- TXT ---------- */

fun paginate(text: String, w: Int, h: Int, fontPx: Float): List<Int> {
    val paint = TextPaint(Paint.ANTI_ALIAS_FLAG)
    paint.textSize = fontPx
    paint.typeface = Typeface.SERIF
    val layout = StaticLayout.Builder.obtain(text, 0, text.length, paint, w).setIncludePad(false).build()
    val lc = layout.lineCount
    if (lc == 0) return listOf(0)
    val lineH = layout.height.toFloat() / lc
    val per = max(1, (h / lineH).toInt() - 1)
    val out = ArrayList<Int>()
    var k = 0
    while (k < lc) {
        out.add(layout.getLineStart(k))
        k += per
    }
    return out
}

@Composable
fun TextReader(book: BookItem, prefs: Prefs, onBack: () -> Unit) {
    val context = LocalContext.current
    var text by remember(book.path) { mutableStateOf<String?>(null) }
    var starts by remember { mutableStateOf<List<Int>>(emptyList()) }
    var charPos by remember { mutableIntStateOf(loadPos(context, book.path)) }
    var target by remember { mutableIntStateOf(0) }

    LaunchedEffect(book.path) {
        text = withContext(Dispatchers.IO) {
            try {
                File(book.path).readText(Charsets.UTF_8).replace("\r", "")
            } catch (e: Throwable) {
                ""
            }
        }
    }
    LaunchedEffect(target, starts) {
        starts.getOrNull(target)?.let {
            charPos = it
            savePos(context, book.path, it)
            saveProgress(context, book.path, (target + 1f) / starts.size)
        }
    }

    ReaderFrame(
        prefs = prefs,
        counter = if (starts.isEmpty()) "" else "${target + 1} / ${starts.size}",
        showFont = true,
        onBack = onBack,
        onPrev = { target = max(0, target - 1) },
        onNext = { target = min(max(0, starts.size - 1), target + 1) },
        progress = if (starts.size > 1) target / (starts.size - 1f) else 0f,
        onSeek = { f -> if (starts.isNotEmpty()) target = (f * (starts.size - 1)).roundToInt().coerceIn(0, starts.size - 1) }
    ) {
        BoxWithConstraints(Modifier.fillMaxSize()) {
            val density = LocalDensity.current
            val wPx = with(density) { (maxWidth - 48.dp).toPx() }.toInt()
            val hPx = with(density) { (maxHeight - 56.dp).toPx() }.toInt()
            val fontPx = with(density) { prefs.fontSize.sp.toPx() }
            val t = text

            LaunchedEffect(t, wPx, hPx, fontPx) {
                if (t != null && t.isNotBlank() && wPx > 100 && hPx > 100) {
                    val res = withContext(Dispatchers.Default) { paginate(t, wPx, hPx, fontPx) }
                    var idx = 0
                    for (k in res.indices) if (res[k] <= charPos) idx = k
                    starts = res
                    target = idx
                }
            }

            val s = starts
            if (t == null) {
                Text("লোড হচ্ছে...", color = Muted, modifier = Modifier.align(Alignment.Center))
            } else if (t.isBlank()) {
                Text("এই বইটা পড়া গেল না", color = Muted, modifier = Modifier.align(Alignment.Center))
            } else if (s.isEmpty()) {
                Text("পাতা সাজানো হচ্ছে...", color = Muted, modifier = Modifier.align(Alignment.Center))
            } else {
                key(s.size, prefs.fontSize) {
                    FlipBook(s.size, prefs.effect, target, { target = it }, prefs.paperBg(), Modifier.fillMaxSize()) { i ->
                        val a = s[i]
                        val b = if (i + 1 < s.size) s[i + 1] else t.length
                        Box(Modifier.fillMaxSize().padding(24.dp)) {
                            Text(
                                t.substring(a, b).trim(),
                                color = prefs.textColor(),
                                fontSize = prefs.fontSize.sp,
                                fontFamily = FontFamily.Serif
                            )
                        }
                    }
                }
            }
        }
    }
}
