package com.perfecta.badiya.android.ui.packs

import android.content.Context
import android.os.StatFs
import android.text.format.Formatter
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.background
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.perfecta.badiya.android.R
import com.perfecta.badiya.sdk.LocationHub
import com.perfecta.badiya.android.ui.components.BigButton
import com.perfecta.badiya.android.ui.components.ButtonKind
import com.perfecta.badiya.android.ui.components.Card
import com.perfecta.badiya.android.ui.components.Hairline
import com.perfecta.badiya.android.ui.components.Icon24
import com.perfecta.badiya.android.ui.components.ProgressLine
import com.perfecta.badiya.android.ui.components.ScreenHeader
import com.perfecta.badiya.android.ui.components.SectionLabel
import com.perfecta.badiya.android.ui.lang
import com.perfecta.badiya.android.ui.theme.Badiya
import com.perfecta.badiya.android.ui.theme.Type
import com.perfecta.badiya.data.PackInstaller
import com.perfecta.badiya.data.SqlPackRepository
import com.perfecta.badiya.domain.navigation.Language
import com.perfecta.badiya.domain.packs.InstalledPack
import com.perfecta.badiya.domain.packs.PackKind
import com.perfecta.badiya.domain.packs.PackPlanner
import com.perfecta.badiya.domain.packs.PackStatus
import com.perfecta.badiya.domain.packs.RegionInfo
import com.perfecta.badiya.domain.settings.FeatureFlags
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import org.koin.compose.viewmodel.koinViewModel

class PacksViewModel(
    private val packs: SqlPackRepository,
    private val installer: PackInstaller,
    private val flags: FeatureFlags,
    val hub: LocationHub,
) : ViewModel() {
    val catalog = packs.observeCatalog().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)
    val installed = packs.observeInstalled().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    val refreshing = MutableStateFlow(false)
    val error = MutableStateFlow<String?>(null)
    val notice = MutableStateFlow<Int?>(null)

    fun refresh() = viewModelScope.launch {
        refreshing.value = true
        packs.refreshCatalog().onFailure { error.value = it.message }.onSuccess { error.value = null }
        refreshing.value = false
    }

    fun download(context: Context, region: RegionInfo) = viewModelScope.launch {
        val free = StatFs(context.filesDir.path).availableBytes
        val version = catalog.value?.version ?: return@launch
        val plan = installer.download(region, version, free, flags.proEnabled)
        if (!plan.fits) notice.value = R.string.not_enough_space
    }

    fun cancel(packId: String) = viewModelScope.launch { installer.cancel(packId) }
    fun remove(region: RegionInfo) = viewModelScope.launch { region.packs.forEach { installer.remove(it.id) } }

    /** Removes packs of a region the catalog no longer lists (for example an old test region). */
    fun removeInstalledRegion(regionId: String) = viewModelScope.launch {
        installed.value.filter { it.info.regionId == regionId }.forEach { installer.remove(it.info.id) }
    }

    val proEnabled get() = flags.proEnabled
}

/** Offline map packs by region (PCK-01..06) and the attributions they carry (APP-07). */
@Composable
fun PacksScreen(onBack: () -> Unit, onOpenMap: () -> Unit = {}, vm: PacksViewModel = koinViewModel()) {
    val catalog by vm.catalog.collectAsStateWithLifecycle()
    val installed by vm.installed.collectAsStateWithLifecycle()
    val refreshing by vm.refreshing.collectAsStateWithLifecycle()
    val error by vm.error.collectAsStateWithLifecycle()
    val notice by vm.notice.collectAsStateWithLifecycle()
    val here by vm.hub.lastFix.collectAsStateWithLifecycle()
    val context = LocalContext.current
    LaunchedEffect(Unit) { vm.refresh() }
    val byId = installed.associateBy { it.info.id }

    // Regions downloading while this screen is open; when one finishes, say so (PCK-05).
    val regions = catalog?.regions.orEmpty()
    val completeIds = regions.filter { regionState(it, byId, vm.proEnabled).complete }.map { it.id }.toSet()
    val downloadingIds = regions.filter { regionState(it, byId, vm.proEnabled).downloading }.map { it.id }.toSet()
    var watching by remember { mutableStateOf(emptySet<String>()) }
    var justReady by remember { mutableStateOf<RegionInfo?>(null) }
    LaunchedEffect(completeIds, downloadingIds) {
        regions.firstOrNull { it.id in watching && it.id in completeIds }?.let { justReady = it }
        watching = (watching - completeIds) + downloadingIds
    }

    Column(Modifier.fillMaxSize().statusBarsPadding()) {
        ScreenHeader(stringResource(R.string.map_packs), onBack)
        LazyColumn(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            item {
                Text(stringResource(R.string.packs_intro), style = Type.body.copy(color = Badiya.AshLight), modifier = Modifier.padding(horizontal = 20.dp))
            }
            justReady?.let { r ->
                item {
                    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp).clip(RoundedCornerShape(14.dp))
                        .background(Badiya.Turquoise.copy(alpha = .14f)).padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(stringResource(R.string.region_ready_title, if (lang() == Language.AR) r.nameAr else r.nameEn),
                            style = Type.name.copy(color = Badiya.TurquoiseLight))
                        Text(stringResource(R.string.region_ready_body), style = Type.body.copy(color = Badiya.AshLight))
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            BigButton(stringResource(R.string.open_map), onOpenMap, Modifier.weight(1f), icon = Icon24.Map, height = 44.dp)
                            BigButton(stringResource(R.string.close), { justReady = null }, kind = ButtonKind.OUTLINE, height = 44.dp)
                        }
                    }
                }
            }
            notice?.let { item { Text(stringResource(it), style = Type.body.copy(color = Badiya.SaduLight), modifier = Modifier.padding(horizontal = 20.dp)) } }
            val c = catalog
            if (c == null) item {
                Card(Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(stringResource(if (refreshing) R.string.loading_catalog else R.string.catalog_unavailable), style = Type.name)
                        if (!refreshing) {
                            Text(stringResource(R.string.catalog_unavailable_body), style = Type.body.copy(color = Badiya.AshLight))
                            BigButton(stringResource(R.string.try_again), { vm.refresh() }, kind = ButtonKind.OUTLINE)
                        }
                    }
                }
            } else {
                val nearest = PackPlanner.nearestRegion(c.regions, here?.point)
                items(c.regions.sortedByDescending { it == nearest }, key = { it.id }) { r ->
                    RegionCard(r, r == nearest && here != null, byId, vm.proEnabled, { vm.download(context, r) }, { vm.remove(r) }, vm::cancel, onOpenMap)
                }
                val listed = c.regions.map { it.id }.toSet()
                val orphans = installed.map { it.info.regionId }.distinct().filter { it !in listed }
                items(orphans, key = { "old-$it" }) { id ->
                    Card(Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(id, style = Type.name)
                                Text(stringResource(R.string.region_no_longer_listed), style = Type.label)
                            }
                            BigButton(stringResource(R.string.delete), { vm.removeInstalledRegion(id) }, kind = ButtonKind.DANGER, height = 44.dp)
                        }
                    }
                }
                item {
                    Column(Modifier.padding(horizontal = 20.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        SectionLabel(stringResource(R.string.attributions))
                        c.regions.flatMap { it.packs }.distinctBy { it.attribution }.forEach { p ->
                            Text("${p.attribution} (${p.license})", style = Type.caption)
                        }
                        Text(stringResource(R.string.catalog_version, c.version), style = Type.caption)
                    }
                }
            }
        }
    }
}

private data class RegionState(val complete: Boolean, val downloading: Boolean, val failed: Boolean, val anyReady: Boolean,
                               val doneBytes: Long, val totalBytes: Long, val wanted: List<com.perfecta.badiya.domain.packs.PackInfo>)

private fun regionState(r: RegionInfo, byId: Map<String, InstalledPack>, proEnabled: Boolean): RegionState {
    val wanted = r.packs.filter { it.kind != PackKind.UNKNOWN && (!it.pro || proEnabled) }
    val states = wanted.map { byId[it.id] }
    val done = states.sumOf { s -> when (s?.status) { PackStatus.READY -> s.info.bytes; PackStatus.DOWNLOADING -> s.downloadedBytes; else -> 0 } }
    return RegionState(
        complete = wanted.isNotEmpty() && states.all { it?.status == PackStatus.READY },
        downloading = states.any { it?.status == PackStatus.DOWNLOADING },
        failed = states.any { it?.status == PackStatus.FAILED },
        anyReady = states.any { it?.status == PackStatus.READY },
        doneBytes = done, totalBytes = wanted.sumOf { it.bytes }, wanted = wanted,
    )
}

@Composable
private fun RegionCard(
    r: RegionInfo, isNearest: Boolean, byId: Map<String, InstalledPack>, proEnabled: Boolean,
    onDownload: () -> Unit, onRemove: () -> Unit, onCancel: (String) -> Unit, onOpenMap: () -> Unit,
) {
    val context = LocalContext.current
    val st = regionState(r, byId, proEnabled)
    // The catalog lists a different file (SHA-256) than the one on the device: an update.
    val updateAvailable = st.complete && st.wanted.any { byId[it.id]?.info?.sha256 != it.sha256 }
    Card(Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(if (lang() == Language.AR) r.nameAr else r.nameEn, style = Type.name)
                    Text(Formatter.formatShortFileSize(context, st.totalBytes), style = Type.label)
                    if (isNearest) Text(stringResource(R.string.you_are_here), style = Type.label.copy(color = Badiya.Sand))
                }
                if (st.complete) Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Icon(Icon24.Check, null, tint = Badiya.Turquoise, modifier = Modifier.size(18.dp))
                    Text(stringResource(R.string.ready_offline), style = Type.label.copy(color = Badiya.Turquoise))
                }
            }
            if (st.downloading) {
                ProgressLine((st.doneBytes.toDouble() / st.totalBytes.coerceAtLeast(1)).toFloat(), color = Badiya.Turquoise)
                Text(stringResource(R.string.downloading_progress, Formatter.formatShortFileSize(context, st.doneBytes),
                    Formatter.formatShortFileSize(context, st.totalBytes)), style = Type.caption)
            }
            if (st.failed && !st.downloading) Text(stringResource(R.string.download_failed), style = Type.caption.copy(color = Badiya.SaduLight))
            Hairline()
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                when {
                    st.downloading -> BigButton(stringResource(R.string.pause), {
                        st.wanted.forEach { p -> if (byId[p.id]?.status == PackStatus.DOWNLOADING) onCancel(p.id) }
                    }, Modifier.weight(1f), kind = ButtonKind.OUTLINE, height = 44.dp)
                    !st.complete -> BigButton(stringResource(if (st.anyReady) R.string.complete_download else R.string.download), onDownload,
                        Modifier.weight(1f), icon = Icon24.Download, height = 44.dp)
                    else -> BigButton(stringResource(R.string.open_map), onOpenMap, Modifier.weight(1f), icon = Icon24.Map, height = 44.dp)
                }
                if (updateAvailable && !st.downloading) BigButton(stringResource(R.string.update), onDownload, kind = ButtonKind.OUTLINE, height = 44.dp)
                if (st.anyReady && !st.downloading) BigButton(stringResource(R.string.delete), onRemove, kind = ButtonKind.DANGER, height = 44.dp)
            }
        }
    }
}
