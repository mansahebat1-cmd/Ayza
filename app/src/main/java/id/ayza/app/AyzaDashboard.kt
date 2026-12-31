package id.ayza.app

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale

private val DashGlass = Brush.linearGradient(listOf(Color(0x17FFFFFF), Color(0x05FFFFFF)))
private val DashBorder = Color(0x52FFFFFF)
private val DashMuted = Color(0xA6FFFFFF)

@Composable
internal fun AyzaDashboard(
    tracks: List<AyzaTrack>,
    favoriteTracks: List<AyzaTrack>,
    historyTracks: List<AyzaTrack>,
    savedLyrics: List<AyzaSavedLyric>,
    listenedSeconds: Int,
    completedTracks: Int,
    topTrackTitle: String,
    customPlaylists: List<String>,
    play: (AyzaTrack, List<AyzaTrack>) -> Unit,
    collection: () -> Unit,
    createCustomPlaylist: () -> Unit,
    openCustomPlaylist: (String) -> Unit,
    openProfile: () -> Unit,
    openSettings: () -> Unit,
    collectionMode: Boolean = false,
    openLyrics: () -> Unit = {},
    openNotes: () -> Unit = {},
    openStats: () -> Unit = {},
    openTimer: () -> Unit = {},
    removeSavedLyric: (AyzaSavedLyric) -> Unit = {}
) {
    var now by remember { mutableStateOf(LocalDateTime.now()) }
    var menuExpanded by remember { mutableStateOf(false) }
    var mode by remember { mutableStateOf("semua") }
    LaunchedEffect(Unit) {
        while (true) {
            now = LocalDateTime.now()
            delay(100L)
        }
    }
    val recommended = tracks.getOrNull(now.dayOfMonth % tracks.size.coerceAtLeast(1)) ?: tracks.firstOrNull()
    val clockTransition = rememberInfiniteTransition(label = "ayza-clock-vinyl")
    val clockRotation by clockTransition.animateFloat(
        0f, 360f, infiniteRepeatable(tween(60_000, easing = LinearEasing)),
        label = "ayza-clock-rotation"
    )
    val heroTransition = rememberInfiniteTransition(label = "ayza-hero-vinyl")
    val heroRotation by heroTransition.animateFloat(
        0f, 360f, infiniteRepeatable(tween(16_000, easing = LinearEasing)),
        label = "ayza-hero-rotation"
    )
    val greeting = when (now.hour) {
        in 0..10 -> "Selamat pagi" to "Pagi-pagi sudah galau aja."
        in 11..14 -> "Selamat siang" to "Istirahat dulu, putar satu lagu."
        in 15..18 -> "Selamat sore" to "Senja memang enaknya pakai lagu."
        else -> "Selamat malam" to "Koleksi galaumu, dibungkus kaca."
    }
    val displayedTracks = when (mode) {
        "favorit" -> favoriteTracks
        "terakhir" -> historyTracks
        "lirik" -> emptyList()
        else -> if (collectionMode) (historyTracks + favoriteTracks).distinctBy { it.index } else tracks
    }
    val moods = listOf(
        Triple(
            "Galau Berat",
            "Dari yang paling sering kamu putar",
            (historyTracks.map { it.index } + favoriteTracks.map { it.index } + listOf(15, 1, 16))
                .distinct().take(5)
        ),
        Triple("Senja", "Buat sore yang pelan", listOf(23, 25, 27, 30, 32, 12, 28)),
        Triple("Pulang", "Buat jalan pulang", listOf(0, 14, 25, 29, 5, 7))
    )
    val allPlaylists = listOf("Galau Berat", "Senja", "Pulang") + customPlaylists
    val glassShape = RoundedCornerShape(22.dp)

    LazyColumn(
        modifier = Modifier.fillMaxSize().widthIn(max = 420.dp),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 20.dp, bottom = 30.dp),
        verticalArrangement = Arrangement.spacedBy(0.dp)
    ) {
        item {
            Row(
                Modifier.fillMaxWidth().padding(bottom = 18.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box {
                        Box(
                            Modifier.size(42.dp).clip(CircleShape).background(Color(0x08FFFFFF))
                                .border(1.dp, Color(0x4DFFFFFF), CircleShape)
                                .clickable { menuExpanded = true },
                            contentAlignment = Alignment.Center
                        ) { Icon(Icons.Filled.Menu, "Menu", tint = Color.White) }
                        DropdownMenu(expanded = menuExpanded, onDismissRequest = { menuExpanded = false }) {
                            DropdownMenuItem(text = { Text("Profil") }, onClick = { menuExpanded = false; openProfile() })
                            DropdownMenuItem(text = { Text("Playlist kamu") }, onClick = { menuExpanded = false; collection() })
                            DropdownMenuItem(text = { Text("Baris lirik favorit") }, onClick = { menuExpanded = false; openLyrics() })
                            DropdownMenuItem(text = { Text("Catatanmu") }, onClick = { menuExpanded = false; openNotes() })
                            DropdownMenuItem(text = { Text("Statistik dengar") }, onClick = { menuExpanded = false; openStats() })
                            DropdownMenuItem(text = { Text("Timer tidur") }, onClick = { menuExpanded = false; openTimer() })
                            DropdownMenuItem(text = { Text("Pengaturan") }, onClick = { menuExpanded = false; openSettings() })
                        }
                    }
                    Text("Ayza", fontSize = 34.sp, fontWeight = FontWeight.Black, modifier = Modifier.padding(start = 9.dp))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                    DashRoundIcon(Icons.Filled.History, "Riwayat", collection)
                    DashRoundIcon(Icons.Filled.Shuffle, "Putar acak") { tracks.randomOrNull()?.let { play(it, tracks) } }
                }
            }
        }
        item {
            Row(
                Modifier.fillMaxWidth().padding(bottom = 18.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(Modifier.weight(1f).padding(end = 8.dp)) {
                    Text(greeting.first, fontSize = 30.sp, fontWeight = FontWeight.Black, lineHeight = 35.sp)
                    Text(greeting.second, color = DashMuted, fontSize = 13.sp, modifier = Modifier.padding(top = 5.dp))
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Box(
                        Modifier.size(104.dp).clip(CircleShape).border(1.dp, Color(0x70FFFFFF), CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        recommended?.let {
                            AyzaArtwork(it.index, Modifier.size(78.dp).rotate(clockRotation)
                                .border(1.dp, Color(0x66FFFFFF), CircleShape), circular = true)
                        }
                        Box(Modifier.align(Alignment.BottomCenter).padding(bottom = 51.dp).width(5.dp).height(27.dp)
                            .rotate(now.hour % 12 * 30f + now.minute * .5f).clip(RoundedCornerShape(5.dp)).background(Color.White))
                        Box(Modifier.align(Alignment.BottomCenter).padding(bottom = 51.dp).width(3.5.dp).height(40.dp)
                            .rotate(now.minute * 6f).clip(RoundedCornerShape(5.dp)).background(Color.White))
                        Box(Modifier.align(Alignment.BottomCenter).padding(bottom = 51.dp).width(2.dp).height(46.dp)
                            .rotate(now.second * 6f).clip(RoundedCornerShape(5.dp)).background(Color(0xFFFF5DA2)))
                        Box(Modifier.size(11.dp).clip(CircleShape).background(Color.White))
                    }
                    Text(now.format(DateTimeFormatter.ofPattern("HH:mm:ss")), fontWeight = FontWeight.Black, fontSize = 13.sp,
                        modifier = Modifier.padding(top = 5.dp))
                    Text(
                        now.format(DateTimeFormatter.ofPattern("EEEE, d MMM", Locale("id"))),
                        color = Color(0xA6FFFFFF), fontSize = 10.sp
                    )
                }
            }
        }
        item {
            Column(
                Modifier.fillMaxWidth().padding(bottom = 20.dp).clip(RoundedCornerShape(30.dp))
                    .background(DashGlass).border(1.dp, Color(0x52FFFFFF), RoundedCornerShape(30.dp))
                    .clickable { recommended?.let { play(it, tracks) } }.padding(18.dp)
            ) {
                Text(
                    "✦ PILIHAN BUAT KAMU",
                    color = Color(0xFFFFD166),
                    fontSize = 12.sp,
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = 2.sp,
                    modifier = Modifier.padding(bottom = 12.dp)
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    recommended?.let {
                        AyzaArtwork(it.index, Modifier.size(112.dp).rotate(heroRotation)
                            .border(2.dp, Color(0x99FFFFFF), CircleShape), circular = true)
                    }
                    Column(Modifier.weight(1f).padding(start = 16.dp)) {
                        Text(recommended?.title ?: "Ayza", fontSize = 23.sp, lineHeight = 26.sp,
                            fontWeight = FontWeight.Black,
                            maxLines = 2, overflow = TextOverflow.Ellipsis)
                        Text(recommended?.artist ?: "", color = DashMuted, fontSize = 12.sp,
                            maxLines = 1, overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(top = 4.dp, bottom = 11.dp))
                        Text(
                            "▶  Putar",
                            modifier = Modifier.clip(RoundedCornerShape(99.dp)).background(Color.White)
                                .padding(horizontal = 18.dp, vertical = 10.dp),
                            color = Color(0xFF111111), fontWeight = FontWeight.ExtraBold, fontSize = 12.sp
                        )
                    }
                }
            }
        }
        item {
            Column(
                Modifier.fillMaxWidth().padding(bottom = 20.dp).offset(y = (-8).dp)
                    .clip(RoundedCornerShape(24.dp)).background(DashGlass)
                    .border(1.dp, Color(0x52FFFFFF), RoundedCornerShape(24.dp))
                    .clickable {
                        val choices = tracks.filter { it.index in listOf(1, 4, 15, 16, 17, 18, 20, 21) }
                        choices.randomOrNull()?.let { play(it, choices) }
                    }.padding(15.dp)
            ) {
                Text("💭 Lagi kangen siapa?", fontWeight = FontWeight.Black, fontSize = 16.sp)
                Text("Biar Ayza yang nebak lagunya buat malam ini", color = Color(0x9EFFFFFF),
                    fontSize = 12.sp, modifier = Modifier.padding(top = 3.dp))
            }
        }
        item {
            Row(Modifier.fillMaxWidth().padding(bottom = 20.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                DashStat(completedTracks.toString(), "Lagu selesai", Modifier.weight(1f))
                DashStat((listenedSeconds / 60).toString(), "Menit dengar", Modifier.weight(1f))
                DashStat(topTrackTitle, "Paling sering", Modifier.weight(1f))
            }
        }
        if (collectionMode) item {
            Column(Modifier.fillMaxWidth().padding(bottom = 10.dp)) {
                Text("Koleksi Kamu", fontSize = 30.sp, fontWeight = FontWeight.Black)
                Text("Yang kamu putar, favoritkan, dan simpan liriknya.", color = DashMuted, fontSize = 13.sp,
                    modifier = Modifier.padding(top = 5.dp))
            }
        }
        item {
            Row(
                Modifier.fillMaxWidth().padding(bottom = 18.dp).horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                listOf("semua" to "Semua", "favorit" to "♥ Favorit", "terakhir" to "Baru diputar", "lirik" to "Baris lirik").forEach { (key, label) ->
                    val selected = mode == key
                    Box(
                        Modifier.clip(RoundedCornerShape(99.dp))
                            .background(if (selected) Color.White else Color(0x08FFFFFF))
                            .border(1.dp, Color(0x4DFFFFFF), RoundedCornerShape(99.dp))
                            .clickable { mode = key }.padding(horizontal = 18.dp, vertical = 10.dp)
                    ) {
                        Text(label, color = if (selected) Color(0xFF111111) else Color.White,
                            fontWeight = FontWeight.Bold, fontSize = 12.sp, maxLines = 1)
                    }
                }
            }
        }
        item {
            Row(Modifier.fillMaxWidth().padding(top = 14.dp, bottom = 14.dp), horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically) {
                Text("Playlist kamu", fontSize = 20.sp, fontWeight = FontWeight.Black)
                TextButton(onClick = createCustomPlaylist) { Text("+ Buat", color = Color.White, fontWeight = FontWeight.ExtraBold) }
            }
        }
        item {
            Row(Modifier.fillMaxWidth().padding(bottom = 20.dp).horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                allPlaylists.forEach { name ->
                    val auto = name in moods.map { it.first }
                    val mood = moods.firstOrNull { it.first == name }
                    val queue = if (mood != null) mood.third.mapNotNull { id -> tracks.firstOrNull { it.index == id } }
                        else emptyList()
                    Column(
                        Modifier.width(142.dp).clip(RoundedCornerShape(24.dp)).background(DashGlass)
                            .border(1.dp, DashBorder, RoundedCornerShape(24.dp))
                            .clickable {
                                if (auto) queue.firstOrNull()?.let { play(it, queue) } else openCustomPlaylist(name)
                            }.padding(16.dp)
                    ) {
                        if (auto) {
                            Text("OTOMATIS", color = Color(0xFF111111), fontSize = 10.sp, fontWeight = FontWeight.Black,
                                modifier = Modifier.padding(bottom = 8.dp).clip(RoundedCornerShape(99.dp))
                                    .background(Color.White).padding(horizontal = 9.dp, vertical = 4.dp))
                        }
                        Row(Modifier.padding(bottom = 12.dp)) {
                            queue.take(3).forEachIndexed { index, track ->
                                AyzaArtwork(track.index, Modifier.size(44.dp).offset(x = (-14 * index).dp)
                                    .border(2.dp, Color(0x99FFFFFF), CircleShape), circular = true)
                            }
                        }
                        Text(name, fontWeight = FontWeight.ExtraBold, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(if (auto) mood?.second ?: "" else "Playlist kamu", color = DashMuted, fontSize = 10.sp,
                            maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 3.dp))
                    }
                }
            }
        }
        item { Text("Piringan favoritmu", fontSize = 20.sp, fontWeight = FontWeight.Black, modifier = Modifier.padding(top = 14.dp, bottom = 14.dp)) }
        item {
            Row(Modifier.fillMaxWidth().padding(bottom = 20.dp).horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                tracks.forEach { track ->
                    Column(Modifier.width(118.dp).clickable { play(track, tracks) }, horizontalAlignment = Alignment.CenterHorizontally) {
                        AyzaArtwork(track.index, Modifier.size(118.dp).border(2.dp, Color(0x73FFFFFF), CircleShape), circular = true)
                        Text(track.title, fontWeight = FontWeight.Bold, fontSize = 12.sp, maxLines = 1,
                            overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 8.dp))
                        Text(track.artist, color = DashMuted, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        }
        item {
            Row(Modifier.fillMaxWidth().padding(bottom = 8.dp), horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically) {
                Text(when (mode) {
                    "favorit" -> "Lagu favorit"
                    "terakhir" -> "Baru diputar"
                    "lirik" -> "Baris lirik favoritmu"
                    else -> if (collectionMode) "Semua koleksimu" else "Semua lagu"
                }, fontSize = 20.sp, fontWeight = FontWeight.Black)
                if (mode != "semua") TextButton(onClick = { mode = "semua" }) { Text("Semua", color = Color.White) }
            }
        }
        if (mode == "lirik") {
            if (savedLyrics.isEmpty()) item {
                Text("Masih kosong.", color = DashMuted, modifier = Modifier.fillMaxWidth().padding(20.dp))
            } else items(savedLyrics, key = { "${it.trackIndex}-${it.text}" }) { line ->
                Row(
                    Modifier.fillMaxWidth().padding(bottom = 10.dp).clip(glassShape).background(DashGlass)
                        .border(1.dp, DashBorder, glassShape).clickable {
                            tracks.firstOrNull { it.index == line.trackIndex }?.let { play(it, tracks) }
                        }.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(Modifier.weight(1f)) {
                        Text("“${line.text}”", fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                        Text(tracks.firstOrNull { it.index == line.trackIndex }?.let { it.title + " • " + it.artist } ?: "Lagu tersimpan lama",
                            color = DashMuted, fontSize = 11.sp, modifier = Modifier.padding(top = 5.dp))
                    }
                    IconButton(onClick = { removeSavedLyric(line) }) {
                        Icon(Icons.Filled.Close, "Hapus lirik tersimpan", tint = DashMuted)
                    }
                }
            }
        } else if (displayedTracks.isEmpty()) {
            item { Text("Masih kosong.", color = DashMuted, modifier = Modifier.fillMaxWidth().padding(20.dp)) }
        } else {
            items(displayedTracks, key = { "${mode}-${it.index}" }) { track ->
                TrackRow(track) { play(track, displayedTracks) }
            }
        }
    }
}

@Composable
private fun DashRoundIcon(icon: androidx.compose.ui.graphics.vector.ImageVector, description: String, onClick: () -> Unit) {
    IconButton(
        onClick = onClick,
        modifier = Modifier.size(42.dp).clip(CircleShape).background(Color(0x08FFFFFF))
            .border(1.dp, Color(0x4DFFFFFF), CircleShape)
    ) { Icon(icon, description, tint = Color.White) }
}

@Composable
private fun DashStat(value: String, label: String, modifier: Modifier = Modifier) {
    Column(
        modifier.clip(RoundedCornerShape(22.dp)).background(DashGlass)
            .border(1.dp, DashBorder, RoundedCornerShape(22.dp))
            .padding(horizontal = 7.dp, vertical = 14.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(value, fontSize = if (value.length > 8) 11.sp else 20.sp, fontWeight = FontWeight.Black,
            maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(label, fontSize = 11.sp, color = DashMuted, maxLines = 1)
    }
}
