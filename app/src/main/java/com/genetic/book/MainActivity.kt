package com.genetic.book

import android.Manifest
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
import android.text.Html
import android.text.StaticLayout
import android.text.TextPaint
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
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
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

fun savePos(c: Context, path: String, v: Int) {
    c.getSharedPreferences("pos", Context.MODE_PRIVATE).edit().putInt(path, v).apply()
}

fun loadPos(c: Context, path: String): Int =
    c.getSharedPreferences("pos", Context.MODE_PRIVATE).getInt(path, 0)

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
        else TextReader(r, r.type == "EPUB", prefs) { reading = null }
    } else {
        Library(books, scanning, access, requestAccess) { b ->
            when (b.type) {
                "PDF", "EPUB", "Text" -> reading = b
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
    var busy by remember { mutableStateOf(false) }
    var toRemove by remember { mutableStateOf<BookItem?>(null) }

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

    val shown = if (category == "All") books.toList() else books.filter { it.type == category }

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
                Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                categories.forEach { c -> Chip(c, c == category) { category = c } }
            }
            Spacer(Modifier.height(16.dp))
            if (shown.isEmpty()) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text(
                        if (scanning) "বই খোঁজা হচ্ছে..." else "এখনো কোনো বই নেই।\nউপরের + চেপে বই যোগ করো।",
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
fun BookCard(b: BookItem, onClick: () -> Unit, onRemove: () -> Unit) {
    val context = LocalContext.current
    val cover by produceState<Bitmap?>(null, b.path) {
        value = withContext(Dispatchers.IO) { coverLock.withLock { loadCover(context, b) } }
    }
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
    body: @Composable BoxScope.() -> Unit
) {
    var panel by remember { mutableStateOf(false) }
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
                Chip("← ফিরে যাও", false, onBack)
                Spacer(Modifier.weight(1f))
                Text(counter, color = Muted, fontSize = 14.sp)
                Spacer(Modifier.width(10.dp))
                Chip("⚙ সেটিং", panel) { panel = !panel }
            }
            Spacer(Modifier.height(10.dp))
            Box(
                Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(6.dp)),
                content = body
            )
            Spacer(Modifier.height(10.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Box(
                    Modifier
                        .glass(RoundedCornerShape(50))
                        .clickable(onClick = onPrev)
                        .padding(horizontal = 28.dp, vertical = 8.dp)
                ) { Text("‹", color = Cream, fontSize = 26.sp) }
                Box(
                    Modifier
                        .glass(RoundedCornerShape(50))
                        .clickable(onClick = onNext)
                        .padding(horizontal = 28.dp, vertical = 8.dp)
                ) { Text("›", color = Cream, fontSize = 26.sp) }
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
        modifier.pointerInput(total) {
            var dx = 0f
            detectHorizontalDragGestures(
                onDragStart = { dx = 0f },
                onDragEnd = {
                    if (!anim) {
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
    val widthPx = context.resources.displayMetrics.widthPixels

    LaunchedEffect(target) { savePos(context, book.path, target) }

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

    ReaderFrame(
        prefs = prefs,
        counter = if (total > 0) "${target + 1} / $total" else "",
        showFont = false,
        onBack = onBack,
        onPrev = { target = max(0, target - 1) },
        onNext = { target = min(max(0, total - 1), target + 1) }
    ) {
        if (renderer == null || total == 0) {
            Text("এই PDF খোলা গেল না", color = Muted, modifier = Modifier.align(Alignment.Center))
        } else {
            FlipBook(total, prefs.effect, target, { target = it }, prefs.paperBg(), Modifier.fillMaxSize()) { i ->
                val bmp = cache[i]
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    if (bmp != null) {
                        Image(
                            bitmap = bmp.asImageBitmap(),
                            contentDescription = null,
                            modifier = Modifier.fillMaxSize(),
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

/* ---------- EPUB / TXT ---------- */

fun attr(tag: String, name: String): String? =
    Regex("\\b$name\\s*=\\s*[\"']([^\"']*)[\"']", RegexOption.IGNORE_CASE).find(tag)?.groupValues?.get(1)

fun epubToText(file: File): String {
    val files = HashMap<String, ByteArray>()
    file.inputStream().use { ins ->
        ZipInputStream(ins).use { zip ->
            var e = zip.nextEntry
            while (e != null) {
                val n = e.name
                val l = n.lowercase()
                if (!e.isDirectory && (l.endsWith(".xml") || l.endsWith(".opf") || l.endsWith(".xhtml") ||
                            l.endsWith(".html") || l.endsWith(".htm"))
                ) {
                    files[n] = zip.readBytes()
                }
                e = zip.nextEntry
            }
        }
    }
    val container = files["META-INF/container.xml"]?.toString(Charsets.UTF_8) ?: return ""
    val opfPath = Regex("full-path\\s*=\\s*\"([^\"]+)\"").find(container)?.groupValues?.get(1) ?: return ""
    val opf = files[opfPath]?.toString(Charsets.UTF_8) ?: return ""
    val dir = if (opfPath.contains('/')) opfPath.substringBeforeLast('/') + "/" else ""

    val manifest = HashMap<String, String>()
    Regex("<item\\s[^>]*>", RegexOption.IGNORE_CASE).findAll(opf).forEach { m ->
        val id = attr(m.value, "id")
        val href = attr(m.value, "href")
        if (id != null && href != null) manifest[id] = href
    }

    val sb = StringBuilder()
    Regex("<itemref\\s[^>]*>", RegexOption.IGNORE_CASE).findAll(opf).forEach { m ->
        val idref = attr(m.value, "idref")
        val href = idref?.let { manifest[it] }
        if (href != null) {
            val clean = URLDecoder.decode(href.substringBefore('#'), "UTF-8")
            val path = File(dir + clean).normalize().invariantSeparatorsPath
            val bytes = files[path] ?: files[dir + clean]
            if (bytes != null) {
                var html = bytes.toString(Charsets.UTF_8)
                html = html.replace(Regex("(?is)<head.*?</head>"), "")
                    .replace(Regex("(?is)<(script|style).*?</\\1>"), "")
                val t = Html.fromHtml(html, Html.FROM_HTML_MODE_LEGACY).toString().replace('\uFFFC', ' ')
                if (t.isNotBlank()) sb.append(t.trim()).append("\n\n")
            }
        }
    }
    return sb.toString().replace("\r", "").replace(Regex("\n{3,}"), "\n\n")
}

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
fun TextReader(book: BookItem, isEpub: Boolean, prefs: Prefs, onBack: () -> Unit) {
    val context = LocalContext.current
    var text by remember(book.path) { mutableStateOf<String?>(null) }
    var starts by remember { mutableStateOf<List<Int>>(emptyList()) }
    var charPos by remember { mutableIntStateOf(loadPos(context, book.path)) }
    var target by remember { mutableIntStateOf(0) }

    LaunchedEffect(book.path) {
        text = withContext(Dispatchers.IO) {
            try {
                val f = File(book.path)
                if (isEpub) epubToText(f)
                else f.readText(Charsets.UTF_8).replace("\r", "")
            } catch (e: Throwable) {
                ""
            }
        }
    }
    LaunchedEffect(target, starts) {
        starts.getOrNull(target)?.let {
            charPos = it
            savePos(context, book.path, it)
        }
    }

    ReaderFrame(
        prefs = prefs,
        counter = if (starts.isEmpty()) "" else "${target + 1} / ${starts.size}",
        showFont = true,
        onBack = onBack,
        onPrev = { target = max(0, target - 1) },
        onNext = { target = min(max(0, starts.size - 1), target + 1) }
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
