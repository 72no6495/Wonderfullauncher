package com.wonderful.launcher.ui

import android.app.Application
import android.content.Intent
import android.graphics.Rect
import android.net.Uri
import android.os.Bundle
import android.provider.MediaStore
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.wonderful.launcher.data.AppInfo
import com.wonderful.launcher.data.AppOrder
import com.wonderful.launcher.data.IconOverride
import com.wonderful.launcher.data.IconSettings
import com.wonderful.launcher.ui.theme.paletteOf
import androidx.compose.ui.graphics.toArgb
import com.wonderful.launcher.data.CylinderItem
import com.wonderful.launcher.data.MAX_CYLINDER_ITEMS
import com.wonderful.launcher.data.AppRepository
import com.wonderful.launcher.data.RecentTab
import com.wonderful.launcher.data.Folder
import com.wonderful.launcher.data.LauncherData
import com.wonderful.launcher.data.LauncherSettings
import com.wonderful.launcher.data.LauncherStore
import com.wonderful.launcher.data.RecentEntry
import com.wonderful.launcher.data.RecentSource
import com.wonderful.launcher.data.SortOrder
import com.wonderful.launcher.data.SystemActions
import com.wonderful.launcher.data.GestureAction
import com.wonderful.launcher.data.Migration
import com.wonderful.launcher.data.WIDGET_COLUMNS
import com.wonderful.launcher.data.WidgetItem
import com.wonderful.launcher.data.WidgetKind
import com.wonderful.launcher.data.WidgetManager
import com.wonderful.launcher.data.findFreeSpot
import com.wonderful.launcher.data.FurnitureItem
import com.wonderful.launcher.data.FurnitureKind
import com.wonderful.launcher.data.MAX_FURNITURE
import com.wonderful.launcher.data.MAX_PETS
import com.wonderful.launcher.data.PetEntry
import com.wonderful.launcher.data.PetTheme
import com.wonderful.launcher.ui.pets.PetPhotos
import com.wonderful.launcher.data.WidgetTarget
import com.wonderful.launcher.data.allWidgets
import com.wonderful.launcher.data.mapAllWidgets
import com.wonderful.launcher.system.BadgeListenerService
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.UUID
import kotlin.random.Random

enum class Panel { NONE, SEARCH, SETTINGS, RECENT, FOLDERS, WIDGETS }

/** 最近の画面の 1 行。count は「今日よく使う」の起動回数 */
data class RecentItem(val app: AppInfo, val time: Long, val count: Int = 0)

class LauncherViewModel(app: Application) : AndroidViewModel(app) {

    private val ctx get() = getApplication<Application>()
    val store = LauncherStore.get(app)
    val repo = AppRepository(app, viewModelScope)
    val widgets = WidgetManager(app)

    /** パッケージ名 → 通知件数（通知へのアクセスが許可されている時だけ入る） */
    val badges: StateFlow<Map<String, Int>> = BadgeListenerService.counts

    val data: StateFlow<LauncherData> = store.data
    val apps: StateFlow<List<AppInfo>> = repo.apps
    val icons = repo.icons

    // ── 画面状態 ──
    private val _panel = MutableStateFlow(Panel.NONE)
    val panel = _panel.asStateFlow()

    /** パネルが飛び出す起点（押したボタンの位置） */
    var panelOrigin: TransformOrigin = TransformOrigin.Center
        private set

    private val _menuApp = MutableStateFlow<AppInfo?>(null)
    val menuApp = _menuApp.asStateFlow()

    private val _recent = MutableStateFlow<List<RecentItem>>(emptyList())
    val recent = _recent.asStateFlow()

    /** 今日起動した回数の多い順 */
    private val _todayTop = MutableStateFlow<List<RecentItem>>(emptyList())
    val todayTop = _todayTop.asStateFlow()

    // ── コントローラー ──
    /** 十字キー・A ボタンからの球体の操作 */
    val sphereCommands = MutableSharedFlow<com.wonderful.launcher.ui.sphere.SphereCommand>(extraBufferCapacity = 16)
    /** 左スティックの傾き */
    val stick = MutableStateFlow(0f to 0f)
    /** パネル以外の小さな画面（見た目の変更など）が開いているか。開いている間はコントローラーで球体を動かさない */
    @Volatile var overlayOpen = false

    /** 飼育モードのドローン：スティック（-1〜1）とボタン */
    val petStick = MutableStateFlow(0f to 0f)
    val petButtons = MutableSharedFlow<com.wonderful.launcher.ui.pets.DroneButton>(extraBufferCapacity = 8)
    /** 飼育モードでシートなどを開いている（コントローラーのボタンは Android の標準の動きに任せる） */
    @Volatile var petUiBusy = false

    /** HOME ボタンが押された回数。スフィアのリセットに使う */
    private val _homePresses = MutableSharedFlow<Unit>(extraBufferCapacity = 1)
    val homePresses: SharedFlow<Unit> = _homePresses.asSharedFlow()

    /** スフィアのアプリ全部（並び順反映済み・表示数で切る前）。フォルダ画面の「スフィア」に出す */
    val sphereOrdered: StateFlow<List<AppInfo>> = combine(apps, data) { all, d -> orderedSphere(all, d) }
        .distinctUntilChanged().stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    /** スフィアに並ぶアプリ（並び順反映済み） */
    val sphereApps: StateFlow<List<AppInfo>> = combine(sphereOrdered, data) { list, d ->
        list.take(d.settings.sphereMaxApps.coerceAtLeast(1))
    }.distinctUntilChanged().stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    private fun orderedSphere(all: List<AppInfo>, d: LauncherData): List<AppInfo> {
        val byKey = all.associateBy { it.key }
        val list = d.sphereApps.mapNotNull { byKey[it] }.filter { it.key !in d.hiddenApps }
        return sortApps(list, d)
    }

    val dockApps: StateFlow<List<AppInfo>> = combine(apps, data) { all, d ->
        val byKey = all.associateBy { it.key }
        d.dockApps.mapNotNull { byKey[it] }
    }.distinctUntilChanged().stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    init {
        // ピン留めショートカット（Web サイトなど）も一覧に入れる
        data.map { it.pinnedShortcuts }.distinctUntilChanged()
            .onEach { repo.setShortcuts(it) }
            .launchIn(viewModelScope)
        // アイコンの形・パック・色・アプリごとの変更が変わったら描き直す
        data.map {
            val s = it.settings
            IconSettings(
                shape = s.iconShape, pack = s.iconPack, packFallback = s.iconPackFallback, style = s.iconStyle,
                tint = paletteOf(s.palette).cyan.toArgb(), overrides = it.iconOverrides,
            )
        }.distinctUntilChanged()
            .onEach { repo.configure(it) }
            .launchIn(viewModelScope)

        // 初回起動時はスフィアとドックに初期アプリを入れる
        // 保存データに無いウィジェット ID を解放
        widgets.releaseOrphans(data.value.allWidgets().mapTo(HashSet()) { it.appWidgetId })

        apps.onEach { list ->
            if (list.isNotEmpty() && !data.value.sphereInitialized) initDefaults(list)
        }.launchIn(viewModelScope)
    }

    private fun sortApps(list: List<AppInfo>, d: LauncherData): List<AppInfo> = when (d.settings.sortOrder) {
        SortOrder.NAME -> list.sortedBy { it.label.lowercase() }
        SortOrder.RECENT_INSTALL -> list.sortedByDescending { it.installTime }
        SortOrder.MOST_LAUNCHED -> list.sortedByDescending { d.launchCounts[it.key] ?: 0 }
        SortOrder.SHUFFLE -> list.sortedBy { it.key }.shuffled(Random(d.settings.shuffleSeed))
        SortOrder.CUSTOM -> list
    }

    private var initializing = false

    private fun initDefaults(list: List<AppInfo>) {
        if (initializing) return
        initializing = true
        viewModelScope.launch {
            val dock = withContext(Dispatchers.Default) {
                defaultHandlerPkgs(dockOnly = true).mapNotNull { p ->
                    list.firstOrNull { it.packageName == p && !it.isWorkProfile }?.key
                }
            }
            val sphere = withContext(Dispatchers.Default) { recommendedSphere(list) }
            store.update {
                if (it.sphereInitialized) it
                else it.copy(
                    sphereApps = sphere,
                    sphereInitialized = true,
                    dockApps = if (it.dockApps.isEmpty()) dock else it.dockApps,
                )
            }
            initializing = false
        }
    }

    /** 電話・メッセージ・ブラウザ・カメラなど、端末の「いつものアプリ」のパッケージ名 */
    private fun defaultHandlerPkgs(dockOnly: Boolean): List<String> {
        val pm = ctx.packageManager
        fun pkgFor(intent: Intent): String? = runCatching {
            pm.resolveActivity(intent, 0)?.activityInfo?.packageName?.takeIf { it != "android" }
        }.getOrNull()
        val dock = listOf(
            Intent(Intent.ACTION_DIAL),
            Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:")),
            Intent(Intent.ACTION_VIEW, Uri.parse("https://example.com")),
            Intent(MediaStore.ACTION_IMAGE_CAPTURE),
        )
        val more = if (dockOnly) emptyList() else listOf(
            Intent(android.provider.Settings.ACTION_SETTINGS),
            Intent(Intent.ACTION_VIEW).setType("image/*"),
            Intent(Intent.ACTION_SENDTO, Uri.parse("mailto:")),
            Intent(Intent.ACTION_VIEW, Uri.parse("geo:0,0")),
            Intent(android.provider.AlarmClock.ACTION_SHOW_ALARMS),
            Intent(Intent.ACTION_VIEW, Uri.parse("content://com.android.calendar/time")),
            Intent(Intent.ACTION_VIEW, Uri.parse("content://contacts/people")),
            Intent(Intent.ACTION_VIEW, Uri.parse("market://details?id=com.android.chrome")),
            Intent(Intent.ACTION_VIEW).setType("audio/*"),
        )
        return (dock + more).mapNotNull(::pkgFor).filter { it != ctx.packageName }.distinct()
    }

    /**
     * 最初に球体へ入れるアプリ。全部入れると多すぎるので、
     * 「いつものアプリ」＋自分で入れたアプリ（新しい順）から最大 [RECOMMENDED_SPHERE] 個に絞る。
     */
    private fun recommendedSphere(list: List<AppInfo>): List<String> {
        val pm = ctx.packageManager
        val main = list.filter { !it.isWorkProfile && it.packageName != ctx.packageName }
        val picked = LinkedHashSet<String>()
        defaultHandlerPkgs(dockOnly = false).forEach { p ->
            main.firstOrNull { it.packageName == p }?.let { picked += it.key }
        }
        fun userInstalled(a: AppInfo): Boolean = runCatching {
            val f = pm.getApplicationInfo(a.packageName, 0).flags
            f and android.content.pm.ApplicationInfo.FLAG_SYSTEM == 0 ||
                f and android.content.pm.ApplicationInfo.FLAG_UPDATED_SYSTEM_APP != 0
        }.getOrDefault(false)
        val (mine, system) = main.filter { it.key !in picked }.partition(::userInstalled)
        mine.sortedByDescending { it.installTime }.forEach { if (picked.size < RECOMMENDED_SPHERE) picked += it.key }
        system.forEach { if (picked.size < RECOMMENDED_SPHERE) picked += it.key }
        return picked.take(RECOMMENDED_SPHERE)
    }

    /** 設定画面の「おすすめだけにする」 */
    fun resetSphereToRecommended() {
        viewModelScope.launch {
            val list = apps.value
            val keys = withContext(Dispatchers.Default) { recommendedSphere(list) }
            store.update { d -> d.copy(sphereApps = keys.filter { it !in d.hiddenApps }) }
        }
    }

    // ── 飼育モード ──

    /** 飼う / やめる。いっぱい（[MAX_PETS] 体）なら false */
    fun togglePet(key: String): Boolean {
        var ok = true
        store.update { d ->
            when {
                d.pets.any { it.key == key } -> d.copy(pets = d.pets.filterNot { it.key == key })
                d.pets.size >= MAX_PETS -> { ok = false; d }
                else -> d.copy(pets = d.pets + PetEntry(key, lastSeen = System.currentTimeMillis()))
            }
        }
        return ok
    }

    /** 1 体ずつの着せ替え */
    fun setPetLook(key: String, f: (PetEntry) -> PetEntry) = store.update { d ->
        d.copy(pets = d.pets.map { if (it.key == key) f(it) else it })
    }

    /** おまかせ：球体のアプリから選ぶ */
    fun autoPickPets(count: Int = 6) {
        store.update { d ->
            val now = System.currentTimeMillis()
            val pool = (d.sphereApps + apps.value.map { it.key }).distinct().filter { k -> apps.value.any { it.key == k } }
            d.copy(pets = pool.take(count.coerceAtMost(MAX_PETS)).map { PetEntry(it, lastSeen = now) })
        }
    }

    /** 飼育モードを離れる時に、お腹の具合・なつき度・ボールの位置を保存 */
    fun savePetState(stats: Map<String, Pair<Float, Float>>, balls: Map<String, Pair<Float, Float>>) {
        val now = System.currentTimeMillis()
        store.update { d ->
            d.copy(
                pets = d.pets.map { e -> stats[e.key]?.let { (f, a) -> e.copy(fullness = f, affection = a, lastSeen = now) } ?: e },
                furniture = d.furniture.map { f -> balls[f.id]?.let { (x, y) -> f.copy(x = x, y = y) } ?: f },
            )
        }
    }

    fun addFurniture(kind: FurnitureKind, x: Float, y: Float, room: PetTheme, photo: String = ""): Boolean {
        var ok = true
        store.update { d ->
            if (d.furniture.count { it.room == room } >= MAX_FURNITURE) { ok = false; d }
            else d.copy(furniture = d.furniture + FurnitureItem(UUID.randomUUID().toString(), kind, x.coerceIn(0f, 1f), y.coerceIn(0f, 1f), room, photo = photo))
        }
        return ok
    }

    /** ウィジェットの家具の大きさを自由に変える（dp） */
    fun setFurnitureSize(id: String, wDp: Float, hDp: Float) = store.update { d ->
        d.copy(furniture = d.furniture.map { if (it.id == id) it.copy(wDp = wDp.coerceIn(48f, 2000f), hDp = hDp.coerceIn(48f, 2000f), scale = 1f) else it })
    }

    fun resetFurnitureSize(id: String) = store.update { d ->
        d.copy(furniture = d.furniture.map { if (it.id == id) it.copy(wDp = 0f, hDp = 0f, scale = 1f) else it })
    }

    fun setFurnitureScale(id: String, scale: Float) = store.update { d ->
        d.copy(furniture = d.furniture.map { if (it.id == id) it.copy(scale = scale.coerceIn(0.4f, 3f)) else it })
    }

    fun setFurniturePhoto(id: String, photo: String) {
        val old = data.value.furniture.firstOrNull { it.id == id }?.photo
        store.update { d -> d.copy(furniture = d.furniture.map { if (it.id == id) it.copy(photo = photo) else it }) }
        if (!old.isNullOrEmpty() && old != photo) PetPhotos.delete(ctx, old)
    }

    fun moveFurniture(id: String, x: Float, y: Float) = store.update { d ->
        d.copy(furniture = d.furniture.map { if (it.id == id) it.copy(x = x.coerceIn(0f, 1f), y = y.coerceIn(0f, 1f)) else it })
    }

    fun removeFurniture(id: String) {
        data.value.furniture.firstOrNull { it.id == id }?.let(::releaseFurniture)
        store.update { d -> d.copy(furniture = d.furniture.filterNot { it.id == id }) }
    }

    fun clearFurniture(room: PetTheme) {
        data.value.furniture.filter { it.room == room }.forEach(::releaseFurniture)
        store.update { d -> d.copy(furniture = d.furniture.filterNot { it.room == room }) }
    }

    /** 家具を片付ける時に、ウィジェットの ID と写真のファイルも片付ける */
    private fun releaseFurniture(f: FurnitureItem) {
        f.widget?.let { if (it.kind == WidgetKind.SYSTEM) widgets.deleteId(it.appWidgetId) }
        if (f.photo.isNotEmpty()) PetPhotos.delete(ctx, f.photo)
    }

    /** 設定画面からの「充電アニメーションを試す」 */
    private val _chargePreview = MutableSharedFlow<Unit>(extraBufferCapacity = 1)
    val chargePreview: SharedFlow<Unit> = _chargePreview.asSharedFlow()
    fun previewCharge() { _chargePreview.tryEmit(Unit) }

    // ── 設定画面の表示位置（閉じても次に開いた時に同じ所から） ──
    var settingsTab by mutableIntStateOf(0)
    var settingsTabRowScroll = 0
    val settingsScroll = HashMap<Int, Int>()

    // ── パネル操作 ──

    fun openPanel(p: Panel, origin: TransformOrigin = TransformOrigin.Center) {
        panelOrigin = origin
        stick.value = 0f to 0f
        if (p == Panel.RECENT) refreshRecent()
        _panel.value = p
    }

    fun closePanel() {
        _panel.value = Panel.NONE
    }

    fun showMenu(app: AppInfo?) {
        _menuApp.value = app
    }

    fun onHomePressed(alreadyHome: Boolean) {
        _menuApp.value = null
        when {
            _panel.value != Panel.NONE -> _panel.value = Panel.NONE
            alreadyHome -> _homePresses.tryEmit(Unit) // ホーム画面でさらにホームボタン → ジェスチャー
        }
    }

    // ── 起動 ──

    fun launch(app: AppInfo, bounds: Rect? = null, opts: Bundle? = null) {
        // PayPay など、ユーザー補助が ON だと使えないアプリは、先にユーザー補助を OFF にしてから開く
        com.wonderful.launcher.system.A11yGuard.launch(ctx, app.packageName) {
            if (SystemActions.launch(ctx, app, bounds, opts)) {
                store.update { d -> AppOrder.recordLaunch(d, app.key, System.currentTimeMillis(), today()) }
            }
        }
    }

    /** ホーム画面に戻った時：アプリが入った・消えたのに一覧が古いままにならないように */
    fun checkAppChanges() = repo.checkForChanges()

    fun refreshRecent() {
        viewModelScope.launch(Dispatchers.IO) {
            val d = data.value
            val count = d.settings.recentCount
            val items = if (d.settings.recentSource == RecentSource.SYSTEM && SystemActions.hasUsageAccess(ctx)) {
                SystemActions.systemRecentPackages(ctx, count * 2).mapNotNull { (pkg, t) ->
                    repo.findByPackage(pkg)?.let { RecentItem(it, t) }
                }
            } else {
                d.recent.mapNotNull { e -> repo.findApp(e.key)?.let { RecentItem(it, e.time) } }
            }
            _recent.value = items.filter { it.app.key !in d.hiddenApps }.take(count)
            // 今日よく使う：システム履歴なら端末全体、それ以外はこのランチャーから起動した回数
            val lastUsed = items.associate { it.app.key to it.time } + d.recent.associate { it.key to it.time }
            val top = if (d.settings.recentSource == RecentSource.SYSTEM && SystemActions.hasUsageAccess(ctx)) {
                SystemActions.systemTodayLaunchCounts(ctx).mapNotNull { (pkg, n) ->
                    repo.findByPackage(pkg)?.let { RecentItem(it, 0L, n) }
                }.sortedByDescending { it.count }
            } else {
                AppOrder.byCount(AppOrder.todayCounts(d.dailyLaunches, d.dailyLaunchDay, today()), lastUsed)
                    .mapNotNull { (key, n) -> repo.findApp(key)?.let { RecentItem(it, lastUsed[key] ?: 0L, n) } }
            }
            _todayTop.value = top.filter { it.app.key !in d.hiddenApps }.take(count)
        }
    }

    private fun today(): Long = java.time.LocalDate.now().toEpochDay()

    fun setRecentTab(tab: RecentTab) = updateSettings { it.copy(recentTab = tab) }

    fun clearRecent() {
        store.update { it.copy(recent = emptyList(), dailyLaunches = emptyMap()) }
        _recent.value = emptyList()
        _todayTop.value = emptyList()
    }

    fun removeRecent(key: String) {
        store.update { d -> d.copy(recent = d.recent.filter { it.key != key }, dailyLaunches = d.dailyLaunches - key) }
        _recent.value = _recent.value.filter { it.app.key != key }
        _todayTop.value = _todayTop.value.filter { it.app.key != key }
    }

    // ── スフィア ──

    fun isInSphere(key: String) = key in data.value.sphereApps

    fun toggleSphere(key: String) = store.update { d ->
        if (key in d.sphereApps) d.copy(sphereApps = d.sphereApps - key)
        else d.copy(sphereApps = d.sphereApps + key)
    }

    fun setSphereApps(keys: List<String>) = store.update { it.copy(sphereApps = keys.distinct()) }

    fun addAllToSphere() = store.update { d ->
        d.copy(sphereApps = apps.value.filter { it.key !in d.hiddenApps }.take(d.settings.sphereMaxApps).map { it.key })
    }

    fun clearSphere() = store.update { it.copy(sphereApps = emptyList()) }

    fun reshuffle() = store.updateSettings { it.copy(shuffleSeed = Random.nextInt()) }

    /**
     * フォルダ画面の「スフィア」で並べ替えた。並び順を「自分で並べる」にして、その順で保存する。
     * それまでの並び（名前順など）で見えていた配置を元にするので、動かしたアプリ以外の場所は変わらない
     */
    fun reorderSphere(keys: List<String>) = store.update { d ->
        val shown = orderedSphere(apps.value, d).map { it.key }
        val stored = if (d.settings.sortOrder == SortOrder.CUSTOM) d.sphereApps else shown + d.sphereApps
        d.copy(
            sphereApps = AppOrder.mergeSphereOrder(keys, stored),
            sphereCustomized = true,
            settings = d.settings.copy(sortOrder = SortOrder.CUSTOM),
        )
    }

    /**
     * 設定で「自分で並べる」を選んだ時：前に自分で並べた順があればそれに戻し、
     * 無ければ今見えている並びをそのまま固定する（配置が急に変わらないように）
     */
    fun chooseCustomOrder() {
        val d = data.value
        if (d.settings.sortOrder == SortOrder.CUSTOM) return
        if (d.sphereCustomized) updateSettings { it.copy(sortOrder = SortOrder.CUSTOM) }
        else reorderSphere(orderedSphere(apps.value, d).map { it.key })
    }

    /** フォルダ画面の「スフィア」で選び直した。今の並びを保ったまま、外したものを抜き、新しいものを後ろに足す */
    fun setSphereKeepingOrder(keys: List<String>) = store.update { d ->
        val picked = keys.toHashSet()
        val visible = orderedSphere(apps.value, d).map { it.key }
        val visibleSet = visible.toHashSet()
        // 画面に出ていないもの（非表示にしたアプリなど）はそのまま残す
        val invisible = d.sphereApps.filter { it !in visibleSet }
        val added = keys.filter { it !in visibleSet && it !in d.sphereApps }
        d.copy(sphereApps = (visible.filter { it in picked } + invisible + added).distinct())
    }

    // ── ドック ──

    fun toggleDock(key: String) = store.update { d ->
        if (key in d.dockApps) d.copy(dockApps = d.dockApps - key)
        else d.copy(dockApps = (d.dockApps + key).takeLast(DOCK_MAX))
    }

    /** ドックの並びをまとめて決める（ドラッグで並べ替えた時） */
    fun setDockOrder(keys: List<String>) = store.update { d ->
        val set = d.dockApps.toHashSet()
        val known = keys.filter { it in set }
        d.copy(dockApps = (known + d.dockApps.filter { it !in known }).distinct())
    }

    fun moveDock(key: String, delta: Int) = store.update { d ->
        val list = d.dockApps.toMutableList()
        val i = list.indexOf(key)
        val j = (i + delta).coerceIn(0, list.lastIndex)
        if (i < 0 || i == j) return@update d
        list.removeAt(i); list.add(j, key)
        d.copy(dockApps = list)
    }

    // ── コントローラーのボタン・コマンド ──

    fun addPadBinding(b: com.wonderful.launcher.data.PadBinding) = store.update { d ->
        if (d.padBindings.size >= 64) d else d.copy(padBindings = d.padBindings + b)
    }

    fun removePadBinding(index: Int) = store.update { d ->
        d.copy(padBindings = d.padBindings.filterIndexed { i, _ -> i != index })
    }

    // ── シリンダーメニュー ──

    fun addCylinderItem(item: CylinderItem) = store.update { d ->
        if (d.cylinderItems.size >= MAX_CYLINDER_ITEMS) d else d.copy(cylinderItems = d.cylinderItems + item)
    }

    fun removeCylinderItem(index: Int) = store.update { d ->
        d.copy(cylinderItems = d.cylinderItems.filterIndexed { i, _ -> i != index })
    }

    fun moveCylinderItem(index: Int, delta: Int) = store.update { d ->
        d.copy(cylinderItems = AppOrder.move(d.cylinderItems, index, (index + delta).coerceIn(0, d.cylinderItems.lastIndex)))
    }

    // ── アイコン・名前の変更 ──

    /** アプリ 1 つの見た目を変える（null で元に戻す）。前に選んだ画像は片付ける */
    fun setIconOverride(key: String, ov: IconOverride?) {
        val old = data.value.iconOverrides[key]
        store.update { d ->
            val clean = ov?.takeIf { it.hasIcon || !it.label.isNullOrBlank() }
            d.copy(iconOverrides = if (clean == null) d.iconOverrides - key else d.iconOverrides + (key to clean))
        }
        if (old?.image != null && old.image != ov?.image) {
            runCatching { java.io.File(AppRepository.customIconDir(ctx), old.image).delete() }
        }
    }

    /** ギャラリーの画像をアイコンにする（正方形に切り抜いて保存） */
    fun setIconImage(key: String, uri: Uri) {
        viewModelScope.launch {
            val name = withContext(Dispatchers.IO) {
                runCatching {
                    val src = ctx.contentResolver.openInputStream(uri)?.use { android.graphics.BitmapFactory.decodeStream(it) }
                        ?: return@runCatching null
                    val side = minOf(src.width, src.height)
                    val crop = android.graphics.Bitmap.createBitmap(src, (src.width - side) / 2, (src.height - side) / 2, side, side)
                    val scaled = android.graphics.Bitmap.createScaledBitmap(crop, 256, 256, true)
                    val file = "${UUID.randomUUID()}.png"
                    java.io.File(AppRepository.customIconDir(ctx), file).outputStream().use {
                        scaled.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it)
                    }
                    file
                }.getOrNull()
            }
            if (name == null) {
                android.widget.Toast.makeText(ctx, "画像を読み込めませんでした", android.widget.Toast.LENGTH_SHORT).show()
                return@launch
            }
            val label = data.value.iconOverrides[key]?.label
            setIconOverride(key, IconOverride(image = name, label = label))
        }
    }

    // ── ピン留めショートカット ──

    /** ショートカットを消す（OS のピン留めも外す） */
    fun removeShortcut(key: String) {
        val sc = data.value.pinnedShortcuts.firstOrNull { it.key == key } ?: return
        store.update { d ->
            d.copy(
                pinnedShortcuts = d.pinnedShortcuts.filter { it.key != key },
                sphereApps = d.sphereApps - key,
                dockApps = d.dockApps - key,
                folders = d.folders.map { f -> f.copy(apps = f.apps - key) },
                iconOverrides = d.iconOverrides - key,
            )
        }
        runCatching { java.io.File(AppRepository.shortcutIconDir(ctx), sc.icon).delete() }
        // 同じアプリの残りのショートカットだけをピン留めし直す
        val user = if (sc.userSerial >= 0) ctx.getSystemService(android.os.UserManager::class.java).getUserForSerialNumber(sc.userSerial) else android.os.Process.myUserHandle()
        val rest = data.value.pinnedShortcuts.filter { it.pkg == sc.pkg && it.userSerial == sc.userSerial }.map { it.shortcutId }
        if (user != null) runCatching { ctx.getSystemService(android.content.pm.LauncherApps::class.java).pinShortcuts(sc.pkg, rest, user) }
    }

    // ── 非表示 ──

    fun toggleHidden(key: String) = store.update { d ->
        if (key in d.hiddenApps) d.copy(hiddenApps = d.hiddenApps - key)
        else d.copy(hiddenApps = d.hiddenApps + key)
    }

    // ── フォルダ ──

    fun createFolder(name: String, colorIndex: Int, apps: List<String> = emptyList()): String {
        val id = UUID.randomUUID().toString()
        store.update { it.copy(folders = it.folders + Folder(id, name.ifBlank { "NEW FOLDER" }, colorIndex, apps)) }
        return id
    }

    fun updateFolder(id: String, transform: (Folder) -> Folder) = store.update { d ->
        d.copy(folders = d.folders.map { if (it.id == id) transform(it) else it })
    }

    fun deleteFolder(id: String) = store.update { d -> d.copy(folders = d.folders.filter { it.id != id }) }

    fun moveFolder(id: String, delta: Int) = store.update { d ->
        val list = d.folders.toMutableList()
        val i = list.indexOfFirst { it.id == id }
        val j = (i + delta).coerceIn(0, list.lastIndex)
        if (i < 0 || i == j) return@update d
        list.add(j, list.removeAt(i))
        d.copy(folders = list)
    }

    fun addToFolder(folderId: String, key: String) = updateFolder(folderId) {
        if (key in it.apps) it else it.copy(apps = it.apps + key)
    }

    fun removeFromFolder(folderId: String, key: String) = updateFolder(folderId) { it.copy(apps = it.apps - key) }

    // ── ウィジェット ──

    /** ウィジェットを空いている場所に置く */
    fun addWidget(kind: WidgetKind, w: Int, h: Int, appWidgetId: Int = -1, provider: String = "") {
        store.update { d ->
            val ww = w.coerceIn(1, WIDGET_COLUMNS)
            val hh = h.coerceIn(1, 24)
            val (x, y) = findFreeSpot(d.widgets, ww, hh)
            val item = WidgetItem(UUID.randomUUID().toString(), kind, appWidgetId, provider, x, y, ww, hh)
            d.copy(widgets = d.widgets + item)
        }
    }

    /**
     * ウィジェットを指定の場所に置く（ウィジェット画面・時計の位置・ジェスチャー・作り直し）。
     * 時計の位置とジェスチャーは 1 つだけなので、前のものは片付ける。
     */
    fun placeWidget(target: WidgetTarget, kind: WidgetKind, w: Int, h: Int, appWidgetId: Int = -1, provider: String = "") {
        val item = WidgetItem(UUID.randomUUID().toString(), kind, appWidgetId, provider, 0, 0, w.coerceIn(1, WIDGET_COLUMNS), h.coerceIn(1, 24))
        when (target) {
            WidgetTarget.Board -> addWidget(kind, w, h, appWidgetId, provider)
            WidgetTarget.Top -> {
                data.value.topWidget?.let { if (it.appWidgetId != appWidgetId) widgets.deleteId(it.appWidgetId) }
                store.update { it.copy(topWidget = item) }
            }
            is WidgetTarget.Gesture -> {
                data.value.gestureWidgets[target.slot]?.let { if (it.appWidgetId != appWidgetId) widgets.deleteId(it.appWidgetId) }
                store.update { it.copy(gestureWidgets = it.gestureWidgets + (target.slot to item)) }
            }
            is WidgetTarget.Replace -> replaceWidgetId(target.itemId, appWidgetId, provider)
            is WidgetTarget.Furniture -> {
                var ok = true
                store.update { d ->
                    if (d.furniture.count { it.room == target.room } >= MAX_FURNITURE) { ok = false; d }
                    else d.copy(furniture = d.furniture + FurnitureItem(UUID.randomUUID().toString(), FurnitureKind.WIDGET, target.x.coerceIn(0f, 1f), target.y.coerceIn(0f, 1f), target.room, widget = item))
                }
                if (!ok) widgets.deleteId(appWidgetId)
            }
        }
    }

    /** 別端末から復元したウィジェットなどを作り直した時に ID を差し替える */
    fun replaceWidgetId(itemId: String, appWidgetId: Int, provider: String) {
        val old = data.value.allWidgets().firstOrNull { it.id == itemId }?.appWidgetId
        if (old != null && old != appWidgetId) widgets.deleteId(old)
        updateWidget(itemId) { it.copy(appWidgetId = appWidgetId, provider = provider) }
    }

    /** どこに置いたウィジェットでも ID で更新できる */
    fun updateWidget(id: String, transform: (WidgetItem) -> WidgetItem) = store.update { d ->
        d.mapAllWidgets { if (it.id == id) transform(it) else it }
    }

    fun removeTopWidget() {
        data.value.topWidget?.let { widgets.deleteId(it.appWidgetId) }
        store.update { it.copy(topWidget = null) }
    }

    fun removeGestureWidget(slot: String) {
        data.value.gestureWidgets[slot]?.let { widgets.deleteId(it.appWidgetId) }
        store.update { it.copy(gestureWidgets = it.gestureWidgets - slot) }
    }

    fun removeWidget(id: String) {
        data.value.widgets.firstOrNull { it.id == id }?.let { widgets.deleteId(it.appWidgetId) }
        store.update { d -> d.copy(widgets = d.widgets.filter { it.id != id }) }
    }

    fun clearWidgets() {
        // ウィジェット画面のものだけ（時計の位置・ジェスチャー用は残す）
        data.value.widgets.forEach { widgets.deleteId(it.appWidgetId) }
        store.update { it.copy(widgets = emptyList()) }
    }

    // ── 設定 ──

    fun updateSettings(transform: (LauncherSettings) -> LauncherSettings) = store.updateSettings { old ->
        val new = transform(old)
        // どの操作でも設定画面を開けなくなる変更は、長押しを「設定」にして防ぐ
        if (Migration.settingsReachable(new)) new else new.copy(longPressAction = GestureAction.SETTINGS)
    }

    fun resetSettings() = store.resetSettings()

    fun exportJson() = store.exportJson()

    /**
     * バックアップを読み込む。
     * Android ウィジェットの ID は端末ごとに違うので、この端末で有効なものだけ残し、
     * それ以外は「再設定」が必要な状態にする。
     */
    fun importJson(text: String): Boolean {
        val before = data.value.allWidgets().mapNotNull { it.appWidgetId.takeIf { id -> id >= 0 } }.toSet()
        if (!store.importJson(text)) return false
        store.update { d ->
            d.mapAllWidgets { w ->
                if (w.kind != WidgetKind.SYSTEM || w.appWidgetId < 0) return@mapAllWidgets w
                val info = widgets.info(w.appWidgetId)
                val valid = w.appWidgetId in before && info?.provider?.flattenToString() == w.provider
                if (valid) w else w.copy(appWidgetId = -1)
            }
        }
        val keep = data.value.allWidgets().mapTo(HashSet()) { it.appWidgetId }
        before.filter { it !in keep }.forEach { widgets.deleteId(it) }
        return true
    }

    fun flush() {
        viewModelScope.launch(Dispatchers.IO) { store.flush() }
    }

    override fun onCleared() {
        repo.dispose()
        super.onCleared()
    }

    companion object {
        const val DOCK_MAX = 6
        /** 初回起動時に球体へ入れるアプリの数 */
        const val RECOMMENDED_SPHERE = 24
    }
}
