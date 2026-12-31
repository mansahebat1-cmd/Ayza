package id.ayza.app

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.Bundle
import android.widget.Toast
import kotlin.math.abs
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.compose.setContent
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.animateFloat
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.scale
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.media3.common.Player
import kotlinx.coroutines.delay

private val AyzaBg = Color(0xFF08080B)
private val AyzaPanel = Color(0xFF17171D)
private val AyzaPink = Color(0xFFFF5DA2)
private val AyzaMuted = Color(0xFF9A9AA5)

class MainActivity : ComponentActivity() {
    companion object {
        @JvmStatic fun dispatchMediaAction(action: String) {}
        @JvmStatic fun dispatchMediaSeek(positionSeconds: Double) {}
        @JvmStatic fun dispatchNativePlaybackChanged(playing: Boolean, positionSeconds: Double) {}
        @JvmStatic fun dispatchNativeTrackChanged(index: Int) {}
    }
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = android.graphics.Color.rgb(8, 8, 11)
        window.navigationBarColor = android.graphics.Color.rgb(8, 8, 11)
        setContent { AyzaApp(this) }
    }
}

@Composable
private fun AyzaApp(context: Context) {
    val tracks = remember { AyzaCatalog.load(context) }
    val prefs = remember { context.getSharedPreferences("ayza_native", Context.MODE_PRIVATE) }
    var tab by remember { mutableStateOf("Beranda") }
    var query by remember { mutableStateOf("") }
    var current by remember { mutableIntStateOf(prefs.getInt("last_track", -1)) }
    var playing by remember { mutableStateOf(Media3PlaybackService.isPlaying) }
    var position by remember { mutableLongStateOf(0L) }
    var duration by remember { mutableLongStateOf(0L) }
    var listenedSeconds by remember { mutableIntStateOf(prefs.getInt("listened_seconds", 0)) }
    var completedTracks by remember { mutableIntStateOf(prefs.getInt("completed_tracks", 0)) }
    var playerOpen by remember { mutableStateOf(false) }
    var miniDiscMode by remember { mutableStateOf(false) }
    var shuffle by remember { mutableStateOf(false) }
    var repeat by remember { mutableIntStateOf(Player.REPEAT_MODE_OFF) }
    var speed by remember { mutableFloatStateOf(1f) }
    var bass by remember { mutableIntStateOf(prefs.getInt("bass", 0)) }
    val favorites = remember { mutableStateListOf<Int>().apply { addAll(prefs.getStringSet("favorites", emptySet()).orEmpty().mapNotNull { it.toIntOrNull() }) } }
    val playCounts = remember { mutableStateMapOf<Int, Int>().apply { tracks.forEach { track -> val count = prefs.getInt("plays_" + track.index, 0); if (count > 0) put(track.index, count) } } }
    val history = remember { mutableStateListOf<Int>().apply {
        addAll(prefs.getString("history_order", "").orEmpty().split(",").mapNotNull { it.toIntOrNull() }.distinct())
    } }
    var playlists by remember { mutableStateOf(prefs.getStringSet("playlist_names", emptySet()).orEmpty().toList().sorted()) }
    var createPlaylist by remember { mutableStateOf(false) }
    var playlistName by remember { mutableStateOf("") }
    var selectedPlaylist by remember { mutableStateOf<String?>(null) }
    var addTrackTarget by remember { mutableStateOf<AyzaTrack?>(null) }
    var deletePlaylistTarget by remember { mutableStateOf<String?>(null) }
    var renamePlaylistTarget by remember { mutableStateOf<String?>(null) }
    var renamePlaylistDraft by remember { mutableStateOf("") }
    var note by remember(current) { mutableStateOf(prefs.getString("note_" + current, "") ?: "") }
    val lyrics = remember(current) { AyzaLyrics.load(context, current) }
    var settings by remember { mutableStateOf(false) }
    var editProfile by remember { mutableStateOf(false) }
    var profileName by remember { mutableStateOf(prefs.getString("profile_name", "Pendengar Ayza") ?: "Pendengar Ayza") }
    var profilePhoto by remember { mutableStateOf(prefs.getString("profile_photo", "") ?: "") }
    var profileCoverIndex by remember { mutableIntStateOf(prefs.getInt("profile_cover", 0)) }
    var showProfileCoverPicker by remember { mutableStateOf(false) }
    val photoPicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) {
            try {
                context.contentResolver.openInputStream(uri)?.use { input ->
                    context.openFileOutput("ayza-profile.jpg", Context.MODE_PRIVATE).use { output -> input.copyTo(output) }
                }
                profilePhoto = context.getFileStreamPath("ayza-profile.jpg").absolutePath
                prefs.edit().putString("profile_photo", profilePhoto).apply()
            } catch (_: Exception) { }
        }
    }
    var activeQueue by remember { mutableStateOf(tracks) }
    var showQueue by remember { mutableStateOf(false) }
    var showSleepTimer by remember { mutableStateOf(false) }
    var showStatsDialog by remember { mutableStateOf(false) }
    var showAmbient by remember { mutableStateOf(false) }
    var showBass by remember { mutableStateOf(false) }
    var ambientName by remember { mutableStateOf(prefs.getString("ambient_name", "") ?: "") }
    var sleepTimerMinutes by remember { mutableIntStateOf(0) }
    var sleepTimerToken by remember { mutableIntStateOf(0) }
    val songDetails = remember { AyzaDetails.load(context) }
    val savedLyrics = remember { mutableStateListOf<AyzaSavedLyric>().apply { addAll(prefs.getStringSet("saved_lyrics", emptySet()).orEmpty().map { AyzaSavedLyric.decode(it) }) } }

    LaunchedEffect(Unit) {
        var previousIndex = current
        var previousPosition = 0L
        var previousDuration = 0L
        var accumulated = 0L
        while (true) {
            playing = Media3PlaybackService.isPlaying
            position = Media3PlaybackService.currentPositionMs
            duration = Media3PlaybackService.currentDurationMs
            val idx = Media3PlaybackService.currentIndex
            if (idx >= 0 && position > 0 && position / 1000L != previousPosition / 1000L) {
                prefs.edit().putLong("last_position", position).apply()
            }
            if (playing && idx >= 0 && idx == previousIndex && position >= previousPosition && position - previousPosition < 1500L) {
                accumulated += position - previousPosition
                if (accumulated >= 1000L) {
                    val add = (accumulated / 1000L).toInt()
                    listenedSeconds += add
                    accumulated %= 1000L
                    prefs.edit().putInt("listened_seconds", listenedSeconds).apply()
                }
            }
            if (idx >= 0 && idx != previousIndex) {
                if (previousIndex >= 0 && previousDuration > 0 && previousPosition >= previousDuration - 1200L) {
                    completedTracks++
                    prefs.edit().putInt("completed_tracks", completedTracks).apply()
                }
                previousIndex = idx
                current = idx
                prefs.edit().putInt("last_track", idx).apply()
                history.remove(idx)
                history.add(0, idx)
                prefs.edit().putString("history_order", history.joinToString(",")).apply()
                accumulated = 0L
            }
            previousPosition = position
            previousDuration = duration
            delay(300)
        }
    }

    fun start(track: AyzaTrack, queue: List<AyzaTrack> = tracks) {
        val list = queue.ifEmpty { tracks }
        activeQueue = list
        val index = list.indexOfFirst { it.index == track.index }.coerceAtLeast(0)
        AyzaPlayback.play(context, list, index)
        if (bass > 0) AyzaPlayback.bass(context, bass)
        playCounts[track.index] = (playCounts[track.index] ?: 0) + 1
        prefs.edit().putInt("plays_" + track.index, playCounts[track.index] ?: 1).apply()
        current = track.index
        playerOpen = true
        prefs.edit().putInt("last_track", track.index).apply()
        history.remove(track.index)
        history.add(0, track.index)
        prefs.edit().putString("history_order", history.joinToString(",")).apply()
    }

    fun togglePlayback() {
        if (Media3PlaybackService.currentIndex < 0 && current >= 0) {
            val index = tracks.indexOfFirst { it.index == current }.coerceAtLeast(0)
            AyzaPlayback.play(context, tracks, index, prefs.getLong("last_position", 0L), true)
        } else {
            AyzaPlayback.toggle(context)
        }
    }

    DisposableEffect(context, tracks) {
        val manager = context.getSystemService(Context.SENSOR_SERVICE) as SensorManager
        val accelerometer = manager.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
        var lastShakeAt = 0L
        val listener = object : SensorEventListener {
            override fun onSensorChanged(event: SensorEvent) {
                val force = abs(event.values[0]) + abs(event.values[1]) + abs(event.values[2])
                val now = System.currentTimeMillis()
                if (force > 42f && now - lastShakeAt > 1600L && tracks.isNotEmpty()) {
                    lastShakeAt = now
                    val chosen = tracks.random()
                    start(chosen, tracks)
                    Toast.makeText(context, "🎲 " + chosen.title, Toast.LENGTH_SHORT).show()
                }
            }
            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
        }
        if (accelerometer != null) manager.registerListener(listener, accelerometer, SensorManager.SENSOR_DELAY_NORMAL)
        onDispose { manager.unregisterListener(listener) }
    }

    MaterialTheme(colorScheme = darkColorScheme(background = AyzaBg, surface = AyzaPanel, primary = Color.White, secondary = AyzaPink)) {
        Surface(Modifier.fillMaxSize(), color = AyzaBg) {
            AnimatedContent(playerOpen, transitionSpec = { fadeIn(tween(180)) togetherWith fadeOut(tween(130)) }, label = "ayza") { full ->
                if (full) {
                    NativePlayer(
                        track = tracks.firstOrNull { it.index == current }, playing = playing,
                        position = position, duration = duration, favorite = current in favorites,
                        onBack = { playerOpen = false }, onToggle = ::togglePlayback,
                        onNext = { AyzaPlayback.next(context) }, onPrevious = { AyzaPlayback.previous(context) },
                        onSeek = { AyzaPlayback.seek(context, it) },
                        onFavorite = {
                            if (current in favorites) favorites.remove(current) else favorites.add(current)
                            prefs.edit().putStringSet("favorites", favorites.map { it.toString() }.toSet()).apply()
                        },
                        shuffle = shuffle, onShuffle = { shuffle = !shuffle; AyzaPlayback.shuffle(context, shuffle) },
                        repeat = repeat, onRepeat = { repeat = (repeat + 1) % 3; AyzaPlayback.repeat(context, repeat) },
                        speed = speed, onSpeed = { speed = when (speed) { 1f -> 1.25f; 1.25f -> 1.5f; 1.5f -> .75f; else -> 1f }; AyzaPlayback.speed(context, speed) },
                        bass = bass, onBass = { showBass = true },
                        note = note, onNote = { note = it; prefs.edit().putString("note_" + current, it).apply() },
                        lyrics = lyrics, detail = songDetails.getOrNull(current), savedLyrics = savedLyrics.toSet(),
                        onSaveLyric = { line ->
                            val entry = AyzaSavedLyric(current, line)
                            if (entry in savedLyrics) savedLyrics.remove(entry) else savedLyrics.add(0, entry)
                            prefs.edit().putStringSet("saved_lyrics", savedLyrics.map { it.encode() }.toSet()).apply()
                        },
                        onQueue = { showQueue = true }, onSleepTimer = { showSleepTimer = true }, onAmbient = { showAmbient = true }, ambientName = ambientName, onShare = { tracks.firstOrNull { it.index == current }?.let { AyzaShareCard.share(context, it, position, duration) } })
                } else {
                    Column(Modifier.fillMaxSize()) {
                        Box(Modifier.weight(1f)) {
                            when (tab) {
                                "Cari" -> SearchPage(query, { query = it }, tracks.filter { it.title.contains(query, true) || it.artist.contains(query, true) || AyzaLyrics.load(context, it.index).contains(query, true) || songDetails.getOrNull(it.index)?.description?.contains(query, true) == true }, ::start)
                                "Koleksi" -> if (selectedPlaylist != null) {
                                    CollectionPage(context, tracks, favorites.toList(), history.toList(), playlists, selectedPlaylist,
                                        onCreate = { createPlaylist = true }, onSelectPlaylist = { selectedPlaylist = it }, onPlay = { track, queue -> start(track, queue) }, onAdd = { addTrackTarget = it }, onDelete = { deletePlaylistTarget = it }, onRename = { renamePlaylistTarget = it; renamePlaylistDraft = it }, onRemove = { track ->
                                            selectedPlaylist?.let { name ->
                                                val key = "playlist_" + name
                                                val ids = prefs.getStringSet(key, emptySet()).orEmpty().toMutableSet()
                                                ids.remove(track.index.toString())
                                                prefs.edit().putStringSet(key, ids).apply()
                                            }
                                        })
                                } else {
                                    AyzaDashboard(tracks, tracks.filter { it.index in favorites }, history.mapNotNull { id -> tracks.firstOrNull { it.index == id } }, savedLyrics.toList(), listenedSeconds, completedTracks,
                                        tracks.firstOrNull { it.index == playCounts.maxByOrNull { entry -> entry.value }?.key }?.title ?: "-",
                                        playlists, { track, queue -> start(track, queue) }, { tab = "Koleksi" },
                                        { createPlaylist = true }, { selectedPlaylist = it; tab = "Koleksi" },
                                        { tab = "Profil" }, { tab = "Pengaturan" }, collectionMode = true,
                                        openLyrics = { tab = "Profil" }, openNotes = { tab = "Profil" },
                                        openStats = { showStatsDialog = true }, openTimer = { showSleepTimer = true },
                                        removeSavedLyric = { line -> savedLyrics.remove(line); prefs.edit().putStringSet("saved_lyrics", savedLyrics.map { it.encode() }.toSet()).apply() })
                                }
                                "Pengaturan" -> SettingsPage(
                                    onBack = { tab = "Beranda" },
                                    onCreator = { tab = "Pembuat" },
                                    onVersion = { Toast.makeText(context, "Ayza 1.0, dibuat Syaddad", Toast.LENGTH_SHORT).show() }
                                )
                                "Pembuat" -> CreatorPage(
                                    onBack = { tab = "Pengaturan" },
                                    onPlayFavorite = { tracks.firstOrNull()?.let { start(it, tracks) } }
                                )
                                "Profil" -> ProfilePage(
                                    name = profileName,
                                    photoPath = profilePhoto,
                                    coverIndex = profileCoverIndex,
                                    favoriteTracks = tracks.filter { it.index in favorites },
                                    historyTracks = history.mapNotNull { id -> tracks.firstOrNull { it.index == id } },
                                    playlistNames = playlists,
                                    catalogTracks = tracks,
                                    savedLyrics = savedLyrics.toList(),
                                    notes = tracks.mapNotNull { track -> prefs.getString("note_" + track.index, null)?.takeIf { it.isNotBlank() }?.let { track to it } },
                                    edit = { editProfile = true },
                                    pickPhoto = { photoPicker.launch("image/*") },
                                    pickCover = { showProfileCoverPicker = true },
                                    dailyCover = {
                                        profilePhoto = ""
                                        profileCoverIndex = (java.time.LocalDateTime.now().dayOfYear + java.time.LocalDateTime.now().hour) % tracks.size.coerceAtLeast(1)
                                        prefs.edit().remove("profile_photo").putInt("profile_cover", profileCoverIndex).apply()
                                    },
                                    settings = { tab = "Pengaturan" },
                                    playTrack = { track -> start(track, tracks) },
                                    openPlaylist = { name -> selectedPlaylist = name; tab = "Koleksi" }
                                )
                                else -> AyzaDashboard(tracks, tracks.filter { it.index in favorites }, history.mapNotNull { id -> tracks.firstOrNull { it.index == id } }, savedLyrics.toList(), listenedSeconds, completedTracks,
                                    tracks.firstOrNull { it.index == playCounts.maxByOrNull { entry -> entry.value }?.key }?.title ?: "-",
                                    playlists, { track, queue -> start(track, queue) }, { tab = "Koleksi" },
                                    { createPlaylist = true }, { selectedPlaylist = it; tab = "Koleksi" },
                                    { tab = "Profil" }, { tab = "Pengaturan" },
                                    openLyrics = { tab = "Profil" }, openNotes = { tab = "Profil" },
                                    openStats = { showStatsDialog = true }, openTimer = { showSleepTimer = true },
                                    removeSavedLyric = { line -> savedLyrics.remove(line); prefs.edit().putStringSet("saved_lyrics", savedLyrics.map { it.encode() }.toSet()).apply() })
                            }
                        }
                        if (current >= 0) MiniPlayer(tracks.firstOrNull { it.index == current }, playing, miniDiscMode, { miniDiscMode = !miniDiscMode }, { playerOpen = true }, ::togglePlayback)
                        val navItems = listOf(
                            "Beranda" to Icons.Filled.Home,
                            "Cari" to Icons.Filled.Search,
                            "Koleksi" to Icons.Filled.LibraryMusic
                        )
                        val selectedIndex = when (tab) {
                            "Cari" -> 1
                            "Koleksi" -> 2
                            else -> 0
                        }
                        BoxWithConstraints(
                            Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 7.dp)
                                .clip(RoundedCornerShape(99.dp))
                                .background(Brush.linearGradient(listOf(Color(0xFF242429), Color(0xFF0C0C0F))))
                                .border(1.dp, Color(0x66FFFFFF), RoundedCornerShape(99.dp))
                                .padding(8.dp)
                        ) {
                            val itemWidth = maxWidth / 3
                            val indicatorX by androidx.compose.animation.core.animateDpAsState(
                                targetValue = itemWidth * selectedIndex,
                                animationSpec = tween(420, easing = androidx.compose.animation.core.FastOutSlowInEasing),
                                label = "ayza-nav-indicator"
                            )
                            Box(
                                Modifier.offset(x = indicatorX).width(itemWidth).height(48.dp)
                                    .clip(RoundedCornerShape(99.dp))
                                    .background(Color.White.copy(alpha = .055f))
                                    .border(1.dp, Color.White.copy(alpha = .65f), RoundedCornerShape(99.dp))
                            )
                            Row(Modifier.fillMaxWidth()) {
                                navItems.forEach { item ->
                                    val selected = tab == item.first
                                    Column(
                                        Modifier.weight(1f).clip(RoundedCornerShape(99.dp))
                                            .clickable { if (item.first == "Koleksi") selectedPlaylist = null; tab = item.first }
                                            .padding(vertical = 7.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally
                                    ) {
                                        Icon(
                                            item.second, null,
                                            tint = Color.White.copy(alpha = if (selected) 1f else .58f),
                                            modifier = Modifier.size(25.dp)
                                        )
                                        Text(
                                            if (item.first == "Koleksi") "Koleksi Kamu" else item.first,
                                            color = Color.White.copy(alpha = if (selected) 1f else .68f),
                                            fontSize = 10.sp,
                                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                            maxLines = 1
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
            if (showProfileCoverPicker) {
                AlertDialog(onDismissRequest = { showProfileCoverPicker = false }, title = { Text("Pilih sampul profil") },
                    text = { LazyColumn(Modifier.heightIn(max = 460.dp)) {
                        items(tracks, key = { it.index }) { track ->
                            Row(Modifier.fillMaxWidth().clickable {
                                profilePhoto = ""
                                profileCoverIndex = track.index
                                prefs.edit().remove("profile_photo").putInt("profile_cover", track.index).apply()
                                showProfileCoverPicker = false
                            }.padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                                AyzaArtwork(track.index, Modifier.size(46.dp), circular = true)
                                Column(Modifier.weight(1f).padding(start = 10.dp)) {
                                    Text(track.title, fontWeight = FontWeight.SemiBold)
                                    Text(track.artist, color = AyzaMuted, fontSize = 12.sp)
                                }
                            }
                        }
                    } },
                    confirmButton = { TextButton(onClick = { showProfileCoverPicker = false }) { Text("Tutup") } })
            }
            if (editProfile) {
                var draftName by remember { mutableStateOf(profileName) }
                AlertDialog(onDismissRequest = { editProfile = false }, title = { Text("Edit profil") },
                    text = { OutlinedTextField(draftName, { draftName = it }, label = { Text("Nama profil") }, singleLine = true) },
                    confirmButton = { TextButton(onClick = {
                        if (draftName.isNotBlank()) {
                            profileName = draftName.trim()
                            prefs.edit().putString("profile_name", profileName).apply()
                        }
                        editProfile = false
                    }) { Text("Simpan") } },
                    dismissButton = { TextButton(onClick = { editProfile = false }) { Text("Batal") } })
            }
            if (createPlaylist) {
                AlertDialog(onDismissRequest = { createPlaylist = false }, title = { Text("Playlist baru") },
                    text = { OutlinedTextField(playlistName, { playlistName = it }, label = { Text("Nama playlist") }, singleLine = true) },
                    confirmButton = { TextButton(onClick = {
                        val name = playlistName.trim()
                        if (name.isNotEmpty() && name !in playlists) {
                            playlists = (playlists + name).sorted()
                            prefs.edit().putStringSet("playlist_names", playlists.toSet()).putStringSet("playlist_" + name, emptySet()).apply()
                        }
                        playlistName = ""; createPlaylist = false
                    }) { Text("Buat") } },
                    dismissButton = { TextButton(onClick = { createPlaylist = false }) { Text("Batal") } })
            }
            if (renamePlaylistTarget != null) {
                val oldName = renamePlaylistTarget!!
                AlertDialog(onDismissRequest = { renamePlaylistTarget = null }, title = { Text("Ubah nama playlist") },
                    text = { OutlinedTextField(renamePlaylistDraft, { renamePlaylistDraft = it }, label = { Text("Nama playlist") }, singleLine = true) },
                    confirmButton = { TextButton(onClick = {
                        val newName = renamePlaylistDraft.trim()
                        if (newName.isNotBlank() && newName != oldName && newName !in playlists) {
                            val ids = prefs.getStringSet("playlist_" + oldName, emptySet()).orEmpty()
                            prefs.edit().remove("playlist_" + oldName).putStringSet("playlist_" + newName, ids)
                                .putStringSet("playlist_names", (playlists - oldName + newName).toSet()).apply()
                            playlists = (playlists - oldName + newName).sorted()
                            if (selectedPlaylist == oldName) selectedPlaylist = newName
                        }
                        renamePlaylistTarget = null
                    }) { Text("Simpan") } },
                    dismissButton = { TextButton(onClick = { renamePlaylistTarget = null }) { Text("Batal") } })
            }
            if (deletePlaylistTarget != null) {
                val target = deletePlaylistTarget!!
                AlertDialog(onDismissRequest = { deletePlaylistTarget = null }, title = { Text("Hapus playlist?") },
                    text = { Text("Playlist “$target” akan dihapus. Lagu di dalamnya tetap ada di katalog.") },
                    confirmButton = { TextButton(onClick = {
                        prefs.edit().remove("playlist_" + target).putStringSet("playlist_names", (playlists - target).toSet()).apply()
                        playlists = playlists - target
                        if (selectedPlaylist == target) selectedPlaylist = null
                        deletePlaylistTarget = null
                    }) { Text("Hapus", color = AyzaPink) } },
                    dismissButton = { TextButton(onClick = { deletePlaylistTarget = null }) { Text("Batal") } })
            }
            if (addTrackTarget != null) {
                AlertDialog(onDismissRequest = { addTrackTarget = null }, title = { Text("Tambahkan ke playlist") },
                    text = { Column { if (playlists.isEmpty()) Text("Buat playlist terlebih dahulu.") else playlists.forEach { name -> TextButton(onClick = {
                        val key = "playlist_" + name
                        val ids = prefs.getStringSet(key, emptySet()).orEmpty().toMutableSet()
                        ids.add(addTrackTarget!!.index.toString())
                        prefs.edit().putStringSet(key, ids).apply()
                        addTrackTarget = null
                    }) { Text(name) } } } },
                    confirmButton = { TextButton(onClick = { addTrackTarget = null }) { Text("Tutup") } })
            }
            if (showBass) {
                AlertDialog(onDismissRequest = { showBass = false }, title = { Text("Bass Boost") },
                    text = { Column {
                        Text("Pilih karakter frekuensi bass.", color = AyzaMuted)
                        listOf(60, 80, 100, 120, 0).forEach { frequency ->
                            TextButton(onClick = {
                                bass = frequency
                                prefs.edit().putInt("bass", bass).apply()
                                AyzaPlayback.bass(context, bass)
                                showBass = false
                            }, modifier = Modifier.fillMaxWidth()) {
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text(if (frequency == 0) "Matikan Bass Boost" else "$frequency Hz")
                                    if (bass == frequency) Icon(Icons.Filled.Check, null, tint = AyzaPink)
                                }
                            }
                        }
                    } },
                    confirmButton = { TextButton(onClick = { showBass = false }) { Text("Tutup") } })
            }
            if (showAmbient) {
                AlertDialog(onDismissRequest = { showAmbient = false }, title = { Text("Ambient Sounds") },
                    text = { Column {
                        Text("Suara latar berjalan bersamaan dengan musik utama.", color = AyzaMuted)
                        listOf("Ocean Waves", "Forest Ambience", "Fireplace", "Flowing Water", "Night Ambience", "White Noise").forEach { name ->
                            TextButton(onClick = {
                                ambientName = name
                                prefs.edit().putString("ambient_name", name).apply()
                                AyzaAmbient.start(name)
                                showAmbient = false
                            }, modifier = Modifier.fillMaxWidth()) {
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text(name)
                                    if (ambientName == name) Icon(Icons.Filled.Check, null, tint = AyzaPink)
                                }
                            }
                        }
                        TextButton(onClick = {
                            AyzaAmbient.stop()
                            ambientName = ""
                            prefs.edit().remove("ambient_name").apply()
                            showAmbient = false
                        }, modifier = Modifier.fillMaxWidth()) { Text("Matikan ambient") }
                    } },
                    confirmButton = { TextButton(onClick = { showAmbient = false }) { Text("Tutup") } })
            }
            if (showQueue) {
                AlertDialog(onDismissRequest = { showQueue = false }, title = { Text("Antrean pemutaran") },
                    text = { LazyColumn(Modifier.heightIn(max = 440.dp)) {
                        itemsIndexed(activeQueue, key = { _, track -> track.index }) { index, track ->
                            Row(Modifier.fillMaxWidth().padding(vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) {
                                AyzaArtwork(track.index, Modifier.size(42.dp))
                                Column(Modifier.weight(1f).padding(horizontal = 8.dp).clickable { showQueue = false; start(track, activeQueue) }) {
                                    Text(track.title, maxLines = 1, overflow = TextOverflow.Ellipsis,
                                        fontWeight = if (track.index == current) FontWeight.Bold else FontWeight.Normal)
                                    Text(track.artist, color = AyzaMuted, fontSize = 12.sp)
                                }
                                IconButton(enabled = index > 0, onClick = {
                                    val next = activeQueue.toMutableList().apply { add(index - 1, removeAt(index)) }
                                    activeQueue = next
                                    val selected = next.indexOfFirst { it.index == current }.coerceAtLeast(0)
                                    AyzaPlayback.replaceQueue(context, next, selected, position, playing)
                                }) { Icon(Icons.Filled.KeyboardArrowUp, "Naikkan") }
                                IconButton(enabled = index < activeQueue.lastIndex, onClick = {
                                    val next = activeQueue.toMutableList().apply { add(index + 1, removeAt(index)) }
                                    activeQueue = next
                                    val selected = next.indexOfFirst { it.index == current }.coerceAtLeast(0)
                                    AyzaPlayback.replaceQueue(context, next, selected, position, playing)
                                }) { Icon(Icons.Filled.KeyboardArrowDown, "Turunkan") }
                                IconButton(onClick = {
                                    val next = activeQueue.filterNot { it.index == track.index }
                                    if (next.isNotEmpty()) {
                                        activeQueue = next
                                        val selected = next.indexOfFirst { it.index == current }
                                        val keepPosition = selected >= 0
                                        AyzaPlayback.replaceQueue(context, next, selected.coerceAtLeast(0), if (keepPosition) position else 0L, playing)
                                    }
                                }) { Icon(Icons.Filled.Close, "Hapus dari antrean", tint = AyzaMuted) }
                            }
                        }
                    } },
                    confirmButton = { TextButton(onClick = { showQueue = false }) { Text("Tutup") } })
            }
            if (showStatsDialog) {
                AlertDialog(
                    onDismissRequest = { showStatsDialog = false },
                    title = { Text("Statistik dengar") },
                    text = {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("Lagu selesai: " + completedTracks)
                            Text("Menit dengar: " + (listenedSeconds / 60))
                            Text("Favorit: " + favorites.size)
                            Text("Playlist: " + playlists.size)
                        }
                    },
                    confirmButton = { TextButton(onClick = { showStatsDialog = false }) { Text("Tutup") } }
                )
            }
            if (showSleepTimer) {
                AlertDialog(onDismissRequest = { showSleepTimer = false }, title = { Text("Timer tidur") },
                    text = { Column {
                        Text("Musik akan berhenti otomatis setelah waktu yang dipilih.")
                        listOf(5, 10, 15, 30, 45, 60, 0).forEach { minutes ->
                            TextButton(onClick = { sleepTimerMinutes = minutes; sleepTimerToken++; showSleepTimer = false }) {
                                Text(if (minutes == 0) "Matikan timer" else "$minutes menit")
                            }
                        }
                    } },
                    confirmButton = { TextButton(onClick = { showSleepTimer = false }) { Text("Tutup") } })
            }
            LaunchedEffect(sleepTimerToken) {
                val minutes = sleepTimerMinutes
                if (minutes > 0) {
                    delay((minutes * 60_000L - 10_000L).coerceAtLeast(0L))
                    for (step in 1..20) {
                        AyzaPlayback.command(context, Media3PlaybackService.VOLUME) {
                            putExtra("volume", (1f - step / 20f).coerceAtLeast(0f))
                        }
                        delay(500)
                    }
                    AyzaPlayback.command(context, Media3PlaybackService.PAUSE)
                    AyzaPlayback.command(context, Media3PlaybackService.VOLUME) { putExtra("volume", 1f) }
                    sleepTimerMinutes = 0
                }
            }
        }
    }
}

@Composable
private fun HomePage(tracks: List<AyzaTrack>, favoriteTracks: List<AyzaTrack>, historyCount: Int, listenedSeconds: Int, completedTracks: Int, topTrackTitle: String, customPlaylists: List<String>, play: (AyzaTrack, List<AyzaTrack>) -> Unit, collection: () -> Unit, createCustomPlaylist: () -> Unit, openCustomPlaylist: (String) -> Unit, openProfile: () -> Unit, openSettings: () -> Unit) {
    var now by remember { mutableStateOf(java.time.LocalDateTime.now()) }
    var chip by remember { mutableStateOf("Semua") }
    var menuExpanded by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { while (true) { now = java.time.LocalDateTime.now(); delay(1000) } }
    val greeting = when (now.hour) { in 5..10 -> "Selamat pagi"; in 11..14 -> "Selamat siang"; in 15..18 -> "Selamat sore"; else -> "Selamat malam" }
    val recommended = tracks.getOrNull((now.dayOfYear + now.hour) % tracks.size.coerceAtLeast(1)) ?: tracks.firstOrNull()
    val clock = rememberInfiniteTransition(label = "clock-vinyl")
    val rotation by clock.animateFloat(0f, 360f, infiniteRepeatable(tween(60_000, easing = LinearEasing)), label = "clock-rotation")
    val favorites = if (favoriteTracks.isEmpty()) tracks.take(6) else favoriteTracks.take(6)
    val glass = Brush.linearGradient(listOf(Color(0x1FFFFFFF), Color(0x08FFFFFF)))
    LazyColumn(Modifier.fillMaxSize().widthIn(max = 420.dp), contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 20.dp, bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(0.dp)) {
        item {
            Row(Modifier.fillMaxWidth().padding(bottom = 18.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box {
                        Box(Modifier.size(42.dp).clip(CircleShape).background(Color(0x0AFFFFFF)).border(1.dp, Color(0x55FFFFFF), CircleShape).clickable { menuExpanded = true }, contentAlignment = Alignment.Center) { Icon(Icons.Filled.Menu, "Menu", tint = Color.White) }
                        DropdownMenu(expanded = menuExpanded, onDismissRequest = { menuExpanded = false }) {
                            DropdownMenuItem(text = { Text("Profil") }, onClick = { menuExpanded = false; openProfile() })
                            DropdownMenuItem(text = { Text("Koleksi") }, onClick = { menuExpanded = false; collection() })
                            DropdownMenuItem(text = { Text("Pengaturan") }, onClick = { menuExpanded = false; openSettings() })
                        }
                    }
                    Text("Ayza", fontSize = 34.sp, fontWeight = FontWeight.Black, modifier = Modifier.padding(start = 10.dp))
                }
                Row {
                    IconButton(onClick = collection, modifier = Modifier.size(42.dp).clip(CircleShape).background(Color(0x0AFFFFFF)).border(1.dp, Color(0x55FFFFFF), CircleShape)) { Icon(Icons.Filled.History, "Riwayat", tint = Color.White) }
                    Spacer(Modifier.width(8.dp))
                    IconButton(onClick = { tracks.randomOrNull()?.let { play(it, tracks) } }, modifier = Modifier.size(42.dp).clip(CircleShape).background(Color(0x0AFFFFFF)).border(1.dp, Color(0x55FFFFFF), CircleShape)) { Icon(Icons.Filled.Shuffle, "Putar acak", tint = Color.White) }
                }
            }
            Row(Modifier.fillMaxWidth().padding(bottom = 18.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(greeting, fontSize = 30.sp, fontWeight = FontWeight.Black, lineHeight = 34.sp)
                    Text("Temukan lagu yang pas untuk hari ini.", color = Color(0xFFA6A6B0), fontSize = 13.sp, modifier = Modifier.padding(top = 5.dp))
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(start = 8.dp)) {
                    Box(Modifier.size(104.dp).clip(CircleShape).border(1.dp, Color(0x77FFFFFF), CircleShape), contentAlignment = Alignment.Center) {
                        recommended?.let { AyzaArtwork(it.index, Modifier.size(78.dp).rotate(rotation).border(1.dp, Color(0x66FFFFFF), CircleShape), circular = true) }
                        Box(Modifier.align(Alignment.BottomCenter).padding(bottom = 51.dp).width(5.dp).height(27.dp).clip(RoundedCornerShape(5.dp)).background(Color.White))
                        Box(Modifier.align(Alignment.BottomCenter).padding(bottom = 51.dp).width(3.dp).height(40.dp).rotate(35f).clip(RoundedCornerShape(5.dp)).background(Color.White))
                        Box(Modifier.align(Alignment.BottomCenter).padding(bottom = 51.dp).width(2.dp).height(46.dp).rotate(115f).clip(RoundedCornerShape(5.dp)).background(AyzaPink))
                        Box(Modifier.size(10.dp).clip(CircleShape).background(Color.White))
                    }
                    Text(now.format(java.time.format.DateTimeFormatter.ofPattern("HH:mm:ss")), fontWeight = FontWeight.Black, fontSize = 13.sp, modifier = Modifier.padding(top = 5.dp))
                    Text(now.format(java.time.format.DateTimeFormatter.ofPattern("EEE, d MMM", java.util.Locale("id"))), color = AyzaMuted, fontSize = 10.sp)
                }
            }
        }
        item {
            Row(Modifier.fillMaxWidth().padding(bottom = 20.dp).clip(RoundedCornerShape(30.dp)).background(Brush.linearGradient(listOf(Color(0xFF33223B), Color(0xFF17151D)))).border(1.dp, Color(0x66FFFFFF), RoundedCornerShape(30.dp)).clickable { recommended?.let { play(it, tracks) } }.padding(18.dp), verticalAlignment = Alignment.CenterVertically) {
                recommended?.let { AyzaArtwork(it.index, Modifier.size(112.dp).border(2.dp, Color(0x99FFFFFF), CircleShape), circular = true) }
                Column(Modifier.weight(1f).padding(start = 15.dp)) {
                    Text("✦ PILIHAN BUAT KAMU", color = Color(0xFFFFD166), fontSize = 11.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = 1.4.sp)
                    Text(recommended?.title ?: "Ayza", fontSize = 22.sp, lineHeight = 25.sp, fontWeight = FontWeight.Black, modifier = Modifier.padding(top = 9.dp), maxLines = 2, overflow = TextOverflow.Ellipsis)
                    Text(recommended?.artist ?: "", color = Color(0xFFA6A6B0), fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 4.dp))
                    Text("▶  PUTAR", modifier = Modifier.padding(top = 12.dp).clip(RoundedCornerShape(99.dp)).background(Color.White).padding(horizontal = 14.dp, vertical = 8.dp), color = Color(0xFF111116), fontWeight = FontWeight.ExtraBold, fontSize = 11.sp)
                }
            }
        }
        item {
            Column(Modifier.fillMaxWidth().padding(bottom = 20.dp).clip(RoundedCornerShape(24.dp)).background(glass).border(1.dp, Color(0x55FFFFFF), RoundedCornerShape(24.dp)).clickable {
                val choices = tracks.filter { it.index in listOf(1, 4, 15, 16, 17, 18, 20, 21) }
                choices.randomOrNull()?.let { play(it, choices) }
            }.padding(15.dp)) {
                Text("💭  Lagi kangen siapa?", fontWeight = FontWeight.Black, fontSize = 16.sp)
                Text("Biar Ayza yang nebak lagunya buat malam ini", color = Color(0xFFA6A6B0), fontSize = 12.sp, modifier = Modifier.padding(top = 4.dp))
            }
        }
        item { Row(Modifier.fillMaxWidth().padding(bottom = 20.dp), horizontalArrangement = Arrangement.spacedBy(9.dp)) {
            Stat("Lagu selesai", completedTracks.toString(), Modifier.weight(1f)); Stat("Menit dengar", (listenedSeconds / 60).toString(), Modifier.weight(1f)); Stat("Paling sering", topTrackTitle, Modifier.weight(1f))
        } }
        item {
            Row(Modifier.fillMaxWidth().padding(bottom = 18.dp).horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("Semua", "♥ Favorit", "Baru diputar", "Baris lirik").forEach { name ->
                    val key = when (name) { "♥ Favorit" -> "Favorit"; "Baru diputar" -> "Baru diputar"; "Baris lirik" -> "Baris lirik"; else -> "Semua" }
                    Box(Modifier.clip(RoundedCornerShape(99.dp)).background(if (chip == key) Color.White else Color(0x0AFFFFFF)).border(1.dp, Color(0x66FFFFFF), RoundedCornerShape(99.dp)).clickable { chip = key; if (key != "Semua") collection() }.padding(horizontal = 13.dp, vertical = 10.dp)) {
                        Text(name, color = if (chip == key) Color(0xFF111116) else Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                    }
                }
            }
        }
        item { Row(Modifier.fillMaxWidth().padding(bottom = 12.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text("Playlist kamu", fontSize = 20.sp, fontWeight = FontWeight.Black); TextButton(onClick = createCustomPlaylist) { Text("+ Buat", color = Color.White, fontWeight = FontWeight.Bold) }
        } }
        item {
            Row(Modifier.fillMaxWidth().padding(bottom = 20.dp).horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                (listOf("Galau Berat", "Senja", "Pulang") + customPlaylists).forEach { name ->
                    Column(Modifier.width(142.dp).clip(RoundedCornerShape(24.dp)).background(glass).border(1.dp, Color(0x55FFFFFF), RoundedCornerShape(24.dp)).clickable {
                        if (name in customPlaylists) openCustomPlaylist(name) else {
                            val ids = when (name) { "Galau Berat" -> listOf(1,4,15,16,17,18,20); "Senja" -> listOf(7,10,23,25,27,30,32); else -> listOf(0,5,7,12,14,25,29) }
                            val queue = tracks.filter { it.index in ids }; queue.firstOrNull()?.let { play(it, queue) }
                        }
                    }.padding(12.dp)) {
                        Row {
                            tracks.getOrNull(if (name == "Galau Berat") 0 else if (name == "Senja") 7 else 12)?.let { AyzaArtwork(it.index, Modifier.size(43.dp), circular = true) }
                            tracks.getOrNull(if (name == "Galau Berat") 4 else if (name == "Senja") 10 else 5)?.let { AyzaArtwork(it.index, Modifier.size(43.dp).offset(x = (-13).dp), circular = true) }
                        }
                        Text(name, fontWeight = FontWeight.ExtraBold, fontSize = 12.sp, modifier = Modifier.padding(top = 9.dp), maxLines = 1)
                        Text(if (name in customPlaylists) "Playlist kamu" else "Playlist otomatis", color = AyzaMuted, fontSize = 10.sp)
                    }
                }
            }
        }
        item { Text("Piringan favoritmu", fontSize = 20.sp, fontWeight = FontWeight.Black, modifier = Modifier.padding(bottom = 12.dp)) }
        item {
            Row(Modifier.fillMaxWidth().padding(bottom = 20.dp).horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                favorites.forEach { track ->
                    Column(Modifier.width(112.dp).clickable { play(track, tracks) }, horizontalAlignment = Alignment.CenterHorizontally) {
                        AyzaArtwork(track.index, Modifier.size(112.dp).border(2.dp, Color(0x77FFFFFF), CircleShape), circular = true)
                        Text(track.title, fontWeight = FontWeight.Bold, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 7.dp))
                        Text(track.artist, color = AyzaMuted, fontSize = 10.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        }
        item { Row(Modifier.fillMaxWidth().padding(bottom = 8.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text("Semua lagu", fontSize = 20.sp, fontWeight = FontWeight.Black); TextButton(onClick = collection) { Text("Koleksi", color = Color.White) }
        } }
        items(tracks, key = { it.index }) { track -> TrackRow(track) { play(track, tracks) } }
    }
}

@Composable
private fun SearchPage(query: String, onQuery: (String) -> Unit, results: List<AyzaTrack>, play: (AyzaTrack) -> Unit) {
    Column(Modifier.fillMaxSize().padding(horizontal = 18.dp)) {
        Text("Cari musik", fontSize = 30.sp, fontWeight = FontWeight.Black, modifier = Modifier.padding(top = 25.dp, bottom = 15.dp))
        OutlinedTextField(query, onQuery, Modifier.fillMaxWidth(), placeholder = { Text("Judul atau penyanyi") }, leadingIcon = { Icon(Icons.Filled.Search, null) }, singleLine = true)
        LazyColumn(contentPadding = PaddingValues(vertical = 12.dp)) { items(results, key = { it.index }) { TrackRow(it) { play(it) } } }
    }
}

@Composable
private fun CollectionPage(context: Context, tracks: List<AyzaTrack>, favorites: List<Int>, history: List<Int>, playlists: List<String>, selected: String?, onCreate: () -> Unit, onSelectPlaylist: (String?) -> Unit, onPlay: (AyzaTrack, List<AyzaTrack>) -> Unit, onAdd: (AyzaTrack) -> Unit, onDelete: (String) -> Unit, onRename: (String) -> Unit, onRemove: (AyzaTrack) -> Unit) {
    val prefs = remember { context.getSharedPreferences("ayza_native", Context.MODE_PRIVATE) }
    var mode by remember { mutableStateOf("Semua") }
    val list = when {
        selected != null -> prefs.getStringSet("playlist_" + selected, emptySet()).orEmpty().mapNotNull { id -> tracks.firstOrNull { it.index == id.toIntOrNull() } }
        mode == "Favorit" -> tracks.filter { it.index in favorites }
        mode == "Riwayat" -> history.mapNotNull { id -> tracks.firstOrNull { it.index == id } }
        else -> tracks
    }
    Column(Modifier.fillMaxSize().padding(horizontal = 18.dp)) {
        Text("Koleksi", fontSize = 30.sp, fontWeight = FontWeight.Black, modifier = Modifier.padding(top = 25.dp, bottom = 12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf("Semua", "Favorit", "Riwayat").forEach { FilterChip(selected = mode == it && selected == null, onClick = { mode = it; onSelectPlaylist(null) }, label = { Text(it) }) }
            FilterChip(selected = false, onClick = onCreate, label = { Text("+ Playlist") })
        }
        if (playlists.isNotEmpty()) {
            Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                playlists.forEach { name ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        FilterChip(selected = selected == name, onClick = { onSelectPlaylist(name) }, label = { Text(name, maxLines = 1) })
                        IconButton(onClick = { onRename(name) }, modifier = Modifier.size(30.dp)) { Icon(Icons.Filled.Edit, "Ubah nama playlist", tint = AyzaMuted, modifier = Modifier.size(16.dp)) }
                        IconButton(onClick = { onDelete(name) }, modifier = Modifier.size(30.dp)) { Icon(Icons.Filled.Close, "Hapus playlist", tint = AyzaMuted, modifier = Modifier.size(16.dp)) }
                    }
                }
            }
        }
        if (list.isNotEmpty() && selected != null) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = { onPlay(list.first(), list) }, modifier = Modifier.weight(1f)) { Icon(Icons.Filled.PlayArrow, null); Text("Putar semua") }
                OutlinedButton(onClick = { val shuffled = list.shuffled(); onPlay(shuffled.first(), shuffled) }, modifier = Modifier.weight(1f)) { Icon(Icons.Filled.Shuffle, null); Text("Acak") }
            }
        }
        LazyColumn(contentPadding = PaddingValues(bottom = 12.dp)) { items(list, key = { it.index }) { track ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.weight(1f)) { TrackRow(track) { onPlay(track, list) } }
                IconButton(onClick = { if (selected != null) onRemove(track) else onAdd(track) }) {
                    Icon(if (selected != null) Icons.Filled.Close else Icons.Filled.Add,
                        if (selected != null) "Hapus dari playlist" else "Tambahkan ke playlist")
                }
            }
        } }
    }
}

@Composable
private fun SettingsPage(onBack: () -> Unit, onCreator: () -> Unit, onVersion: () -> Unit) {
    LazyColumn(
        Modifier.fillMaxSize().padding(horizontal = 20.dp),
        contentPadding = PaddingValues(top = 20.dp, bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack) { Icon(Icons.Filled.ArrowBack, "Kembali") }
                Text("PENGATURAN", fontSize = 12.sp, color = AyzaMuted, fontWeight = FontWeight.Bold)
            }
            Text("Pengaturan", fontSize = 30.sp, fontWeight = FontWeight.Black)
            Text("Tentang aplikasi ini dan orang di baliknya.", color = AyzaMuted)
        }
        item {
            Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(AyzaPanel)
                    .clickable(onClick = onCreator).padding(16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Filled.Person, null, tint = AyzaPink)
                Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                    Text("Pembuat aplikasi", fontWeight = FontWeight.Bold)
                    Text("Kenalan sama yang bikin Ayza", color = AyzaMuted, fontSize = 12.sp)
                }
                Icon(Icons.Filled.ChevronRight, null, tint = AyzaMuted)
            }
        }
        item {
            Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(AyzaPanel)
                    .clickable(onClick = onVersion).padding(16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Filled.Info, null, tint = AyzaPink)
                Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                    Text("Versi aplikasi", fontWeight = FontWeight.Bold)
                    Text("Ayza 1.0, edisi galau dibungkus kaca", color = AyzaMuted, fontSize = 12.sp)
                }
            }
        }
    }
}

@Composable
private fun CreatorPage(onBack: () -> Unit, onPlayFavorite: () -> Unit) {
    LazyColumn(
        Modifier.fillMaxSize().padding(horizontal = 20.dp),
        contentPadding = PaddingValues(top = 20.dp, bottom = 30.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack) { Icon(Icons.Filled.ArrowBack, "Kembali") }
                Text("PEMBUAT APLIKASI", fontSize = 12.sp, color = AyzaMuted, fontWeight = FontWeight.Bold)
            }
            Column(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp))
                    .background(Brush.linearGradient(listOf(Color(0xFF27202D), Color(0xFF121218))))
                    .border(1.dp, Color(0x55FFFFFF), RoundedCornerShape(24.dp)).padding(20.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                AyzaArtwork(0, Modifier.size(112.dp), circular = true)
                Text("✦ PEMBUAT AYZA", color = Color(0xFFFFD166), fontSize = 11.sp, fontWeight = FontWeight.ExtraBold,
                    modifier = Modifier.padding(top = 14.dp))
                Text("Syaddad Gharazimi", fontSize = 24.sp, fontWeight = FontWeight.Black,
                    modifier = Modifier.padding(top = 6.dp))
                Text("Pembuat, perancang, sekaligus kurator lagu galau", color = AyzaMuted, fontSize = 12.sp)
                Text("@rataa_a123", color = AyzaPink, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 8.dp))
            }
        }
        item {
            Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(AyzaPanel).padding(15.dp)) {
                listOf(
                    "Nama" to "Syaddad Gharazimi",
                    "Nama panggilan" to "Syaddad",
                    "Instagram" to "@rataa_a123",
                    "Jabatan" to "CEO Ayza (sendirian)",
                    "Bagian" to "Semua bagian",
                    "Keahlian" to "Bikin aplikasi sambil galau",
                    "Playlist andalan" to "Galau Berat",
                    "Status" to "Masih memutar lagu yang sama"
                ).forEach { (label, value) ->
                    Row(Modifier.fillMaxWidth().padding(vertical = 7.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(label, color = AyzaMuted, fontSize = 12.sp)
                        Text(value, fontWeight = FontWeight.SemiBold, fontSize = 12.sp)
                    }
                }
            }
        }
        item {
            Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(AyzaPanel).padding(16.dp)) {
                Text("Ayza kubuat buat menemani hari-hari yang rasanya berat, terutama malam-malam yang isinya cuma kepikiran orang yang sama. Semua lagu, piringan yang muter, lirik yang menyala, sampai gelombang di pinggir piringan itu kupilih satu-satu biar galau pun tetap estetik.")
                Text("Kalau kamu lagi sedih, putar satu lagu. Kalau masih sedih, putar lagi. Itu memang fungsi aplikasi ini.", color = AyzaMuted,
                    modifier = Modifier.padding(top = 12.dp))
                Text("— Syaddad, pembuat Ayza", fontWeight = FontWeight.Bold,
                    modifier = Modifier.fillMaxWidth().padding(top = 12.dp), textAlign = androidx.compose.ui.text.style.TextAlign.End)
            }
        }
        item {
            Button(onClick = onPlayFavorite, modifier = Modifier.fillMaxWidth()) {
                Icon(Icons.Filled.PlayArrow, null); Spacer(Modifier.width(8.dp)); Text("Putar lagu favorit pembuat")
            }
        }
    }
}

@Composable
private fun ProfilePage(
    name: String,
    photoPath: String,
    coverIndex: Int,
    favoriteTracks: List<AyzaTrack>,
    historyTracks: List<AyzaTrack>,
    playlistNames: List<String>,
    catalogTracks: List<AyzaTrack>,
    savedLyrics: List<AyzaSavedLyric>,
    notes: List<Pair<AyzaTrack, String>>,
    edit: () -> Unit,
    pickPhoto: () -> Unit,
    pickCover: () -> Unit,
    dailyCover: () -> Unit,
    settings: () -> Unit,
    playTrack: (AyzaTrack) -> Unit,
    openPlaylist: (String) -> Unit
) {
    var creator by remember { mutableStateOf(false) }
    val photo = remember(photoPath) {
        if (photoPath.isNotBlank()) try { android.graphics.BitmapFactory.decodeFile(photoPath)?.asImageBitmap() } catch (_: Exception) { null } else null
    }
    LazyColumn(
        Modifier.fillMaxSize().padding(horizontal = 22.dp),
        contentPadding = PaddingValues(top = 22.dp, bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Text("Profil", fontSize = 32.sp, fontWeight = FontWeight.Black)
            Box(
                Modifier.size(104.dp).clip(CircleShape)
                    .background(Brush.linearGradient(listOf(AyzaPink, Color(0xFF6148A8)))),
                contentAlignment = Alignment.Center
            ) {
                if (photo != null) Image(photo, contentDescription = "Foto profil", modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                else AyzaArtwork(coverIndex, Modifier.fillMaxSize(), circular = true)
            }
            Text(name, fontSize = 24.sp, fontWeight = FontWeight.Bold)
            Text(
                "${favoriteTracks.size} lagu favorit • ${playlistNames.size} playlist • ${savedLyrics.size} baris lirik",
                color = AyzaMuted
            )
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                OutlinedButton(onClick = edit, modifier = Modifier.weight(1f)) { Icon(Icons.Filled.Edit, null); Spacer(Modifier.width(4.dp)); Text("Nama") }
                OutlinedButton(onClick = pickPhoto, modifier = Modifier.weight(1f)) { Icon(Icons.Filled.PhotoCamera, null); Spacer(Modifier.width(4.dp)); Text("Foto") }
                OutlinedButton(onClick = pickCover, modifier = Modifier.weight(1f)) { Icon(Icons.Filled.Album, null); Spacer(Modifier.width(4.dp)); Text("Sampul") }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Stat("Favorit", favoriteTracks.size.toString(), Modifier.weight(1f))
                Stat("Riwayat", historyTracks.size.toString(), Modifier.weight(1f))
                Stat("Playlist", playlistNames.size.toString(), Modifier.weight(1f))
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = dailyCover, modifier = Modifier.weight(1f)) { Text("Sampul harian") }
                Button(onClick = settings, modifier = Modifier.weight(1f)) { Icon(Icons.Filled.Settings, null); Spacer(Modifier.width(5.dp)); Text("Pengaturan") }
            }
        }
        item { Text("Lagu favorit", fontSize = 19.sp, fontWeight = FontWeight.Black) }
        if (favoriteTracks.isEmpty()) item { Text("Belum ada lagu favorit.", color = AyzaMuted) }
        else items(favoriteTracks.take(5), key = { "profile-fav-${it.index}" }) { track -> TrackRow(track) { playTrack(track) } }
        item { Text("Baru diputar", fontSize = 19.sp, fontWeight = FontWeight.Black, modifier = Modifier.padding(top = 5.dp)) }
        if (historyTracks.isEmpty()) item { Text("Riwayat masih kosong.", color = AyzaMuted) }
        else items(historyTracks.take(5), key = { "profile-history-${it.index}" }) { track -> TrackRow(track) { playTrack(track) } }
        item { Text("Playlist kamu", fontSize = 19.sp, fontWeight = FontWeight.Black, modifier = Modifier.padding(top = 5.dp)) }
        if (playlistNames.isEmpty()) item { Text("Belum ada playlist.", color = AyzaMuted) }
        else items(playlistNames, key = { "profile-playlist-$it" }) { playlist ->
            Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(AyzaPanel)
                    .clickable { openPlaylist(playlist) }.padding(14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Filled.QueueMusic, null, tint = AyzaPink)
                Text(playlist, modifier = Modifier.weight(1f).padding(start = 10.dp), fontWeight = FontWeight.SemiBold)
                Icon(Icons.Filled.ChevronRight, null, tint = AyzaMuted)
            }
        }
        item { Text("Baris lirik tersimpan", fontSize = 19.sp, fontWeight = FontWeight.Black, modifier = Modifier.padding(top = 5.dp)) }
        if (savedLyrics.isEmpty()) item { Text("Belum ada baris lirik yang disimpan.", color = AyzaMuted) }
        else items(savedLyrics.take(8), key = { "profile-lyric-${it.trackIndex}-${it.text}" }) { line ->
            Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(AyzaPanel)
                .clickable { catalogTracks.firstOrNull { it.index == line.trackIndex }?.let { playTrack(it) } }.padding(12.dp)) {
                Text("“${line.text}”", fontWeight = FontWeight.Medium)
                Text(catalogTracks.firstOrNull { it.index == line.trackIndex }?.title ?: "Lagu tersimpan lama",
                    color = AyzaMuted, fontSize = 12.sp, modifier = Modifier.padding(top = 5.dp))
            }
        }
        item { Text("Catatan lagu", fontSize = 19.sp, fontWeight = FontWeight.Black, modifier = Modifier.padding(top = 5.dp)) }
        if (notes.isEmpty()) item { Text("Belum ada catatan lagu.", color = AyzaMuted) }
        else items(notes.take(8), key = { "profile-note-${it.first.index}" }) { (track, note) ->
            Column(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(AyzaPanel)
                    .clickable { playTrack(track) }.padding(13.dp)
            ) {
                Text(note, fontWeight = FontWeight.Medium)
                Text(track.title, color = AyzaMuted, fontSize = 12.sp, modifier = Modifier.padding(top = 5.dp))
            }
        }
        item {
            OutlinedButton(onClick = { creator = true }, modifier = Modifier.fillMaxWidth()) {
                Icon(Icons.Filled.Info, null); Spacer(Modifier.width(8.dp)); Text("Tentang pembuat Ayza")
            }
        }
    }
    if (creator) {
        AlertDialog(onDismissRequest = { creator = false }, title = { Text("Pembuat Ayza") },
            text = { Text("Ayza dirancang dan dikembangkan oleh Syaddad Gharazimi. Semua bagian aplikasi, pengalaman pemutar, dan kurasi lagu dikembangkan untuk Ayza.") },
            confirmButton = { TextButton(onClick = { creator = false }) { Text("Tutup") } })
    }
}

@Composable
private fun NativePlayer(track: AyzaTrack?, playing: Boolean, position: Long, duration: Long, favorite: Boolean, onBack: () -> Unit, onToggle: () -> Unit, onNext: () -> Unit, onPrevious: () -> Unit, onSeek: (Long) -> Unit, onFavorite: () -> Unit, shuffle: Boolean, onShuffle: () -> Unit, repeat: Int, onRepeat: () -> Unit, speed: Float, onSpeed: () -> Unit, bass: Int, onBass: () -> Unit, note: String, onNote: (String) -> Unit, lyrics: String, detail: AyzaSongDetail?, savedLyrics: Set<AyzaSavedLyric>, onSaveLyric: (String) -> Unit, onQueue: () -> Unit, onSleepTimer: () -> Unit, onAmbient: () -> Unit, ambientName: String, onShare: () -> Unit) {
    var slider by remember(position) { mutableFloatStateOf(if (duration > 0) position.toFloat() / duration else 0f) }
    var fullLyrics by remember(track?.index) { mutableStateOf(false) }
    val lyricLines = remember(lyrics) {
        lyrics.lineSequence().mapNotNull { line ->
            val match = Regex("^\\[(\\d+):(\\d+(?:\\.\\d+)?)\\]\\s*(.*)$").find(line)
            match?.let { (it.groupValues[1].toLongOrNull() ?: 0L) * 60_000L +
                ((it.groupValues[2].toDoubleOrNull() ?: 0.0) * 1000).toLong() to it.groupValues[3] }
        }.toList()
    }
    val activeLyric = lyricLines.indexOfLast { position >= it.first }.coerceAtLeast(0)
    val vinylTransition = rememberInfiniteTransition(label = "vinyl-spin")
    val vinylRotation by vinylTransition.animateFloat(0f, 360f,
        infiniteRepeatable(tween(16_000, easing = LinearEasing)), label = "vinyl-rotation")
    val visualizerPhase by vinylTransition.animateFloat(0f, 6.28f,
        infiniteRepeatable(tween(1_100, easing = LinearEasing)), label = "visualizer-phase")
    Column(Modifier.fillMaxSize().padding(horizontal = 22.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Row(Modifier.fillMaxWidth().padding(top = 12.dp, bottom = 22.dp), horizontalArrangement = Arrangement.SpaceBetween) {
            IconButton(onClick = onBack) { Icon(Icons.Filled.KeyboardArrowDown, "Tutup") }
            Text("SEDANG DIPUTAR", color = AyzaMuted, fontSize = 11.sp, modifier = Modifier.align(Alignment.CenterVertically))
            IconButton(onClick = onFavorite) { Icon(if (favorite) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder, "Favorit", tint = if (favorite) AyzaPink else Color.White) }
        }
        if (track != null) {
            var swipeDistance by remember(track.index) { mutableFloatStateOf(0f) }
            Box(Modifier.size(260.dp).pointerInput(track.index) {
                detectHorizontalDragGestures(
                    onHorizontalDrag = { _, amount -> swipeDistance += amount },
                    onDragEnd = {
                        if (swipeDistance < -70f) onNext()
                        else if (swipeDistance > 70f) onPrevious()
                        swipeDistance = 0f
                    },
                    onDragCancel = { swipeDistance = 0f }
                )
            }.pointerInput(track.index) {
                detectTapGestures(onDoubleTap = { onFavorite() })
            }) {
                AyzaArtwork(track.index, Modifier.fillMaxSize().rotate(if (playing) vinylRotation else 0f), circular = true)
            }
        } else {
            Box(Modifier.size(260.dp).clip(CircleShape).background(Brush.linearGradient(listOf(Color(0xFF47314B), Color(0xFF16161D)))), contentAlignment = Alignment.Center) {
                Text("AYZA", fontSize = 38.sp, fontWeight = FontWeight.Black)
            }
        }
        Row(Modifier.fillMaxWidth().height(30.dp), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
            repeat(17) { index ->
                val height = if (playing) (5f + kotlin.math.abs(kotlin.math.sin((visualizerPhase + index * .58f).toDouble())).toFloat() * 22f).dp else 4.dp
                Box(Modifier.padding(horizontal = 2.dp).width(3.dp).height(height).clip(RoundedCornerShape(4.dp)).background(if (playing) AyzaPink else AyzaMuted))
            }
        }
        Text(track?.title ?: "Pilih lagu", fontSize = 23.sp, fontWeight = FontWeight.Black, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 22.dp))
        Text(track?.artist ?: "", color = AyzaMuted)
        if (detail != null) {
            var aboutExpanded by remember(track?.index) { mutableStateOf(false) }
            TextButton(onClick = { aboutExpanded = !aboutExpanded }, modifier = Modifier.fillMaxWidth()) {
                Text(if (aboutExpanded) "Tutup informasi lagu ▲" else "Tentang lagu ini  ·  ketuk untuk membaca ▼")
            }
            if (aboutExpanded) {
                Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(AyzaPanel).padding(15.dp)) {
                    Text(detail.description, lineHeight = 21.sp)
                    Spacer(Modifier.height(12.dp))
                    Text("Pencipta", color = AyzaMuted, fontSize = 12.sp)
                    Text(detail.creator, fontWeight = FontWeight.SemiBold)
                    Spacer(Modifier.height(8.dp))
                    Text("Album", color = AyzaMuted, fontSize = 12.sp)
                    Text(detail.album, fontWeight = FontWeight.SemiBold)
                }
            }
        }
        Slider(value = slider.coerceIn(0f, 1f), onValueChange = { slider = it }, onValueChangeFinished = { onSeek((slider * duration).toLong()) }, modifier = Modifier.padding(top = 18.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) { Text(timeText(position), color = AyzaMuted); Text(timeText(duration), color = AyzaMuted) }
        Row(Modifier.fillMaxWidth().padding(top = 14.dp), horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onPrevious) { Icon(Icons.Filled.SkipPrevious, "Sebelumnya", modifier = Modifier.size(34.dp)) }
            FilledIconButton(onClick = onToggle, modifier = Modifier.size(70.dp), shape = CircleShape) { Icon(if (playing) Icons.Filled.Pause else Icons.Filled.PlayArrow, "Putar/Jeda", modifier = Modifier.size(38.dp)) }
            IconButton(onClick = onNext) { Icon(Icons.Filled.SkipNext, "Berikutnya", modifier = Modifier.size(34.dp)) }
        }
        Row(Modifier.fillMaxWidth().padding(top = 12.dp), horizontalArrangement = Arrangement.SpaceEvenly) {
            TextButton(onClick = onShuffle) { Text(if (shuffle) "Acak aktif" else "Acak") }
            TextButton(onClick = onRepeat) { Text(listOf("Ulang mati", "Ulang semua", "Ulang satu")[repeat]) }
            TextButton(onClick = onSpeed) { Text(speed.toString() + "×") }
            TextButton(onClick = onBass) { Text(if (bass == 0) "Bass" else bass.toString() + " Hz") }
        }
        OutlinedTextField(note, onNote, Modifier.fillMaxWidth().padding(top = 10.dp), label = { Text("Catatan lagu") }, minLines = 2)
        Row(Modifier.fillMaxWidth().padding(top = 8.dp), horizontalArrangement = Arrangement.SpaceEvenly) {
            TextButton(onClick = onQueue) { Icon(Icons.Filled.QueueMusic, null); Spacer(Modifier.width(5.dp)); Text("Antrean") }
            TextButton(onClick = onSleepTimer) { Icon(Icons.Filled.Timer, null); Spacer(Modifier.width(5.dp)); Text("Timer tidur") }
            TextButton(onClick = onAmbient) { Icon(Icons.Filled.Waves, null); Spacer(Modifier.width(5.dp)); Text(if (ambientName.isBlank()) "Ambient" else ambientName) }
            TextButton(onClick = onShare) { Icon(Icons.Filled.Share, null); Spacer(Modifier.width(5.dp)); Text("Kartu") }
        }
        Row(Modifier.fillMaxWidth().padding(top = 10.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text("LIRIK", color = AyzaPink, fontSize = 11.sp, fontWeight = FontWeight.Bold)
            Row(verticalAlignment = Alignment.CenterVertically) {
                TextButton(onClick = {
                    val normalized = lyricLines.map { it.second.lowercase().replace(Regex("[^a-z0-9 ]"), "").trim() }
                    val counts = normalized.filter { it.length > 8 }.groupingBy { it }.eachCount()
                    val candidates = lyricLines.indices.filter { index ->
                        val key = normalized[index]
                        key.length > 8 && (counts[key] ?: 0) >= 2 && lyricLines[index].first >= 20_000L
                    }
                    val target = if (candidates.isEmpty()) {
                        if (duration > 0L) duration * 42L / 100L else return@TextButton
                    } else {
                        val first = lyricLines[candidates.first()].first
                        if (position < first - 3_000L) first
                        else candidates.firstOrNull { lyricLines[it].first > position + 8_000L }?.let { lyricLines[it].first } ?: first
                    }
                    onSeek(target)
                    if (!playing) onToggle()
                }) { Text("⏭ Reff") }
                TextButton(onClick = { fullLyrics = true }) { Text("Layar penuh") }
            }
        }
        val lyricListState = rememberLazyListState()
        LaunchedEffect(activeLyric, lyricLines.size) {
            if (lyricLines.isNotEmpty()) lyricListState.animateScrollToItem(activeLyric.coerceIn(0, lyricLines.lastIndex))
        }
        if (lyricLines.isNotEmpty()) {
            val startAt = lyricLines[activeLyric].first
            val nextAt = lyricLines.getOrNull(activeLyric + 1)?.first ?: (startAt + 4_000L)
            val lineProgress = ((position - startAt).toFloat() / (nextAt - startAt).coerceAtLeast(1L)).coerceIn(0f, 1f)
            LazyColumn(state = lyricListState, modifier = Modifier.fillMaxWidth().weight(1f, fill = false).padding(top = 8.dp), contentPadding = PaddingValues(vertical = 12.dp)) {
                items(lyricLines.size) { index ->
                    val line = lyricLines[index].second
                    val highlighted = index == activeLyric
                    val words = line.split(Regex("\\s+"))
                    val annotated = buildAnnotatedString {
                        words.forEachIndexed { wordIndex, word ->
                            val wordProgress = (wordIndex + 1).toFloat() / words.size.coerceAtLeast(1)
                            val color = if (highlighted && lineProgress >= wordProgress) Color.White else if (highlighted) AyzaPink else AyzaMuted
                            withStyle(SpanStyle(color = color, fontWeight = if (highlighted && lineProgress >= wordProgress) FontWeight.Bold else FontWeight.Medium)) {
                                append(word)
                            }
                            if (wordIndex < words.lastIndex) append(" ")
                        }
                    }
                    Text(annotated, fontSize = if (highlighted) 18.sp else 14.sp,
                        fontWeight = if (highlighted) FontWeight.Bold else FontWeight.Normal,
                        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).clickable { onSaveLyric(line) }.background(if (track != null && track?.let { currentTrack -> savedLyrics.any { it.trackIndex == currentTrack.index && it.text == line } } == true) AyzaPink.copy(alpha = .16f) else Color.Transparent).padding(vertical = 10.dp, horizontal = 8.dp))
                }
            }
            Text("Ketuk baris lirik untuk menyimpan atau menghapusnya dari koleksi.", color = AyzaMuted, fontSize = 11.sp, modifier = Modifier.padding(top = 8.dp))
        } else Text(if (lyrics.isBlank()) "Lirik belum tersedia untuk lagu ini." else lyrics,
            color = AyzaMuted, fontSize = 13.sp, modifier = Modifier.fillMaxWidth().padding(top = 12.dp))
    }

    if (fullLyrics) {
        Dialog(onDismissRequest = { fullLyrics = false }, properties = androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false)) {
            Surface(Modifier.fillMaxSize(), color = AyzaBg) {
                Column(Modifier.fillMaxSize().padding(20.dp)) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text("LIRIK", color = AyzaPink, fontWeight = FontWeight.Bold)
                            Text(track?.title ?: "Ayza", fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        IconButton(onClick = { fullLyrics = false }) { Icon(Icons.Filled.Close, "Tutup lirik") }
                    }
                    if (lyricLines.isEmpty()) {
                        LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(vertical = 18.dp)) {
                            item { Text(lyrics.ifBlank { "Lirik belum tersedia untuk lagu ini." }, lineHeight = 25.sp) }
                        }
                    } else {
                        LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(vertical = 18.dp)) {
                            items(lyricLines.size) { index ->
                                val line = lyricLines[index].second
                                Text(line, color = if (index == activeLyric) Color.White else AyzaMuted,
                                    fontSize = if (index == activeLyric) 20.sp else 16.sp,
                                    fontWeight = if (index == activeLyric) FontWeight.Bold else FontWeight.Medium,
                                    modifier = Modifier.fillMaxWidth().clickable { onSaveLyric(line) }.background(if (track?.let { currentTrack -> savedLyrics.any { it.trackIndex == currentTrack.index && it.text == line } } == true) AyzaPink.copy(alpha = .16f) else Color.Transparent).padding(vertical = 13.dp, horizontal = 8.dp))
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MiniPlayer(track: AyzaTrack?, playing: Boolean, discMode: Boolean, toggleDiscMode: () -> Unit, open: () -> Unit, toggle: () -> Unit) {
    val transition = rememberInfiniteTransition(label = "mini-vinyl")
    val rotation by transition.animateFloat(0f, 360f, infiniteRepeatable(tween(14_000, easing = LinearEasing)), label = "mini-rotation")
    val pulse by transition.animateFloat(0.88f, 1.12f, infiniteRepeatable(tween(900), repeatMode = androidx.compose.animation.core.RepeatMode.Reverse), label = "mini-pulse")
    Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp).clip(RoundedCornerShape(22.dp))
        .background(Brush.linearGradient(listOf(Color(0x1FFFFFFF), Color(0x08FFFFFF))))
        .border(1.dp, Color(0x66FFFFFF), RoundedCornerShape(22.dp))
        .pointerInput(discMode) { detectTapGestures(onTap = { toggleDiscMode() }, onDoubleTap = { open() }) }
        .padding(9.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(if (discMode) 56.dp else 46.dp), contentAlignment = Alignment.Center) {
            if (track != null) AyzaArtwork(track.index, Modifier.fillMaxSize().rotate(if (playing) rotation else 0f).border(1.dp, Color(0x99FFFFFF), CircleShape), circular = true)
            else Box(Modifier.fillMaxSize().clip(CircleShape).background(Color(0xFF433047)), contentAlignment = Alignment.Center) { Text("♪", fontSize = 22.sp) }
            if (discMode && playing) Box(Modifier.size(70.dp).scale(pulse).border(1.dp, Color(0x44FFFFFF), CircleShape))
        }
        if (!discMode) Column(Modifier.weight(1f).padding(horizontal = 10.dp)) {
            Text(track?.title ?: "Ayza", fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(track?.artist ?: "", color = AyzaMuted, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        } else {
            Spacer(Modifier.weight(1f))
            Row(horizontalArrangement = Arrangement.spacedBy(3.dp), verticalAlignment = Alignment.CenterVertically) {
                repeat(11) { index ->
                    val height = if (playing) (5 + ((index * 7 + (rotation / 18).toInt()) % 13)).dp else 4.dp
                    Box(Modifier.width(3.dp).height(height).clip(RoundedCornerShape(4.dp)).background(Color.White.copy(alpha = .78f)))
                }
            }
            Spacer(Modifier.weight(1f))
        }
        IconButton(onClick = toggle, modifier = Modifier.size(44.dp).clip(CircleShape).background(Color(0x14FFFFFF)).border(1.dp, Color(0x55FFFFFF), CircleShape)) {
            Icon(if (playing) Icons.Filled.Pause else Icons.Filled.PlayArrow, "Putar/Jeda", tint = Color.White)
        }
    }
}
@Composable
internal fun TrackRow(track: AyzaTrack, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(15.dp)).clickable(onClick = onClick).padding(vertical = 8.dp, horizontal = 3.dp), verticalAlignment = Alignment.CenterVertically) {
        AyzaArtwork(track.index, Modifier.size(47.dp))
        Column(Modifier.weight(1f).padding(start = 12.dp)) {
            Text(track.title, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(track.artist, color = AyzaMuted, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Icon(Icons.Filled.PlayArrow, null, tint = AyzaMuted)
    }
}

@Composable
private fun Stat(label: String, value: String, modifier: Modifier = Modifier) {
    Column(modifier.clip(RoundedCornerShape(17.dp)).background(AyzaPanel).padding(13.dp)) {
        Text(value, fontSize = 21.sp, fontWeight = FontWeight.Black)
        Text(label, color = AyzaMuted, fontSize = 12.sp)
    }
}

private fun timeText(ms: Long): String {
    val seconds = (ms.coerceAtLeast(0) / 1000)
    return (seconds / 60).toString() + ":" + (seconds % 60).toString().padStart(2, '0')
}
