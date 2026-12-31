package com.vidora.app

import android.app.DownloadManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.os.Environment
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.MediaItem
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import kotlinx.coroutines.delay
import org.json.JSONArray
import org.json.JSONObject
import java.net.URLDecoder
import java.util.Locale

private val Ink = Color(0xFF0B1220)
private val Panel = Color(0xFF151F30)
private val Teal = Color(0xFF19D6C2)
private val Muted = Color(0xFF91A0B5)
private val Good = Color(0xFF55D6A5)
private val Bad = Color(0xFFFF7777)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { VidoraApp() }
    }
}

private enum class DownloadState { QUEUED, RUNNING, PAUSED, COMPLETE, FAILED, UNKNOWN }
private data class DownloadEntry(
    val id: Long, val url: String, val name: String,
    val state: DownloadState = DownloadState.QUEUED,
    val downloaded: Long = 0, val total: Long = -1, val reason: Int = 0
) {
    val progress get() = if (total > 0) (downloaded.toFloat() / total).coerceIn(0f, 1f) else 0f
}

@Composable
private fun VidoraApp() {
    val context = LocalContext.current
    val dm = remember { context.getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager }
    val prefs = remember { context.getSharedPreferences("vidora_downloads", Context.MODE_PRIVATE) }
    val downloads = remember { mutableStateListOf<DownloadEntry>() }
    var url by remember { mutableStateOf("") }
    var playerUrl by remember { mutableStateOf("") }
    var arabic by remember { mutableStateOf(true) }
    var tab by remember { mutableIntStateOf(0) }

    fun save() {
        val a = JSONArray()
        downloads.forEach { a.put(JSONObject().put("id", it.id).put("url", it.url).put("name", it.name)) }
        prefs.edit().putString("items", a.toString()).apply()
    }
    fun refresh() {
        for (i in downloads.indices) {
            val old = downloads[i]
            try {
                dm.query(DownloadManager.Query().setFilterById(old.id))?.use { c ->
                    if (c.moveToFirst()) {
                        val s = c.getInt(c.getColumnIndexOrThrow(DownloadManager.COLUMN_STATUS))
                        val state = when (s) {
                            DownloadManager.STATUS_PENDING -> DownloadState.QUEUED
                            DownloadManager.STATUS_RUNNING -> DownloadState.RUNNING
                            DownloadManager.STATUS_PAUSED -> DownloadState.PAUSED
                            DownloadManager.STATUS_SUCCESSFUL -> DownloadState.COMPLETE
                            DownloadManager.STATUS_FAILED -> DownloadState.FAILED
                            else -> DownloadState.UNKNOWN
                        }
                        downloads[i] = old.copy(
                            state = state,
                            downloaded = c.getLong(c.getColumnIndexOrThrow(DownloadManager.COLUMN_BYTES_DOWNLOADED_SO_FAR)),
                            total = c.getLong(c.getColumnIndexOrThrow(DownloadManager.COLUMN_TOTAL_SIZE_BYTES)),
                            reason = c.getInt(c.getColumnIndexOrThrow(DownloadManager.COLUMN_REASON))
                        )
                    } else downloads[i] = old.copy(state = DownloadState.UNKNOWN)
                }
            } catch (_: Exception) { downloads[i] = old.copy(state = DownloadState.UNKNOWN) }
        }
    }
    LaunchedEffect(Unit) {
        try {
            val a = JSONArray(prefs.getString("items", "[]"))
            for (i in 0 until a.length()) {
                val o = a.getJSONObject(i)
                downloads.add(DownloadEntry(o.getLong("id"), o.optString("url"), o.optString("name")))
            }
        } catch (_: Exception) { }
        refresh()
    }
    LaunchedEffect(downloads.size) {
        while (true) { refresh(); delay(1000) }
    }
    fun start(raw: String) {
        val clean = raw.trim()
        val uri = try { Uri.parse(clean) } catch (_: Exception) { null }
        if (uri == null || (uri.scheme != "https" && uri.scheme != "http") || uri.host.isNullOrBlank()) {
            Toast.makeText(context, if (arabic) "أدخل رابط HTTP أو HTTPS صحيحاً" else "Enter a valid HTTP or HTTPS URL", Toast.LENGTH_LONG).show()
            return
        }
        try {
            val rawName = uri.lastPathSegment?.let { URLDecoder.decode(it, "UTF-8") }?.takeIf { it.contains(".") }
            val name = (rawName ?: "vidora_" + System.currentTimeMillis() + ".media")
                .replace(Regex("[^A-Za-z0-9._-]"), "_").take(100)
            val request = DownloadManager.Request(uri).setTitle(name).setDescription("VIDORA")
                .setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
                .setAllowedOverMetered(true).setAllowedOverRoaming(false)
                .setDestinationInExternalPublicDir(Environment.DIRECTORY_DOWNLOADS, "VIDORA/$name")
            downloads.add(0, DownloadEntry(dm.enqueue(request), clean, name))
            save(); url = ""; tab = 1
            Toast.makeText(context, if (arabic) "أُضيف إلى قائمة التنزيلات" else "Added to downloads", Toast.LENGTH_SHORT).show()
        } catch (_: Exception) {
            Toast.makeText(context, if (arabic) "تعذر بدء التنزيل. افحص الرابط والاتصال." else "Could not start download.", Toast.LENGTH_LONG).show()
        }
    }
    fun open(item: DownloadEntry) {
        try {
            val file = dm.getUriForDownloadedFile(item.id) ?: return
            val ext = item.name.substringAfterLast('.', "").lowercase(Locale.ROOT)
            val mime = when (ext) {
                "mp4", "m4v", "mov", "webm", "mkv" -> "video/*"
                "mp3", "m4a", "aac", "wav", "ogg", "flac" -> "audio/*"
                "jpg", "jpeg", "png", "webp" -> "image/*"
                "pdf" -> "application/pdf"
                else -> "*/*"
            }
            context.startActivity(Intent(Intent.ACTION_VIEW).setDataAndType(file, mime)
                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK))
        } catch (_: Exception) {
            Toast.makeText(context, if (arabic) "لا يوجد تطبيق مناسب لفتح الملف" else "No compatible app found", Toast.LENGTH_LONG).show()
        }
    }

    MaterialTheme(colorScheme = darkColorScheme(primary = Teal, background = Ink, surface = Panel, onSurface = Color.White)) {
        CompositionLocalProvider(LocalLayoutDirection provides if (arabic) LayoutDirection.Rtl else LayoutDirection.Ltr) {
            Scaffold(containerColor = Ink, bottomBar = {
                NavigationBar(containerColor = Panel) {
                    NavigationBarItem(tab == 0, { tab = 0 }, icon = { Icon(Icons.Default.Home, null) }, label = { Text(if (arabic) "الرئيسية" else "Home") })
                    NavigationBarItem(tab == 1, { tab = 1 }, icon = { Icon(Icons.Default.Download, null) }, label = { Text(if (arabic) "التنزيلات" else "Downloads") })
                    NavigationBarItem(tab == 2, { tab = 2 }, icon = { Icon(Icons.Default.VideoLibrary, null) }, label = { Text(if (arabic) "المشغل" else "Player") })
                }
            }) { padding ->
                Column(Modifier.fillMaxSize().padding(padding).padding(horizontal = 20.dp)) {
                    Row(Modifier.fillMaxWidth().padding(top = 18.dp, bottom = 22.dp), verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(44.dp).background(Teal, RoundedCornerShape(14.dp)), contentAlignment = Alignment.Center) {
                            Text("V", color = Ink, fontSize = 26.sp, fontWeight = FontWeight.Black)
                        }
                        Spacer(Modifier.width(11.dp))
                        Column(Modifier.weight(1f)) {
                            Text("VIDORA", fontSize = 22.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = 2.sp)
                            Text("VIDEO • MUSIC • OFFLINE", color = Muted, fontSize = 9.sp, letterSpacing = 1.sp)
                        }
                        IconButton(onClick = { arabic = !arabic }) { Icon(Icons.Default.Language, "Language", tint = Teal) }
                    }
                    when (tab) {
                        0 -> {
                            Text(if (arabic) "عالمك، بين يديك" else "Your world, in your hands", fontSize = 25.sp, fontWeight = FontWeight.Bold)
                            Text(if (arabic) "نزّل الملفات التي تملك حق حفظها وشاهدها لاحقاً." else "Download media you are allowed to save.", color = Muted, fontSize = 13.sp, modifier = Modifier.padding(top = 6.dp, bottom = 20.dp))
                            Card(colors = CardDefaults.cardColors(containerColor = Panel), shape = RoundedCornerShape(22.dp), modifier = Modifier.fillMaxWidth()) {
                                Column(Modifier.padding(17.dp)) {
                                    Text(if (arabic) "رابط مباشر للفيديو أو الصوت" else "Direct video or audio URL", color = Teal, fontWeight = FontWeight.SemiBold)
                                    Spacer(Modifier.height(12.dp))
                                    OutlinedTextField(url, { url = it }, modifier = Modifier.fillMaxWidth(), singleLine = true, placeholder = { Text("https://example.com/video.mp4", color = Muted, fontSize = 12.sp) }, shape = RoundedCornerShape(13.dp))
                                    Spacer(Modifier.height(12.dp))
                                    Button({ start(url) }, modifier = Modifier.fillMaxWidth().height(50.dp), shape = RoundedCornerShape(14.dp)) {
                                        Icon(Icons.Default.Download, null); Spacer(Modifier.width(8.dp))
                                        Text(if (arabic) "بدء التنزيل" else "Start download", fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                            Spacer(Modifier.height(18.dp))
                            Text(if (arabic) "مميزات VIDORA" else "VIDORA features", fontWeight = FontWeight.Bold, fontSize = 17.sp)
                            FeatureRow(if (arabic) "متابعة التنزيل" else "Download tracking", if (arabic) "اعرض التقدم والحالة وحجم الملف" else "Track progress, status and file size")
                            FeatureRow(if (arabic) "مشغل داخلي" else "Built-in player", if (arabic) "شغّل روابط الفيديو المتوافقة" else "Play compatible video links")
                            FeatureRow(if (arabic) "حفظ محلي" else "Local storage", if (arabic) "ملفاتك في Downloads/VIDORA" else "Files saved in Downloads/VIDORA")
                        }
                        1 -> {
                            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f)) {
                                    Text(if (arabic) "التنزيلات" else "Downloads", fontSize = 25.sp, fontWeight = FontWeight.Bold)
                                    Text(if (arabic) "حالة الملفات وتقدم التنزيل" else "File status and progress", color = Muted, fontSize = 12.sp)
                                }
                                IconButton(onClick = { refresh() }) { Icon(Icons.Default.Refresh, "Refresh", tint = Teal) }
                            }
                            Spacer(Modifier.height(12.dp))
                            if (downloads.isEmpty()) EmptyState(if (arabic) "لا توجد تنزيلات بعد" else "No downloads yet")
                            LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp), contentPadding = PaddingValues(bottom = 16.dp)) {
                                items(downloads, key = { it.id }) { item ->
                                    DownloadCard(item, arabic, { open(item) }, { start(item.url) }, {
                                        if (item.state != DownloadState.COMPLETE) dm.remove(item.id)
                                        downloads.removeAll { it.id == item.id }; save()
                                    })
                                }
                            }
                        }
                        else -> {
                            Text(if (arabic) "المشغل الداخلي" else "Built-in player", fontSize = 25.sp, fontWeight = FontWeight.Bold)
                            Text(if (arabic) "ألصق رابط فيديو مباشر لتشغيله" else "Paste a direct video URL to play", color = Muted, modifier = Modifier.padding(top = 5.dp, bottom = 15.dp))
                            OutlinedTextField(playerUrl, { playerUrl = it }, modifier = Modifier.fillMaxWidth(), singleLine = true, placeholder = { Text("https://example.com/video.mp4") })
                            if (playerUrl.startsWith("https://") || playerUrl.startsWith("http://")) {
                                Spacer(Modifier.height(18.dp)); VideoPlayer(playerUrl)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DownloadCard(item: DownloadEntry, arabic: Boolean, onOpen: () -> Unit, onRetry: () -> Unit, onDelete: () -> Unit) {
    val status = when (item.state) {
        DownloadState.QUEUED -> if (arabic) "بانتظار التنزيل" else "Queued"
        DownloadState.RUNNING -> if (arabic) "جارٍ التنزيل" else "Downloading"
        DownloadState.PAUSED -> if (arabic) "متوقف مؤقتاً من النظام" else "Paused by system"
        DownloadState.COMPLETE -> if (arabic) "اكتمل التنزيل" else "Completed"
        DownloadState.FAILED -> if (arabic) "فشل التنزيل • رمز " + item.reason else "Download failed • " + item.reason
        DownloadState.UNKNOWN -> if (arabic) "الحالة غير متاحة" else "Status unavailable"
    }
    val color = if (item.state == DownloadState.COMPLETE) Good else if (item.state == DownloadState.FAILED) Bad else Teal
    Card(colors = CardDefaults.cardColors(containerColor = Panel), shape = RoundedCornerShape(17.dp), modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(if (item.state == DownloadState.COMPLETE) Icons.Default.CheckCircle else if (item.state == DownloadState.FAILED) Icons.Default.ErrorOutline else Icons.Default.Download, null, tint = color)
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    Text(item.name, maxLines = 1, overflow = TextOverflow.Ellipsis, fontWeight = FontWeight.SemiBold)
                    Text(status, color = color, fontSize = 12.sp)
                }
                IconButton(onClick = onDelete) { Icon(Icons.Default.Delete, "Remove", tint = Muted) }
            }
            if (item.state == DownloadState.RUNNING || item.state == DownloadState.QUEUED || item.state == DownloadState.PAUSED) {
                Spacer(Modifier.height(9.dp))
                LinearProgressIndicator(progress = { item.progress }, modifier = Modifier.fillMaxWidth(), color = Teal, trackColor = Ink)
                Spacer(Modifier.height(5.dp))
                Text(if (item.total > 0) formatBytes(item.downloaded) + " / " + formatBytes(item.total) + " • " + (item.progress * 100).toInt() + "%"
                    else if (arabic) "بانتظار معلومات حجم الملف" else "Waiting for file size", color = Muted, fontSize = 11.sp)
            }
            if (item.state == DownloadState.COMPLETE) {
                Text(if (item.total > 0) formatBytes(item.total) else if (arabic) "تم الحفظ" else "Saved", color = Muted, fontSize = 11.sp)
                TextButton(onClick = onOpen) { Icon(Icons.Default.FolderOpen, null); Spacer(Modifier.width(6.dp)); Text(if (arabic) "فتح الملف" else "Open file") }
            }
            if (item.state == DownloadState.FAILED) {
                Text(if (arabic) "تحقق من الرابط والاتصال ثم أعد المحاولة." else "Check the URL and connection, then retry.", color = Muted, fontSize = 11.sp)
                TextButton(onClick = onRetry) { Icon(Icons.Default.Refresh, null); Spacer(Modifier.width(6.dp)); Text(if (arabic) "إعادة المحاولة" else "Retry") }
            }
        }
    }
}
private fun formatBytes(n: Long): String = when {
    n < 0 -> "—"
    n < 1024 -> "$n B"
    n < 1024L * 1024 -> String.format(Locale.US, "%.1f KB", n / 1024.0)
    n < 1024L * 1024 * 1024 -> String.format(Locale.US, "%.1f MB", n / (1024.0 * 1024.0))
    else -> String.format(Locale.US, "%.2f GB", n / (1024.0 * 1024.0 * 1024.0))
}
@Composable
private fun FeatureRow(title: String, subtitle: String) {
    Row(Modifier.fillMaxWidth().padding(top = 12.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(36.dp).background(Color(0xFF173B43), CircleShape), contentAlignment = Alignment.Center) {
            Icon(Icons.Default.Download, null, tint = Teal, modifier = Modifier.size(18.dp))
        }
        Spacer(Modifier.width(12.dp)); Column { Text(title, fontWeight = FontWeight.SemiBold, fontSize = 14.sp); Text(subtitle, color = Muted, fontSize = 11.sp) }
    }
}
@Composable
private fun EmptyState(message: String) {
    Box(Modifier.fillMaxWidth().padding(top = 70.dp), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(Icons.Default.VideoLibrary, null, tint = Muted, modifier = Modifier.size(48.dp))
            Spacer(Modifier.height(12.dp)); Text(message, color = Muted)
        }
    }
}
@Composable
private fun VideoPlayer(url: String) {
    val context = LocalContext.current
    val player = remember(url) {
        ExoPlayer.Builder(context).build().apply { setMediaItem(MediaItem.fromUri(url)); prepare(); playWhenReady = true }
    }
    DisposableEffect(player) { onDispose { player.release() } }
    AndroidView(factory = { ctx -> PlayerView(ctx).also { it.player = player } }, update = { it.player = player }, modifier = Modifier.fillMaxWidth().height(220.dp))
}
