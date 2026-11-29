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
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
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
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.scale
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
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.net.URLDecoder
import java.time.LocalDate
import java.util.zip.ZipFile
import java.util.zip.ZipInputStream
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin

val Cream = Color(0xFFF3E6C8)
val Gold = Color(0xFFC98A3B)
val Muted = Color(0xFFB89B72)
const val PIF = 3.1415927f

data class BookItem(val title: String, val path: String, val type: String)

object Fg {
    @Volatile
    var on = false
}

class Prefs {
    var effect by mutableStateOf("Curl")
    var theme by mutableStateOf("Light")
    var dim by mutableFloatStateOf(0f)
    var fontSize by mutableIntStateOf(18)
    var sound by mutableStateOf(true)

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

fun loadPrefs(c: Context, p: Prefs) {
    val s = c.getSharedPreferences("settings", Context.MODE_PRIVATE)
    p.effect = s.getString("effect", "Curl") ?: "Curl"
    p.theme = s.getString("theme", "Light") ?: "Light"
    p.fontSize = s.getInt("font", 18)
    p.sound = s.getBoolean("sound", true)
}

fun savePrefs(c: Context, p: Prefs) {
    c.getSharedPreferences("settings", Context.MODE_PRIVATE).edit()
        .putString("effect", p.effect)
        .putString("theme", p.theme)
        .putInt("font", p.fontSize)
        .putBoolean("sound", p.sound)
        .apply()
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
        Fg.on = true
        resumeTick++
    }

    override fun onPause() {
        super.onPause()
        Fg.on = false
    }
}

fun Modifier.glass(shape: Shape = RoundedCornerShape(22.dp)): Modifier = this
    .clip(shape)
    .background(Brush.linearGradient(listOf(Color(0x33FFFFFF), Color(0x0DFFFFFF))))
    .border(1.dp, Brush.linearGradient(listOf(Color(0x66FFFFFF), Color(0x11FFFFFF))), shape)

/* ---------- Page sound ---------- */

object PageSound {
    private var track: AudioTrack? = null

    fun play() {
        try {
            if (track == null) {
                val sr = 22050
                val n = (sr * 0.16f).toInt()
                val data = ShortArray(n)
                val rnd = java.util.Random(7)
                var lp = 0f
                for (i in 0 until n) {
                    val t = i / n.toFloat()
                    val env = if (t < 0.08f) t / 0.08f else (1f - t) / 0.92f
                    val noise = rnd.nextFloat() * 2f - 1f
                    lp += 0.35f * (noise - lp)
                    val hp = noise - lp
                    data[i] = (hp * env * env * 9000f).toInt().toShort()
                }
                val tr = AudioTrack.Builder()
                    .setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_GAME)
                            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                            .build()
                    )
                    .setAudioFormat(
                        AudioFormat.Builder()
                            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                            .setSampleRate(sr)
                            .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                            .build()
                    )
                    .setBufferSizeInBytes(n * 2)
                    .setTransferMode(AudioTrack.MODE_STATIC)
                    .build()
                tr.write(data, 0, n)
                track = tr
            }
            val t = track
            if (t != null) {
                t.stop()
                t.reloadStaticData()
                t.play()
            }
        } catch (_: Throwable) {
        }
    }
}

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

fun loadBookmarks(c: Context, key: String): List<Int> {
    val s = c.getSharedPreferences("bm", Context.MODE_PRIVATE).getString(key, "") ?: ""
    return s.split(",").mapNotNull { it.toIntOrNull() }
}

fun saveBookmarks(c: Context, key: String, list: List<Int>) {
    c.getSharedPreferences("bm", Context.MODE_PRIVATE).edit()
        .putString(key, list.joinToString(",")).apply()
}

fun addSeconds(c: Context, path: String, s: Int) {
    val sp = c.getSharedPreferences("stats", Context.MODE_PRIVATE)
    val k = "d_" + LocalDate.now().toString()
    val bk = "b_$path"
    sp.edit()
        .putLong(k, sp.getLong(k, 0L) + s)
        .putLong(bk, sp.getLong(bk, 0L) + s)
        .apply()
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

/* ---------- Annotations (pen, highlight, notes) ---------- */

val PEN_COLORS = intArrayOf(0xFF222222.toInt(), 0xFFD32F2F.toInt(), 0xFF1976D2.toInt(), 0xFF2E7D32.toInt())
val HL_COLORS = intArrayOf(0xFFFFEB3B.toInt(), 0xFF8BC34A.toInt(), 0xFFFF80AB.toInt(), 0xFF64B5F6.toInt())
val PEN_W = floatArrayOf(0.0025f, 0.005f, 0.009f)
val HL_W = floatArrayOf(0.018f, 0.03f, 0.045f)

class InkStroke(val hl: Boolean, val color: Int, val w: Float, val pts: List<Offset>)

class NoteItem(val x: Float, val y: Float, val text: String)

class NoteEdit(val page: Int, val note: NoteItem?, val x: Float, val y: Float)

class PageAnnot {
    val strokes = mutableStateListOf<InkStroke>()
    val notes = mutableStateListOf<NoteItem>()
}

fun annotFile(c: Context, path: String): File {
    val dir = File(c.filesDir, "annot")
    dir.mkdirs()
    return File(dir, "${path.hashCode()}.json")
}

class AnnotStore(c: Context, path: String) {
    private val pages = HashMap<Int, PageAnnot>()
    private val file = annotFile(c, path)

    init {
        load()
    }

    fun page(i: Int): PageAnnot = pages.getOrPut(i) { PageAnnot() }

    fun undo(i: Int) {
        val pa = page(i)
        if (pa.strokes.isNotEmpty()) {
            pa.strokes.removeAt(pa.strokes.lastIndex)
            save()
        }
    }

    private fun load() {
        try {
            if (!file.exists()) return
            val root = JSONObject(file.readText())
            val arr = root.optJSONArray("pages") ?: return
            for (k in 0 until arr.length()) {
                val o = arr.getJSONObject(k)
                val pa = page(o.getInt("p"))
                val ss = o.optJSONArray("s")
                if (ss != null) {
                    for (j in 0 until ss.length()) {
                        val so = ss.getJSONObject(j)
                        val d = so.getJSONArray("d")
                        val pts = ArrayList<Offset>()
                        var m = 0
                        while (m + 1 < d.length()) {
                            pts.add(Offset(d.getDouble(m).toFloat(), d.getDouble(m + 1).toFloat()))
                            m += 2
                        }
                        pa.strokes.add(InkStroke(so.optBoolean("h", false), so.getInt("c"), so.getDouble("w").toFloat(), pts))
                    }
                }
                val ns = o.optJSONArray("n")
                if (ns != null) {
                    for (j in 0 until ns.length()) {
                        val no = ns.getJSONObject(j)
                        pa.notes.add(NoteItem(no.getDouble("x").toFloat(), no.getDouble("y").toFloat(), no.getString("t")))
                    }
                }
            }
        } catch (_: Throwable) {
        }
    }

    fun save() {
        try {
            val root = JSONObject()
            val arr = JSONArray()
            pages.forEach { (i, pa) ->
                if (pa.strokes.isEmpty() && pa.notes.isEmpty()) return@forEach
                val o = JSONObject()
                o.put("p", i)
                val ss = JSONArray()
                pa.strokes.forEach { st ->
                    val so = JSONObject()
                    so.put("h", st.hl)
                    so.put("c", st.color)
                    so.put("w", st.w.toDouble())
                    val d = JSONArray()
                    st.pts.forEach {
                        d.put(it.x.toDouble())
                        d.put(it.y.toDouble())
                    }
                    so.put("d", d)
                    ss.put(so)
                }
                o.put("s", ss)
                val ns = JSONArray()
                pa.notes.forEach { n ->
                    val no = JSONObject()
                    no.put("x", n.x.toDouble())
                    no.put("y", n.y.toDouble())
                    no.put("t", n.text)
                    ns.put(no)
                }
                o.put("n", ns)
                arr.put(o)
            }
            root.put("pages", arr)
            file.writeText(root.toString())
        } catch (_: Throwable) {
        }
    }
}

fun DrawScope.drawAnnot(
    pts: List<Offset>, hl: Boolean, color: Int, w: Float,
    ox: Float, oy: Float, dw: Float, dh: Float
) {
    if (pts.isEmpty()) return
    val col = Color(color).copy(alpha = if (hl) 0.38f else 1f)
    val mode = if (hl) BlendMode.Multiply else BlendMode.SrcOver
    val first = Offset(ox + pts[0].x * dw, oy + pts[0].y * dh)
    if (pts.size == 1) {
        drawCircle(col, radius = w / 2f, center = first, blendMode = mode)
        return
    }
    val path = Path()
    path.moveTo(first.x, first.y)
    for (i in 1 until pts.size) {
        val pr = Offset(ox + pts[i - 1].x * dw, oy + pts[i - 1].y * dh)
        val q = Offset(ox + pts[i].x * dw, oy + pts[i].y * dh)
        path.quadraticBezierTo(pr.x, pr.y, (pr.x + q.x) / 2f, (pr.y + q.y) / 2f)
    }
    drawPath(path, col, style = Stroke(width = w, cap = StrokeCap.Round, join = StrokeJoin.Round), blendMode = mode)
}

@Composable
fun PageAnnotLayer(
    idx: Int,
    bmp: Bitmap?,
    store: AnnotStore,
    tool: String,
    color: Int,
    widthSel: Int,
    onNote: (NoteItem?, Float, Float) -> Unit
) {
    if (bmp != null) {
        val pa = store.page(idx)
        val live = remember(idx) { mutableStateListOf<Offset>() }
        BoxWithConstraints(Modifier.fillMaxSize()) {
            val W = constraints.maxWidth.toFloat()
            val H = constraints.maxHeight.toFloat()
            val s = min(W / bmp.width, H / bmp.height)
            val dw = bmp.width * s
            val dh = bmp.height * s
            val ox = (W - dw) / 2f
            val oy = (H - dh) / 2f
            val hl = tool == "hl"
            val wf = if (hl) HL_W[widthSel] else PEN_W[widthSel]

            Canvas(Modifier.fillMaxSize()) {
                for (st in pa.strokes) drawAnnot(st.pts, st.hl, st.color, st.w * dw, ox, oy, dw, dh)
                if (live.isNotEmpty()) drawAnnot(live.toList(), hl, color, wf * dw, ox, oy, dw, dh)
            }

            val gesture: Modifier = when (tool) {
                "pen", "hl" -> Modifier.pointerInput(tool, idx, W, H, color, widthSel) {
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        down.consume()
                        live.clear()
                        live.add(
                            Offset(
                                ((down.position.x - ox) / dw).coerceIn(0f, 1f),
                                ((down.position.y - oy) / dh).coerceIn(0f, 1f)
                            )
                        )
                        var cancelled = false
                        while (true) {
                            val ev = awaitPointerEvent()
                            if (ev.changes.count { it.pressed } > 1) {
                                cancelled = true
                                break
                            }
                            val c = ev.changes.firstOrNull() ?: break
                            if (!c.pressed) break
                            live.add(
                                Offset(
                                    ((c.position.x - ox) / dw).coerceIn(0f, 1f),
                                    ((c.position.y - oy) / dh).coerceIn(0f, 1f)
                                )
                            )
                            c.consume()
                        }
                        if (!cancelled && live.isNotEmpty()) {
                            pa.strokes.add(InkStroke(hl, color, wf, live.toList()))
                            store.save()
                        }
                        live.clear()
                    }
                }
                "eraser" -> Modifier.pointerInput(tool, idx, W, H) {
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        down.consume()
                        var touched = false
                        fun erase(pos: Offset) {
                            val removed = pa.strokes.removeAll { st ->
                                st.pts.any {
                                    (Offset(ox + it.x * dw, oy + it.y * dh) - pos).getDistance() < 30f
                                }
                            }
                            if (removed) touched = true
                        }
                        erase(down.position)
                        while (true) {
                            val ev = awaitPointerEvent()
                            if (ev.changes.count { it.pressed } > 1) break
                            val c = ev.changes.firstOrNull() ?: break
                            if (!c.pressed) break
                            erase(c.position)
                            c.consume()
                        }
                        if (touched) store.save()
                    }
                }
                "note" -> Modifier.pointerInput(tool, idx, W, H) {
                    detectTapGestures { pos ->
                        onNote(
                            null,
                            ((pos.x - ox) / dw).coerceIn(0f, 1f),
                            ((pos.y - oy) / dh).coerceIn(0f, 1f)
                        )
                    }
                }
                else -> Modifier
            }
            if (tool != "none") Box(Modifier.fillMaxSize().then(gesture))

            pa.notes.forEach { n ->
                Box(
                    Modifier
                        .offset { IntOffset((ox + n.x * dw).roundToInt() - 16, (oy + n.y * dh).roundToInt() - 16) }
                        .size(32.dp)
                        .clip(CircleShape)
                        .background(Color(0xFFFFD54F))
                        .clickable { onNote(n, n.x, n.y) },
                    contentAlignment = Alignment.Center
                ) { Text("📝", fontSize = 15.sp) }
            }
        }
    }
}

@Composable
fun AnnotBar(
    tool: String,
    onTool: (String) -> Unit,
    color: Int,
    onColor: (Int) -> Unit,
    widthSel: Int,
    onWidth: (Int) -> Unit,
    onUndo: () -> Unit,
    onDone: () -> Unit
) {
    val colors = if (tool == "hl") HL_COLORS else PEN_COLORS
    Row(
        Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Chip("🖊 পেন", tool == "pen") { onTool("pen") }
        Chip("🖍 হাইলাইট", tool == "hl") { onTool("hl") }
        Chip("🧽 রাবার", tool == "eraser") { onTool("eraser") }
        Chip("📝 নোট", tool == "note") { onTool("note") }
        if (tool == "pen" || tool == "hl") {
            colors.forEach { c ->
                Box(
                    Modifier
                        .size(26.dp)
                        .clip(CircleShape)
                        .background(Color(c))
                        .border(
                            if (c == color) 3.dp else 1.dp,
                            if (c == color) Cream else Color(0x66FFFFFF),
                            CircleShape
                        )
                        .clickable { onColor(c) }
                )
            }
            Chip("সরু", widthSel == 0) { onWidth(0) }
            Chip("মাঝারি", widthSel == 1) { onWidth(1) }
            Chip("মোটা", widthSel == 2) { onWidth(2) }
        }
        Chip("↶ আনডু", false, onUndo)
        Chip("✓ শেষ", false, onDone)
    }
}

/* ---------- Library state (favorites, shelves, recent) ---------- */

class LibState(private val c: Context) {
    var favs by mutableStateOf<Set<String>>(emptySet())
    var shelves by mutableStateOf<Map<String, List<String>>>(emptyMap())
    var opened by mutableStateOf<Map<String, Long>>(emptyMap())

    init {
        reload()
    }

    fun reload() {
        val sp = c.getSharedPreferences("lib", Context.MODE_PRIVATE)
        favs = HashSet(sp.getStringSet("favs", emptySet()) ?: emptySet())
        val m = LinkedHashMap<String, List<String>>()
        try {
            val o = JSONObject(sp.getString("shelves", "{}") ?: "{}")
            o.keys().forEach { k ->
                val a = o.getJSONArray(k)
                m[k] = (0 until a.length()).map { a.getString(it) }
            }
        } catch (_: Throwable) {
        }
        shelves = m
        val op = HashMap<String, Long>()
        c.getSharedPreferences("opened", Context.MODE_PRIVATE).all.forEach { (k, v) ->
            if (v is Long) op[k] = v
        }
        opened = op
    }

    private fun saveFavs() {
        c.getSharedPreferences("lib", Context.MODE_PRIVATE).edit()
            .putStringSet("favs", HashSet(favs)).apply()
    }

    private fun saveShelves() {
        val o = JSONObject()
        shelves.forEach { (k, v) -> o.put(k, JSONArray(v)) }
        c.getSharedPreferences("lib", Context.MODE_PRIVATE).edit()
            .putString("shelves", o.toString()).apply()
    }

    fun addFav(p: String) {
        if (p !in favs) {
            favs = favs + p
            saveFavs()
        }
    }

    fun toggleFav(p: String) {
        favs = if (p in favs) favs - p else favs + p
        saveFavs()
    }

    fun createShelf(n: String) {
        val t = n.trim()
        if (t.isNotEmpty() && t !in shelves) {
            shelves = shelves + (t to emptyList<String>())
            saveShelves()
        }
    }

    fun deleteShelf(n: String) {
        shelves = shelves - n
        saveShelves()
    }

    fun addToShelf(n: String, p: String) {
        createShelf(n)
        val l = shelves[n] ?: return
        if (p !in l) {
            shelves = shelves + (n to (l + p))
            saveShelves()
        }
    }

    fun removeFromShelf(n: String, p: String) {
        val l = shelves[n] ?: return
        shelves = shelves + (n to (l - p))
        saveShelves()
    }

    fun setOpened(p: String, t: Long) {
        opened = opened + (p to t)
        c.getSharedPreferences("opened", Context.MODE_PRIVATE).edit().putLong(p, t).apply()
    }

    fun touch(p: String) = setOpened(p, System.currentTimeMillis())
}

/* ---------- Backup / restore ---------- */

fun bookId(b: BookItem): String = b.title + "|" + File(b.path).length()

fun buildBackup(c: Context, books: List<BookItem>, lib: LibState, prefs: Prefs): String {
    val root = JSONObject()
    root.put("app", "Book")
    root.put("version", 2)
    val p = JSONObject()
    p.put("effect", prefs.effect)
    p.put("theme", prefs.theme)
    p.put("font", prefs.fontSize)
    p.put("sound", prefs.sound)
    root.put("prefs", p)
    val bs = JSONObject()
    books.forEach { b ->
        val o = JSONObject()
        o.put("title", b.title)
        o.put("pos", loadPos(c, b.path))
        o.put("epos", loadPos(c, "epub:" + b.path))
        o.put("prog", loadProgress(c, b.path).toDouble())
        o.put("bm", loadBookmarks(c, b.path).joinToString(","))
        o.put("ebm", loadBookmarks(c, "epub:" + b.path).joinToString(","))
        o.put("fav", b.path in lib.favs)
        o.put("opened", lib.opened[b.path] ?: 0L)
        val sh = JSONArray()
        lib.shelves.forEach { (n, l) -> if (b.path in l) sh.put(n) }
        o.put("shelves", sh)
        val af = annotFile(c, b.path)
        if (af.exists()) {
            try { o.put("annot", af.readText()) } catch (_: Throwable) {}
        }
        bs.put(bookId(b), o)
    }
    root.put("books", bs)
    root.put("shelfNames", JSONArray(lib.shelves.keys.toList()))
    val st = JSONObject()
    c.getSharedPreferences("stats", Context.MODE_PRIVATE).all.forEach { (k, v) ->
        if (k.startsWith("d_") && v is Long) st.put(k, v)
    }
    root.put("stats", st)
    return root.toString()
}

fun applyBookData(c: Context, path: String, o: JSONObject, lib: LibState) {
    val pos = o.optInt("pos", 0)
    if (loadPos(c, path) == 0 && pos > 0) savePos(c, path, pos)
    val epos = o.optInt("epos", 0)
    if (loadPos(c, "epub:$path") == 0 && epos > 0) savePos(c, "epub:$path", epos)
    val prog = o.optDouble("prog", 0.0).toFloat()
    if (loadProgress(c, path) < prog) saveProgress(c, path, prog)
    val bm = (loadBookmarks(c, path) + o.optString("bm", "").split(",").mapNotNull { it.toIntOrNull() })
        .distinct().sorted()
    if (bm.isNotEmpty()) saveBookmarks(c, path, bm)
    val ebm = (loadBookmarks(c, "epub:$path") + o.optString("ebm", "").split(",").mapNotNull { it.toIntOrNull() })
        .distinct().sorted()
    if (ebm.isNotEmpty()) saveBookmarks(c, "epub:$path", ebm)
    if (o.optBoolean("fav", false)) lib.addFav(path)
    val op = o.optLong("opened", 0L)
    if (op > (lib.opened[path] ?: 0L)) lib.setOpened(path, op)
    val sh = o.optJSONArray("shelves")
    if (sh != null) {
        for (i in 0 until sh.length()) lib.addToShelf(sh.getString(i), path)
    }
    val an = o.optString("annot", "")
    if (an.isNotEmpty()) {
        try {
            val af = annotFile(c, path)
            if (!af.exists()) af.writeText(an)
        } catch (_: Throwable) {
        }
    }
}

fun applyPending(c: Context, b: BookItem, lib: LibState) {
    val sp = c.getSharedPreferences("restore", Context.MODE_PRIVATE)
    val id = bookId(b)
    val s = sp.getString(id, null) ?: return
    try {
        applyBookData(c, b.path, JSONObject(s), lib)
    } catch (_: Throwable) {
    }
    sp.edit().remove(id).apply()
}

fun restoreBackup(c: Context, text: String, books: List<BookItem>, lib: LibState, prefs: Prefs): Int {
    val root = JSONObject(text)
    root.optJSONObject("prefs")?.let { p ->
        prefs.effect = p.optString("effect", prefs.effect)
        prefs.theme = p.optString("theme", prefs.theme)
        prefs.fontSize = p.optInt("font", prefs.fontSize)
        prefs.sound = p.optBoolean("sound", prefs.sound)
    }
    val names = root.optJSONArray("shelfNames")
    if (names != null) {
        for (i in 0 until names.length()) lib.createShelf(names.getString(i))
    }
    val st = root.optJSONObject("stats")
    if (st != null) {
        val sp = c.getSharedPreferences("stats", Context.MODE_PRIVATE)
        val e = sp.edit()
        st.keys().forEach { k ->
            val v = st.optLong(k, 0L)
            if (v > sp.getLong(k, 0L)) e.putLong(k, v)
        }
        e.apply()
    }
    val bs = root.optJSONObject("books") ?: return 0
    val pend = c.getSharedPreferences("restore", Context.MODE_PRIVATE).edit()
    val ids = books.associateBy { bookId(it) }
    var matched = 0
    bs.keys().forEach { id ->
        val o = bs.getJSONObject(id)
        val b = ids[id]
        if (b != null) {
            applyBookData(c, b.path, o, lib)
            matched++
        } else {
            pend.putString(id, o.toString())
        }
    }
    pend.apply()
    return matched
}

/* ---------- Covers ---------- */

val coverLock = Mutex()

fun imgExt(n: String): Boolean {
    val l = n.lowercase()
    return l.endsWith(".jpg") || l.endsWith(".jpeg") || l.endsWith(".png") || l.endsWith(".webp")
}

fun natKey(s: String): String = s.lowercase().replace(Regex("\\d+")) { it.value.padStart(8, '0') }

fun comicNames(zf: ZipFile): List<String> =
    zf.entries().toList().filter { !it.isDirectory && imgExt(it.name) }.map { it.name }.sortedBy { natKey(it) }

fun decodeComic(zf: ZipFile, name: String, maxW: Int): Bitmap? {
    return try {
        val e = zf.getEntry(name)
        if (e == null) {
            null
        } else {
            val bytes = zf.getInputStream(e).use { it.readBytes() }
            val o = BitmapFactory.Options()
            o.inJustDecodeBounds = true
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size, o)
            var s = 1
            while (o.outWidth / s > maxW) s *= 2
            val o2 = BitmapFactory.Options()
            o2.inSampleSize = s
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size, o2)
        }
    } catch (t: Throwable) {
        null
    }
}

fun comicCover(path: String): Bitmap? {
    return try {
        ZipFile(File(path)).use { zf ->
            val n = comicNames(zf).firstOrNull()
            if (n == null) null else decodeComic(zf, n, 360)
        }
    } catch (t: Throwable) {
        null
    }
}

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
        "Comic" -> comicCover(b.path)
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
    val scope = rememberCoroutineScope()
    val prefs = remember { Prefs().also { loadPrefs(context, it) } }
    val lib = remember { LibState(context) }
    var showSplash by remember { mutableStateOf(true) }
    var reading by remember { mutableStateOf<BookItem?>(null) }
    var showStats by remember { mutableStateOf(false) }
    val books = remember { mutableStateListOf<BookItem>().apply { addAll(loadBooks(context)) } }
    var access by remember { mutableStateOf(hasStorageAccess(context)) }
    var scanning by remember { mutableStateOf(false) }
    var scanTick by remember { mutableIntStateOf(0) }

    val permLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        scanTick++
    }

    val exportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val text = buildBackup(context, books.toList(), lib, prefs)
                val ok = withContext(Dispatchers.IO) {
                    try {
                        context.contentResolver.openOutputStream(uri)?.use { it.write(text.toByteArray(Charsets.UTF_8)) }
                        true
                    } catch (e: Throwable) {
                        false
                    }
                }
                Toast.makeText(
                    context,
                    if (ok) "ব্যাকআপ সেভ হয়েছে" else "ব্যাকআপ সেভ করা যায়নি",
                    Toast.LENGTH_LONG
                ).show()
            }
        }
    }

    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            scope.launch {
                val text = withContext(Dispatchers.IO) {
                    try {
                        context.contentResolver.openInputStream(uri)?.use { String(it.readBytes(), Charsets.UTF_8) }
                    } catch (e: Throwable) {
                        null
                    }
                }
                if (text == null) {
                    Toast.makeText(context, "ফাইল পড়া যায়নি", Toast.LENGTH_LONG).show()
                } else {
                    try {
                        val n = restoreBackup(context, text, books.toList(), lib, prefs)
                        lib.reload()
                        Toast.makeText(
                            context,
                            "ফিরে এসেছে। $n টি বইয়ের তথ্য মিলেছে, বাকিগুলো বই পাওয়া গেলেই মিলবে",
                            Toast.LENGTH_LONG
                        ).show()
                    } catch (e: Throwable) {
                        Toast.makeText(context, "এটা ঠিক ব্যাকআপ ফাইল না", Toast.LENGTH_LONG).show()
                    }
                }
            }
        }
    }

    LaunchedEffect(Unit) {
        delay(3000)
        showSplash = false
    }

    LaunchedEffect(prefs.effect, prefs.theme, prefs.fontSize, prefs.sound) {
        savePrefs(context, prefs)
    }

    LaunchedEffect(reading?.path) {
        val p = reading?.path
        if (p != null) {
            while (true) {
                delay(10000)
                if (Fg.on) addSeconds(context, p, 10)
            }
        }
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
                    val nb = BookItem(f.name, f.absolutePath, typeOf(f.name))
                    books.add(nb)
                    applyPending(context, nb, lib)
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
                lib.reload()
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
    } else if (showStats) {
        StatsScreen(books) { showStats = false }
    } else if (r != null) {
        if (r.type == "PDF") PdfReader(r, prefs) { reading = null }
        else if (r.type == "EPUB") EpubReader(r, prefs) { reading = null }
        else if (r.type == "Comic") ComicReader(r, prefs) { reading = null }
        else TextReader(r, prefs) { reading = null }
    } else {
        Library(
            books = books,
            lib = lib,
            scanning = scanning,
            access = access,
            onRequestAccess = requestAccess,
            onStats = { showStats = true },
            onExport = { exportLauncher.launch("Book-backup.json") },
            onImport = { importLauncher.launch(arrayOf("*/*")) }
        ) { b ->
            when (b.type) {
                "PDF", "EPUB", "Text", "Comic" -> {
                    if (b.path.lowercase().endsWith(".cbr")) {
                        Toast.makeText(context, "CBR এখনো সাপোর্ট করে না, CBZ ব্যবহার করো", Toast.LENGTH_SHORT).show()
                    } else {
                        lib.touch(b.path)
                        reading = b
                    }
                }
                else -> Toast.makeText(context, "এই format-এর reader নেই", Toast.LENGTH_SHORT).show()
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

/* ---------- Stats screen ---------- */

fun fmtTime(sec: Long): String {
    val h = sec / 3600
    val m = (sec % 3600) / 60
    return if (h > 0) "$h ঘণ্টা $m মিনিট" else "$m মিনিট"
}

@Composable
fun StatsScreen(books: List<BookItem>, onBack: () -> Unit) {
    val context = LocalContext.current
    BackHandler(onBack = onBack)
    val sp = context.getSharedPreferences("stats", Context.MODE_PRIVATE)
    val today = LocalDate.now()
    val days = (6 downTo 0).map { today.minusDays(it.toLong()) }
    val secs = days.map { sp.getLong("d_$it", 0L) }
    val mx = max(60L, secs.maxOrNull() ?: 0L)
    var total = 0L
    sp.all.forEach { (k, v) -> if (k.startsWith("d_") && v is Long) total += v }
    var streak = 0
    var d = today
    if (sp.getLong("d_$d", 0L) == 0L) d = d.minusDays(1)
    while (sp.getLong("d_$d", 0L) > 0L) {
        streak++
        d = d.minusDays(1)
    }
    val finished = books.count { loadProgress(context, it.path) >= 0.97f }
    val started = books.count { loadProgress(context, it.path) > 0.01f }

    Column(
        Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(Color(0xFF2A1B12), Color(0xFF0F0A07))))
            .systemBarsPadding()
            .padding(20.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Chip("← ফিরে", false, onBack)
            Spacer(Modifier.width(14.dp))
            Text("পড়ার হিসাব", color = Cream, fontSize = 24.sp, fontFamily = FontFamily.Serif, fontWeight = FontWeight.Bold)
        }
        Spacer(Modifier.height(24.dp))
        Column(Modifier.fillMaxWidth().glass().padding(18.dp)) {
            Text("আজ", color = Muted, fontSize = 13.sp)
            Text(fmtTime(secs.last()), color = Cream, fontSize = 28.sp, fontFamily = FontFamily.Serif)
        }
        Spacer(Modifier.height(14.dp))
        Column(Modifier.fillMaxWidth().glass().padding(18.dp)) {
            Text("গত ৭ দিন", color = Muted, fontSize = 13.sp)
            Spacer(Modifier.height(12.dp))
            Row(
                Modifier.fillMaxWidth().height(130.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.Bottom
            ) {
                for (i in 0 until 7) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("${secs[i] / 60}", color = Muted, fontSize = 10.sp)
                        Spacer(Modifier.height(3.dp))
                        Box(
                            Modifier
                                .width(22.dp)
                                .height(max(3f, 90f * secs[i] / mx).dp)
                                .clip(RoundedCornerShape(5.dp))
                                .background(Gold)
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(days[i].dayOfWeek.name.take(3), color = Muted, fontSize = 10.sp)
                    }
                }
            }
            Text("(মিনিটে)", color = Muted, fontSize = 10.sp)
        }
        Spacer(Modifier.height(14.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            Column(Modifier.weight(1f).glass().padding(16.dp)) {
                Text("মোট সময়", color = Muted, fontSize = 12.sp)
                Text(fmtTime(total), color = Cream, fontSize = 16.sp)
            }
            Column(Modifier.weight(1f).glass().padding(16.dp)) {
                Text("টানা দিন", color = Muted, fontSize = 12.sp)
                Text("$streak দিন", color = Cream, fontSize = 16.sp)
            }
        }
        Spacer(Modifier.height(14.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            Column(Modifier.weight(1f).glass().padding(16.dp)) {
                Text("শুরু করেছি", color = Muted, fontSize = 12.sp)
                Text("$started টি বই", color = Cream, fontSize = 16.sp)
            }
            Column(Modifier.weight(1f).glass().padding(16.dp)) {
                Text("শেষ করেছি", color = Muted, fontSize = 12.sp)
                Text("$finished টি বই", color = Cream, fontSize = 16.sp)
            }
        }
        Spacer(Modifier.height(14.dp))
        Text("সময় গোনা হয় শুধু বই খোলা থাকা অবস্থায়।", color = Muted, fontSize = 12.sp)
    }
}

/* ---------- Library ---------- */

@Composable
fun Library(
    books: SnapshotStateList<BookItem>,
    lib: LibState,
    scanning: Boolean,
    access: Boolean,
    onRequestAccess: () -> Unit,
    onStats: () -> Unit,
    onExport: () -> Unit,
    onImport: () -> Unit,
    onOpen: (BookItem) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var filter by remember { mutableStateOf("All") }
    var sortRecent by remember { mutableStateOf(false) }
    var query by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var toRemove by remember { mutableStateOf<BookItem?>(null) }
    var menuBook by remember { mutableStateOf<BookItem?>(null) }
    var toolsOpen by remember { mutableStateOf(false) }
    var newShelfOpen by remember { mutableStateOf(false) }
    var newShelfName by remember { mutableStateOf("") }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
        if (uris.isNotEmpty()) {
            scope.launch {
                busy = true
                val added = withContext(Dispatchers.IO) { uris.mapNotNull { copyIntoApp(context, it) } }
                added.forEach { nb ->
                    val dup = books.any { it.title == nb.title && File(it.path).length() == File(nb.path).length() }
                    if (dup) {
                        File(nb.path).delete()
                    } else {
                        books.add(nb)
                        applyPending(context, nb, lib)
                    }
                }
                saveBooks(context, books)
                lib.reload()
                busy = false
            }
        }
    }

    val recent = books
        .filter { (lib.opened[it.path] ?: 0L) > 0L }
        .sortedByDescending { lib.opened[it.path] ?: 0L }
        .take(10)

    val filtered = books.filter { b ->
        val okF = when {
            filter == "All" -> true
            filter == "FAV" -> b.path in lib.favs
            filter.startsWith("T:") -> b.type == filter.substring(2)
            filter.startsWith("S:") -> b.path in (lib.shelves[filter.substring(2)] ?: emptyList())
            else -> true
        }
        okF && (query.isBlank() || b.title.contains(query.trim(), ignoreCase = true))
    }
    val shown = if (sortRecent) filtered.sortedByDescending { lib.opened[it.path] ?: 0L }
    else filtered.sortedBy { it.title.lowercase() }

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
                        .clickable { toolsOpen = true }
                        .padding(horizontal = 16.dp, vertical = 10.dp)
                ) { Text("☰", color = Cream, fontSize = 22.sp) }
                Spacer(Modifier.width(10.dp))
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
                Chip("All", filter == "All") { filter = "All" }
                Chip("♥ প্রিয়", filter == "FAV") { filter = "FAV" }
                lib.shelves.keys.forEach { n ->
                    Chip("📚 $n", filter == "S:$n") { filter = "S:$n" }
                }
                Chip("＋ Shelf", false) { newShelfOpen = true }
                listOf("PDF", "EPUB", "Comic", "Text", "Other").forEach { t ->
                    Chip(t, filter == "T:$t") { filter = "T:$t" }
                }
                Chip(if (sortRecent) "↕ সবশেষ পড়া" else "↕ নাম", false) { sortRecent = !sortRecent }
            }
            if (filter.startsWith("S:")) {
                Spacer(Modifier.height(8.dp))
                Text(
                    "🗑 এই shelf মুছো (বই মুছবে না)", color = Muted, fontSize = 12.sp,
                    modifier = Modifier.clickable {
                        lib.deleteShelf(filter.substring(2))
                        filter = "All"
                    }.padding(vertical = 4.dp)
                )
            }
            Spacer(Modifier.height(16.dp))
            if (shown.isEmpty()) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text(
                        if (scanning) "বই খোঁজা হচ্ছে..."
                        else if (query.isNotBlank()) "কোনো বই পাওয়া যায়নি"
                        else if (filter != "All") "এখানে কোনো বই নেই"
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
                    if (recent.isNotEmpty() && filter == "All" && query.isBlank()) {
                        item(span = { GridItemSpan(maxLineSpan) }) {
                            RecentBar(recent, onOpen)
                        }
                    }
                    items(shown, key = { it.path }) { b ->
                        BookCard(b, b.path in lib.favs, { onOpen(b) }, { menuBook = b })
                    }
                }
            }
        }
    }

    if (toolsOpen) {
        AlertDialog(
            onDismissRequest = { toolsOpen = false },
            title = { Text("টুলস") },
            text = {
                Column {
                    TextButton(onClick = { toolsOpen = false; onStats() }) { Text("📊 পড়ার হিসাব দেখো") }
                    TextButton(onClick = { toolsOpen = false; onExport() }) { Text("💾 ব্যাকআপ তৈরি করো (Export)") }
                    TextButton(onClick = { toolsOpen = false; onImport() }) { Text("📥 ব্যাকআপ ফিরিয়ে আনো (Import)") }
                }
            },
            confirmButton = { TextButton(onClick = { toolsOpen = false }) { Text("বন্ধ") } }
        )
    }

    if (newShelfOpen) {
        AlertDialog(
            onDismissRequest = { newShelfOpen = false },
            title = { Text("নতুন shelf") },
            text = {
                Box(Modifier.fillMaxWidth().glass(RoundedCornerShape(12.dp)).padding(12.dp)) {
                    if (newShelfName.isEmpty()) Text("যেমন: উপন্যাস", color = Muted, fontSize = 15.sp)
                    BasicTextField(
                        value = newShelfName,
                        onValueChange = { newShelfName = it },
                        singleLine = true,
                        textStyle = TextStyle(color = Color.White, fontSize = 15.sp),
                        cursorBrush = SolidColor(Gold),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    lib.createShelf(newShelfName)
                    if (newShelfName.isNotBlank()) filter = "S:" + newShelfName.trim()
                    newShelfName = ""
                    newShelfOpen = false
                }) { Text("বানাও") }
            },
            dismissButton = { TextButton(onClick = { newShelfOpen = false }) { Text("না") } }
        )
    }

    val mb = menuBook
    if (mb != null) {
        AlertDialog(
            onDismissRequest = { menuBook = null },
            title = { Text(mb.title.substringBeforeLast('.'), maxLines = 2, overflow = TextOverflow.Ellipsis) },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    TextButton(onClick = { lib.toggleFav(mb.path) }) {
                        Text(if (mb.path in lib.favs) "♥ প্রিয় থেকে সরাও" else "♥ প্রিয়তে রাখো")
                    }
                    lib.shelves.forEach { (n, l) ->
                        val inShelf = mb.path in l
                        TextButton(onClick = {
                            if (inShelf) lib.removeFromShelf(n, mb.path) else lib.addToShelf(n, mb.path)
                        }) { Text((if (inShelf) "✓ " else "＋ ") + "📚 " + n) }
                    }
                    TextButton(onClick = { menuBook = null; toRemove = mb }) { Text("✕ লাইব্রেরি থেকে সরাও") }
                }
            },
            confirmButton = { TextButton(onClick = { menuBook = null }) { Text("ঠিক আছে") } }
        )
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
fun RecentBar(list: List<BookItem>, onOpen: (BookItem) -> Unit) {
    Column(Modifier.fillMaxWidth()) {
        Text("সম্প্রতি পড়া", color = Gold, fontSize = 13.sp)
        Spacer(Modifier.height(8.dp))
        Row(
            Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            list.forEach { b -> RecentItem(b) { onOpen(b) } }
        }
        Spacer(Modifier.height(4.dp))
    }
}

@Composable
fun RecentItem(b: BookItem, onClick: () -> Unit) {
    val context = LocalContext.current
    val cover by rememberCover(b)
    val prog = loadProgress(context, b.path)
    Column(
        Modifier
            .width(92.dp)
            .clickable(onClick = onClick)
    ) {
        Box(
            Modifier
                .fillMaxWidth()
                .height(128.dp)
                .clip(RoundedCornerShape(4.dp, 8.dp, 8.dp, 4.dp))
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
            Box(
                Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .padding(6.dp)
            ) { ProgressBar(prog) }
        }
        Spacer(Modifier.height(4.dp))
        Text(
            b.title.substringBeforeLast('.'), color = Cream, fontSize = 11.sp,
            maxLines = 1, overflow = TextOverflow.Ellipsis
        )
        Text("${(prog * 100).toInt()}%", color = Muted, fontSize = 10.sp)
    }
}

@Composable
fun BookCard(b: BookItem, fav: Boolean, onClick: () -> Unit, onMenu: () -> Unit) {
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
            if (fav) {
                Text(
                    "♥", color = Color(0xFFE05A5A), fontSize = 16.sp,
                    modifier = Modifier.align(Alignment.TopStart).padding(start = 14.dp, top = 8.dp)
                )
            }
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
                    .clickable(onClick = onMenu)
                    .padding(horizontal = 11.dp, vertical = 3.dp)
            ) { Text("⋮", color = Cream, fontSize = 14.sp) }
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
    topExtra: (@Composable () -> Unit)? = null,
    annotBar: (@Composable () -> Unit)? = null,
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
                if (topExtra != null) {
                    topExtra()
                    Spacer(Modifier.width(8.dp))
                }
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
            if (annotBar != null) {
                Spacer(Modifier.height(8.dp))
                annotBar()
            }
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
                Row(
                    Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Chip("কাগজ বাঁকানো", prefs.effect == "Curl") { prefs.effect = "Curl" }
                    Chip("3D ফ্লিপ", prefs.effect == "3D") { prefs.effect = "3D" }
                    Chip("স্লাইড", prefs.effect == "Slide") { prefs.effect = "Slide" }
                    Chip("নেই", prefs.effect == "None") { prefs.effect = "None" }
                    Chip(if (prefs.sound) "🔊 শব্দ" else "🔇 শব্দ", prefs.sound) { prefs.sound = !prefs.sound }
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

/* ---------- Zoom ---------- */

class ZoomState {
    var zoom by mutableFloatStateOf(1f)
    var offset by mutableStateOf(Offset.Zero)
    var drawMode = false

    fun reset() {
        zoom = 1f
        offset = Offset.Zero
    }
}

fun Modifier.zoomable(zs: ZoomState): Modifier = this
    .pointerInput(zs) {
        detectTapGestures(onDoubleTap = {
            if (zs.zoom > 1.01f) zs.reset() else zs.zoom = 2.5f
        })
    }
    .pointerInput(zs) {
        awaitEachGesture {
            awaitFirstDown(requireUnconsumed = false)
            do {
                val event = awaitPointerEvent()
                val pressed = event.changes.count { it.pressed }
                if (pressed >= 2 || (zs.zoom > 1.01f && !zs.drawMode)) {
                    val zc = event.calculateZoom()
                    val pan = event.calculatePan()
                    val nz = (zs.zoom * zc).coerceIn(1f, 5f)
                    val mx = (nz - 1f) * size.width / 2f
                    val my = (nz - 1f) * size.height / 2f
                    zs.zoom = nz
                    zs.offset = if (nz <= 1.01f) Offset.Zero
                    else Offset(
                        (zs.offset.x + pan.x).coerceIn(-mx, mx),
                        (zs.offset.y + pan.y).coerceIn(-my, my)
                    )
                    event.changes.forEach { if (it.positionChanged()) it.consume() }
                }
            } while (event.changes.any { it.pressed })
        }
    }

/* ---------- Flip engine (3D / slide) ---------- */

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
    sound: Boolean = true,
    page: @Composable (Int) -> Unit
) {
    val prog = remember { Animatable(0f) }
    var from by remember { mutableIntStateOf(target.coerceIn(0, max(0, total - 1))) }
    var to by remember { mutableIntStateOf(from) }
    var anim by remember { mutableStateOf(false) }

    LaunchedEffect(target) {
        if (target != from && target in 0 until total) {
            if (sound) PageSound.play()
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

/* ---------- Real paper curl ---------- */

fun DrawScope.drawFitImg(img: ImageBitmap, filter: ColorFilter?) {
    val s = min(size.width / img.width, size.height / img.height)
    val dw = img.width * s
    val dh = img.height * s
    drawImage(
        img,
        dstOffset = IntOffset(((size.width - dw) / 2f).roundToInt(), ((size.height - dh) / 2f).roundToInt()),
        dstSize = IntSize(max(1, dw.roundToInt()), max(1, dh.roundToInt())),
        colorFilter = filter
    )
}

fun DrawScope.drawCurl(a: ImageBitmap, q: Float, paper: Color, filter: ColorFilter?) {
    val W = size.width
    val H = size.height
    val s = min(W / a.width, H / a.height)
    val dw = a.width * s
    val dh = a.height * s
    val ox = (W - dw) / 2f
    val oy = (H - dh) / 2f
    val r = dw * 0.085f
    val p = dw - q * (dw + r)
    val dstO = IntOffset(ox.roundToInt(), oy.roundToInt())
    val dstS = IntSize(max(1, dw.roundToInt()), max(1, dh.roundToInt()))
    val half = PIF / 2f

    // shadow cast on the page below, right of the curl crest
    val crest = p + r
    if (crest < dw) {
        val left = max(0f, crest)
        val wdt = min(r * 2.4f, dw - left)
        if (wdt > 0f) {
            drawRect(
                Brush.horizontalGradient(
                    listOf(Color(0x66000000), Color.Transparent),
                    startX = ox + left,
                    endX = ox + left + r * 2.4f
                ),
                topLeft = Offset(ox + left, oy),
                size = Size(wdt, dh)
            )
        }
    }

    // flat part of the turning page
    val flatEnd = min(p, dw)
    if (flatEnd > 0f) {
        clipRect(left = ox, top = 0f, right = ox + flatEnd, bottom = H) {
            drawImage(a, dstOffset = dstO, dstSize = dstS, colorFilter = filter)
        }
    }

    // flap start edge and its shadow on the flat page
    val c = 2f * p + PIF * r
    val backL = max(0f, c - dw)
    val backR = min(p, dw)
    val hasBack = (c - dw) < p && backR > backL
    if (hasBack && backL > 0f) {
        val sh = 34f
        drawRect(
            Brush.horizontalGradient(
                listOf(Color.Transparent, Color(0x55000000)),
                startX = ox + backL - sh,
                endX = ox + backL
            ),
            topLeft = Offset(ox + max(0f, backL - sh), oy),
            size = Size(min(sh, backL), dh)
        )
    }

    // curved part
    val wrapEnd = min(dw, p + PIF * r)
    var x0 = max(p, 0f)
    while (x0 < wrapEnd) {
        val x1 = min(x0 + 3f, wrapEnd)
        val t0 = (x0 - p) / r
        val t1 = (x1 - p) / r
        val sc0 = p + r * sin(t0)
        val sc1 = p + r * sin(t1)
        val left = min(sc0, sc1)
        val right = max(sc0, sc1)
        if (right > 0f && left < dw) {
            val dl = ox + left
            val wd = max(1f, right - left) + 1f
            if (t0 < half) {
                val sxi = min((x0 / s).toInt(), a.width - 1)
                val swi = max(1, min(((x1 - x0) / s).roundToInt(), a.width - sxi))
                drawImage(
                    a,
                    srcOffset = IntOffset(sxi, 0),
                    srcSize = IntSize(swi, a.height),
                    dstOffset = IntOffset(dl.roundToInt(), oy.roundToInt()),
                    dstSize = IntSize(max(1, wd.roundToInt()), dstS.height),
                    colorFilter = filter
                )
                drawRect(Color.Black.copy(alpha = 0.20f * t0 / half), Offset(dl, oy), Size(wd, dh))
            } else {
                drawRect(paper, Offset(dl, oy), Size(wd, dh))
                val k = (t0 - half) / half
                drawRect(
                    Color.Black.copy(alpha = (0.10f + 0.20f * (1f - k)).coerceIn(0f, 1f)),
                    Offset(dl, oy),
                    Size(wd, dh)
                )
            }
        }
        x0 = x1
    }

    // flat back side of the flap
    if (hasBack) {
        drawRect(paper, Offset(ox + backL, oy), Size(backR - backL, dh))
        clipRect(left = ox + backL, top = 0f, right = ox + backR, bottom = H) {
            scale(-1f, 1f, pivot = Offset(ox + c / 2f, 0f)) {
                drawImage(a, dstOffset = dstO, dstSize = dstS, alpha = 0.10f, colorFilter = filter)
            }
        }
        drawRect(
            Brush.horizontalGradient(
                listOf(Color.Transparent, Color(0x30000000)),
                startX = ox + backL,
                endX = ox + backR
            ),
            topLeft = Offset(ox + backL, oy),
            size = Size(backR - backL, dh)
        )
    }
}

@Composable
fun CurlBook(
    total: Int,
    target: Int,
    onTarget: (Int) -> Unit,
    bg: Color,
    filter: ColorFilter?,
    sound: Boolean,
    zs: ZoomState,
    swipeEnabled: Boolean,
    getBmp: (Int) -> Bitmap?,
    modifier: Modifier = Modifier,
    overlay: @Composable (Int) -> Unit = {}
) {
    var cur by remember { mutableIntStateOf(target.coerceIn(0, max(0, total - 1))) }
    var mode by remember { mutableIntStateOf(0) }
    var qv by remember { mutableFloatStateOf(0f) }
    var locked by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    fun settle(m: Int, complete: Boolean) {
        if (locked) return
        scope.launch {
            locked = true
            if (complete && sound) PageSound.play()
            val goal = if (m == 1) (if (complete) 1f else 0f) else (if (complete) 0f else 1f)
            animate(qv, goal, animationSpec = tween(320, easing = FastOutSlowInEasing)) { v, _ -> qv = v }
            if (complete) cur = if (m == 1) cur + 1 else cur - 1
            mode = 0
            qv = 0f
            if (complete) onTarget(cur)
            locked = false
        }
    }

    LaunchedEffect(target, locked) {
        if (!locked && target != cur && target in 0 until total) {
            if (target == cur + 1) {
                mode = 1
                qv = 0f
                settle(1, true)
            } else if (target == cur - 1) {
                mode = 2
                qv = 1f
                settle(2, true)
            } else {
                cur = target
                mode = 0
            }
        }
    }

    val aIdx = if (mode == 2) cur - 1 else cur
    val bIdx = if (mode == 1) cur + 1 else if (mode == 2) cur else -1
    val aBmp = getBmp(aIdx)
    val bBmp = if (bIdx >= 0) getBmp(bIdx) else null
    val aImg = remember(aBmp) { aBmp?.asImageBitmap() }
    val bImg = remember(bBmp) { bBmp?.asImageBitmap() }

    Box(
        modifier.pointerInput(total, swipeEnabled, sound) {
            var dm = 0
            var startX = 0f
            detectHorizontalDragGestures(
                onDragStart = { dm = 0 },
                onDragEnd = {
                    if (dm != 0) {
                        val m = dm
                        dm = 0
                        settle(m, if (m == 1) qv > 0.2f else qv < 0.8f)
                    }
                },
                onDragCancel = {
                    if (dm != 0) {
                        val m = dm
                        dm = 0
                        settle(m, false)
                    }
                },
                onHorizontalDrag = { change, dx ->
                    if (swipeEnabled && !locked) {
                        val w = size.width.toFloat()
                        if (dm == 0) {
                            if (dx < 0f && cur < total - 1) {
                                dm = 1
                                mode = 1
                                startX = change.previousPosition.x
                            } else if (dx > 0f && cur > 0) {
                                dm = 2
                                mode = 2
                                startX = change.previousPosition.x
                            }
                        }
                        if (dm == 1) {
                            qv = ((startX - change.position.x) / (w * 0.85f)).coerceIn(0f, 1f)
                            change.consume()
                        } else if (dm == 2) {
                            qv = (1f - (change.position.x - startX) / (w * 0.85f)).coerceIn(0f, 1f)
                            change.consume()
                        }
                    }
                }
            )
        }
    ) {
        Box(
            Modifier
                .fillMaxSize()
                .zoomable(zs)
        ) {
            Box(
                Modifier
                    .fillMaxSize()
                    .graphicsLayer(
                        scaleX = zs.zoom,
                        scaleY = zs.zoom,
                        translationX = zs.offset.x,
                        translationY = zs.offset.y
                    )
            ) {
                Canvas(Modifier.fillMaxSize()) {
                    drawRect(bg)
                    if (mode == 0) {
                        if (aImg != null) drawFitImg(aImg, filter)
                    } else {
                        if (bImg != null) drawFitImg(bImg, filter)
                        if (aImg != null) drawCurl(aImg, qv, bg, filter)
                    }
                }
                if (mode == 0) overlay(cur)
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
    val zs = remember { ZoomState() }
    var bms by remember { mutableStateOf(loadBookmarks(context, book.path)) }

    val store = remember(book.path) { AnnotStore(context, book.path) }
    var annotOn by remember { mutableStateOf(false) }
    var tool by remember { mutableStateOf("none") }
    var penColor by remember { mutableIntStateOf(PEN_COLORS[1]) }
    var hlColor by remember { mutableIntStateOf(HL_COLORS[0]) }
    var widthSel by remember { mutableIntStateOf(1) }
    var noteEdit by remember { mutableStateOf<NoteEdit?>(null) }
    zs.drawMode = tool != "none"

    LaunchedEffect(target) {
        zs.reset()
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
    val eff = prefs.effect

    val overlay: @Composable (Int) -> Unit = { i ->
        PageAnnotLayer(
            idx = i,
            bmp = cache[i],
            store = store,
            tool = tool,
            color = if (tool == "hl") hlColor else penColor,
            widthSel = widthSel,
            onNote = { n, x, y -> noteEdit = NoteEdit(i, n, x, y) }
        )
    }

    val bar: (@Composable () -> Unit)? = if (annotOn) {
        @Composable {
            AnnotBar(
                tool = tool,
                onTool = { tool = it },
                color = if (tool == "hl") hlColor else penColor,
                onColor = { if (tool == "hl") hlColor = it else penColor = it },
                widthSel = widthSel,
                onWidth = { widthSel = it },
                onUndo = { store.undo(target) },
                onDone = {
                    annotOn = false
                    tool = "none"
                }
            )
        }
    } else null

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
        onJumpBookmark = { target = it.coerceIn(0, max(0, total - 1)) },
        topExtra = {
            Chip("✏", annotOn) {
                annotOn = !annotOn
                tool = if (annotOn) "pen" else "none"
            }
        },
        annotBar = bar
    ) {
        if (renderer == null || total == 0) {
            Text("এই PDF খোলা গেল না", color = Muted, modifier = Modifier.align(Alignment.Center))
        } else if (eff == "Curl") {
            CurlBook(
                total = total,
                target = target,
                onTarget = { target = it },
                bg = prefs.paperBg(),
                filter = prefs.pdfFilter(),
                sound = prefs.sound,
                zs = zs,
                swipeEnabled = zs.zoom <= 1.01f && tool == "none",
                getBmp = { cache[it] },
                modifier = Modifier.fillMaxSize(),
                overlay = overlay
            )
        } else {
            FlipBook(
                total, eff, target, { target = it }, prefs.paperBg(),
                Modifier.fillMaxSize(),
                swipeEnabled = zs.zoom <= 1.01f && tool == "none",
                sound = prefs.sound
            ) { i ->
                val bmp = cache[i]
                Box(
                    Modifier
                        .fillMaxSize()
                        .zoomable(zs),
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        Modifier
                            .fillMaxSize()
                            .graphicsLayer(
                                scaleX = zs.zoom,
                                scaleY = zs.zoom,
                                translationX = zs.offset.x,
                                translationY = zs.offset.y
                            )
                    ) {
                        if (bmp != null) {
                            Image(
                                bitmap = bmp.asImageBitmap(),
                                contentDescription = null,
                                modifier = Modifier.fillMaxSize(),
                                contentScale = ContentScale.Fit,
                                colorFilter = prefs.pdfFilter()
                            )
                            overlay(i)
                        } else {
                            Text("লোড হচ্ছে...", color = prefs.textColor(), modifier = Modifier.align(Alignment.Center))
                        }
                    }
                }
            }
        }
    }

    val ne = noteEdit
    if (ne != null) {
        var text by remember(ne) { mutableStateOf(ne.note?.text ?: "") }
        AlertDialog(
            onDismissRequest = { noteEdit = null },
            title = { Text("নোট (পাতা ${ne.page + 1})") },
            text = {
                Box(Modifier.fillMaxWidth().glass(RoundedCornerShape(12.dp)).padding(12.dp)) {
                    if (text.isEmpty()) Text("এখানে লেখো...", color = Muted, fontSize = 15.sp)
                    BasicTextField(
                        value = text,
                        onValueChange = { text = it },
                        textStyle = TextStyle(color = Color.White, fontSize = 15.sp),
                        cursorBrush = SolidColor(Gold),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    val pa = store.page(ne.page)
                    ne.note?.let { pa.notes.remove(it) }
                    if (text.isNotBlank()) pa.notes.add(NoteItem(ne.x, ne.y, text.trim()))
                    store.save()
                    noteEdit = null
                }) { Text("সেভ") }
            },
            dismissButton = {
                Row {
                    if (ne.note != null) {
                        TextButton(onClick = {
                            store.page(ne.page).notes.remove(ne.note)
                            store.save()
                            noteEdit = null
                        }) { Text("মুছো") }
                    }
                    TextButton(onClick = { noteEdit = null }) { Text("বন্ধ") }
                }
            }
        )
    }
}

/* ---------- Comic (CBZ) ---------- */

val comicLock = Mutex()

@Composable
fun ComicReader(book: BookItem, prefs: Prefs, onBack: () -> Unit) {
    val context = LocalContext.current
    val zf = remember(book.path) {
        try { ZipFile(File(book.path)) } catch (e: Throwable) { null }
    }
    val names = remember(zf) {
        if (zf == null) emptyList<String>()
        else try { comicNames(zf) } catch (e: Throwable) { emptyList() }
    }
    DisposableEffect(zf) {
        onDispose {
            try { zf?.close() } catch (_: Throwable) {}
        }
    }
    val total = names.size
    var target by remember {
        mutableIntStateOf(loadPos(context, book.path).coerceIn(0, max(0, total - 1)))
    }
    val cache = remember { mutableStateMapOf<Int, Bitmap>() }
    val zs = remember { ZoomState() }
    val maxW = (context.resources.displayMetrics.widthPixels * 1.6f).toInt()

    LaunchedEffect(target) {
        zs.reset()
        savePos(context, book.path, target)
        if (total > 0) saveProgress(context, book.path, (target + 1f) / total)
    }

    LaunchedEffect(target, zf) {
        if (zf != null) {
            for (i in listOf(target, target + 1, target - 1)) {
                if (i in 0 until total && cache[i] == null) {
                    val bmp = withContext(Dispatchers.IO) {
                        comicLock.withLock { decodeComic(zf, names[i], maxW) }
                    }
                    if (bmp != null) cache[i] = bmp
                }
            }
            cache.keys.filter { abs(it - target) > 2 }.forEach { cache.remove(it) }
        }
    }

    val eff = prefs.effect

    ReaderFrame(
        prefs = prefs,
        counter = if (total > 0) "${target + 1} / $total" else "",
        showFont = false,
        onBack = onBack,
        onPrev = { target = max(0, target - 1) },
        onNext = { target = min(max(0, total - 1), target + 1) },
        progress = if (total > 1) target / (total - 1f) else 0f,
        onSeek = { f -> if (total > 0) target = (f * (total - 1)).roundToInt().coerceIn(0, total - 1) }
    ) {
        if (zf == null || total == 0) {
            Text("এই comic খোলা গেল না", color = Muted, modifier = Modifier.align(Alignment.Center))
        } else if (eff == "Curl") {
            CurlBook(
                total = total,
                target = target,
                onTarget = { target = it },
                bg = Color(0xFF111111),
                filter = null,
                sound = prefs.sound,
                zs = zs,
                swipeEnabled = zs.zoom <= 1.01f,
                getBmp = { cache[it] },
                modifier = Modifier.fillMaxSize()
            )
        } else {
            FlipBook(
                total, eff, target, { target = it }, Color(0xFF111111),
                Modifier.fillMaxSize(), swipeEnabled = zs.zoom <= 1.01f, sound = prefs.sound
            ) { i ->
                val bmp = cache[i]
                Box(
                    Modifier
                        .fillMaxSize()
                        .zoomable(zs),
                    contentAlignment = Alignment.Center
                ) {
                    if (bmp != null) {
                        Image(
                            bitmap = bmp.asImageBitmap(),
                            contentDescription = null,
                            modifier = Modifier
                                .fillMaxSize()
                                .graphicsLayer(
                                    scaleX = zs.zoom,
                                    scaleY = zs.zoom,
                                    translationX = zs.offset.x,
                                    translationY = zs.offset.y
                                ),
                            contentScale = ContentScale.Fit
                        )
                    } else {
                        Text("লোড হচ্ছে...", color = Muted)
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

    fun eff(): String = if (prefs.effect == "Curl") "3D" else prefs.effect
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
            val e = eff()
            val canNext = page < pageCount - 1
            val canPrev = page > 0
            val ok = if (forward) canNext || chapter < spine.size - 1 else canPrev || chapter > 0
            if (ok) {
                if (prefs.sound) PageSound.play()
                dir = if (forward) -1f else 1f
                if (e != "None") {
                    fold.animateTo(1f, tween(if (e == "Slide") 150 else 230, easing = FastOutSlowInEasing))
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
                if (e != "None") {
                    fold.animateTo(0f, tween(if (e == "Slide") 170 else 260, easing = FastOutSlowInEasing))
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
                    val e = eff()
                    if (e == "3D") {
                        rotationY = -80f * fold.value
                        cameraDistance = 14f * density
                        transformOrigin = TransformOrigin(0f, 0.5f)
                        alpha = 1f - 0.5f * fold.value
                    } else if (e == "Slide") {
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
    val eff = if (prefs.effect == "Curl") "3D" else prefs.effect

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
                    FlipBook(
                        s.size, eff, target, { target = it }, prefs.paperBg(),
                        Modifier.fillMaxSize(), sound = prefs.sound
                    ) { i ->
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
