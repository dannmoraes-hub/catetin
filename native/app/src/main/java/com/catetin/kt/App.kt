package com.catetin.kt

import android.app.Activity
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.time.LocalDate

/** Keadaan layar yang dipakai bersama semua halaman. */
class Screen(
    val store: Store,
    val today: String,
    val month: String,
    val openTx: (Tx?) -> Unit,
    val toast: (message: String, undo: (() -> Unit)?) -> Unit,
    val setMonth: (String) -> Unit,
    val goTo: (Int) -> Unit,
    val celebrate: (name: String, amount: Long) -> Unit,
) {
    val data get() = store.data
    fun update(next: AppData) = store.update(next)
}

private val TABS = listOf(
    "Beranda" to Icons.Default.Home, "Transaksi" to Icons.AutoMirrored.Filled.List, "Wishlist" to Icons.Default.Favorite,
    "Anggaran" to Icons.Default.PieChart, "Data" to Icons.Default.Storage,
)

@Composable
fun App(store: Store, catatRequest: Boolean, catatHandled: () -> Unit) {
    CatetinTheme(store.dark) {
        val context = LocalContext.current
        var today by remember { mutableStateOf(todayString()) }
        var month by rememberSaveable { mutableStateOf(todayString().substring(0, 7)) }
        var tab by rememberSaveable { mutableIntStateOf(0) }
        var sheet by remember { mutableStateOf(false) }
        var editing by remember { mutableStateOf<Tx?>(null) }
        // di tingkat aplikasi: kartu barang yang dibeli bisa keluar dari layar
        var party by remember { mutableStateOf<Pair<String, Long>?>(null) }
        var askExit by remember { mutableStateOf(false) }
        var intro by rememberSaveable { mutableStateOf(true) }
        val snackbar = remember { SnackbarHostState() }
        val scope = rememberCoroutineScope()

        // ganti hari saat aplikasi dibuka lagi
        val owner = LocalLifecycleOwner.current
        DisposableEffect(owner) {
            val watch = LifecycleEventObserver { _, event ->
                if (event == Lifecycle.Event.ON_RESUME) {
                    val now = todayString()
                    if (month == today.substring(0, 7)) month = now.substring(0, 7)
                    today = now
                }
            }
            owner.lifecycle.addObserver(watch)
            onDispose { owner.lifecycle.removeObserver(watch) }
        }

        val screen = Screen(
            store, today, month,
            openTx = { editing = it; sheet = true },
            toast = { message, undo ->
                scope.launch {
                    snackbar.currentSnackbarData?.dismiss()
                    val result = snackbar.showSnackbar(message, if (undo != null) "Batalkan" else null, duration = SnackbarDuration.Short)
                    if (result == SnackbarResult.ActionPerformed) undo?.invoke()
                }
            },
            setMonth = { month = it },
            goTo = { tab = it },
            celebrate = { name, amount -> party = name to amount },
        )

        LaunchedEffect(catatRequest) {
            if (catatRequest) { month = today.substring(0, 7); screen.openTx(null); catatHandled() }
        }
        BackHandler { if (tab != 0) tab = 0 else askExit = true }

        val dark = store.dark ?: androidx.compose.foundation.isSystemInDarkTheme()
        Scaffold(
            topBar = {
                Row(
                    Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.background).statusBarsPadding().padding(12.dp, 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(Modifier.size(40.dp).clip(RoundedCornerShape(13.dp)).background(Forest), contentAlignment = Alignment.Center) { Logo(26) }
                    Text("Catetin", Modifier.padding(start = 10.dp).weight(1f), fontSize = 19.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                    IconButton({ if (month > "2000-01") month = shift(month, -1) }) { Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, "Bulan sebelumnya") }
                    Text(monthShort(month) + " " + month.substring(0, 4), fontWeight = FontWeight.Bold, fontSize = 14.sp)
                    IconButton({ if (month < "2100-12") month = shift(month, 1) }) { Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, "Bulan berikutnya") }
                    IconButton({ store.setTheme(!dark) }) { Icon(if (dark) Icons.Default.LightMode else Icons.Default.DarkMode, "Ganti tema") }
                }
            },
            bottomBar = {
                NavigationBar {
                    TABS.forEachIndexed { i, (label, icon) ->
                        NavigationBarItem(tab == i, { tab = i }, { Icon(icon, null) }, label = { Text(label, fontSize = 11.sp, maxLines = 1) })
                    }
                }
            },
            floatingActionButton = {
                FloatingActionButton({ screen.openTx(null) }, containerColor = Lime, contentColor = Forest) { Icon(Icons.Default.Add, "Catat") }
            },
            snackbarHost = { SnackbarHost(snackbar) },
        ) { padding ->
            val list = rememberLazyListState()
            LaunchedEffect(tab) { list.scrollToItem(0) }
            // setiap halaman mengisi satu daftar yang sama, footer selalu di ujungnya
            val page: LazyListScope.() -> Unit = when (tab) {
                0 -> homePage(screen)
                1 -> transactionsPage(screen)
                2 -> wishlistPage(screen)
                3 -> budgetsPage(screen)
                else -> dataPage(screen)
            }
            LazyColumn(
                Modifier.fillMaxSize().padding(padding), state = list,
                contentPadding = PaddingValues(16.dp, 8.dp, 16.dp, 88.dp), verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                page()
                item(key = "footer") {
                    Text(copyright(LocalDate.parse(today).year), Modifier.fillMaxWidth().padding(top = 10.dp), color = extra.muted, fontSize = 13.sp, textAlign = TextAlign.Center)
                }
            }
        }

        if (sheet) TxSheet(screen, editing) { sheet = false }
        party?.let { (name, amount) -> Party(name, amount) { party = null } }
        if (askExit) Confirm("Keluar aplikasi?", "Catatan Anda sudah tersimpan.", "Keluar", false, { askExit = false }) { (context as Activity).finish() }

        if (intro) {
            var leaving by remember { mutableStateOf(false) }
            val alpha by animateFloatAsState(if (leaving) 0f else 1f, tween(300), label = "intro")
            LaunchedEffect(Unit) { delay(900); leaving = true; delay(300); intro = false }
            Column(
                Modifier.fillMaxSize().alpha(alpha).background(Forest),
                horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center,
            ) {
                Logo(112)
                Text("Catetin", Modifier.padding(top = 18.dp), color = androidx.compose.ui.graphics.Color.White, fontSize = 22.sp, fontWeight = FontWeight.Bold)
            }
        }
    }
}
