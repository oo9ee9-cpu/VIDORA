package com.vidora.app

import android.app.DownloadManager
import android.content.Context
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
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.VideoLibrary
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
import java.net.URLDecoder

private val Ink = Color(0xFF0B1220)
private val Panel = Color(0xFF151F30)
private val Teal = Color(0xFF19D6C2)
private val Muted = Color(0xFF91A0B5)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { VidoraApp() }
    }
}

private data class DownloadEntry(val id: Long, val name: String)

@Composable
private fun VidoraApp() {
    val context = LocalContext.current
    var url by remember { mutableStateOf("") }
    var playerUrl by remember { mutableStateOf("") }
    var isArabic by remember { mutableStateOf(true) }
    var tab by remember { mutableIntStateOf(0) }
    val downloads = remember { mutableStateListOf<DownloadEntry>() }
    val dm = remember { context.getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager }
    val rtl = if (isArabic) LayoutDirection.Rtl else LayoutDirection.Ltr

    MaterialTheme(colorScheme = darkColorScheme(primary = Teal, background = Ink, surface = Panel, onSurface = Color.White)) {
        CompositionLocalProvider(LocalLayoutDirection provides rtl) {
            Scaffold(
                containerColor = Ink,
                bottomBar = {
                    NavigationBar(containerColor = Panel) {
                        NavigationBarItem(selected = tab == 0, onClick = { tab = 0 }, icon = { Icon(Icons.Default.Home, null) }, label = { Text(if (isArabic) "الرئيسية" else "Home") })
                        NavigationBarItem(selected = tab == 1, onClick = { tab = 1 }, icon = { Icon(Icons.Default.Download, null) }, label = { Text(if (isArabic) "التنزيلات" else "Downloads") })
                        NavigationBarItem(selected = tab == 2, onClick = { tab = 2 }, icon = { Icon(Icons.Default.VideoLibrary, null) }, label = { Text(if (isArabic) "المشغل" else "Player") })
                    }
                }
            ) { padding ->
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
                        IconButton(onClick = { isArabic = !isArabic }) { Icon(Icons.Default.Language, "Language", tint = Teal) }
                    }
                    when (tab) {
                        0 -> {
                            Text(if (isArabic) "عالمك، بين يديك" else "Your world, in your hands", fontSize = 25.sp, fontWeight = FontWeight.Bold)
                            Text(if (isArabic) "نزّل ملفاتك المسموح بها وشاهدها لاحقاً." else "Download media you are allowed to save.", color = Muted, fontSize = 13.sp, modifier = Modifier.padding(top = 6.dp, bottom = 20.dp))
                            Card(colors = CardDefaults.cardColors(containerColor = Panel), shape = RoundedCornerShape(22.dp), modifier = Modifier.fillMaxWidth()) {
                                Column(Modifier.padding(17.dp)) {
                                    Text(if (isArabic) "رابط مباشر للفيديو أو الصوت" else "Direct video or audio URL", color = Teal, fontWeight = FontWeight.SemiBold)
                                    Spacer(Modifier.height(12.dp))
                                    OutlinedTextField(value = url, onValueChange = { url = it }, modifier = Modifier.fillMaxWidth(), singleLine = true, placeholder = { Text("https://example.com/video.mp4", color = Muted, fontSize = 12.sp) }, shape = RoundedCornerShape(13.dp))
                                    Spacer(Modifier.height(12.dp))
                                    Button(onClick = {
                                        val clean = url.trim()
                                        if (!clean.startsWith("https://", true) && !clean.startsWith("http://", true)) {
                                            Toast.makeText(context, if (isArabic) "أدخل رابط HTTP أو HTTPS صحيحاً" else "Enter a valid HTTP or HTTPS URL", Toast.LENGTH_SHORT).show()
                                        } else {
                                            try {
                                                val uri = Uri.parse(clean)
                                                val rawName = uri.lastPathSegment?.let { URLDecoder.decode(it, "UTF-8") }?.takeIf { it.contains(".") }
                                                val filename = (rawName ?: ("vidora_" + System.currentTimeMillis() + ".media")).replace(Regex("[^A-Za-z0-9._-]"), "_").take(100)
                                                val request = DownloadManager.Request(uri)
                                                    .setTitle(filename)
                                                    .setDescription("VIDORA")
                                                    .setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
                                                    .setAllowedOverMetered(true)
                                                    .setAllowedOverRoaming(false)
                                                    .setDestinationInExternalPublicDir(Environment.DIRECTORY_DOWNLOADS, "VIDORA/" + filename)
                                                val id = dm.enqueue(request)
                                                downloads.add(0, DownloadEntry(id, filename))
                                                Toast.makeText(context, if (isArabic) "بدأ التنزيل" else "Download started", Toast.LENGTH_SHORT).show()
                                                url = ""
                                                tab = 1
                                            } catch (e: Exception) {
                                                Toast.makeText(context, if (isArabic) "تعذر بدء التنزيل. تحقق من الرابط." else "Could not start download.", Toast.LENGTH_LONG).show()
                                            }
                                        }
                                    }, modifier = Modifier.fillMaxWidth().height(50.dp), shape = RoundedCornerShape(14.dp)) {
                                        Icon(Icons.Default.Download, null)
                                        Spacer(Modifier.width(8.dp))
                                        Text(if (isArabic) "بدء التنزيل" else "Start download", fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                            Spacer(Modifier.height(18.dp))
                            Text(if (isArabic) "مميزات VIDORA" else "VIDORA features", fontWeight = FontWeight.Bold, fontSize = 17.sp)
                            FeatureRow(if (isArabic) "تنزيل مباشر" else "Direct downloads", if (isArabic) "احفظ الملفات في مجلد VIDORA" else "Save files in your VIDORA folder")
                            FeatureRow(if (isArabic) "مشغل داخلي" else "Built-in player", if (isArabic) "شغّل روابط الفيديو المتوافقة" else "Play compatible video links")
                            FeatureRow(if (isArabic) "بدون اشتراك" else "No subscription", if (isArabic) "لا توجد رسوم داخل التطبيق" else "No in-app subscription")
                        }
                        1 -> {
                            Text(if (isArabic) "التنزيلات" else "Downloads", fontSize = 25.sp, fontWeight = FontWeight.Bold)
                            Text(if (isArabic) "الملفات التي أضفتها إلى مدير التنزيلات" else "Items submitted to Android Download Manager", color = Muted, modifier = Modifier.padding(top = 5.dp, bottom = 16.dp))
                            if (downloads.isEmpty()) EmptyState(if (isArabic) "لا توجد تنزيلات بعد" else "No downloads yet")
                            LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                items(downloads) { item ->
                                    Card(colors = CardDefaults.cardColors(containerColor = Panel), shape = RoundedCornerShape(15.dp)) {
                                        Row(Modifier.fillMaxWidth().padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                                            Icon(Icons.Default.Download, null, tint = Teal)
                                            Spacer(Modifier.width(12.dp))
                                            Column(Modifier.weight(1f)) {
                                                Text(item.name, maxLines = 1, overflow = TextOverflow.Ellipsis, fontWeight = FontWeight.SemiBold)
                                                Text(if (isArabic) "يتولى نظام Android التنزيل" else "Managed by Android", color = Muted, fontSize = 11.sp)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                        else -> {
                            Text(if (isArabic) "المشغل الداخلي" else "Built-in player", fontSize = 25.sp, fontWeight = FontWeight.Bold)
                            Text(if (isArabic) "ألصق رابط فيديو مباشر لتشغيله" else "Paste a direct video URL to play", color = Muted, modifier = Modifier.padding(top = 5.dp, bottom = 15.dp))
                            OutlinedTextField(value = playerUrl, onValueChange = { playerUrl = it }, modifier = Modifier.fillMaxWidth(), singleLine = true, placeholder = { Text("https://example.com/video.mp4") })
                            if (playerUrl.startsWith("https://") || playerUrl.startsWith("http://")) {
                                Spacer(Modifier.height(18.dp))
                                VideoPlayer(playerUrl)
                            }
                        }
                    }
                    Spacer(Modifier.height(18.dp))
                }
            }
        }
    }
}

@Composable
private fun FeatureRow(title: String, subtitle: String) {
    Row(Modifier.fillMaxWidth().padding(top = 12.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(36.dp).background(Color(0xFF173B43), CircleShape), contentAlignment = Alignment.Center) {
            Icon(Icons.Default.Download, null, tint = Teal, modifier = Modifier.size(18.dp))
        }
        Spacer(Modifier.width(12.dp))
        Column {
            Text(title, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
            Text(subtitle, color = Muted, fontSize = 11.sp)
        }
    }
}

@Composable
private fun EmptyState(message: String) {
    Box(Modifier.fillMaxWidth().padding(top = 70.dp), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(Icons.Default.VideoLibrary, null, tint = Muted, modifier = Modifier.size(48.dp))
            Spacer(Modifier.height(12.dp))
            Text(message, color = Muted)
        }
    }
}

@Composable
private fun VideoPlayer(url: String) {
    val context = LocalContext.current
    val player = remember(url) {
        ExoPlayer.Builder(context).build().apply {
            setMediaItem(MediaItem.fromUri(url))
            prepare()
            playWhenReady = true
        }
    }
    DisposableEffect(player) { onDispose { player.release() } }
    AndroidView(factory = { ctx -> PlayerView(ctx).apply { player = this@apply.player; this.player = player } }, update = { it.player = player }, modifier = Modifier.fillMaxWidth().height(220.dp))
}
