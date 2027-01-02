package app.pangyi.android.core

import android.content.Context
import android.content.SharedPreferences
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

@Serializable
data class MuseumExhibit(
    val id: String,
    val hallId: String,
    val code: String,
    val titleZh: String,
    val labelRu: String,
    val labelZh: String,
    val era: String = ""
)

@Serializable
data class MuseumHall(
    val id: String,
    val order: Int,
    val titleZh: String,
    val titleRu: String,
    val summaryZh: String = "",
    val summaryRu: String = "",
    val exhibits: List<MuseumExhibit> = emptyList()
)

@Serializable
data class MuseumExhibition(
    val version: Int = 1,
    val exhibitionId: String = "exhibition-northern-collection",
    val titleZh: String,
    val titleRu: String,
    val halls: List<MuseumHall>
) {
    companion object {
        fun defaultOffline(): MuseumExhibition = MuseumExhibition(
            version = 1,
            exhibitionId = "exhibition-northern-collection",
            titleZh = "极地艺术与器物 · 三厅离线导览",
            titleRu = "Се́верная колле́кция · Офла́йн-гид (3 за́ла)",
            halls = listOf(
                MuseumHall(
                    id = "hall-1",
                    order = 1,
                    titleZh = "第一厅 · 古代陶器",
                    titleRu = "Зал 1 · Дре́вняя кера́мика",
                    summaryZh = "展示北方河谷出土的实用陶罐与彩绘器皿。",
                    summaryRu = "Бытова́я и расписна́я кера́мика се́верных речны́х доли́н.",
                    exhibits = listOf(
                        MuseumExhibit("ex-1-1", "hall-1", "H1-01", "双耳彩绘陶壶", "Гли́няный кувши́н с дву́мя ру́чками и геометри́ческим орна́ментом (XII век).", "十二世纪带几何纹样的双耳陶壶。", "XII век"),
                        MuseumExhibit("ex-1-2", "hall-1", "H1-02", "冬夜陶油灯", "Керами́ческая ма́сляная ла́мпа для до́лгих зи́мних вечеро́в.", "漫长冬夜使用的陶瓷油灯。", "XIII век")
                    )
                ),
                MuseumHall(
                    id = "hall-2",
                    order = 2,
                    titleZh = "第二厅 · 冬日油画",
                    titleRu = "Зал 2 · Зи́мняя жи́вопись",
                    summaryZh = "集中呈现冰河、雪松与北方港口题材的布面油画。",
                    summaryRu = "Пейза́жи се́верных рек, засне́женных лесо́в и зи́мних порто́в.",
                    exhibits = listOf(
                        MuseumExhibit("ex-2-1", "hall-2", "H2-01", "冰封河岸的晨雾", "У́тренний тума́н над замёрзшим бе́регом ре́ки. Холст, ма́сло.", "冰封河岸上的晨雾，布面油画。", "1894 г."),
                        MuseumExhibit("ex-2-2", "hall-2", "H2-02", "雪夜灯塔", "Свет маяка́ сквозь янва́рскую мете́ль на Бе́лом мо́ре.", "白海一月暴雪中的灯塔微光。", "1908 г.")
                    )
                ),
                MuseumHall(
                    id = "hall-3",
                    order = 3,
                    titleZh = "第三厅 · 传统乐器",
                    titleRu = "Зал 3 · Музыка́льные инструме́нты",
                    summaryZh = "收录巴拉莱卡琴、古斯里琴与冬日民谣手稿。",
                    summaryRu = "Балала́йки, гу́сли и рукопи́сные но́ты наро́дных пе́сен.",
                    exhibits = listOf(
                        MuseumExhibit("ex-3-1", "hall-3", "H3-01", "枫木三角巴拉莱卡琴", "Конце́ртная балала́йка из клёна с инкруста́цией перламу́тром.", "镶嵌珍珠母的枫木音乐会巴拉莱卡琴。", "1912 г."),
                        MuseumExhibit("ex-3-2", "hall-3", "H3-02", "十二弦翼形古斯里琴", "Двена́дцатиструнные крылови́дные гу́сли се́верной рабо́ты.", "北方工匠制作的十二弦翼形古斯里琴。", "1886 г.")
                    )
                )
            )
        )
    }
}

data class MuseumFavoriteEntry(
    val exhibit: MuseumExhibit,
    val hallTitleZh: String,
    val hallTitleRu: String,
    val isHallClosed: Boolean,
    val favoriteOrder: Int
)

@Serializable
data class MuseumGuideSnapshot(
    val favoriteExhibitIds: List<String> = emptyList(),
    val closedHallIds: Set<String> = emptySet(),
    val currentHallId: String = "hall-1"
)

data class MuseumGuideUiState(
    val snapshot: MuseumGuideSnapshot,
    val orderedHalls: List<MuseumHall>,
    val openHalls: List<MuseumHall>,
    val currentHall: MuseumHall?,
    val favorites: List<MuseumFavoriteEntry>
)

interface MuseumGuidePersistence {
    fun read(): String?
    fun write(raw: String)
}

class SharedPrefsMuseumPersistence(private val prefs: SharedPreferences, private val key: String = "museum_guide_v1") : MuseumGuidePersistence {
    override fun read(): String? = prefs.getString(key, null)
    override fun write(raw: String) {
        prefs.edit().putString(key, raw).apply()
    }
}

class InMemoryMuseumPersistence(var backing: String? = null) : MuseumGuidePersistence {
    override fun read(): String? = backing
    override fun write(raw: String) { backing = raw }
}

class MuseumGuideStore(
    val exhibition: MuseumExhibition = MuseumExhibition.defaultOffline(),
    private val persistence: MuseumGuidePersistence = InMemoryMuseumPersistence()
) {
    private val json = Json { ignoreUnknownKeys = true }

    var snapshot: MuseumGuideSnapshot = loadSnapshot()
        private set

    init {
        ensureCurrentHallIsOpen()
    }

    private fun loadSnapshot(): MuseumGuideSnapshot {
        val raw = persistence.read() ?: return MuseumGuideSnapshot(
            currentHallId = exhibition.halls.minByOrNull { it.order }?.id ?: "hall-1"
        )
        return runCatching { json.decodeFromString<MuseumGuideSnapshot>(raw) }
            .getOrElse { MuseumGuideSnapshot(currentHallId = exhibition.halls.minByOrNull { it.order }?.id ?: "hall-1") }
    }

    val orderedHalls: List<MuseumHall>
        get() = exhibition.halls.sortedBy { it.order }

    val activeTourHalls: List<MuseumHall>
        get() = orderedHalls.filter { it.id !in snapshot.closedHallIds }

    val currentHall: MuseumHall?
        get() = activeTourHalls.firstOrNull { it.id == snapshot.currentHallId } ?: activeTourHalls.firstOrNull()

    fun isHallClosed(hallId: String): Boolean = hallId in snapshot.closedHallIds
    fun isFavorited(exhibitId: String): Boolean = exhibitId in snapshot.favoriteExhibitIds

    fun toggleFavorite(exhibitId: String): MuseumGuideSnapshot {
        val next = snapshot.favoriteExhibitIds.toMutableList()
        if (!next.remove(exhibitId)) {
            next.add(exhibitId)
        }
        snapshot = snapshot.copy(favoriteExhibitIds = next)
        persist()
        return snapshot
    }

    fun setHallClosed(hallId: String, closed: Boolean): MuseumGuideSnapshot {
        val nextClosed = snapshot.closedHallIds.toMutableSet()
        if (closed) nextClosed.add(hallId) else nextClosed.remove(hallId)
        snapshot = snapshot.copy(closedHallIds = nextClosed)
        ensureCurrentHallIsOpen()
        persist()
        return snapshot
    }

    fun selectHall(hallId: String): MuseumGuideSnapshot {
        if (hallId in snapshot.closedHallIds) return snapshot
        if (orderedHalls.none { it.id == hallId }) return snapshot
        snapshot = snapshot.copy(currentHallId = hallId)
        persist()
        return snapshot
    }

    fun advanceToNextOpenHall(): MuseumHall? {
        val open = activeTourHalls
        if (open.isEmpty()) return null
        val curIdx = open.indexOfFirst { it.id == snapshot.currentHallId }
        val next = if (curIdx >= 0) open[(curIdx + 1) % open.size] else open[0]
        snapshot = snapshot.copy(currentHallId = next.id)
        persist()
        return next
    }

    val orderedFavoriteEntries: List<MuseumFavoriteEntry>
        get() {
            val hallMap = exhibition.halls.associateBy { it.id }
            val exhibitMap = exhibition.halls.flatMap { it.exhibits }.associateBy { it.id }
            return snapshot.favoriteExhibitIds.mapIndexedNotNull { index, exhibitId ->
                val exhibit = exhibitMap[exhibitId] ?: return@mapIndexedNotNull null
                val hall = hallMap[exhibit.hallId] ?: return@mapIndexedNotNull null
                MuseumFavoriteEntry(
                    exhibit = exhibit,
                    hallTitleZh = hall.titleZh,
                    hallTitleRu = hall.titleRu,
                    isHallClosed = hall.id in snapshot.closedHallIds,
                    favoriteOrder = index + 1
                )
            }
        }


    fun uiStateFor(state: MuseumGuideSnapshot): MuseumGuideUiState {
        val ordered = exhibition.halls.sortedBy { it.order }
        val open = ordered.filter { it.id !in state.closedHallIds }
        val current = open.firstOrNull { it.id == state.currentHallId } ?: open.firstOrNull()
        val hallMap = exhibition.halls.associateBy { it.id }
        val exhibitMap = exhibition.halls.flatMap { it.exhibits }.associateBy { it.id }
        val favs = state.favoriteExhibitIds.mapIndexedNotNull { index, exhibitId ->
            val exhibit = exhibitMap[exhibitId] ?: return@mapIndexedNotNull null
            val hall = hallMap[exhibit.hallId] ?: return@mapIndexedNotNull null
            MuseumFavoriteEntry(
                exhibit = exhibit,
                hallTitleZh = hall.titleZh,
                hallTitleRu = hall.titleRu,
                isHallClosed = hall.id in state.closedHallIds,
                favoriteOrder = index + 1
            )
        }
        return MuseumGuideUiState(
            snapshot = state,
            orderedHalls = ordered,
            openHalls = open,
            currentHall = current,
            favorites = favs
        )
    }

    private fun ensureCurrentHallIsOpen() {
        if (snapshot.currentHallId in snapshot.closedHallIds) {
            val fallback = activeTourHalls.firstOrNull()
            if (fallback != null) {
                snapshot = snapshot.copy(currentHallId = fallback.id)
            }
        }
    }

    private fun persist() {
        persistence.write(json.encodeToString(snapshot))
    }

    companion object {
        fun fromContext(context: Context): MuseumGuideStore {
            val json = Json { ignoreUnknownKeys = true }
            val exhibition = runCatching {
                context.assets.open("offline_data/museum-guide.json").bufferedReader().use {
                    json.decodeFromString<MuseumExhibition>(it.readText())
                }
            }.getOrElse { MuseumExhibition.defaultOffline() }
            val prefs = context.getSharedPreferences("pangyi_museum_guide", Context.MODE_PRIVATE)
            return MuseumGuideStore(exhibition, SharedPrefsMuseumPersistence(prefs))
        }
    }
}
