package com.wonderful.launcher.data

import kotlinx.serialization.Serializable

/** スフィアの並べ方 */
enum class SphereLayout(val label: String) {
    SPHERE("球体"),
    RING("リング"),
    HELIX("螺旋"),
    GALAXY("銀河"),
}

enum class IconShape(val label: String) {
    CIRCLE("円"),
    SQUIRCLE("スクワークル"),
    ROUNDED("角丸"),
    HEXAGON("六角形"),
    ORIGINAL("オリジナル"),
}

enum class LabelMode(val label: String) {
    NONE("非表示"),
    FRONT("前面のみ"),
    ALL("すべて"),
}

enum class SortOrder(val label: String) {
    NAME("名前順"),
    RECENT_INSTALL("新しい順"),
    MOST_LAUNCHED("よく使う順"),
    SHUFFLE("シャッフル"),
    /** フォルダ画面の「スフィア」で自分で並べた順 */
    CUSTOM("自分で並べる"),
}

enum class WallpaperType(val label: String, val animated: Boolean = true) {
    VAPOR_GRID("ヴェイパー"),
    SYSTEM("システム", animated = false),
    IMAGE("画像", animated = false),
    GRADIENT("グラデ"),
    SOLID("単色", animated = false),
    UNDERWATER("水中"),
    MAZE("迷路"),
    GLITCH("グリッチ"),
    MATRIX("デジタル雨"),
    STARFIELD("ワープ"),
    LAVA("ラバランプ"),
    AURORA("オーロラ"),
    LIFE("ライフゲーム"),
    /** ライフゲームの広い世界を、一番変化が起きている所を追いかけて映す */
    LIFE_FOLLOW("ライフゲーム追尾"),
    /** ホーム画面そのものが奥へ奥へと映り込む合わせ鏡 */
    MIRROR("合わせ鏡"),
    /** カメラで見ている景色 */
    CAMERA("カメラ", animated = false),
}

/** ライフゲームにときどき降ってくる模様 */
enum class LifeInject(val label: String) {
    GLIDER("グライダー"),
    LWSS("宇宙船"),
    R_PENTOMINO("Rペントミノ"),
    ACORN("どんぐり"),
    RANDOM("ランダム"),
}

/** 合わせ鏡の画質（軽さとのかね合い） */
enum class MirrorQuality(val label: String, val scale: Float) {
    LIGHT("軽い", 0.35f),
    NORMAL("ふつう", 0.5f),
    FINE("きれい", 0.75f),
}

@Serializable
data class MirrorConfig(
    /** 1 枚奥に映るまでの遅れ（秒） */
    val delaySec: Float = 0.12f,
    /** 1 枚奥に行くごとの大きさ */
    val shrink: Float = 0.86f,
    /** 1 枚奥に行くごとの回転（度） */
    val rotation: Float = 0f,
    /** 1 枚奥に行くごとに暗くなる */
    val darken: Float = 0.12f,
    /** 鏡なので 1 枚ごとに左右反転 */
    val flip: Boolean = false,
    /** ゆらゆら揺れる */
    val wobble: Float = 0f,
    /** 鏡の枠 */
    val frame: Boolean = true,
    /** 奥に行くほど色が変わる */
    val rainbow: Boolean = false,
    val quality: MirrorQuality = MirrorQuality.NORMAL,
)

enum class CameraLens(val label: String) {
    BACK("外カメラ"),
    FRONT("内カメラ"),
}

/** カメラ映像にかける色の効果 */
enum class CameraEffect(val label: String) {
    NORMAL("そのまま"),
    MONO("モノクロ"),
    SEPIA("セピア"),
    VAPOR("ヴェイパー"),
    NIGHT("暗視"),
    INVERT("反転"),
}

@Serializable
data class CameraConfig(
    val lens: CameraLens = CameraLens.BACK,
    val effect: CameraEffect = CameraEffect.NORMAL,
    /** 走査線 */
    val scanlines: Boolean = false,
)

/** 残像の描き方 */
enum class TrailStyle(val label: String) {
    GHOST("アイコン"),
    NEON("ネオン光"),
    LINE("光の線"),
}

enum class MazeSolver(val label: String) {
    BFS("幅優先"),
    DFS("深さ優先"),
    ASTAR("A*"),
    RIGHT_HAND("右手法"),
}

enum class MazeGenerator(val label: String) {
    BACKTRACK("穴掘り"),
    PRIM("プリム"),
}

enum class MatrixCharset(val label: String, val chars: String) {
    KATAKANA("カタカナ", "ｱｲｳｴｵｶｷｸｹｺｻｼｽｾｿﾀﾁﾂﾃﾄﾅﾆﾇﾈﾉﾊﾋﾌﾍﾎﾏﾐﾑﾒﾓﾔﾕﾖﾗﾘﾙﾚﾛﾜｦﾝ0123456789"),
    BINARY("2進数", "01"),
    HEX("16進数", "0123456789ABCDEF"),
    SYMBOLS("記号", "★☆♪♫◆◇○●□■△▽※♥♦♣♠"),
}

enum class ColorMode(val label: String) {
    PALETTE("テーマ色"),
    CLASSIC("緑"),
    RAINBOW("虹"),
}

/** ライフゲームのルール（B=誕生する近傍数 / S=生き残る近傍数） */
enum class LifeRule(val label: String, val birth: String, val survive: String) {
    CONWAY("コンウェイ", "3", "23"),
    HIGHLIFE("ハイライフ", "36", "23"),
    DAY_NIGHT("昼と夜", "3678", "34678"),
    SEEDS("シーズ", "2", ""),
    MAZE("迷路", "3", "12345"),
    CORAL("サンゴ", "3", "45678"),
    NO_DEATH("不死", "3", "012345678"),
    TWO_BY_TWO("2x2", "36", "125"),
    MOVE("ムーブ", "368", "245"),
    AMOEBA("アメーバ", "357", "1358"),
    REPLICATOR("複製", "1357", "1357"),
    DIAMOEBA("ダイアメーバ", "35678", "5678"),
    ANNEAL("アニール", "4678", "35678"),
}

enum class LifeColor(val label: String) {
    AGE("年齢"),
    RAINBOW("虹"),
    NEIGHBORS("近傍数"),
    HEAT("ヒート"),
    MONO("単色"),
}

enum class CellShape(val label: String) {
    SQUARE("四角"),
    ROUND("丸"),
    DIAMOND("ひし形"),
    PIXEL("ドット"),
}

enum class LifeSeed(val label: String) {
    RANDOM("ランダム"),
    SYMMETRIC("対称"),
    GLIDERS("グライダー群"),
    GUN("グライダー銃"),
    R_PENTOMINO("Rペントミノ"),
    SOUP("中央に塊"),
    ACORN("どんぐり"),
}

// ── 壁紙ごとの詳細設定 ──

@Serializable
data class VaporConfig(
    val horizon: Float = 0.62f,
    val gridDensity: Float = 1f,
    val sunSize: Float = 1f,
    val starCount: Int = 90,
    val gridGlow: Boolean = true,
)

@Serializable
data class UnderwaterConfig(
    val bubbles: Int = 46,
    val fish: Int = 6,
    val lightRays: Boolean = true,
    val caustics: Boolean = true,
    val seaweed: Boolean = true,
    val plankton: Boolean = true,
    val depth: Float = 0.5f,
)

@Serializable
data class MazeConfig(
    val cellDp: Float = 26f,
    val generator: MazeGenerator = MazeGenerator.BACKTRACK,
    val solver: MazeSolver = MazeSolver.BFS,
    val genSpeed: Float = 1f,
    val solveSpeed: Float = 1f,
    val showSearch: Boolean = true,
    val holdSec: Float = 2.6f,
    val wallWidth: Float = 1f,
    val wallGlow: Boolean = true,
)

@Serializable
data class GlitchConfig(
    val intensity: Float = 0.5f,
    val frequency: Float = 0.5f,
    val showText: Boolean = true,
    val text: String = "ｗｏｎｄｅｒｆｕｌ",
    val invertFlash: Boolean = true,
    val shapes: Boolean = true,
)

@Serializable
data class MatrixConfig(
    val charSizeDp: Float = 18f,
    val density: Float = 1f,
    val trail: Float = 1f,
    val charset: MatrixCharset = MatrixCharset.KATAKANA,
    val color: ColorMode = ColorMode.PALETTE,
)

@Serializable
data class StarfieldConfig(
    val count: Int = 260,
    val warp: Float = 1f,
    val streak: Float = 1f,
    val centerGlow: Boolean = true,
    val color: ColorMode = ColorMode.PALETTE,
)

@Serializable
data class LavaConfig(
    val blobs: Int = 7,
    val size: Float = 1f,
    val glossy: Boolean = true,
)

@Serializable
data class AuroraConfig(
    val ribbons: Int = 3,
    val brightness: Float = 1f,
    val stars: Boolean = true,
    val mountains: Boolean = true,
)

@Serializable
data class LifeConfig(
    val cellDp: Float = 12f,
    val stepMs: Float = 110f,
    val density: Float = 0.28f,
    val rule: LifeRule = LifeRule.CONWAY,
    val wrap: Boolean = true,
    val shape: CellShape = CellShape.SQUARE,
    val color: LifeColor = LifeColor.AGE,
    val afterglow: Float = 0.5f,
    val cellGap: Float = 0.18f,
    val glow: Boolean = true,
    val gridLines: Boolean = false,
    val hud: Boolean = true,
    /** 情報表示の位置（時計と重ならないよう変えられる） */
    val hudCorner: ScreenCorner = ScreenCorner.BOTTOM_LEFT,
    /** 端からの距離（dp） */
    val hudMarginDp: Float = 130f,
    val seed: LifeSeed = LifeSeed.RANDOM,
    val autoReseed: Boolean = true,
    val maxGenerations: Int = 600,
    val injectGliders: Boolean = false,
    /** 何もない所をタップするとセルを置ける */
    val touch: Boolean = true,
    /** 追尾モードの世界の広さ（画面の何倍か） */
    val followWorld: Float = 3f,
    /** 追尾モードでカメラが追いかける速さ */
    val followSpeed: Float = 1f,
    /** 追尾モード：変化が広がったら引いて、まとまったら寄る */
    val followAutoZoom: Boolean = true,
    /** 追尾モード：世界の地図を表示 */
    val minimap: Boolean = true,
    /** 突然変異：毎世代ランダムにセルを反転させる割合（%） */
    val mutation: Float = 0f,
    /** ときどき降ってくる模様と間隔（injectGliders が ON の時） */
    val injectPattern: LifeInject = LifeInject.GLIDER,
    val injectEverySec: Float = 3f,
    /** 光の大きさ */
    val glowSize: Float = 1f,
    /** セルが脈打つ */
    val pulse: Boolean = false,
    /** 生まれた瞬間に光る */
    val birthFlash: Boolean = false,
    /** 誕生の光が消えるまでの秒数と大きさ */
    val birthFlashSec: Float = 0.9f,
    val birthFlashSize: Float = 1.3f,
    /** 追尾モード：何秒ごとに追いかけ直すか（0 = いつも追いかける） */
    val followInterval: Float = 0f,
)

/** 画面上部（時計の位置）に表示するもの */
enum class TopSlot(val label: String) {
    CLOCK("時計"),
    WIDGET("ウィジェット"),
    CLOCK_AND_WIDGET("時計＋ウィジェット"),
    NONE("なし"),
}

/** 画面上の表示位置 */
enum class ScreenCorner(val label: String) {
    TOP_LEFT("左上"),
    TOP_RIGHT("右上"),
    BOTTOM_LEFT("左下"),
    BOTTOM_RIGHT("右下"),
}

/** 充電を始めた時のアニメーション */
enum class ChargeStyle(val label: String) {
    BATTERY("ネオン電池"),
    RING("リング"),
    LIGHTNING("稲妻"),
    WAVE("液体"),
}

/** アイコンをタップした時の動き */
enum class TapEffect(val label: String) {
    JELLY("ぷるん"),
    BOUNCE("バウンド"),
    SPIN("スピン"),
    NONE("なし"),
}

enum class ClockStyle(val label: String) {
    NEON("ネオン"),
    CHROME("クローム"),
    LCD("液晶"),
    FLIP("フリップ"),
    ANALOG("アナログ"),
    NIXIE("ニキシー管"),
    DOTS("ドット"),
    OUTLINE("アウトライン"),
    MINIMAL("ミニマル"),
}

/*
 * ⚠ バックアップ互換性のための約束
 * - enum の定数は名前で保存される。既存の定数の名前変更・削除は禁止（追加のみ OK）
 * - 設定項目を追加するときは必ずデフォルト値を付ける
 * - 意味が変わる変更は Migration.kt にマイグレーションを書く
 */

/** 四隅のボタンに割り当てる機能 */
enum class CornerAction(val label: String) {
    SEARCH("検索"),
    SETTINGS("設定"),
    RECENT("最近"),
    FOLDERS("フォルダ"),
    WIDGETS("ウィジェット"),
    NONE("なし"),
}

/** ジェスチャーに割り当てる機能 */
enum class GestureAction(val label: String, val needsAccessibility: Boolean = false) {
    NONE("なし"),
    SEARCH("検索"),
    SETTINGS("設定"),
    RECENT("最近"),
    FOLDERS("フォルダ"),
    WIDGETS("ウィジェット"),
    NOTIFICATIONS("通知"),
    QUICK_SETTINGS("クイック設定"),
    RESET_SPHERE("回転リセット"),
    SHUFFLE_SPHERE("シャッフル"),
    SPIN_SPHERE("スピン"),
    LAUNCH_APP("アプリ起動"),
    ALARM("アラーム"),
    SHOW_WIDGET("ウィジェット表示"),
    CAMERA("カメラ"),
    ASSISTANT("アシスタント"),
    FLASHLIGHT("ライト"),
    DND("おやすみ切替"),
    LOCK_SCREEN("画面ロック", needsAccessibility = true),
    SYSTEM_RECENTS("タスク一覧", needsAccessibility = true),
    SCREENSHOT("スクショ", needsAccessibility = true),
    POWER_MENU("電源メニュー", needsAccessibility = true),
}

/** ジェスチャーの種類（LAUNCH_APP のときの起動アプリを紐付けるキー） */
enum class GestureSlot(val label: String) {
    DOUBLE_TAP("何もない所をダブルタップ"),
    LONG_PRESS("何もない所を長押し"),
    SWIPE_DOWN("上部を下にスワイプ"),
    SWIPE_UP("下部を上にスワイプ"),
    SWIPE_LEFT("上部を左にスワイプ"),
    SWIPE_RIGHT("上部を右にスワイプ"),
    TWO_FINGER_DOWN("2本指で下にスワイプ"),
    TWO_FINGER_UP("2本指で上にスワイプ"),
    HOME_BUTTON("ホームでホームボタン"),
    CLOCK_TAP("時計をタップ"),
}

/** ウィジェットの種類 */
enum class WidgetKind(val label: String) {
    SYSTEM("Androidウィジェット"),
    CLOCK("レトロ時計"),
    BATTERY("バッテリー"),
    NOTE("メモ"),
    MEMORY("メモリ"),
    CPU("CPU"),
    TEMPERATURE("温度"),
    STORAGE("ストレージ"),
    NETWORK("通信速度"),
    BOOST("メモリ解放"),
    SYSMON("システムモニター"),
}

enum class PalettePreset(val label: String) {
    VAPORWAVE("Vaporwave"),
    SYNTHWAVE("Synthwave"),
    OUTRUN("Outrun"),
    MIAMI("Miami"),
    SEAPUNK("Seapunk"),
    MACPLUS("Mac Plus"),
}

enum class PanelAnim(val label: String) {
    ZOOM("ズーム"),
    SLIDE("スライド"),
    GLITCH("グリッチ"),
    FADE("フェード"),
}

/** シリンダーメニューに置けるショートカット（アプリ以外） */
enum class CylinderAction(val label: String, val short: String, val needsAccessibility: Boolean = false) {
    HOME("ランチャーを開く", "HOME"),
    SEARCH("検索", "検索"),
    RECENT("最近", "最近"),
    FOLDERS("フォルダ", "フォルダ"),
    WIDGETS("ウィジェット", "WIDGET"),
    SETTINGS("ランチャーの設定", "設定"),
    NOTIFICATIONS("通知", "通知"),
    QUICK_SETTINGS("クイック設定", "QS"),
    CAMERA("カメラ", "CAM"),
    ASSISTANT("アシスタント", "AI"),
    FLASHLIGHT("ライト", "ライト"),
    DND("おやすみ切替", "DND"),
    ALARM("アラーム", "アラーム"),
    LOCK_SCREEN("画面ロック", "LOCK", needsAccessibility = true),
    SCREENSHOT("スクショ", "SS", needsAccessibility = true),
    SYSTEM_RECENTS("タスク一覧", "TASK", needsAccessibility = true),
    POWER_MENU("電源メニュー", "電源", needsAccessibility = true),
    CYLINDER("シリンダーメニューを出す", "CYL"),
    MEDIA_PLAY_PAUSE("再生 / 一時停止", "再生"),
    MEDIA_NEXT("次の曲・動画", "次"),
    MEDIA_PREV("前の曲・動画", "前"),
    MEDIA_OPEN("再生中のアプリを開く", "再生元"),
    VOLUME_UP("音量を上げる", "音+"),
    VOLUME_DOWN("音量を下げる", "音−"),
}

/** ドックの見た目 */
enum class DockStyle(val label: String) {
    CLASSIC("いつものドック"),
    XP("Windows XP風"),
}

/** ドックの場所 */
enum class DockPosition(val label: String) {
    BOTTOM("画面の下"),
    TOP("画面の上"),
}

/** いつものドックのアイコンの並べ方 */
enum class DockAlign(val label: String) {
    SPREAD("均等に広げる"),
    CENTER("中央に寄せる"),
    START("左に寄せる"),
    END("右に寄せる"),
}

/** XP風ドックの配色（XP の 3 つのテーマ＋好きな色） */
enum class XpTheme(val label: String) {
    BLUE("ブルー"),
    OLIVE("オリーブ"),
    SILVER("シルバー"),
    CUSTOM("好きな色"),
}

/** スタートボタンの形 */
enum class StartShape(val label: String) {
    XP("XP（右だけ丸い）"),
    PILL("まるい"),
    SQUARE("四角"),
    ORB("丸ボタン"),
}

/** スタートメニューの右側に並べるもの */
enum class XpMenuItem(val label: String) {
    SEARCH("検索"),
    RECENT("最近使ったもの"),
    FOLDERS("フォルダ"),
    WIDGETS("ウィジェット"),
    LAUNCHER_SETTINGS("ランチャーの設定"),
    ANDROID_SETTINGS("コントロール パネル"),
}

/** XP風ドックの右側（通知領域）に並べるもの */
enum class TrayItem(val label: String) {
    NOTIFICATIONS("通知の数"),
    BATTERY("電池"),
    DATE("日付"),
    CLOCK("時刻"),
    WEEKDAY("曜日"),
}

/** アイコン全体の色の雰囲気 */
enum class IconStyle(val label: String) {
    NORMAL("そのまま"),
    MONO("モノクロ"),
    SEPIA("セピア"),
    THEME("テーマ色"),
    NEGATIVE("反転"),
}

/**
 * アプリ 1 つごとの見た目の変更。どれか 1 つのアイコンの指定と、名前の変更
 */
@Serializable
data class IconOverride(
    /** アイコンパックの中の絵（パッケージ名と drawable 名） */
    val packPkg: String? = null,
    val drawable: String? = null,
    /** ギャラリーから選んだ画像（アプリ内に保存したファイル名） */
    val image: String? = null,
    /** 文字アイコン（文字と背景色） */
    val text: String? = null,
    val textBg: Long = 0xFFFF4FA3,
    /** 表示名（空なら元の名前） */
    val label: String? = null,
) {
    val hasIcon: Boolean get() = image != null || text != null || (packPkg != null && drawable != null)
}

/** PayPay のパッケージ名（ユーザー補助が ON だと使えないアプリ） */
const val PAYPAY_PACKAGE = "jp.ne.paypay.android.app"

/** ショートカットのキーの先頭 */
const val SHORTCUT_PREFIX = "shortcut:"

/** ショートカットのキー（仕事用プロファイルならユーザー番号を付ける） */
fun shortcutKey(pkg: String, id: String, userSerial: Long = -1L): String =
    SHORTCUT_PREFIX + pkg + "/" + id + if (userSerial >= 0) "@$userSerial" else ""

/** ブラウザの「ホーム画面に追加」などで置かれたショートカット */
@Serializable
data class PinnedShortcut(
    /** AppInfo.key として使う一意キー（"shortcut:パッケージ/ID"） */
    val key: String,
    val pkg: String,
    val shortcutId: String,
    /** 仕事用プロファイルなどのユーザー（-1 = 自分） */
    val userSerial: Long = -1L,
    val label: String,
    /** アプリ内に保存したアイコンのファイル名 */
    val icon: String = "",
    /** 追加した日時（「新しく入れた」に並べるため） */
    val addedAt: Long = 0L,
)

/**
 * コントローラーのボタン入力で実行するもの。
 * hold = true：ホットキーを押しながら keys を順に押して、ホットキーを離すと実行（ほかのアプリにはボタンが届かない）
 * hold = false：そのまま keys を続けて押すと実行（コマンド。ボタンはほかのアプリにも届く）
 */
@Serializable
data class PadBinding(
    /** Android のキーコード（KeyEvent.KEYCODE_*） */
    val keys: List<Int>,
    val item: CylinderItem,
    val hold: Boolean = true,
)

@Serializable
data class ControllerConfig(
    /** ホーム画面をコントローラーで操作する */
    val homeNav: Boolean = true,
    /** ボタン・コマンドでアプリやショートカットを実行する */
    val commands: Boolean = false,
    /** 押しながら入力するボタン（初期値 SELECT / −） */
    val hotkey: Int = 109,
    /** コマンドの 1 つ 1 つのボタンの間で待つ最大の時間（ミリ秒） */
    val commandGapMs: Int = 1200,
    /** 実行した時に名前を出す・振動する */
    val feedback: Boolean = true,
    /** ホーム画面のボタンの割り当て（動作 → ボタンのキーコード） */
    val homeKeys: Map<HomePadAction, List<Int>> = DEFAULT_HOME_KEYS,
    /** 十字キー 1 回で回す量（アイコン何個分か）と、スティックで回す速さ（倍） */
    val dpadStep: Float = 1f,
    val stickSpeed: Float = 1f,
    /** 回す向きを逆にする（左右・上下） */
    val invertX: Boolean = false,
    val invertY: Boolean = false,
    /** スティックも十字キーの割り当てに従う（十字キーがスティックとして届くコントローラーのため） */
    val stickFollowsDpad: Boolean = true,
    /** ホットキーを押して離すと待ち受けに入り、指を離してからボタンを押してもコマンドを実行できる */
    val hotkeyLatch: Boolean = false,
    /** 待ち受けの長さ（ミリ秒。ボタンを押すたびにここから数え直す） */
    val latchMs: Int = 3000,
    /** 押し続けると段々速く回る（0 = 速くならない。値は最高で何倍ぶん上乗せするか） */
    val accel: Float = 1f,
    /** コントローラーで回した時のぷるぷる（アイコンの弾み）を強くする（0 = 設定どおり） */
    val wobble: Float = 0.4f,
    /** ランチャーでコントローラーを使った時、押したボタンを画面の端にネオンで出す */
    val hud: Boolean = true,
    /** ほかのアプリを使っている時、ホットキーを押したら重ねて表示する（コントローラー用のユーザー補助が必要） */
    val hudOverlay: Boolean = false,
    val hudCorner: HudCorner = HudCorner.BOTTOM_RIGHT,
    val hudScale: Float = 1f,
    /** ネオンの色（0 = シアン） */
    val hudColor: Long = 0L,
)

/** ボタン表示を出す画面の角 */
enum class HudCorner(val label: String) {
    TOP_LEFT("左上"),
    TOP_RIGHT("右上"),
    BOTTOM_LEFT("左下"),
    BOTTOM_RIGHT("右下"),
}

/** コントローラーでホーム画面にできること */
enum class HomePadAction(val label: String) {
    ROTATE_LEFT("球体を左へ回す"),
    ROTATE_RIGHT("球体を右へ回す"),
    ROTATE_UP("球体を上へ回す"),
    ROTATE_DOWN("球体を下へ回す"),
    LAUNCH("手前のアプリを起動"),
    SPIN_LEFT("大きく左へ回す"),
    SPIN_RIGHT("大きく右へ回す"),
    RESET("回転を元に戻す"),
    SEARCH("検索を開く"),
    FOLDERS("フォルダを開く"),
    RECENT("最近を開く"),
    WIDGETS("ウィジェットを開く"),
    SETTINGS("設定を開く"),
    CYLINDER("シリンダーメニューを出す"),
    NOTIFICATIONS("通知を出す"),
    MEDIA_PLAY_PAUSE("再生 / 一時停止"),
    MEDIA_NEXT("次の曲・動画"),
    MEDIA_PREV("前の曲・動画"),
    VOLUME_UP("音量を上げる"),
    VOLUME_DOWN("音量を下げる"),
}

/** ホーム画面のボタンの初期の割り当て（Android のゲームパッドのキーコード） */
val DEFAULT_HOME_KEYS: Map<HomePadAction, List<Int>> = mapOf(
    HomePadAction.ROTATE_LEFT to listOf(21),
    HomePadAction.ROTATE_RIGHT to listOf(22),
    HomePadAction.ROTATE_UP to listOf(19),
    HomePadAction.ROTATE_DOWN to listOf(20),
    HomePadAction.LAUNCH to listOf(96, 23, 66),
    HomePadAction.SPIN_LEFT to listOf(104),
    HomePadAction.SPIN_RIGHT to listOf(105),
    HomePadAction.RESET to emptyList(),
    HomePadAction.SEARCH to listOf(99),
    HomePadAction.FOLDERS to listOf(100),
    HomePadAction.RECENT to listOf(102),
    HomePadAction.WIDGETS to listOf(103),
    HomePadAction.SETTINGS to listOf(108),
    HomePadAction.CYLINDER to emptyList(),
    HomePadAction.NOTIFICATIONS to emptyList(),
    HomePadAction.MEDIA_PLAY_PAUSE to emptyList(),
    HomePadAction.MEDIA_NEXT to emptyList(),
    HomePadAction.MEDIA_PREV to emptyList(),
    HomePadAction.VOLUME_UP to emptyList(),
    HomePadAction.VOLUME_DOWN to emptyList(),
)

/** シリンダーメニューに置ける数 */
const val MAX_CYLINDER_ITEMS = 24

/** シリンダーメニューの 1 つの穴（チャンバー）に入れるもの */
@Serializable
data class CylinderItem(
    /** アプリなら AppInfo.key、ショートカットなら null */
    val app: String? = null,
    val action: CylinderAction? = null,
)

/** シリンダーメニューの色 */
enum class CylinderColor(val label: String, val argb: Long) {
    CYAN("シアン", 0xFF4FF5FF),
    PINK("ピンク", 0xFFFF5FD2),
    GREEN("グリーン", 0xFF5CFF9A),
    GOLD("ゴールド", 0xFFFFD25C),
    VIOLET("バイオレット", 0xFFB48CFF),
}

@Serializable
data class CylinderConfig(
    val enabled: Boolean = false,
    /** 反応する所（画面の右上の端）：幅・上からの位置・長さ（dp） */
    val triggerWidthDp: Float = 18f,
    val triggerTopDp: Float = 40f,
    val triggerLengthDp: Float = 140f,
    /** 反応する所をうっすら表示（位置合わせ用） */
    val showTrigger: Boolean = false,
    /** シリンダーの大きさ（画面の高さに対する半径の割合）と縦の位置 */
    val size: Float = 0.62f,
    val centerY: Float = 0.45f,
    val color: CylinderColor = CylinderColor.CYAN,
    val showLabel: Boolean = true,
    /** 何秒さわらないと引っ込むか */
    val autoHideSec: Float = 5f,
    /** シリンダーの外をさわったら引っ込む */
    val closeOnOutside: Boolean = true,
    /** 下から上へ素早くはじいたら引っ込む（OFF なら上へはじいても回るだけ） */
    val closeOnFlickUp: Boolean = true,
    val haptics: Boolean = true,
    /** ホログラムのゆらぎ・走査線を動かす（OFF にすると、さわっている時しか描き直さない） */
    val hologramMotion: Boolean = true,
    /** アイコンを覚えておく（次から速く出る代わりにメモリを使う） */
    val cacheIcons: Boolean = false,
    /** 常駐して安定動作（通知領域に常駐する。OFF だとしばらくすると止められることがある） */
    val keepAlive: Boolean = true,
)

/** メディアパネルのボタン */
enum class MediaButton(val label: String) {
    VOL_DOWN("音量を下げる"),
    PREV("前へ"),
    PLAY_PAUSE("再生 / 一時停止"),
    NEXT("次へ"),
    VOL_UP("音量を上げる"),
    OPEN("再生しているアプリを開く"),
    SEEK_BACK("10秒戻す"),
    SEEK_FWD("10秒進める"),
}

val DEFAULT_MEDIA_BUTTONS = listOf(
    MediaButton.VOL_DOWN, MediaButton.PREV, MediaButton.PLAY_PAUSE,
    MediaButton.NEXT, MediaButton.VOL_UP, MediaButton.OPEN,
)

/** メディアパネルの見た目 */
enum class MediaCardStyle(val label: String) {
    GLASS("ガラス"),
    NEON("ネオン"),
    COMPACT("コンパクト（1行）"),
}

/** メディアパネルの場所 */
enum class MediaCardPlace(val label: String) {
    UNDER_CLOCK("時計の下"),
    ABOVE_DOCK("ドックの上"),
}

/** 最近の画面のタブ */
enum class RecentTab(val label: String) {
    RECENT("最近"),
    TODAY("今日よく使う"),
    INSTALLED("新しく入れた"),
}

enum class RecentSource(val label: String) {
    LAUNCHER("ランチャー"),
    SYSTEM("システム"),
}

enum class FontStyle(val label: String) {
    MONO("等幅"),
    SANS("ゴシック"),
    SERIF("明朝"),
}

enum class OrientationMode(val label: String) {
    PORTRAIT("縦固定"),
    AUTO("自動"),
    LANDSCAPE("横固定"),
}

// ─────────────────────────────────────────────
// 飼育モード（横持ちの時だけ）
// ─────────────────────────────────────────────

enum class PetTheme(val label: String) {
    CASUAL("カジュアル"),
    VAPOR("ヴェイパー"),
    AQUARIUM("アクアリウム"),
    MEADOW("野原"),
    /** 体の中。アプリが微生物の姿になって大腸菌を食べる */
    BODY("体内"),
}

/** 体内テーマでの姿 */
enum class MicrobeStyle(val label: String) {
    PHAGE("T2ファージ"),
    MACROPHAGE("マクロファージ"),
}

/** 目の種類。MIXED は「1 体ずつバラバラ」 */
enum class EyeStyle(val label: String) {
    GOOGLY("ぎょろ目"),
    DOTS("つぶら"),
    ANIME("キラキラ"),
    SMILE("にっこり"),
    SLEEPY("ねむそう"),
    ANGRY("つり目"),
    CYCLOPS("ひとつ目"),
    SPIDER("クモの8つ目"),
    HEART("ハート"),
    STAR("ほし"),
    BUTTON("ボタン"),
    SHADES("サングラス"),
    MIXED("バラバラ"),
}

/** 頭につける物 */
enum class Accessory(val label: String) {
    NONE("なし"),
    RIBBON("リボン"),
    TOPHAT("シルクハット"),
    CROWN("王冠"),
    PARTY("パーティー帽"),
    FLOWER("お花"),
    HEADPHONES("ヘッドホン"),
    ANTENNA("アンテナ"),
    HALO("天使の輪"),
    CAT_EARS("ネコ耳"),
    BEANIE("ニット帽"),
    MIXED("バラバラ"),
}

/** 足の見た目 */
enum class LegStyle(val label: String) {
    THIN("ふつう"),
    HAIRY("もじゃもじゃ"),
    ROBOT("メカ"),
    CANDY("しましま"),
    STUBBY("ずんぐり"),
    MIXED("バラバラ"),
}

/** 足の色 */
enum class LegColor(val label: String) {
    THEME("テーマの色"),
    ICON("アイコンの色"),
    RAINBOW("虹色"),
    MIXED("バラバラ"),
}

/** 置ける家具。※ 保存データに名前で入るので、名前の変更・削除はしないこと */
enum class FurnitureKind(val label: String, val emoji: String, val aquarium: Boolean = false, val outdoor: Boolean = false, val body: Boolean = false) {
    BED("ベッド", "🛏"),
    SOFA("ソファ", "🛋"),
    BALL("ボール", "⚽"),
    PLANT("観葉植物", "🪴"),
    LAMP("ランプ", "💡"),
    RUG("ラグ", "🟪"),
    TOWER("やぐら", "🗼"),
    TV("テレビ", "📺"),
    BOWL("エサ皿", "🥣"),
    PALM("ヤシの木", "🌴"),
    BUST("石膏像", "🗿"),
    ROCK("岩", "🪨", aquarium = true),
    SEAWEED("水草", "🌿", aquarium = true),
    CASTLE("お城", "🏰", aquarium = true),
    CHEST("宝箱", "🧰", aquarium = true),
    CORAL("サンゴ", "🪸", aquarium = true),
    SHELL("貝", "🐚", aquarium = true),
    TREE("木", "🌳", outdoor = true),
    STUMP("切り株", "🪵", outdoor = true),
    MUSHROOM("キノコ", "🍄", outdoor = true),
    TENT("テント", "⛺", outdoor = true),
    SUNFLOWER("ひまわり", "🌻", outdoor = true),
    DOGHOUSE("小屋", "🛖", outdoor = true),
    BLOODCELL("赤血球", "🔴", body = true),
    CELL("細胞", "🧫", body = true),
    DNA("DNA", "🧬", body = true),
    CAPSULE("カプセル", "💊", body = true),
    FOOD_LUMP("食べ物", "🍙", body = true),
    TUMOR("悪性腫瘍", "🟣", body = true),
    BATTERY("電池", "🔋", body = true),
    COIN("コイン", "🪙", body = true),
    MARBLE("ビー玉", "🔮", body = true),
    /** 好きな写真（写真立て） */
    PHOTO("写真", "🖼"),
    /** 好きなウィジェット */
    WIDGET("ウィジェット", "🧩"),
}

/** その部屋（テーマ）に置ける家具か */
fun FurnitureKind.availableIn(room: PetTheme): Boolean = this == FurnitureKind.PHOTO || this == FurnitureKind.WIDGET || when (room) {
    PetTheme.AQUARIUM -> aquarium || this == FurnitureKind.BALL
    PetTheme.MEADOW -> outdoor || this in setOf(FurnitureKind.BALL, FurnitureKind.BOWL, FurnitureKind.RUG, FurnitureKind.ROCK, FurnitureKind.PALM)
    PetTheme.BODY -> body || this in setOf(FurnitureKind.BALL, FurnitureKind.BOWL)
    PetTheme.CASUAL, PetTheme.VAPOR -> !aquarium && !outdoor && !body
}

@Serializable
data class PetConfig(
    /** 横持ちにすると飼育モードになる */
    val enabled: Boolean = true,
    val theme: PetTheme = PetTheme.CASUAL,
    /** 動く速さ */
    val speed: Float = 1f,
    /** 大きさ */
    val scale: Float = 1f,
    /** 飼育モードの最大フレームレート */
    val fps: Int = 30,
    val showNames: Boolean = true,
    /** 画面の回転ロック中でも横向きにする */
    val ignoreRotationLock: Boolean = false,
    /** お腹いっぱいからお腹ペコペコになるまでの時間 */
    val hungerHours: Float = 6f,
    /** 撫でた時などに振動 */
    val haptic: Boolean = true,
    /** 足の本数（片側） */
    val legPairs: Int = 4,
    val eyes: EyeStyle = EyeStyle.MIXED,
    val accessory: Accessory = Accessory.MIXED,
    val legStyle: LegStyle = LegStyle.THIN,
    val legColor: LegColor = LegColor.THEME,
    /** 効果音 */
    val sound: Boolean = true,
    val soundVolume: Float = 0.7f,
    /** マナーモード・サイレント中は鳴らさない */
    val soundRespectSilent: Boolean = true,
    /** 仲間どうしで遊ぶ（おしゃべり・おにごっこ・ダンスなど） */
    val social: Boolean = true,
    /** 気持ちを吹き出しで出す */
    val emotes: Boolean = true,
    /** 体内テーマでの姿 */
    val microbe: MicrobeStyle = MicrobeStyle.PHAGE,
    /** 体内テーマで大腸菌が自然にわく */
    val autoBacteria: Boolean = true,
    /** 左上に操作のヒントを出す */
    val showHints: Boolean = true,
    /** コントローラーがつながっている時、ドローンを出してコントローラーで操縦する */
    val drone: Boolean = true,
)

/** 飼っているアプリ 1 体 */
@Serializable
data class PetEntry(
    val key: String,
    /** 満腹度 0〜1 */
    val fullness: Float = 0.8f,
    /** なつき度 0〜1 */
    val affection: Float = 0.2f,
    /** 最後に様子を保存した時刻（離れていた間にお腹が減る） */
    val lastSeen: Long = 0,
    /** 着せ替え（null = 飼育モードの設定に従う） */
    val eyes: EyeStyle? = null,
    val accessory: Accessory? = null,
    val legStyle: LegStyle? = null,
)

/** 1 体ぶんの見た目（設定と個別の着せ替えから決まる） */
data class PetLook(val eyes: EyeStyle, val accessory: Accessory, val legStyle: LegStyle, val legColor: LegColor)

/** 「バラバラ」の時はアプリごとに決まった物を選ぶ（毎回変わらないように） */
private fun <T : Enum<T>> pick(global: T, own: T?, mixed: T, all: List<T>, key: String, salt: Int): T {
    val v = own?.takeIf { it != mixed } ?: global
    if (v != mixed) return v
    val pool = all.filter { it != mixed }
    return pool[Math.floorMod(key.hashCode() * 31 + salt, pool.size)]
}

fun PetConfig.lookFor(e: PetEntry?, key: String): PetLook = PetLook(
    eyes = pick(eyes, e?.eyes, EyeStyle.MIXED, EyeStyle.entries, key, 1),
    accessory = pick(accessory, e?.accessory, Accessory.MIXED, Accessory.entries, key, 7),
    legStyle = pick(legStyle, e?.legStyle, LegStyle.MIXED, LegStyle.entries, key, 13),
    legColor = pick(legColor, null, LegColor.MIXED, LegColor.entries, key, 29),
)

/** 置いた家具。位置は画面に対する割合（0〜1） */
@Serializable
data class FurnitureItem(
    val id: String,
    val kind: FurnitureKind = FurnitureKind.BALL,
    val x: Float = 0.5f,
    val y: Float = 0.5f,
    /** どの部屋に置いたか（カジュアル/ヴェイパーとアクアリウムで別） */
    val room: PetTheme = PetTheme.CASUAL,
    /** 大きさ（1 = ふつう） */
    val scale: Float = 1f,
    /** 写真：アプリ内に保存した画像のファイル名 */
    val photo: String = "",
    /** ウィジェット */
    val widget: WidgetItem? = null,
    /** ウィジェットの大きさ（dp）。0 ならウィジェットの標準の大きさ */
    val wDp: Float = 0f,
    val hDp: Float = 0f,
)

const val MAX_PETS = 10
const val MAX_FURNITURE = 30

/**
 * ランチャーの全設定。値を追加する場合はデフォルト値を必ず付ける
 * （古いバックアップやバージョンから読み込んでも壊れないように）。
 */
@Serializable
data class LauncherSettings(
    // ── スフィア ──
    val sphereLayout: SphereLayout = SphereLayout.SPHERE,
    val sphereSize: Float = 0.85f,
    val iconSizeDp: Float = 54f,
    val perspective: Float = 0.55f,
    val depthFade: Float = 0.7f,
    val depthScale: Float = 0.55f,
    val dragSensitivity: Float = 1f,
    val inertia: Float = 0.85f,
    val autoRotate: Boolean = true,
    val autoRotateSpeed: Float = 0.25f,
    val autoRotateTilt: Float = 18f,
    val autoRotateResumeSec: Float = 2.5f,
    val reverseAutoRotate: Boolean = false,
    val labelMode: LabelMode = LabelMode.FRONT,
    val labelSizeSp: Float = 11f,
    val iconShape: IconShape = IconShape.CIRCLE,
    /** アイコンパック（パッケージ名。空なら使わない） */
    val iconPack: String = "",
    /** アイコンパックに無いアプリにも、パックの背景や枠を付ける */
    val iconPackFallback: Boolean = true,
    val iconStyle: IconStyle = IconStyle.NORMAL,
    val iconGlow: Boolean = true,
    val glowIntensity: Float = 0.6f,
    val iconRing: Boolean = true,
    val sortOrder: SortOrder = SortOrder.NAME,
    val shuffleSeed: Int = 0,
    val wireframe: Boolean = true,
    val wireframeOpacity: Float = 0.35f,
    val pinchToZoom: Boolean = true,
    val tapBounce: Boolean = true, // v2 までの項目。v3 からは tapEffect に移行
    val launchZoom: Boolean = true,
    val entranceAnim: Boolean = true,
    val focusFrontIcon: Boolean = true,
    val haptics: Boolean = true,
    val sphereMaxApps: Int = 80,

    // ── 四隅ボタン ──
    val cornerTopLeft: CornerAction = CornerAction.RECENT,
    val cornerTopRight: CornerAction = CornerAction.SEARCH,
    val cornerBottomLeft: CornerAction = CornerAction.FOLDERS,
    val cornerBottomRight: CornerAction = CornerAction.WIDGETS,
    val cornerSizeDp: Float = 54f,
    val cornerOpacity: Float = 0.95f,
    val cornerSpread: Float = 1f,
    val cornerLabels: Boolean = true,
    val cornerFloat: Boolean = true,
    val cornerFloatAmount: Float = 0.5f,
    val cornerFloatSpeed: Float = 1f,
    val cornerGlow: Boolean = true,

    // ── 見た目 ──
    val palette: PalettePreset = PalettePreset.VAPORWAVE,
    val fontStyle: FontStyle = FontStyle.MONO,
    val scanlines: Boolean = true,
    val scanlineIntensity: Float = 0.12f,
    val vignette: Boolean = true,
    val chromaticText: Boolean = true,
    val animSpeed: Float = 1f,
    val panelAnim: PanelAnim = PanelAnim.ZOOM,
    val panelOpacity: Float = 0.9f,
    val windowChrome: Boolean = true,

    // ── 壁紙 ──
    val wallpaperType: WallpaperType = WallpaperType.VAPOR_GRID,
    val wallpaperImageVersion: Long = 0L,
    val wallpaperDim: Float = 0.15f,
    val wallpaperBlur: Float = 0f,
    val gridSpeed: Float = 1f,
    val showSun: Boolean = true,
    val showStars: Boolean = true,
    val showMountains: Boolean = true,
    val sunStripes: Boolean = true,
    val solidColor: Long = 0xFF1A0033,
    val gradientAngle: Float = 90f,
    val mazeCellDp: Float = 26f, // v3 の項目。v4 からは maze.cellDp
    val glitchIntensity: Float = 0.5f, // v3 の項目。v4 からは glitch.intensity
    val vapor: VaporConfig = VaporConfig(),
    val underwater: UnderwaterConfig = UnderwaterConfig(),
    val maze: MazeConfig = MazeConfig(),
    val glitch: GlitchConfig = GlitchConfig(),
    val matrix: MatrixConfig = MatrixConfig(),
    val starfield: StarfieldConfig = StarfieldConfig(),
    val lava: LavaConfig = LavaConfig(),
    val aurora: AuroraConfig = AuroraConfig(),
    val life: LifeConfig = LifeConfig(),
    val mirror: MirrorConfig = MirrorConfig(),
    val camera: CameraConfig = CameraConfig(),
    val cylinder: CylinderConfig = CylinderConfig(),
    val controller: ControllerConfig = ControllerConfig(),
    val gradientAnimate: Boolean = true,

    // ── 時計 ──
    val showClock: Boolean = true, // v4 までの項目。v5 からは topSlot
    /** 時計の位置に表示するもの */
    val topSlot: TopSlot = TopSlot.CLOCK,
    /** 時計の位置のウィジェットの高さ */
    val topWidgetHeightDp: Float = 150f,
    /** ジェスチャーで出すウィジェットの高さ（グリッドのマス数） */
    val popupWidgetRows: Int = 5,
    val clock24h: Boolean = true,
    val showSeconds: Boolean = false,
    val showDate: Boolean = true,
    val clockStyle: ClockStyle = ClockStyle.NEON,
    /** 動画や音楽を再生している時、時計の下にメディアの操作パネルを出す（「通知へのアクセス」が必要） */
    val mediaCard: Boolean = true,
    val mediaCardArt: Boolean = true,
    /** メディアパネルに並べるボタン（この順で並ぶ） */
    val mediaButtons: List<MediaButton> = DEFAULT_MEDIA_BUTTONS,
    val mediaCardStyle: MediaCardStyle = MediaCardStyle.GLASS,
    val mediaCardPlace: MediaCardPlace = MediaCardPlace.UNDER_CLOCK,
    /** ボタンの大きさ（倍率） */
    val mediaButtonScale: Float = 1f,
    /** パネルとボタンの色（0 = テーマのピンク） */
    val mediaCardColor: Long = 0L,
    /** パネルの背景の濃さ */
    val mediaCardOpacity: Float = 1f,
    val mediaShowTitle: Boolean = true,
    /** 再生位置のバー（タップでその位置へ） */
    val mediaShowProgress: Boolean = true,
    /** 「通知へのアクセス」が無くても、音が鳴っていればボタンだけのパネルを出す */
    val mediaWithoutAccess: Boolean = true,
    /** 一時停止してから何分間パネルを残すか（0 = すぐ消す） */
    val mediaKeepMinutes: Float = 10f,
    /** パネルの右上に、タップで開く/畳むボタンを出す */
    val mediaToggleButton: Boolean = true,
    /** 畳んでいる（1 行だけ） */
    val mediaCollapsed: Boolean = false,
    val clockScale: Float = 1f,
    val clockTapOpensAlarm: Boolean = true, // v1 の項目。v2 からは clockTapAction に移行
    val clockTapAction: GestureAction = GestureAction.ALARM,

    // ── 検索 ──
    val searchAutoKeyboard: Boolean = true,
    val searchPackageNames: Boolean = false,
    val searchEnterLaunches: Boolean = true,
    val searchWebFallback: Boolean = true,
    val searchColumns: Int = 4,
    val searchShowHidden: Boolean = false,

    // ── 最近 ──
    val recentSource: RecentSource = RecentSource.LAUNCHER,
    val recentCount: Int = 15,
    val recentShowTime: Boolean = true,
    /** 最近の画面で最後に選んでいたタブ（閉じても覚えておく） */
    val recentTab: RecentTab = RecentTab.RECENT,

    // ── フォルダ ──
    val folderColumns: Int = 4,
    val folderShowLabels: Boolean = true,

    // ── ドック ──
    val showDock: Boolean = true,
    val dockIconSizeDp: Float = 50f,
    /** 背景を付ける（OFF なら透明でアイコンだけ） */
    val dockGlass: Boolean = true,
    val dockPosition: DockPosition = DockPosition.BOTTOM,
    /** 画面の端（下または上）からの距離と、左右の余白（dp） */
    val dockMarginDp: Float = 10f,
    val dockSideMarginDp: Float = 16f,
    val dockAlign: DockAlign = DockAlign.SPREAD,
    /** アイコンの間隔（均等以外の並べ方の時） */
    val dockIconGapDp: Float = 14f,
    /** 背景の色（0 ならテーマ色のグラデーション）と濃さ */
    val dockColor: Long = 0L,
    val dockOpacity: Float = 1f,
    val dockBorder: Boolean = true,
    val dockCornerDp: Float = 22f,
    /** 背景の内側の上下の余白（dp） */
    val dockPaddingDp: Float = 10f,
    val dockShowLabels: Boolean = false,
    val dockStyle: DockStyle = DockStyle.CLASSIC,
    /** XP風：右側に並べるもの（この順で並ぶ） */
    val xpTray: List<TrayItem> = listOf(TrayItem.NOTIFICATIONS, TrayItem.BATTERY, TrayItem.CLOCK),
    val xpStartLabel: String = "スタート",
    /** スタートボタンの絵を、Windows の旗ではなくこのアプリのアイコンにする */
    val xpStartAppIcon: Boolean = false,
    val xpTheme: XpTheme = XpTheme.BLUE,
    /** タスクバーの高さ・ピン留めアイコンの大きさ（dp）・スタートボタンの大きさ（倍） */
    val xpBarHeightDp: Float = 46f,
    val xpIconSizeDp: Float = 28f,
    val xpStartScale: Float = 1f,
    /** スタートボタンの色（0 なら XP の緑）と形 */
    val xpStartColor: Long = 0L,
    val xpStartShape: StartShape = StartShape.XP,
    /** スタートメニュー：ピン留め（ドックのアプリ）・よく使うアプリとその数・ユーザー名の欄・右側の項目・ロック/電源・高さ */
    val xpMenuShowPinned: Boolean = false,
    val xpMenuShowFrequent: Boolean = true,
    val xpMenuFrequentCount: Int = 8,
    val xpMenuShowUser: Boolean = true,
    val xpMenuUserAppIcon: Boolean = false,
    val xpMenuItems: List<XpMenuItem> = XpMenuItem.entries.toList(),
    val xpMenuShowPower: Boolean = true,
    val xpMenuHeightDp: Float = 380f,
    /** ドックが画面の下にある時、ドックの下（ナビゲーションバーの部分など）の隙間をドックの色で埋める */
    val dockFillBottom: Boolean = false,
    val xpUserName: String = "ユーザー",

    // ── ジェスチャー ──
    val doubleTapAction: GestureAction = GestureAction.NOTIFICATIONS,
    val longPressAction: GestureAction = GestureAction.SETTINGS,
    val swipeDownAction: GestureAction = GestureAction.NOTIFICATIONS,
    val swipeUpAction: GestureAction = GestureAction.SEARCH,
    val swipeLeftAction: GestureAction = GestureAction.NONE,
    val swipeRightAction: GestureAction = GestureAction.NONE,
    val twoFingerDownAction: GestureAction = GestureAction.QUICK_SETTINGS,
    val twoFingerUpAction: GestureAction = GestureAction.WIDGETS,
    val homeButtonAction: GestureAction = GestureAction.SPIN_SPHERE,
    /** LAUNCH_APP 用: GestureSlot 名 → アプリのキー */
    val gestureApps: Map<String, String> = emptyMap(),

    // ── Shizuku でしっかりメモリ解放・キャッシュ削除 ──
    /** Shizuku が使える時は、メモリ解放を Shizuku の権限でしっかり行う */
    val deepBoost: Boolean = true,
    /** メモリ解放の時、裏で動いているアプリを強制停止もする（通知やアラームが止まることがある。初期値 OFF） */
    val boostForceStop: Boolean = false,
    /** メモリ解放で止めないアプリ（パッケージ名） */
    val boostKeepApps: List<String> = emptyList(),
    /** メモリ解放と一緒に全アプリのキャッシュも消す */
    val boostWithCache: Boolean = false,

    // ── 通知バッジ（通知へのアクセス許可が必要） ──
    val showBadges: Boolean = true,
    val badgeShowCount: Boolean = true,

    // ── エフェクト ──
    /** ゴムのようにビヨンビヨン（0 = OFF） */
    val rubber: Float = 0.45f,
    /** 弾み（大きいほど揺れが長く続く） */
    val rubberBounce: Float = 0.6f,
    /** 伸び縮みの強さ */
    val rubberStretch: Float = 0.5f,
    /** どこまで遅れてついてくるか（アイコン何個ぶん） */
    val rubberMaxLag: Float = 0.8f,
    /** ボタンやタイルも弾ませる */
    val rubberButtons: Boolean = true,
    /** 回転が速いほど揺れを抑える（裏返り防止） */
    val rubberSpeedLimit: Boolean = true,
    val glowSize: Float = 1f,
    val glowAll: Boolean = false,
    val glowPulse: Boolean = false,
    val trailStyle: TrailStyle = TrailStyle.NEON,
    val trailSpacing: Float = 0.5f,
    val tapEffect: TapEffect = TapEffect.JELLY,
    val tapParticles: Boolean = true,
    val iconFloat: Float = 0f,
    val trailLength: Float = 0f,
    val rainbowGlow: Boolean = false,
    /** 奥のアイコンをぼかす（被写界深度、Android 12+） */
    val dofBlur: Float = 0.35f,
    /** パネルを開いた時に後ろをぼかす（Android 12+） */
    val panelBlur: Boolean = true,
    val filmGrain: Float = 0f,
    val vhsTracking: Boolean = false,
    val glitchOverlay: Boolean = false,

    // ── 充電アニメーション ──
    val chargeAnim: Boolean = true,
    val chargeStyle: ChargeStyle = ChargeStyle.BATTERY,
    val chargeDurationSec: Float = 3.5f,
    val chargeOnUnplug: Boolean = false,
    val chargeHaptic: Boolean = true,

    // ── 飼育モード ──
    val pet: PetConfig = PetConfig(),

    // ── 軽量化 ──
    /** ぼかし・残像・粒・画面エフェクトなど重い演出をまとめて止める */
    val liteMode: Boolean = false,
    /** 電池が少なくなったら（充電していない時）自動で軽量モードにする */
    val batterySaver: Boolean = true,
    val batterySaverLevel: Int = 30,

    // ── ユーザー補助を嫌がるアプリ ──
    /**
     * 下のアプリを開いている間だけユーザー補助を自動で OFF にする（予備の仕組み。初期値は OFF）。
     * ON の間は、そのアプリの画面の切り替わりだけを受け取って、開いたことに気づく
     */
    val a11yPauseEnabled: Boolean = false,
    /** 開いている間だけユーザー補助を自動で OFF にするアプリ（パッケージ名）。PayPay など */
    val a11yPauseApps: List<String> = listOf(PAYPAY_PACKAGE),
    /** ホーム画面に戻ったら自動で ON に戻す（「安全な設定の書き込み」の許可が必要） */
    val a11yAutoResume: Boolean = true,
    /** ON なのに「動作していません」になったユーザー補助を、ホーム画面に戻った時に自動で入れ直す（「安全な設定の書き込み」の許可が必要） */
    val a11yAutoRepair: Boolean = true,
    /** 描画の最大フレームレート（0 = 制限なし＝画面の最大。144Hz の端末だと 144fps になり発熱する） */
    val fpsLimit: Int = 60,
    /** 何秒操作しないと動く壁紙と自動回転を止めるか（0 = 止めない） */
    val idleSleepSec: Float = 0f,

    // ── ウィジェット画面 ──
    val widgetFrame: Boolean = true,
    val widgetGrid: Boolean = true,

    // ── システム ──
    val hideStatusBar: Boolean = false,
    val hideNavBar: Boolean = false,
    val orientation: OrientationMode = OrientationMode.PORTRAIT,
)

@Serializable
data class Folder(
    val id: String,
    val name: String,
    val colorIndex: Int = 0,
    val apps: List<String> = emptyList(),
)

@Serializable
data class RecentEntry(val key: String, val time: Long)

/**
 * 画面に置いたウィジェット 1 つ。位置とサイズは [WIDGET_COLUMNS] 列のグリッド単位。
 */
@Serializable
data class WidgetItem(
    val id: String,
    val kind: WidgetKind = WidgetKind.SYSTEM,
    /** Android ウィジェットの ID（SYSTEM のみ） */
    val appWidgetId: Int = -1,
    /** "package/class"。別端末へ復元した時に作り直すために保存しておく */
    val provider: String = "",
    val x: Int = 0,
    val y: Int = 0,
    val w: Int = 4,
    val h: Int = 2,
    /** メモの内容など */
    val text: String = "",
)

const val WIDGET_COLUMNS = 8

/** ディスクに保存されるランチャーの全状態 */
@Serializable
data class LauncherData(
    val settings: LauncherSettings = LauncherSettings(),
    val sphereApps: List<String> = emptyList(),
    val sphereInitialized: Boolean = false,
    /** スフィアを自分で並べたことがある（sphereApps の並びがその順） */
    val sphereCustomized: Boolean = false,
    val folders: List<Folder> = emptyList(),
    val dockApps: List<String> = emptyList(),
    val hiddenApps: Set<String> = emptySet(),
    val recent: List<RecentEntry> = emptyList(),
    val launchCounts: Map<String, Int> = emptyMap(),
    /** 今日（[dailyLaunchDay]）起動した回数。日付が変わったら数え直す */
    val dailyLaunches: Map<String, Int> = emptyMap(),
    /** [dailyLaunches] を数えている日（1970-01-01 からの日数） */
    val dailyLaunchDay: Long = 0L,
    /** ブラウザの「ホーム画面に追加」などのショートカット */
    val pinnedShortcuts: List<PinnedShortcut> = emptyList(),
    /** コントローラーのボタン・コマンド */
    val padBindings: List<PadBinding> = emptyList(),
    /** ユーザー補助を一時的に OFF にした原因のアプリ（空なら OFF にしていない） */
    val a11yPausedFor: String = "",
    /** そのとき OFF にしたユーザー補助（"gesture" / "controller"） */
    val a11yPausedServices: List<String> = emptyList(),
    /** アプリごとのアイコン・名前の変更（キー → 変更内容） */
    val iconOverrides: Map<String, IconOverride> = emptyMap(),
    /** シリンダーメニューに並べるもの（上から時計回り） */
    val cylinderItems: List<CylinderItem> = listOf(
        CylinderItem(action = CylinderAction.HOME),
        CylinderItem(action = CylinderAction.NOTIFICATIONS),
        CylinderItem(action = CylinderAction.FLASHLIGHT),
        CylinderItem(action = CylinderAction.CAMERA),
        CylinderItem(action = CylinderAction.SEARCH),
        CylinderItem(action = CylinderAction.RECENT),
    ),
    val widgets: List<WidgetItem> = emptyList(),
    /** 時計の位置に表示するウィジェット */
    val topWidget: WidgetItem? = null,
    /** ジェスチャーで呼び出すウィジェット（GestureSlot 名 → ウィジェット） */
    val gestureWidgets: Map<String, WidgetItem> = emptyMap(),
    /** 飼育モードで飼っているアプリ（最大 [MAX_PETS]） */
    val pets: List<PetEntry> = emptyList(),
    /** 飼育モードに置いた家具 */
    val furniture: List<FurnitureItem> = emptyList(),
    /**
     * 保存形式のバージョン。v1（最初のリリース）にはこの項目が無いので、
     * 読み込み時に無ければ 1 として扱いマイグレーションする。
     */
    val dataVersion: Int = 1,
)
