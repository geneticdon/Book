package com.genetic.book

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.Bundle
import android.os.ParcelFileDescriptor
import android.provider.OpenableColumns
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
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
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

val Cream = Color(0xFFF3E6C8)
val Gold = Color(0xFFC98A3B)
val Muted = Color(0xFFB89B72)

data class BookItem(val title: String, val uri: Uri, val type: String)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
        )
        setContent {
            MaterialTheme(colorScheme = darkColorScheme()) { App() }
        }
    }
}

fun Modifier.glass(shape: Shape = RoundedCornerShape(22.dp)): Modifier = this
    .clip(shape)
    .background(Brush.linearGradient(listOf(Color(0x33FFFFFF), Color(0x0DFFFFFF))))
    .border(1.dp, Brush.linearGradient(listOf(Color(0x66FFFFFF), Color(0x11FFFFFF))), shape)

fun fileName(context: Context, uri: Uri): String {
    var name = "Book"
    try {
        context.contentResolver.query(uri, null, null, null, null)?.use { c ->
            val i = c.getColumnIndex(OpenableColumns.DISPLAY_NAME)
            if (i >= 0 && c.moveToFirst()) name = c.getString(i)
        }
    } catch (_: Exception) {}
    return name
}

fun typeOf(name: String): String = when (name.substringAfterLast('.', "").lowercase()) {
    "pdf" -> "PDF"
    "epub" -> "EPUB"
    "cbz", "cbr" -> "Comic"
    "txt" -> "Text"
    else -> "Other"
}

@Composable
fun App() {
    var showSplash by remember { mutableStateOf(true) }
    var reading by remember { mutableStateOf<Uri?>(null) }
    val books = remember { mutableStateListOf<BookItem>() }
    LaunchedEffect(Unit) {
        delay(3000)
        showSplash = false
    }
    val r = reading
    if (showSplash) Splash()
    else if (r != null) PdfReader(r) { reading = null }
    else Library(books) { reading = it }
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
fun Library(books: SnapshotStateList<BookItem>, onOpenPdf: (Uri) -> Unit) {
    val context = LocalContext.current
    val categories = listOf("All", "PDF", "EPUB", "Comic", "Text", "Other")
    var category by remember { mutableStateOf("All") }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
        uris.forEach { uri ->
            try {
                context.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
            } catch (_: Exception) {}
            if (books.none { it.uri == uri }) {
                val name = fileName(context, uri)
                books.add(BookItem(name, uri, typeOf(name)))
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
                    Text("আমার লাইব্রেরি", color = Muted, fontSize = 14.sp)
                }
                Box(
                    Modifier
                        .glass(CircleShape)
                        .clickable { picker.launch(arrayOf("*/*")) }
                        .padding(horizontal = 20.dp, vertical = 10.dp)
                ) { Text("+", color = Cream, fontSize = 26.sp) }
            }
            Spacer(Modifier.height(18.dp))
            Row(
                Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                categories.forEach { c ->
                    val sel = c == category
                    Box(
                        Modifier
                            .glass(RoundedCornerShape(50))
                            .background(if (sel) Color(0x55C98A3B) else Color.Transparent)
                            .clickable { category = c }
                            .padding(horizontal = 16.dp, vertical = 8.dp)
                    ) { Text(c, color = if (sel) Cream else Muted, fontSize = 14.sp) }
                }
            }
            Spacer(Modifier.height(16.dp))
            if (shown.isEmpty()) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text(
                        "এখনো কোনো বই নেই।\nউপরের + চেপে বই যোগ করো।",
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
                    items(shown) { b ->
                        BookCard(b) {
                            if (b.type == "PDF") onOpenPdf(b.uri)
                            else Toast.makeText(context, "এই format-এর reader পরের ধাপে আসছে", Toast.LENGTH_SHORT).show()
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun BookCard(b: BookItem, onClick: () -> Unit) {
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
            .clickable(onClick = onClick)
            .padding(12.dp)
    ) {
        Box(
            Modifier
                .fillMaxWidth()
                .aspectRatio(0.72f)
                .clip(RoundedCornerShape(4.dp, 10.dp, 10.dp, 4.dp))
                .background(Brush.verticalGradient(listOf(tint, tint.copy(alpha = 0.6f)))),
            contentAlignment = Alignment.Center
        ) {
            Text(b.type, color = Cream, fontSize = 22.sp, fontFamily = FontFamily.Serif, fontWeight = FontWeight.Bold)
        }
        Spacer(Modifier.height(8.dp))
        Text(b.title, color = Cream, fontSize = 13.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
fun PdfReader(uri: Uri, onBack: () -> Unit) {
    val context = LocalContext.current
    BackHandler(onBack = onBack)

    val holder = remember(uri) {
        try {
            val pfd: ParcelFileDescriptor? = context.contentResolver.openFileDescriptor(uri, "r")
            if (pfd != null) Pair(pfd, PdfRenderer(pfd)) else null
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
    var page by remember { mutableIntStateOf(0) }
    var bitmap by remember { mutableStateOf<Bitmap?>(null) }
    val widthPx = context.resources.displayMetrics.widthPixels

    LaunchedEffect(page, renderer) {
        if (renderer != null) {
            bitmap = withContext(Dispatchers.IO) {
                val p = renderer.openPage(page)
                try {
                    val h = (widthPx.toFloat() * p.height / p.width).toInt()
                    val bmp = Bitmap.createBitmap(widthPx, h, Bitmap.Config.ARGB_8888)
                    bmp.eraseColor(android.graphics.Color.WHITE)
                    p.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                    bmp
                } finally {
                    p.close()
                }
            }
        }
    }

    Column(
        Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(Color(0xFF2A1B12), Color(0xFF0F0A07))))
            .systemBarsPadding()
            .padding(16.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier
                    .glass(RoundedCornerShape(50))
                    .clickable(onClick = onBack)
                    .padding(horizontal = 16.dp, vertical = 8.dp)
            ) { Text("← ফিরে যাও", color = Cream, fontSize = 14.sp) }
            Spacer(Modifier.weight(1f))
            Text("${page + 1} / $total", color = Muted, fontSize = 14.sp)
        }
        Spacer(Modifier.height(12.dp))
        Box(
            Modifier
                .weight(1f)
                .fillMaxWidth()
                .pointerInput(page) {
                    var dx = 0f
                    detectHorizontalDragGestures(
                        onDragStart = { dx = 0f },
                        onDragEnd = {
                            if (dx < -120f && page < total - 1) page++
                            else if (dx > 120f && page > 0) page--
                        },
                        onHorizontalDrag = { _, d -> dx += d }
                    )
                },
            contentAlignment = Alignment.Center
        ) {
            val bmp = bitmap
            if (renderer == null) {
                Text("এই PDF খোলা গেল না", color = Muted)
            } else if (bmp != null) {
                Image(
                    bitmap = bmp.asImageBitmap(),
                    contentDescription = null,
                    modifier = Modifier
                        .fillMaxSize()
                        .clip(RoundedCornerShape(6.dp)),
                    contentScale = ContentScale.Fit
                )
            } else {
                Text("লোড হচ্ছে...", color = Muted)
            }
        }
        Spacer(Modifier.height(12.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Box(
                Modifier
                    .glass(RoundedCornerShape(50))
                    .clickable { if (page > 0) page-- }
                    .padding(horizontal = 28.dp, vertical = 10.dp)
            ) { Text("‹", color = Cream, fontSize = 26.sp) }
            Box(
                Modifier
                    .glass(RoundedCornerShape(50))
                    .clickable { if (page < total - 1) page++ }
                    .padding(horizontal = 28.dp, vertical = 10.dp)
            ) { Text("›", color = Cream, fontSize = 26.sp) }
        }
    }
}
