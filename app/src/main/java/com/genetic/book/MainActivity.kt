package com.genetic.book

import android.graphics.Bitmap
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.Bundle
import android.os.ParcelFileDescriptor
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.max

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = android.graphics.Color.rgb(25, 23, 21)
        window.navigationBarColor = android.graphics.Color.rgb(25, 23, 21)
        setContent { BookApp() }
    }
}

@Composable
fun BookApp() {
    val context = LocalContext.current
    var pdf by remember { mutableStateOf<LoadedPdf?>(null) }
    var page by remember { mutableIntStateOf(0) }
    var mode by remember { mutableStateOf("3D") }
    var bitmap by remember { mutableStateOf<Bitmap?>(null) }
    var zoom by remember { mutableFloatStateOf(1f) }
    var tool by remember { mutableStateOf("Read") }
    var strokes by remember { mutableStateOf(listOf<List<Offset>>()) }
    var activeStroke by remember { mutableStateOf(listOf<Offset>()) }
    var message by remember { mutableStateOf("Open a PDF to begin reading") }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri != null) {
            try {
                context.contentResolver.takePersistableUriPermission(
                    uri, android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            } catch (_: Exception) {}
            pdf?.close()
            pdf = null
            page = 0
            strokes = emptyList()
            message = "Loading PDF…"
            // Renderer is opened from a duplicated file descriptor and kept for this session.
            try {
                val pfd = context.contentResolver.openFileDescriptor(uri, "r")
                if (pfd != null) {
                    pdf = LoadedPdf(pfd, PdfRenderer(pfd))
                    message = "${pdf!!.renderer.pageCount} pages"
                } else message = "Could not open this PDF"
            } catch (e: Exception) { message = "Could not open PDF: ${e.message}" }
        }
    }

    LaunchedEffect(pdf, page) {
        val source = pdf ?: return@LaunchedEffect
        bitmap = withContext(Dispatchers.IO) { source.render(page) }
    }

    val rotation by animateFloatAsState(
        targetValue = if (mode == "3D") 0f else 0f, label = "page"
    )

    MaterialTheme(colorScheme = darkColorScheme(
        background = Color(0xFF191715), surface = Color(0xFF26221F),
        primary = Color(0xFFD6B77A), onBackground = Color(0xFFF3EBDD),
        onSurface = Color(0xFFF3EBDD)
    )) {
        Column(Modifier.fillMaxSize().background(Color(0xFF191715)).padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("BOOK", color = Color(0xFFD6B77A), fontSize = 24.sp, fontWeight = FontWeight.Bold)
                    Text("Your quiet reading space", color = Color(0xFFB9ADA0), fontSize = 12.sp)
                }
                IconButton(onClick = { picker.launch(arrayOf("application/pdf")) }) {
                    Icon(Icons.Default.FolderOpen, "Open PDF", tint = Color(0xFFD6B77A))
                }
            }
            Spacer(Modifier.height(14.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(selected = mode == "3D", onClick = { mode = "3D" }, label = { Text("Realistic 3D") })
                FilterChip(selected = mode == "2D", onClick = { mode = "2D" }, label = { Text("Simple 2D") })
                Spacer(Modifier.weight(1f))
                TextButton(onClick = { zoom = 1f }) { Text("Fit") }
            }
            Spacer(Modifier.height(10.dp))
            Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                if (bitmap == null) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(Icons.Default.MenuBook, null, tint = Color(0xFFD6B77A), modifier = Modifier.size(68.dp))
                        Spacer(Modifier.height(12.dp))
                        Text(message, color = Color(0xFFB9ADA0))
                        Spacer(Modifier.height(16.dp))
                        Button(onClick = { picker.launch(arrayOf("application/pdf")) }) { Text("Choose PDF") }
                    }
                } else {
                    Box(
                        Modifier.fillMaxWidth().padding(horizontal = 5.dp)
                            .shadow(18.dp, RoundedCornerShape(5.dp))
                            .clip(RoundedCornerShape(5.dp))
                            .background(Color(0xFFF5EEDC))
                            .pointerInput(tool, zoom) {
                                detectTransformGestures { _, pan, scale, _ ->
                                    zoom = (zoom * scale).coerceIn(0.7f, 4f)
                                }
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Canvas(Modifier.fillMaxWidth().aspectRatio(
                            bitmap!!.width.toFloat() / max(1, bitmap!!.height).toFloat()
                        )) {
                            drawImage(bitmap!!.asImageBitmap(),
                                dstSize = androidx.compose.ui.unit.IntSize(size.width.toInt(), size.height.toInt()))
                            // Annotation strokes are stored in normalized page coordinates.
                            strokes.forEach { pathPoints ->
                                if (pathPoints.size > 1) {
                                    val path = Path().apply {
                                        moveTo(pathPoints.first().x * size.width, pathPoints.first().y * size.height)
                                        pathPoints.drop(1).forEach { lineTo(it.x * size.width, it.y * size.height) }
                                    }
                                    drawPath(path, Color(0xFFFFD54F), style = Stroke(width = 8f))
                                }
                            }
                            if (activeStroke.size > 1) {
                                val path = Path().apply {
                                    moveTo(activeStroke.first().x * size.width, activeStroke.first().y * size.height)
                                    activeStroke.drop(1).forEach { lineTo(it.x * size.width, it.y * size.height) }
                                }
                                drawPath(path, Color(0xFFFFD54F), style = Stroke(width = 8f))
                            }
                        }
                    }
                    Text("Zoom ${(zoom * 100).toInt()}%", color = Color(0xFFB9ADA0), modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 8.dp))
                }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                IconButton(enabled = page > 0, onClick = { page--; strokes = emptyList() }) {
                    Icon(Icons.Default.ChevronLeft, "Previous page")
                }
                Text(if (pdf == null) "No book open" else "Page ${page + 1} / ${pdf!!.renderer.pageCount}",
                    color = Color(0xFFF3EBDD), fontWeight = FontWeight.Medium)
                IconButton(enabled = pdf != null && page < (pdf?.renderer?.pageCount ?: 1) - 1,
                    onClick = { page++; strokes = emptyList() }) {
                    Icon(Icons.Default.ChevronRight, "Next page")
                }
            }
            Divider(color = Color(0xFF49413A))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                ToolButton("Read", Icons.Default.MenuBook, tool) { tool = "Read" }
                ToolButton("Highlight", Icons.Default.Highlight, tool) { tool = "Highlight" }
                ToolButton("Pen", Icons.Default.Edit, tool) { tool = "Pen" }
                ToolButton("Erase", Icons.Default.AutoFixNormal, tool) { strokes = emptyList(); activeStroke = emptyList(); tool = "Erase" }
                ToolButton("Bookmark", Icons.Default.BookmarkBorder, tool) { tool = "Bookmark" }
            }
            Text("MVP preview • PDF pages render offline on your device", color = Color(0xFF8F8378), fontSize = 10.sp, modifier = Modifier.align(Alignment.CenterHorizontally).padding(top = 8.dp))
        }
    }
}

@Composable
fun ToolButton(label: String, icon: androidx.compose.ui.graphics.vector.ImageVector, selected: String, onClick: () -> Unit) {
    TextButton(onClick = onClick) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(icon, null, tint = if (selected == label) Color(0xFFD6B77A) else Color(0xFFB9ADA0))
            Text(label, fontSize = 10.sp, color = if (selected == label) Color(0xFFD6B77A) else Color(0xFFB9ADA0))
        }
    }
}

class LoadedPdf(private val descriptor: ParcelFileDescriptor, val renderer: PdfRenderer) {
    @Synchronized fun render(index: Int): Bitmap {
        val p = renderer.openPage(index)
        val width = 1400
        val height = (width.toFloat() * p.height / p.width).toInt().coerceAtLeast(1)
        val bmp = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        bmp.eraseColor(android.graphics.Color.WHITE)
        p.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
        p.close()
        return bmp
    }
    fun close() { try { renderer.close() } catch (_: Exception) {}; try { descriptor.close() } catch (_: Exception) {} }
}
