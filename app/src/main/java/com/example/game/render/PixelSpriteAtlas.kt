package com.example.game.render

import android.content.Context
import android.content.res.Resources
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.annotation.DrawableRes
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import com.example.R
import com.example.game.catalog.EquipRarity
import com.example.game.catalog.EquipSlot
import com.example.game.catalog.HeroCatalog
import com.example.game.catalog.PetSpec
import com.example.game.catalog.SkillRarity
import com.example.game.catalog.WeaponOrnamentKind
import com.example.game.catalog.WeaponRarity
import com.example.game.catalog.WeaponTemplate
import com.example.game.engine.BulletVisualKind

enum class EnemyKind {
    CYBER_DRONE,
    SPIRE_CULTIST,
    CRIMSON_SLIME,
    RAIL_SNIPER,
    VOID_KNIGHT,
    FROST_ELEMENTAL,
    VENOM_SPIDER,
    MECHA_TURRET,
    SHADOW_ASSASSIN,
    GOBLIN_BOMBER,
    ABYSS_NECROMANCER,
    SHIELD_JUGGERNAUT,
    MAGMA_GEOMANCER,
    FROST_WEAVER,
    ELITE_VALKYRIE,
    BOSS_OVERLORD,
    BOSS_CRIMSON_EMPRESS,
    BOSS_VOID_ARCHITECT,
    // Restored legacy fine-pixel Elite Bosses (from f7f94ca)
    ELITE_LEGACY_VOID_KNIGHT,
    ELITE_LEGACY_FROST_LORD,
    ELITE_LEGACY_MECHA_TITAN,
    ELITE_LEGACY_SHADOW_REAPER,
    ELITE_LEGACY_ABYSS_LICH,
    ELITE_LEGACY_IRON_JUGGERNAUT,
    // Brand-new Elite Bosses
    ELITE_VENOM_MATRIARCH,
    ELITE_SOLAR_INQUISITOR,
    ELITE_STORM_VALKYRIE,
    // Sovereign Overlord Bosses (Campaign F8 & Endless F10/F20/F30/F40...)
    OVERLORD_SERAPH_AURELIA,
    OVERLORD_ABYSS_SELENE,
    OVERLORD_ASTRAL_CHRONOS,
    // v1.4 New Monsters, Elite Bosses & Sovereign Overlord
    TENTACLE_HORROR,
    CRYSTAL_MIMIC,
    PLASMA_JELLYFISH,
    CLOCKWORK_SCARAB,
    PHANTOM_LANTERN,
    ELITE_CRYSTAL_DUCHESS,
    ELITE_BLOOD_ALCHEMIST,
    OVERLORD_PHANTOM_NYX
}

/**
 * Loads and caches high-detail transparent pixel-art PNG sprites (all 20 custom-outfit unarmed heroine skins
 * with 5-pose animation strips, 4 anime-girl pets + 12 skins, 17+ weapons, and 18 enemies/bosses)
 * with zero per-frame allocations.
 */
object PixelSpriteAtlas {
    @Volatile
    private var appResources: Resources? = null

    private val drawableCache = HashMap<Int, ImageBitmap>()
    private val animFramesCache = HashMap<Int, List<ImageBitmap>>()
    private val propCache = HashMap<String, ImageBitmap>()
    private val biomeFloorCache = HashMap<String, List<ImageBitmap>>()
    private val biomeObstacleCache = HashMap<String, ImageBitmap>()
    private val equipIconCache = HashMap<Pair<EquipSlot, EquipRarity>, ImageBitmap>()
    private val bulletPaletteCache = HashMap<String, ImageBitmap>()
    private val enemyFilterCache = HashMap<EnemyKind, ColorFilter?>()

    /** Pure crisp white impact flash for hit-feedback on enemies. */
    val hitFlashWhiteFilter: ColorFilter = ColorFilter.tint(Color(0xF0FFFFFF), BlendMode.SrcAtop)

    /** Crimson bleed flash when player takes hull/HP damage. */
    val hitFlashCrimsonFilter: ColorFilter = ColorFilter.tint(Color(0xB8FF1A40), BlendMode.SrcAtop)

    private val fallbackPixel: ImageBitmap by lazy {
        Bitmap.createBitmap(intArrayOf(0x00000000), 1, 1, Bitmap.Config.ARGB_8888).asImageBitmap()
    }

    fun init(context: Context) {
        if (appResources == null) {
            appResources = context.applicationContext.resources
        }
    }

    private fun loadDrawable(@DrawableRes resId: Int): ImageBitmap {
        synchronized(drawableCache) {
            drawableCache[resId]?.let { return it }
            val res = appResources ?: return fallbackPixel
            val opts = BitmapFactory.Options().apply {
                inScaled = false
                inPreferredConfig = Bitmap.Config.ARGB_8888
            }
            val decoded = BitmapFactory.decodeResource(res, resId, opts) ?: return fallbackPixel
            val img = decoded.asImageBitmap()
            drawableCache[resId] = img
            return img
        }
    }

    private fun loadAnimFrames(@DrawableRes sheetResId: Int): List<ImageBitmap> {
        synchronized(animFramesCache) {
            animFramesCache[sheetResId]?.let { return it }
            val res = appResources ?: return listOf(fallbackPixel, fallbackPixel, fallbackPixel, fallbackPixel)
            val opts = BitmapFactory.Options().apply {
                inScaled = false
                inPreferredConfig = Bitmap.Config.ARGB_8888
            }
            val sheet = BitmapFactory.decodeResource(res, sheetResId, opts)
                ?: return listOf(fallbackPixel, fallbackPixel, fallbackPixel, fallbackPixel)
            val frames = try {
                val frameCount = if (sheet.height > 0 && sheet.width >= sheet.height * 5) 5 else 4
                val fw = (sheet.width / frameCount).coerceAtLeast(1)
                val fh = sheet.height.coerceAtLeast(1)
                List(frameCount) { idx ->
                    val x = (idx * fw).coerceIn(0, (sheet.width - fw).coerceAtLeast(0))
                    Bitmap.createBitmap(sheet, x, 0, fw, fh).asImageBitmap()
                }
            } finally {
                sheet.recycle()
            }
            animFramesCache[sheetResId] = frames
            return frames
        }
    }

    /** Returns a specific animation strip frame by raw index (0..4), clamped safely for legacy 4-frame sheets. */
    fun heroineAnimFrameByIndex(heroId: String, skinId: String = "", frameIndex: Int): ImageBitmap {
        val skin = if (skinId.isNotBlank()) {
            HeroCatalog.skins.firstOrNull { it.id == skinId }
        } else null
        val resolvedSkin = skin ?: HeroCatalog.defaultSkinForHero(heroId)
        val frames = loadAnimFrames(resolvedSkin.animSheetRes)
        return frames[frameIndex.coerceIn(0, frames.lastIndex)]
    }

    /** Loads the unarmed portrait sprite for the equipped skin (for Lobby/HUD avatars). */
    fun heroineSprite(heroId: String, skinId: String = ""): ImageBitmap {
        val skin = if (skinId.isNotBlank()) {
            HeroCatalog.skins.firstOrNull { it.id == skinId }
        } else null
        val resId = skin?.spriteRes ?: HeroCatalog.heroById(heroId).portraitRes
        return loadDrawable(resId)
    }

    fun skinSprite(skinId: String): ImageBitmap {
        val skin = HeroCatalog.skinById(skinId)
        return loadDrawable(skin.spriteRes)
    }

    fun petSprite(pet: PetSpec, petSkinId: String = ""): ImageBitmap {
        val resId = if (petSkinId.isNotBlank()) {
            HeroCatalog.petSkins.firstOrNull { it.id == petSkinId && it.petId == pet.id }?.spriteRes ?: pet.spriteRes
        } else pet.spriteRes
        return loadDrawable(resId)
    }

    fun petSkinSprite(petSkinId: String): ImageBitmap =
        loadDrawable(HeroCatalog.petSkinById(petSkinId).spriteRes)

    /** Loads the weapon's own bespoke transparent pixel-art PNG at native resolution (zero recoloring). */
    fun weaponSprite(template: WeaponTemplate): ImageBitmap =
        loadDrawable(template.spriteRes)

    fun dropSprite(kind: com.example.game.engine.PickupKind): ImageBitmap {
        val resId = when (kind) {
            com.example.game.engine.PickupKind.GOLD -> R.drawable.sprite_drop_gold
            com.example.game.engine.PickupKind.ENERGY -> R.drawable.sprite_drop_energy
            com.example.game.engine.PickupKind.HEAL -> R.drawable.sprite_drop_heal
            com.example.game.engine.PickupKind.SHARD -> R.drawable.sprite_drop_shard
        }
        return loadDrawable(resId)
    }

    fun skillBookDropSprite(): ImageBitmap = loadDrawable(R.drawable.sprite_drop_skillbook)

    fun skillBookSprite(rarity: SkillRarity): ImageBitmap {
        val resId = when (rarity) {
            SkillRarity.LEGENDARY -> R.drawable.sprite_book_legendary
            SkillRarity.MYTHIC -> R.drawable.sprite_book_mythic
            else -> R.drawable.sprite_book_epic
        }
        return loadDrawable(resId)
    }

    fun furnaceSprite(lit: Boolean): ImageBitmap =
        loadDrawable(if (lit) R.drawable.sprite_prop_furnace_lit else R.drawable.sprite_prop_furnace_out)

    fun chestSprite(opened: Boolean): ImageBitmap =
        loadDrawable(if (opened) R.drawable.sprite_prop_chest_open else R.drawable.sprite_prop_chest_closed)

    fun shrineSprite(): ImageBitmap =
        loadDrawable(R.drawable.sprite_prop_shrine)

    fun merchantSprite(variant: Int): ImageBitmap {
        val resId = when (variant.mod(3)) {
            1 -> R.drawable.sprite_npc_merchant_2
            2 -> R.drawable.sprite_npc_merchant_3
            else -> R.drawable.sprite_npc_merchant_1
        }
        return loadDrawable(resId)
    }

    fun merchantProfile(variant: Int): Triple<String, String, String> = when (variant.mod(3)) {
        1 -> Triple("炼金药师·米娅", "神秘配方行商", "「刚熬好的魔药与稀罕神器，要顺手带一份吗？」")
        2 -> Triple("猫耳宝商·铃音", "奇珍异宝行商", "「喵~ 金币管够的话，本喵这里什么宝贝都能刷新出来！」")
        else -> Triple("星旅商女·菲露", "游走尖塔行商", "「旅途辛苦啦！挑件趁手的武器或者补给吧~」")
    }

    fun enemySprite(kind: EnemyKind): ImageBitmap {
        val resId = when (kind) {
            EnemyKind.CRIMSON_SLIME -> R.drawable.sprite_enemy_slime
            EnemyKind.CYBER_DRONE -> R.drawable.sprite_enemy_wraith
            EnemyKind.SPIRE_CULTIST -> R.drawable.sprite_enemy_cultist
            EnemyKind.RAIL_SNIPER -> R.drawable.sprite_enemy_sniper
            EnemyKind.VOID_KNIGHT -> R.drawable.sprite_enemy_knight
            EnemyKind.FROST_ELEMENTAL -> R.drawable.sprite_enemy_frost
            EnemyKind.VENOM_SPIDER -> R.drawable.sprite_enemy_spider
            EnemyKind.MECHA_TURRET -> R.drawable.sprite_enemy_turret
            EnemyKind.SHADOW_ASSASSIN -> R.drawable.sprite_enemy_assassin
            EnemyKind.GOBLIN_BOMBER -> R.drawable.sprite_enemy_bomber
            EnemyKind.ABYSS_NECROMANCER -> R.drawable.sprite_enemy_necromancer
            EnemyKind.SHIELD_JUGGERNAUT -> R.drawable.sprite_enemy_juggernaut
            EnemyKind.MAGMA_GEOMANCER -> R.drawable.sprite_enemy_magma
            EnemyKind.FROST_WEAVER -> R.drawable.sprite_enemy_frost_weaver
            EnemyKind.ELITE_VALKYRIE -> R.drawable.sprite_enemy_elite
            EnemyKind.BOSS_OVERLORD -> R.drawable.sprite_enemy_boss
            EnemyKind.BOSS_CRIMSON_EMPRESS -> R.drawable.sprite_boss_empress
            EnemyKind.BOSS_VOID_ARCHITECT -> R.drawable.sprite_boss_architect
            EnemyKind.ELITE_LEGACY_VOID_KNIGHT -> R.drawable.sprite_elite_legacy_knight
            EnemyKind.ELITE_LEGACY_FROST_LORD -> R.drawable.sprite_elite_legacy_frost
            EnemyKind.ELITE_LEGACY_MECHA_TITAN -> R.drawable.sprite_elite_legacy_turret
            EnemyKind.ELITE_LEGACY_SHADOW_REAPER -> R.drawable.sprite_elite_legacy_assassin
            EnemyKind.ELITE_LEGACY_ABYSS_LICH -> R.drawable.sprite_elite_legacy_necromancer
            EnemyKind.ELITE_LEGACY_IRON_JUGGERNAUT -> R.drawable.sprite_elite_legacy_juggernaut
            EnemyKind.ELITE_VENOM_MATRIARCH -> R.drawable.sprite_elite_venom_matriarch
            EnemyKind.ELITE_SOLAR_INQUISITOR -> R.drawable.sprite_elite_solar_inquisitor
            EnemyKind.ELITE_STORM_VALKYRIE -> R.drawable.sprite_elite_storm_valkyrie
            EnemyKind.OVERLORD_SERAPH_AURELIA -> R.drawable.sprite_overlord_aurelia
            EnemyKind.OVERLORD_ABYSS_SELENE -> R.drawable.sprite_overlord_selene
            EnemyKind.OVERLORD_ASTRAL_CHRONOS -> R.drawable.sprite_overlord_chronos
            EnemyKind.TENTACLE_HORROR -> R.drawable.sprite_enemy_tentacle
            EnemyKind.CRYSTAL_MIMIC -> R.drawable.sprite_enemy_mimic
            EnemyKind.PLASMA_JELLYFISH -> R.drawable.sprite_enemy_jellyfish
            EnemyKind.CLOCKWORK_SCARAB -> R.drawable.sprite_enemy_scarab
            EnemyKind.PHANTOM_LANTERN -> R.drawable.sprite_enemy_lantern
            EnemyKind.ELITE_CRYSTAL_DUCHESS -> R.drawable.sprite_elite_crystal_duchess
            EnemyKind.ELITE_BLOOD_ALCHEMIST -> R.drawable.sprite_elite_blood_alchemist
            EnemyKind.OVERLORD_PHANTOM_NYX -> R.drawable.sprite_overlord_nyx
        }
        return loadDrawable(resId)
    }

    fun enemyColorFilter(kind: EnemyKind): ColorFilter? = null

    fun propSprite(propKey: String): ImageBitmap {
        synchronized(propCache) {
            return propCache.getOrPut(propKey) { buildPropSprite(propKey) }
        }
    }

    /** Crisp 20x20 animated pixel-art floor zone tiles (2 frames per kind). */
    fun hazardTileSprite(kind: com.example.game.engine.HazardTileKind, frame: Int): ImageBitmap {
        val f = frame and 1
        synchronized(propCache) {
            return propCache.getOrPut("hazard_${kind.name}_$f") { buildHazardTileSprite(kind, f) }
        }
    }

    /** Crisp 28x28 animated 4-frame pixel-art archway portal with swirling vortex. */
    fun portalSprite(frame: Int): ImageBitmap {
        val f = frame and 3
        synchronized(propCache) {
            return propCache.getOrPut("portal_$f") { buildPortalSprite(f) }
        }
    }

    /** Grand 48x48 animated 4-frame obsidian-gold Sovereign Overlord Boss Portal. */
    fun bossPortalSprite(frame: Int): ImageBitmap {
        val f = frame and 3
        synchronized(propCache) {
            return propCache.getOrPut("boss_portal_$f") { buildBossPortalSprite(f) }
        }
    }

    /** Fractured 32x32 animated 4-frame Unknown Mystery Portal with glowing pixel question mark. */
    fun unknownPortalSprite(frame: Int): ImageBitmap {
        val f = frame and 3
        synchronized(propCache) {
            return propCache.getOrPut("unknown_portal_$f") { buildUnknownPortalSprite(f) }
        }
    }

    private fun buildHazardTileSprite(kind: com.example.game.engine.HazardTileKind, frame: Int): ImageBitmap {
        return when (kind) {
            com.example.game.engine.HazardTileKind.LAVA -> {
                val map = mapOf(
                    'r' to 0xFF1B0B0A.toInt(),
                    'd' to 0xFF6B1504.toInt(),
                    'm' to 0xFF8C1D04.toInt(),
                    'o' to 0xFFFF5A1F.toInt(),
                    'y' to 0xFFFFD166.toInt(),
                    'w' to 0xFFFFF3B0.toInt()
                )
                val rows = if (frame == 0) listOf(
                    "......rrrrrrrr......",
                    "....rrddddddddrr....",
                    "..rrddmmmmmmmmddrr..",
                    "..rdmmooooooommmdr..",
                    ".rdmmooyyoooyoommdr.",
                    ".rdmooywyooooyoomdr.",
                    "rdmmooyyoommmoyommdr",
                    "rdmmoooooommooyyomdr",
                    "rdmmoommmmooooywomdr",
                    "rdmooyyommmmooyyomdr",
                    "rdmooywommooooooomdr",
                    "rdmmooyoommooyyoomdr",
                    "rdmmooooooomoyyoomdr",
                    ".rdmmooyyoomoooomdr.",
                    ".rdmmoywyooyyoommdr.",
                    "..rdmmooooywyommdr..",
                    "..rrddmmmmoyomddrr..",
                    "....rrddddddddrr....",
                    "......rrrrrrrr......",
                    "...................."
                ) else listOf(
                    "......rrrrrrrr......",
                    "....rrddddddddrr....",
                    "..rrddmmmmmmmmddrr..",
                    "..rdmmooooyyommmdr..",
                    ".rdmmooyoooyyoommdr.",
                    ".rdmoommmoywyoommdr.",
                    "rdmmooooommoyyoommdr",
                    "rdmmooyyooomooooomdr",
                    "rdmmooywyommooyyomdr",
                    "rdmooooyoommoywyomdr",
                    "rdmmooommmmooyyoomdr",
                    "rdmmooyyoommooooomdr",
                    "rdmooywyoomooyyoomdr",
                    ".rdmooyyoommoywoomr.",
                    ".rdmmooooommooyomdr.",
                    "..rdmmooyyooooommdr.",
                    "..rrddmmoywommddrr..",
                    "....rrddddddddrr....",
                    "......rrrrrrrr......",
                    "...................."
                )
                renderGrid(rows, map)
            }
            com.example.game.engine.HazardTileKind.FROST -> {
                val map = mapOf(
                    'r' to 0xFF0D2D44.toInt(),
                    'd' to 0xFF144266.toInt(),
                    'b' to 0xFF1E5C8A.toInt(),
                    'c' to 0xFF67E8F9.toInt(),
                    'w' to 0xFFE0F9FF.toInt()
                )
                val rows = if (frame == 0) listOf(
                    "......rrrrrrrr......",
                    "....rrddddddddrr....",
                    "..rrddbbbbbbbbddrr..",
                    ".rddbccccbbccccbddr.",
                    ".rdbcbbwbbbbwbbcbr..",
                    "rdbcbbbbwbbwbbbbcbdr",
                    "rdbcbwbbcbwcbbwbbcbr",
                    "rdbbbbcbbbbbbcbbbbdr",
                    "rdbcbwbbwccwbbwbcbdr",
                    "rdbbbbcwccccwcbbbbdr",
                    "rdbbbbcwccccwcbbbbdr",
                    "rdbcbwbbwccwbbwbcbdr",
                    "rdbbbbcbbbbbbcbbbbdr",
                    "rdbcbwbbcbwcbbwbbcbr",
                    "rdbcbbbbwbbwbbbbcbdr",
                    ".rdbcbbwbbbbwbbcbr..",
                    ".rddbccccbbccccbddr.",
                    "..rrddbbbbbbbbddrr..",
                    "....rrddddddddrr....",
                    "...................."
                ) else listOf(
                    "......rrrrrrrr......",
                    "....rrddddddddrr....",
                    "..rrddbbccccbbddrr..",
                    ".rddbbccbbbbccbbddr.",
                    ".rdbcbwbbccbbwbbcbr.",
                    "rdbcbwbbcbwcbbwbbcbr",
                    "rdbbbbcbbbbbbcbbbbdr",
                    "rdbcbwbbcwwcbbwbcbdr",
                    "rdbbbbccwccwccbbbbdr",
                    "rdbcbwbcwwwwcbwbcbdr",
                    "rdbcbwbcwwwwcbwbcbdr",
                    "rdbbbbccwccwccbbbbdr",
                    "rdbcbwbbcwwcbbwbcbdr",
                    "rdbbbbcbbbbbbcbbbbdr",
                    "rdbcbwbbcbwcbbwbbcbr",
                    ".rdbcbwbbccbbwbbcbr.",
                    ".rddbbccbbbbccbbddr.",
                    "..rrddbbccccbbddrr..",
                    "....rrddddddddrr....",
                    "...................."
                )
                renderGrid(rows, map)
            }
            com.example.game.engine.HazardTileKind.BOOST -> {
                val map = mapOf(
                    'r' to 0xFF092E25.toInt(),
                    'd' to 0xFF0E4537.toInt(),
                    'g' to 0xFF115E49.toInt(),
                    'e' to 0xFF34D399.toInt(),
                    'w' to 0xFFA7F3D0.toInt()
                )
                val rows = if (frame == 0) listOf(
                    "......rrrrrrrr......",
                    "....rrddddddddrr....",
                    "..rrddggggggggddrr..",
                    ".rddggggggggggggddr.",
                    ".rdggggggwwggggggdr.",
                    "rdggggggweewggggggdr",
                    "rdgggggweeeewgggggdr",
                    "rdggggweeggeewggggdr",
                    "rdgggweeggggeewgggdr",
                    "rdgggweegwwgeewgggdr",
                    "rdggggggweewggggggdr",
                    "rdgggggweeeewgggggdr",
                    "rdggggweeggeewggggdr",
                    "rdgggweeggggeewgggdr",
                    "rdgggeeggggggeegggdr",
                    ".rdggggggggggggggdr.",
                    ".rddggggggggggggddr.",
                    "..rrddggggggggddrr..",
                    "....rrddddddddrr....",
                    "...................."
                ) else listOf(
                    "......rrrrrrrr......",
                    "....rrddddddddrr....",
                    "..rrddgggwwgggddrr..",
                    ".rddggggweewggggddr.",
                    ".rdggggweeeewggggdr.",
                    "rdggggweeggeewggggdr",
                    "rdgggweeggggeewgggdr",
                    "rdgggeeggggggeegggdr",
                    "rdgggggggwwgggggggdr",
                    "rdggggggweewggggggdr",
                    "rdgggggweeeewgggggdr",
                    "rdggggweeggeewggggdr",
                    "rdgggweeggggeewgggdr",
                    "rdggggggggggggggggdr",
                    "rdgggggggwwgggggggdr",
                    ".rdgggggweewgggggdr.",
                    ".rddgggweeeewgggddr.",
                    "..rrddggggggggddrr..",
                    "....rrddddddddrr....",
                    "...................."
                )
                renderGrid(rows, map)
            }
        }
    }

    private fun buildPortalSprite(frame: Int): ImageBitmap {
        val w = 28
        val h = 28
        val pixels = IntArray(w * h)
        val outline = 0xFF0D0919.toInt()
        val stoneDark = 0xFF2A2145.toInt()
        val stoneLight = 0xFF4C3D7A.toInt()
        val runeCyan = 0xFF00F0FF.toInt()
        val vortexDeep = 0xFF12082B.toInt()
        val vortexMid = 0xFF6D28D9.toInt()
        val vortexArc = 0xFFB366FF.toInt()
        val vortexWhite = 0xFFFFFFFF.toInt()
        val phase = frame * (kotlin.math.PI.toFloat() * 0.5f)
        val cx = 13.5f
        val cy = 14.0f

        for (y in 0 until h) {
            for (x in 0 until w) {
                val dx = x - cx
                val dy = (y - cy) * 0.92f
                val dist = kotlin.math.hypot(dx, dy)
                val isBase = y in 23..26 && x in 3..24
                if (isBase) {
                    pixels[y * w + x] = when {
                        y == 23 || y == 26 || x == 3 || x == 24 -> outline
                        y == 24 && (x % 4 == 0) -> runeCyan
                        y == 24 -> stoneLight
                        else -> stoneDark
                    }
                    continue
                }
                if (dist in 9.8f..12.8f && y <= 24) {
                    val ang = kotlin.math.atan2(dy, dx)
                    val runeSpot = ((kotlin.math.abs(ang * 4f / kotlin.math.PI.toFloat()) % 1f) < 0.22f) && dist in 10.6f..11.9f && (y % 2 == frame % 2)
                    pixels[y * w + x] = when {
                        dist >= 12.1f || dist <= 10.2f -> outline
                        runeSpot -> runeCyan
                        y < 10 -> stoneLight
                        else -> stoneDark
                    }
                } else if (dist < 9.8f) {
                    val ang = kotlin.math.atan2(dy, dx)
                    val swirl = kotlin.math.sin(ang * 3f + dist * 0.95f - phase)
                    pixels[y * w + x] = when {
                        dist < 2.2f -> if (frame % 2 == 0) vortexWhite else runeCyan
                        dist < 3.8f -> if (swirl > 0f) runeCyan else vortexArc
                        swirl > 0.65f -> runeCyan
                        swirl > 0.15f -> vortexArc
                        swirl > -0.35f -> vortexMid
                        else -> vortexDeep
                    }
                } else {
                    pixels[y * w + x] = 0x00000000
                }
            }
        }
        return Bitmap.createBitmap(pixels, w, h, Bitmap.Config.ARGB_8888).asImageBitmap()
    }

    private fun buildBossPortalSprite(frame: Int): ImageBitmap {
        val w = 48
        val h = 48
        val pixels = IntArray(w * h)
        val outline = 0xFF0A0510.toInt()
        val obsDark = 0xFF1E132B.toInt()
        val obsMid = 0xFF342048.toInt()
        val goldDark = 0xFFB45309.toInt()
        val goldMid = 0xFFF59E0B.toInt()
        val goldBright = 0xFFFFE58F.toInt()
        val crimsonDeep = 0xFF450A1B.toInt()
        val crimsonMid = 0xFFBE123C.toInt()
        val crimsonBright = 0xFFFF2E63.toInt()
        val coreWhite = 0xFFFFFFFF.toInt()
        val cx = 23.5f
        val cy = 24.5f
        val phase = frame * (kotlin.math.PI.toFloat() * 0.5f)

        for (y in 0 until h) {
            for (x in 0 until w) {
                val dx = x - cx
                val dy = (y - cy) * 0.90f
                val dist = kotlin.math.hypot(dx, dy)

                // Stepped imperial altar base (bottom 8 rows)
                if (y in 40..46) {
                    val halfSpan = when (y) {
                        40 -> 18; 41 -> 19; 42 -> 20; 43 -> 21; else -> 22
                    }
                    if (kotlin.math.abs(x - cx) <= halfSpan) {
                        val isEdge = y == 40 || y == 46 || kotlin.math.abs(x - cx) >= halfSpan - 0.8f
                        val rune = (y == 42 || y == 44) && (x % 4 == (frame % 2))
                        pixels[y * w + x] = when {
                            isEdge -> outline
                            y == 41 -> goldMid
                            rune -> if (frame % 2 == 0) goldBright else crimsonBright
                            y % 2 == 0 -> obsMid
                            else -> obsDark
                        }
                        continue
                    }
                }

                // Twin ornate obsidian-gold side pillars
                val inLeftPillar = x in 4..9 && y in 12..40
                val inRightPillar = x in 38..43 && y in 12..40
                if (inLeftPillar || inRightPillar) {
                    val localX = if (inLeftPillar) x - 4 else x - 38
                    val isTrim = localX == 0 || localX == 5 || y == 12
                    val runeBand = (y in 18..36 && y % 5 == 0 && localX in 2..3)
                    pixels[y * w + x] = when {
                        isTrim -> outline
                        localX == 1 || localX == 4 -> if (y % 4 == 0) goldBright else goldDark
                        runeBand -> if (frame % 2 == 0) crimsonBright else goldBright
                        localX == 2 -> obsMid
                        else -> obsDark
                    }
                    continue
                }

                // Blazing pillar-top braziers with animated pixel flame
                val leftFlameDist = kotlin.math.abs(x - 6.5f)
                val rightFlameDist = kotlin.math.abs(x - 40.5f)
                if ((leftFlameDist <= 3.2f || rightFlameDist <= 3.2f) && y in 5..12) {
                    val fd = minOf(leftFlameDist, rightFlameDist)
                    val flicker = ((x + y + frame * 2) % 3)
                    if (y == 11 || y == 12) {
                        pixels[y * w + x] = if (fd > 2.5f) outline else goldDark
                    } else {
                        val heightLimit = 6 + (if (fd < 1.2f) 0 else if (fd < 2.2f) 2 else 3) + (flicker % 2)
                        if (y >= heightLimit) {
                            pixels[y * w + x] = when {
                                y >= 9 && fd < 1.2f -> coreWhite
                                y >= 8 && fd < 2.0f -> goldBright
                                fd < 2.4f -> goldMid
                                else -> crimsonBright
                            }
                        }
                    }
                    continue
                }

                // Imperial spiked crown crest at arch apex
                if (y in 1..10 && x in 15..32) {
                    val crownDist = kotlin.math.abs(x - cx)
                    val spike = (crownDist < 1.5f && y >= 1) ||
                        (crownDist in 3.5f..5.5f && y >= 3) ||
                        (crownDist in 6.5f..8.5f && y >= 5)
                    if (spike || y in 6..10) {
                        val isGem = y in 7..8 && (crownDist < 1.5f || crownDist in 4.0f..5.2f)
                        val isEdge = y == 10 || (crownDist > 7.8f && y >= 6) || (spike && y == (if (crownDist < 1.5f) 1 else if (crownDist < 5.5f) 3 else 5))
                        pixels[y * w + x] = when {
                            isGem -> if (frame % 2 == 0) crimsonBright else goldBright
                            isEdge -> outline
                            y <= 5 -> goldBright
                            y in 6..8 -> goldMid
                            else -> goldDark
                        }
                        continue
                    }
                }

                // Massive arched obsidian-gold ring surrounding the vortex
                if (dist in 13.8f..17.6f && y in 8..40) {
                    val ang = kotlin.math.atan2(dy, dx)
                    val runeSpot = ((kotlin.math.abs(ang * 6f / kotlin.math.PI.toFloat()) % 1f) < 0.24f) &&
                        dist in 14.9f..16.5f && ((x + y) % 2 == frame % 2)
                    pixels[y * w + x] = when {
                        dist >= 17.0f || dist <= 14.2f -> outline
                        dist in 14.2f..14.8f -> goldBright
                        runeSpot -> if (frame % 2 == 0) crimsonBright else goldBright
                        dist > 16.2f -> goldDark
                        y < 16 -> obsMid
                        else -> obsDark
                    }
                } else if (dist < 13.8f && y in 9..40) {
                    // Swirling molten-gold & abyssal-crimson boss vortex
                    val ang = kotlin.math.atan2(dy, dx)
                    val swirl = kotlin.math.sin(ang * 4f + dist * 0.72f - phase)
                    val corePulse = kotlin.math.cos(dist * 1.1f + phase)
                    pixels[y * w + x] = when {
                        dist < 2.8f -> if (frame % 2 == 0) coreWhite else goldBright
                        dist < 5.0f && corePulse > -0.2f -> if (swirl > 0f) goldBright else crimsonBright
                        swirl > 0.62f -> goldBright
                        swirl > 0.28f -> goldMid
                        swirl > -0.10f -> crimsonBright
                        swirl > -0.50f -> crimsonMid
                        else -> crimsonDeep
                    }
                } else {
                    pixels[y * w + x] = 0x00000000
                }
            }
        }
        return Bitmap.createBitmap(pixels, w, h, Bitmap.Config.ARGB_8888).asImageBitmap()
    }

    private fun buildUnknownPortalSprite(frame: Int): ImageBitmap {
        val w = 32
        val h = 32
        val pixels = IntArray(w * h)
        val outline = 0xFF0A0614.toInt()
        val stoneDark = 0xFF1E1730.toInt()
        val stoneLight = 0xFF3E2D63.toInt()
        val violet = 0xFFA855F7.toInt()
        val teal = 0xFF2DD4BF.toInt()
        val rose = 0xFFFB7185.toInt()
        val mistDeep = 0xFF140B29.toInt()
        val white = 0xFFFFFFFF.toInt()
        val cx = 15.5f
        val cy = 15.5f
        val phase = frame * (kotlin.math.PI.toFloat() * 0.5f)
        val qGlyph = listOf(
            "011110",
            "110011",
            "000011",
            "001110",
            "001100",
            "000000",
            "001100",
            "001100"
        )
        val qTop = 11 + (if (frame == 1) -1 else if (frame == 3) 1 else 0)
        val qLeft = 13

        for (y in 0 until h) {
            for (x in 0 until w) {
                val dx = x - cx
                val dy = (y - cy) * 0.92f
                val dist = kotlin.math.hypot(dx, dy)
                val isBase = y in 26..29 && x in 4..27
                if (isBase) {
                    pixels[y * w + x] = when {
                        y == 26 || y == 29 || x == 4 || x == 27 -> outline
                        y == 27 && (x % 4 == frame % 2) -> teal
                        y == 27 -> stoneLight
                        else -> stoneDark
                    }
                    continue
                }
                if (dist in 10.6f..14.0f && y <= 27) {
                    val ang = kotlin.math.atan2(dy, dx)
                    val crack = ((kotlin.math.abs(ang * 5f / kotlin.math.PI.toFloat()) % 1f) < 0.22f) && dist in 11.4f..13.2f
                    pixels[y * w + x] = when {
                        dist >= 13.4f || dist <= 11.0f -> outline
                        crack -> when ((frame + y) % 3) {
                            0 -> violet; 1 -> teal; else -> rose
                        }
                        y < 12 -> stoneLight
                        else -> stoneDark
                    }
                } else if (dist < 10.6f && y <= 27) {
                    val ang = kotlin.math.atan2(dy, dx)
                    val swirl = kotlin.math.sin(ang * 3f - dist * 0.85f + phase)
                    val gx = x - qLeft
                    val gy = y - qTop
                    val onQuestion = gy in qGlyph.indices && gx in 0..5 && qGlyph[gy][gx] == '1'
                    pixels[y * w + x] = when {
                        onQuestion -> if (frame % 2 == 0) white else 0xFFFFE58F.toInt()
                        swirl > 0.55f -> teal
                        swirl > 0.10f -> violet
                        swirl > -0.35f -> rose.let { (0xFF shl 24) or ((it shr 16 and 0xFF) / 2 shl 16) or ((it shr 8 and 0xFF) / 2 shl 8) or ((it and 0xFF) / 2) }
                        else -> mistDeep
                    }
                } else {
                    pixels[y * w + x] = 0x00000000
                }
            }
        }
        return Bitmap.createBitmap(pixels, w, h, Bitmap.Config.ARGB_8888).asImageBitmap()
    }

    /** Crisp pixel-art equipment slot icons (Helmet/Armor/Ring/Core) backed by dedicated PNG drawables. */
    fun equipSlotIcon(slot: EquipSlot, rarity: EquipRarity): ImageBitmap {
        val resId = when (slot) {
            EquipSlot.HELMET -> R.drawable.sprite_equip_helmet
            EquipSlot.ARMOR -> R.drawable.sprite_equip_armor
            EquipSlot.RING -> R.drawable.sprite_equip_ring
            EquipSlot.CORE -> R.drawable.sprite_equip_core
        }
        return loadDrawable(resId)
    }

    /** Crisp cached pixel-art projectile models for all 42 player, enemy, and Boss bullet archetypes with dynamic weapon palettization. */
    fun bulletSprite(
        kind: BulletVisualKind,
        primaryColorHex: Int = 0,
        accentColorHex: Int = 0xFFFFFFFF.toInt()
    ): ImageBitmap {
        val isPlayerShape = kind.ordinal < BulletVisualKind.ENEMY_SLIME_GLOB.ordinal
        val pKey = if (isPlayerShape && primaryColorHex != 0) (primaryColorHex and 0xFFFFFF) else 0
        val aKey = if (isPlayerShape && primaryColorHex != 0) (accentColorHex and 0xFFFFFF) else 0
        val key = if (pKey == 0) "b_${kind.name}" else "b_${kind.name}_${pKey}_${aKey}"
        synchronized(bulletPaletteCache) {
            bulletPaletteCache[key]?.let { return it }
            if (bulletPaletteCache.size > 512) bulletPaletteCache.clear()
            val built = buildBulletSprite(kind, pKey, aKey)
            bulletPaletteCache[key] = built
            return built
        }
    }

    private fun mixRgb(a: Int, b: Int, t: Float): Int {
        val k = t.coerceIn(0f, 1f)
        val ar = (a ushr 16) and 0xFF
        val ag = (a ushr 8) and 0xFF
        val ab = a and 0xFF
        val br = (b ushr 16) and 0xFF
        val bg = (b ushr 8) and 0xFF
        val bb = b and 0xFF
        val nr = (ar + (br - ar) * k).toInt().coerceIn(0, 255)
        val ng = (ag + (bg - ag) * k).toInt().coerceIn(0, 255)
        val nb = (ab + (bb - ab) * k).toInt().coerceIn(0, 255)
        return (0xFF shl 24) or (nr shl 16) or (ng shl 8) or nb
    }

    private fun buildBulletSprite(kind: BulletVisualKind, customPrimaryRgb: Int, customAccentRgb: Int): ImageBitmap {
        val o = 0xFF0A0714.toInt()
        val w = 0xFFFFFFFF.toInt()
        fun pal(defaultPrimary: Int, defaultAccent: Int = 0xFFE0F9FF.toInt()): Map<Char, Int> {
            val c = if (customPrimaryRgb != 0) (0xFF shl 24) or customPrimaryRgb else defaultPrimary
            val a = if (customPrimaryRgb != 0 && customAccentRgb != 0) (0xFF shl 24) or customAccentRgb else defaultAccent
            val d = mixRgb(c, 0xFF0F172A.toInt(), 0.48f)
            val l = mixRgb(c, 0xFFFFFFFF.toInt(), 0.56f)
            return mapOf('o' to o, 'C' to c, 'D' to d, 'L' to l, 'A' to a, 'W' to w)
        }
        return when (kind) {
            BulletVisualKind.PLASMA_BOLT -> renderGrid(
                listOf(
                    "....oooooo....",
                    "..ooDDCCDDoo..",
                    ".oDCCLLLLCCDo.",
                    "oDCLLWWWWLLCDo",
                    "oDCLLWWWWLLCDo",
                    ".oDCCLLLLCCDo.",
                    "..ooDDCCDDoo..",
                    "....oooooo...."
                ),
                pal(0xFF00F0FF.toInt())
            )
            BulletVisualKind.REVOLVER_SLUG -> renderGrid(
                listOf(
                    ".ooooooooooooo..",
                    "oDDCCLLLLCCAAoo.",
                    "oDCCCWWWWWWAAAWo",
                    "oDCCCWWWWWWAAAWo",
                    "oDDCCLLLLCCAAoo.",
                    ".ooooooooooooo.."
                ),
                pal(0xFFCBD5E1.toInt(), 0xFFFFD166.toInt())
            )
            BulletVisualKind.NEEDLE_BURST -> renderGrid(
                listOf(
                    ".............ooo...",
                    "..ooo..ooo..oLLWo..",
                    ".oDCCooCCLLoCWWWWo.",
                    "oDDDDCCLLLLWWWWWWWo",
                    ".oDCCooCCLLoCWWWWo.",
                    "..ooo..ooo..oLLWo..",
                    ".............ooo..."
                ),
                pal(0xFF38BDF8.toInt(), 0xFFFFE066.toInt())
            )
            BulletVisualKind.TWIN_HELIX_DART -> renderGrid(
                listOf(
                    "...ooo....ooo..",
                    "..oACCo..oLLWo.",
                    ".oAACCCooCCWWWo",
                    "oDDDDLLLLWWWWWo",
                    ".oLLCCCoAACCCo.",
                    "..oLLWo..oACo..",
                    "...ooo....ooo.."
                ),
                pal(0xFFFF4D6D.toInt(), 0xFF67E8F9.toInt())
            )
            BulletVisualKind.KUNAI_BLADE -> renderGrid(
                listOf(
                    "............ooo...",
                    ".ooo.......oLLWo..",
                    "oAoCo..ooooCCWWWo.",
                    "o.oCCooDDCCCWWWWWo",
                    "oAoCo..ooooCCWWWo.",
                    ".ooo.......oLLWo..",
                    "............ooo..."
                ),
                pal(0xFFC084FC.toInt(), 0xFFFFE066.toInt())
            )
            BulletVisualKind.SHURIKEN_STAR -> renderGrid(
                listOf(
                    "......oo......",
                    ".....oWWo.....",
                    "....oCCWWo....",
                    ".oooCCCWWoooo.",
                    "oWWCCCWWCCCWWo",
                    ".oWWCCAWCCWWo.",
                    "..ooDDAWDDoo..",
                    ".oWWDDWWDDWWo.",
                    "oWWCCCDDCCWWWo",
                    ".ooooWWCCCooo.",
                    "....oWWCCo....",
                    ".....oWWo.....",
                    "......oo......"
                ),
                pal(0xFF22D3EE.toInt(), 0xFFFFE066.toInt())
            )
            BulletVisualKind.SAKURA_FAN_NEEDLE -> renderGrid(
                listOf(
                    "....oooo.......",
                    "..ooALLLoo..oo.",
                    ".oACCWWWLLooWWo",
                    "oDDCCWWWWWWWWW.",
                    ".oACCWWWLLooWWo",
                    "..ooALLLoo..oo.",
                    "....oooo......."
                ),
                pal(0xFFD946EF.toInt(), 0xFFFFB7D5.toInt())
            )
            BulletVisualKind.SWORD_WAVE -> renderGrid(
                listOf(
                    ".....oooo.....",
                    "....oCLWWo....",
                    "...oCLWWCCo...",
                    "..oCLWWCCDo...",
                    ".oCLWWCCDo....",
                    "oCLWWCCDo.....",
                    "oCLWWCCDo.....",
                    ".oCLWWCCDo....",
                    "..oCLWWCCDo...",
                    "...oCLWWCCo...",
                    "....oCLWWo....",
                    ".....oooo....."
                ),
                pal(0xFF38BDF8.toInt())
            )
            BulletVisualKind.CROSS_SLASH_X -> renderGrid(
                listOf(
                    ".oo........oo.",
                    "oWWo......oAAo",
                    ".oLWo....oALo.",
                    "..oCLo..oACo..",
                    "...oCWooWAo...",
                    "....oWWWWo....",
                    "....oWWWWo....",
                    "...oAWooWCo...",
                    "..oCAo..oLCo..",
                    ".oLAo....oWLo.",
                    "oAAo......oWWo",
                    ".oo........oo."
                ),
                pal(0xFF67E8F9.toInt(), 0xFFFF7A45.toInt())
            )
            BulletVisualKind.FLAME_CRESCENT -> renderGrid(
                listOf(
                    "....ooooo.....",
                    "...oACLLWo....",
                    "..oDCCLWWWo...",
                    ".oDDCCLLWWCo..",
                    "oDDCCALWWCCo..",
                    "oDCCAAWWCCDo..",
                    "oDDCCALWWCCo..",
                    ".oDDCCLLWWCo..",
                    "..oDCCLWWWo...",
                    "...oACLLWo....",
                    "....ooooo....."
                ),
                pal(0xFFFF4D6D.toInt(), 0xFFFFD166.toInt())
            )
            BulletVisualKind.FROST_PETAL_WAVE -> renderGrid(
                listOf(
                    "......ooo.....",
                    "....ooLWWo....",
                    "...oCCLLWWo...",
                    "..oDCLLAWWCo..",
                    ".oDCCLWWCCDo..",
                    "oDCCLLWWCCDo..",
                    "oDCCLLWWCCDo..",
                    ".oDCCLWWCCDo..",
                    "..oDCLLAWWCo..",
                    "...oCCLLWWo...",
                    "....ooLWWo....",
                    "......ooo....."
                ),
                pal(0xFF67E8F9.toInt(), 0xFFE0F2FE.toInt())
            )
            BulletVisualKind.REAPER_SCYTHE_DISC -> renderGrid(
                listOf(
                    "...oooooooo...",
                    "..oCCLLLLWWo..",
                    ".oDCCo..ooCWo.",
                    "oDCo..oo..oLWo",
                    "oDCo.oAAo.oCCo",
                    "oDCo.oWWo.oCCo",
                    "oLWo..oo..oCDo",
                    ".oWCo..ooCDDo.",
                    "..oWWLLLLCCo..",
                    "...oooooooo..."
                ),
                pal(0xFFFF2E63.toInt(), 0xFFFFE066.toInt())
            )
            BulletVisualKind.SUPREME_PRISM_BLADE -> renderGrid(
                listOf(
                    "......oooo......",
                    "....ooAWLLoo....",
                    "...oAAWWLLCCo...",
                    "..oCCAWWWWCCDo..",
                    ".oDCCAWWWWLCCo..",
                    "oDDCCWWAAWWLLWo.",
                    "oDDCCWWAAWWLLWo.",
                    ".oDCCAWWWWLCCo..",
                    "..oCCAWWWWCCDo..",
                    "...oAAWWLLCCo...",
                    "....ooAWLLoo....",
                    "......oooo......"
                ),
                pal(0xFF67E8F9.toInt(), 0xFFFFE066.toInt())
            )
            BulletVisualKind.CRYSTAL_ARROW -> renderGrid(
                listOf(
                    "............oo..",
                    "...........oWWo.",
                    ".oo..oooo.oCWWWo",
                    "oCooooCCCCWWWWW.",
                    ".oCWWWWWWWWWWCCo",
                    "oCooooCCCCWWWWW.",
                    ".oo..oooo.oCWWWo",
                    "...........oWWo.",
                    "............oo.."
                ),
                pal(0xFF67E8F9.toInt(), 0xFFFFE066.toInt())
            )
            BulletVisualKind.BROADHEAD_BOLT -> renderGrid(
                listOf(
                    "...........ooo..",
                    ".ooo......oLLWo.",
                    "oDDooooooCCWWWWo",
                    "oDDCCLLLLWWWWWWo",
                    "oDDooooooCCWWWWo",
                    ".ooo......oLLWo.",
                    "...........ooo.."
                ),
                pal(0xFFE879F9.toInt(), 0xFFFFD166.toInt())
            )
            BulletVisualKind.BUCKSHOT_PELLET -> renderGrid(
                listOf(
                    "..ooo..ooo..",
                    ".oLLWo.oCLo.",
                    "oCCWWo.oWWCo",
                    ".oCCoo.oDDo.",
                    "..oo.oo.oo..",
                    "....oLLWo...",
                    "....oWWCo...",
                    ".....ooo...."
                ),
                pal(0xFFFB923C.toInt(), 0xFFFEF08A.toInt())
            )
            BulletVisualKind.NEON_CHAKRAM -> renderGrid(
                listOf(
                    "....oooooo....",
                    "..ooCCCCCCoo..",
                    ".oCCWWooWWCCo.",
                    ".oCWo....oWCo.",
                    "oCCWo.AA.oWCCo",
                    "oCCWo.AA.oWCCo",
                    ".oCWo....oWCo.",
                    ".oCCWWooWWCCo.",
                    "..ooCCCCCCoo..",
                    "....oooooo...."
                ),
                pal(0xFF2EE59D.toInt(), 0xFF67E8F9.toInt())
            )
            BulletVisualKind.SOLAR_SAW_WHEEL -> renderGrid(
                listOf(
                    "...o..oo..o...",
                    "..oAoALLAoAo..",
                    ".oACCLWWLCCAo.",
                    "oALLWo..oWLLAo",
                    ".oCCo.AA.oCCo.",
                    ".oCCo.AA.oCCo.",
                    "oALLWo..oWLLAo",
                    ".oACCLWWLCCAo.",
                    "..oAoALLAoAo..",
                    "...o..oo..o..."
                ),
                pal(0xFFFF9F43.toInt(), 0xFFFFE066.toInt())
            )
            BulletVisualKind.MORTAR_SHELL -> renderGrid(
                listOf(
                    ".....oo.oAo...",
                    "....oDDooLo...",
                    "..ooDDDDDo....",
                    ".oDDCCDDDDoo..",
                    "oDDCCDDLLDDDo.",
                    "oDDDDDLWWLDDDo",
                    "oDDDDDDDDDDDDo",
                    ".oDDDDDDDDDDo.",
                    "..ooDDDDDDoo..",
                    "....oooooo...."
                ),
                pal(0xFF64748B.toInt(), 0xFFFFD166.toInt())
            )
            BulletVisualKind.METEOR_COMET -> renderGrid(
                listOf(
                    "......oooo..oAo.",
                    "....ooCCLLooAo..",
                    "..ooDDCCLLCCoo..",
                    ".oDDCCLLLLWWCCo.",
                    "oDDCCALWWWWWLLCo",
                    ".oDDCCLLLLWWCCo.",
                    "..ooDDCCDDCCoo..",
                    "....ooDDDDoo..o.",
                    "......oooo......"
                ),
                pal(0xFFF97316.toInt(), 0xFFFEF08A.toInt())
            )
            BulletVisualKind.ARCANE_STAR -> renderGrid(
                listOf(
                    "......oo......",
                    ".....oCCo.....",
                    ".....oWWo.....",
                    "....oCWWCo....",
                    ".oooCCWWCCooo.",
                    "oCCWWWWWWWWCCo",
                    ".ooCWWWWWWCoo.",
                    "...oCCWWCCo...",
                    "..oCCoAAoCCo..",
                    "..oCo.oo.oCo..",
                    "...o......o..."
                ),
                pal(0xFFC084FC.toInt(), 0xFFFFE066.toInt())
            )
            BulletVisualKind.RUNE_SIGIL_HEX -> renderGrid(
                listOf(
                    "...oooooooo...",
                    "..oAAoCCoAAo..",
                    ".oACCLWWLCCAo.",
                    "oACo.oWWo.oCAo",
                    "oCCo.oWWo.oCCo",
                    "oACo.oWWo.oCAo",
                    ".oACCLWWLCCAo.",
                    "..oAAoCCoAAo..",
                    "...oooooooo..."
                ),
                pal(0xFF2EE59D.toInt(), 0xFFFFE066.toInt())
            )
            BulletVisualKind.LIGHTNING_SPEAR -> renderGrid(
                listOf(
                    ".............oo.",
                    "....oo....oooWWo",
                    "..ooCCoo.oCCWWWo",
                    "oCCWWWWCCCCWWWWo",
                    ".oWWCCAAWWCCWWo.",
                    "..oo....oo..oo.."
                ),
                pal(0xFF38BDF8.toInt(), 0xFFFEF08A.toInt())
            )
            BulletVisualKind.SPIRIT_LANTERN_FLAME -> renderGrid(
                listOf(
                    ".....ooo......",
                    "....oLLWo.....",
                    "...oCCWWCo....",
                    "..oDCLWWLCo...",
                    ".oDDCCWWCCDo..",
                    ".oDDCAWWACDo..",
                    "..oDCCLLCCDo..",
                    "...oDDCCDo....",
                    "....ooooo....."
                ),
                pal(0xFFFF7A45.toInt(), 0xFFFEF08A.toInt())
            )
            BulletVisualKind.VOID_SINGULARITY_CORE -> renderGrid(
                listOf(
                    "...oooooooo...",
                    "..oAALLLLAAo..",
                    ".oALCDDDDCLLo.",
                    "oALCDoWWoDCLCo",
                    "oCLCDoAAoDCLCo",
                    "oALCDoWWoDCLCo",
                    ".oALCDDDDCLLo.",
                    "..oAALLLLAAo..",
                    "...oooooooo..."
                ),
                pal(0xFFA855F7.toInt(), 0xFF67E8F9.toInt())
            )
            BulletVisualKind.CELESTIAL_GLYPH_RING -> renderGrid(
                listOf(
                    ".....oooo.....",
                    "...ooAAAAoo...",
                    "..oACoWWoCAo..",
                    ".oACo.LL.oCAo.",
                    "oAWo.oWWo.oWAo",
                    "oAWo.oWWo.oWAo",
                    ".oACo.LL.oCAo.",
                    "..oACoWWoCAo..",
                    "...ooAAAAoo...",
                    ".....oooo....."
                ),
                pal(0xFF38BDF8.toInt(), 0xFFFFE066.toInt())
            )
            BulletVisualKind.RAIL_LANCE -> renderGrid(
                listOf(
                    "..oooooooooooooooo..",
                    ".oAACCWWWWWWWWCCAAoo",
                    "oACWWWWWWWWWWWWWWCAo",
                    "oACWWWWWWWWWWWWWWCAo",
                    ".oAACCWWWWWWWWCCAAoo",
                    "..oooooooooooooooo.."
                ),
                pal(0xFF00F0FF.toInt(), 0xFFFFD166.toInt())
            )
            BulletVisualKind.HARP_NOTE_LANCE -> renderGrid(
                listOf(
                    "....oooo.......oo...",
                    "...oAAAAoo...ooWWo..",
                    "..oAAooAAoo.oCCWWWo.",
                    "oCCWWCCLLCCCCWWWWWWo",
                    "..oAAooAAoo.oCCWWWo.",
                    "...oAAAAoo...ooWWo..",
                    "....oooo.......oo..."
                ),
                pal(0xFFFFD166.toInt(), 0xFF67E8F9.toInt())
            )
            BulletVisualKind.PRISM_DIAMOND_BEAM -> renderGrid(
                listOf(
                    "........oooo........",
                    "......ooLWWLoo......",
                    ".oooooCCAWWACCooooo.",
                    "oDDCCCLLWWWWLLCCCDDo",
                    ".oooooCCAWWACCooooo.",
                    "......ooLWWLoo......",
                    "........oooo........"
                ),
                pal(0xFF00F0FF.toInt(), 0xFFE879F9.toInt())
            )
            BulletVisualKind.SNIPER_AP_NEEDLE -> renderGrid(
                listOf(
                    ".oo.............ooo...",
                    "oAAoooooooLLLLooLLWWo.",
                    "oWWWWWWWWWCCCCWWWWWWWo",
                    "oAAoooooooLLLLooLLWWo.",
                    ".oo.............ooo..."
                ),
                pal(0xFFFFB830.toInt(), 0xFF00F0FF.toInt())
            )
            BulletVisualKind.CRYSTAL_ORB -> renderGrid(
                listOf(
                    "....oooooo....",
                    "..ooCCWWCCoo..",
                    ".oCCWWCCWWCCo.",
                    ".oCWWWCCWWBCo.",
                    "oCCWWCCCCBWWCo",
                    "oCCCBBBBBBCCCo",
                    ".oCCBBCCBBCCo.",
                    "..ooCCCCCCoo..",
                    "....oooooo...."
                ),
                pal(0xFF38BDF8.toInt()) + mapOf('B' to mixRgb(if (customPrimaryRgb != 0) (0xFF shl 24) or customPrimaryRgb else 0xFF38BDF8.toInt(), 0xFF0F172A.toInt(), 0.50f))
            )
            BulletVisualKind.SHOCKWAVE_FIST_HAMMER -> renderGrid(
                listOf(
                    "....oooooooo....",
                    "..ooCCLLLLCCoo..",
                    ".oDDCCWWWWCCDDoo",
                    "oDDCCAWWWWACCDDo",
                    "oDDCCAWWWWACCDDo",
                    ".oDDCCWWWWCCDDoo",
                    "..ooDDCCCCDDoo..",
                    "....oooooooo...."
                ),
                pal(0xFF94A3B8.toInt(), 0xFFFFB830.toInt())
            )
            BulletVisualKind.HOMING_MISSILE -> renderGrid(
                listOf(
                    ".oo.....oooo....",
                    "oAAoo..oLLCCoo..",
                    "oWWAAooLWWCCWWo.",
                    "oAAoo..oLLCCoo..",
                    ".oo.....oooo...."
                ),
                pal(0xFFFF2E63.toInt(), 0xFFFFB830.toInt())
            )
            BulletVisualKind.SUPREME_SOLAR_FLARE -> renderGrid(
                listOf(
                    "......oooo......",
                    "....ooAWWAoo....",
                    "..ooAALWWLAAoo..",
                    ".oAACCWWWWCCAAo.",
                    "oAAWWWWWWWWWWAAo",
                    "oAAWWWWWWWWWWAAo",
                    ".oAACCWWWWCCAAo.",
                    "..ooAALWWLAAoo..",
                    "....ooAWWAoo....",
                    "......oooo......"
                ),
                pal(0xFF00F0FF.toInt(), 0xFFFFE066.toInt())
            )
            BulletVisualKind.ENEMY_SLIME_GLOB -> renderGrid(
                listOf(
                    "...oooooo...",
                    ".ooRRWWWRoo.",
                    "oRRWWWRRRRRo",
                    "oRRRRRRRRRDo",
                    ".oRRRRRRDDo.",
                    "..ooDDDooo..",
                    "....oooo...."
                ),
                mapOf('o' to o, 'R' to 0xFFFF365C.toInt(), 'W' to 0xFFFFCDD8.toInt(), 'D' to 0xFF9F1239.toInt())
            )
            BulletVisualKind.ENEMY_VENOM_NEEDLE -> renderGrid(
                listOf(
                    ".........oooo..",
                    "..oooo..oGGWWo.",
                    ".oGGGGooGWWWWWo",
                    "oGGGGGGGGWWWWWo",
                    ".oGGGGooGWWWWWo",
                    "..oooo..oGGWWo.",
                    ".........oooo.."
                ),
                mapOf('o' to o, 'G' to 0xFF84CC16.toInt(), 'W' to 0xFFECFCCB.toInt())
            )
            BulletVisualKind.ENEMY_BONE_ARROW -> renderGrid(
                listOf(
                    "...........oo..",
                    ".oWWo.....oWWo.",
                    "oWWWWoooooWWWWo",
                    ".oWWo.....oWWo.",
                    "...........oo.."
                ),
                mapOf('o' to o, 'W' to 0xFFFEF3C7.toInt())
            )
            BulletVisualKind.ENEMY_FIRE_BOMB -> renderGrid(
                listOf(
                    "....oo..oYo...",
                    "...oFFooFo....",
                    "..oFFFFoooo...",
                    ".oFYYFFKKKKo..",
                    "oFFYYFFKKKKKo.",
                    "oFFFFFFKWWKKo.",
                    ".oFFFFKKKKKo..",
                    "..oFFKKKKKo...",
                    "...ooooooo...."
                ),
                mapOf('o' to o, 'F' to 0xFFFF6B1A.toInt(), 'Y' to 0xFFFEF08A.toInt(), 'K' to 0xFF27272A.toInt(), 'W' to 0xFFA1A1AA.toInt())
            )
            BulletVisualKind.ENEMY_FROST_SHARD -> renderGrid(
                listOf(
                    ".....ooo......",
                    "...ooCWWoo....",
                    ".ooCCCWWWWoo..",
                    "oCCCWWWWWWCCo.",
                    ".ooCCCWWWWoo..",
                    "...ooCWWoo....",
                    ".....ooo......"
                ),
                mapOf('o' to o, 'C' to 0xFF38BDF8.toInt(), 'W' to 0xFFE0F2FE.toInt())
            )
            BulletVisualKind.ENEMY_HEX_SKULL -> renderGrid(
                listOf(
                    "...oooooo...",
                    "..oPPWWPPo..",
                    ".oPPWWWWPPo.",
                    ".oPWWoWWoPo.",
                    ".oPPWWWWPPo.",
                    "..oPPWWPPo..",
                    "..oPoWWoPo..",
                    "...oo..oo..."
                ),
                mapOf('o' to o, 'P' to 0xFFC084FC.toInt(), 'W' to 0xFFF5D0FE.toInt())
            )
            BulletVisualKind.BOSS_CRIMSON_BLADE -> renderGrid(
                listOf(
                    ".....ooooo......",
                    "....oRRWWRoo....",
                    "..ooRRWWWWWRo...",
                    ".oRRWWWWWWWRRo..",
                    "oRRWWWRRRRRRRo..",
                    ".oRRWWWWWWWRRo..",
                    "..ooRRWWWWWRo...",
                    "....oRRWWRoo....",
                    ".....ooooo......"
                ),
                mapOf('o' to o, 'R' to 0xFFFF1E56.toInt(), 'W' to 0xFFFFCBD6.toInt())
            )
            BulletVisualKind.BOSS_VOID_STAR -> renderGrid(
                listOf(
                    "......oo......",
                    ".....oGGoo....",
                    "....oGYYGo....",
                    ".oooGYYYYGooo.",
                    "oPPGGYWWYGGPPo",
                    ".ooPGGYYGGPoo.",
                    "...oPGYYGPo...",
                    "..oPPoGGoPPo..",
                    "..oPo.oo.oPo..",
                    "...o......o..."
                ),
                mapOf('o' to o, 'P' to 0xFF9333EA.toInt(), 'G' to 0xFFFFB830.toInt(), 'Y' to 0xFFFEF08A.toInt(), 'W' to w)
            )
        }
    }

    private fun buildEquipIcon(slot: EquipSlot, rarity: EquipRarity): ImageBitmap {
        val o = 0xFF090612.toInt()
        val m = 0xFF6B7280.toInt()
        val ml = 0xFFCBD5E1.toInt()
        val md = 0xFF334155.toInt()
        val gold = 0xFFF59E0B.toInt()
        val goldL = 0xFFFDE68A.toInt()
        val gem: Int = when (rarity) {
            EquipRarity.RARE -> 0xFF38BDF8.toInt()
            EquipRarity.EPIC -> 0xFFC084FC.toInt()
            EquipRarity.LEGENDARY -> 0xFFFFB830.toInt()
            EquipRarity.MYTHIC -> 0xFFFF2E63.toInt()
        }
        val gemL: Int = when (rarity) {
            EquipRarity.RARE -> 0xFFE0F2FE.toInt()
            EquipRarity.EPIC -> 0xFFF5D0FE.toInt()
            EquipRarity.LEGENDARY -> 0xFFFFFBEB.toInt()
            EquipRarity.MYTHIC -> 0xFFFFCBD6.toInt()
        }
        val palette = mapOf(
            'o' to o, 'M' to m, 'L' to ml, 'D' to md,
            'G' to gold, 'Y' to goldL, 'R' to gem, 'W' to gemL
        )
        return when (slot) {
            EquipSlot.HELMET -> renderGrid(
                listOf(
                    "......oooo......",
                    ".....oRRRRo.....",
                    "....oRWWWWRo....",
                    "...ooGGGGGGoo...",
                    "..oLLLLMMMMMMo..",
                    ".oLLMMMGRRMMMDo.",
                    ".oLMMMMGWRMMMDo.",
                    ".oMMMMMGGGGMMDo.",
                    ".oMMDooooooDMDo.",
                    ".oMMDoWWWWoDMDo.",
                    ".oMMDooooooDMDo.",
                    "..oMDDMMMMDDDo..",
                    "..oDDDDooDDDDo..",
                    "...ooDD..DDoo...",
                    ".....oo..oo.....",
                    "................"
                ),
                palette
            )
            EquipSlot.ARMOR -> renderGrid(
                listOf(
                    "..oooo....oooo..",
                    ".oLLLLooooLLLLo.",
                    "oLLMMMDooDMMMDDo",
                    "oLMMMMMGGMMMMMDo",
                    ".oDMMMGYYGMMMDo.",
                    "..oMMMGWWGMMDo..",
                    "..oMMMGWRGMMDo..",
                    "..oMMMGGRGMMDo..",
                    "..oMMMMGGMMMDo..",
                    "...oLMMMMMMDo...",
                    "...oMMMMMMDDo...",
                    "...oGGDDDDGGo...",
                    "...oYMMMMMMDo...",
                    "....oDDDDDDo....",
                    ".....oooooo.....",
                    "................"
                ),
                palette
            )
            EquipSlot.RING -> renderGrid(
                listOf(
                    "......oooo......",
                    ".....oRWWWo.....",
                    "....oRWWWRRo....",
                    "....oRRRRRRo....",
                    ".....oGGGGoo....",
                    "...ooGYYYYGGoo..",
                    "..oGGLLooLLGGDo.",
                    ".oGGLo....oLGGDo",
                    ".oGGo......oGGDo",
                    ".oGGo......oGGDo",
                    ".oGGo......oGGDo",
                    "..oGDo....oDGDo.",
                    "...oDGGGGGGDDo..",
                    "....ooDDDDooo...",
                    "......oooo......",
                    "................"
                ),
                palette
            )
            EquipSlot.CORE -> renderGrid(
                listOf(
                    "......oooo......",
                    "....ooYYYYoo....",
                    "...oYDoRRoDYo...",
                    "..oYDoRWWWoDYo..",
                    ".oYDoRWWWRRoDYo.",
                    "oYDoRRWWWRRRoDYo",
                    "oGDoRRRRRRRRoDGo",
                    "oGDoRRRRRRRRoDGo",
                    "oGDoRRRRRRRRoDGo",
                    ".oDDoRRRRRRoDDo.",
                    "..oDDoRRRRoDDo..",
                    "...oDDoRRoDDo...",
                    "....ooDGGDoo....",
                    "......oDDo......",
                    ".......oo.......",
                    "................"
                ),
                palette
            )
        }
    }

    /** Crisp pixel-art HUD icons rendered with FilterQuality.None. */
    fun hudIcon(iconKey: String): ImageBitmap {
        synchronized(propCache) {
            return propCache.getOrPut("hud_$iconKey") { buildHudIcon(iconKey) }
        }
    }

    private fun buildHudIcon(key: String): ImageBitmap {
        val o = 0xFF0A0714.toInt()
        return when (key) {
            "heart" -> renderGrid(
                listOf(
                    "..oooo..oooo..",
                    ".oRRRRooRRRRo.",
                    "oRWWWRRRRkRRRo",
                    "oRWWRRRRRRRRRo",
                    "oRRRRRRRRRRRRo",
                    "oRRRRRRRRRRDDo",
                    ".oRRRRRRRRDDo.",
                    "..oRRRRRRDDo..",
                    "...oRRRRDDo...",
                    "....oRRDDo....",
                    ".....oDDo.....",
                    "......oo......"
                ),
                mapOf('o' to o, 'R' to 0xFFFF2E63.toInt(), 'W' to 0xFFFFB3C6.toInt(), 'k' to 0xFFFF5C8A.toInt(), 'D' to 0xFFC2184B.toInt())
            )
            "shield" -> renderGrid(
                listOf(
                    "...oooooooooo...",
                    ".ooLLLLLLLLLLoo.",
                    "oLLGGGGGGGGGGDDo",
                    "oLGGAAAAAAAAADDo",
                    "oLGGAAAWWAAAADDo",
                    "oLGGAAWCCWAAADDo",
                    "oLGGAWCCCCWAADDo",
                    ".oLGAWCCCCWADDo.",
                    ".oLGAAWCCWAADDo.",
                    "..oLGAAWWAAADo..",
                    "..oLGAAAAAADDo..",
                    "...oLGGGGGDDo...",
                    "....oLGGGGDo....",
                    ".....oLGGDo.....",
                    "......oDDo......",
                    ".......oo......."
                ),
                mapOf(
                    'o' to o,
                    'G' to 0xFFF59E0B.toInt(),
                    'A' to 0xFFD97706.toInt(),
                    'L' to 0xFFFDE68A.toInt(),
                    'D' to 0xFF92400E.toInt(),
                    'C' to 0xFF38BDF8.toInt(),
                    'W' to 0xFFE0F9FF.toInt()
                )
            )
            "btn_attack" -> renderGrid(
                listOf(
                    "..........ooo...",
                    ".........oWWWo..",
                    "........oWWRRWo.",
                    "..o....oWWRRRo..",
                    "......oWWRRRo...",
                    ".....oWWRRRo..o.",
                    "..oo.oWWRRRo....",
                    ".oGGooWRRRo.....",
                    ".oYYGGWRRo......",
                    "..oGGYYGGo......",
                    "...oDDGYYGo.....",
                    "..oBBDoGYYo.....",
                    ".oBBDo..oo......",
                    "oYYBDo..........",
                    "oGYYo...........",
                    ".ooo............"
                ),
                mapOf(
                    'o' to o,
                    'W' to 0xFFFFF5F7.toInt(),
                    'R' to 0xFFFF2E63.toInt(),
                    'G' to 0xFFFFB830.toInt(),
                    'Y' to 0xFFFFF3B0.toInt(),
                    'D' to 0xFF92400E.toInt(),
                    'B' to 0xFF7C2D12.toInt()
                )
            )
            "btn_move" -> renderGrid(
                listOf(
                    ".......oo.......",
                    "......oWWo......",
                    ".....oWCCWo.....",
                    "....oCCCCCCo....",
                    "...oCCDDDDCCo...",
                    "....ooo..ooo....",
                    "..oo...oo...oo..",
                    ".oWCo.oWWo.oCWo.",
                    "oWCCo.oCCo.oCCWo",
                    ".oDCo.oDDo.oCDo.",
                    "..oo...oo...oo..",
                    "....ooo..ooo....",
                    "...oCCDDDDCCo...",
                    "....oCCCCCCo....",
                    ".....oWDDWo.....",
                    "......oooo......"
                ),
                mapOf(
                    'o' to o,
                    'W' to 0xFFE0F9FF.toInt(),
                    'C' to 0xFF00F0FF.toInt(),
                    'D' to 0xFF0284C7.toInt()
                )
            )
            "btn_dash" -> renderGrid(
                listOf(
                    "........oooooo..",
                    ".......oWWWWEEo.",
                    "......oWWEEEEo..",
                    ".ooo.oWWEEEEo...",
                    "oEEooWWEEEEo....",
                    "...oWWEEEEEEEEo.",
                    "..oWWEEEEEEEEEDo",
                    ".ooEEEEEWWEEEEDo",
                    "oEEoo..oWWEEDDo.",
                    "......oWWEEDDo..",
                    "..oo.oWWEEDDo...",
                    ".oEEoWWEEDDo....",
                    "....oEEEDDo.....",
                    "...oEEDDo.......",
                    "..oEDDo.........",
                    "..ooo..........."
                ),
                mapOf(
                    'o' to o,
                    'W' to 0xFFECFDF5.toInt(),
                    'E' to 0xFF2EE59D.toInt(),
                    'D' to 0xFF059669.toInt()
                )
            )
            "btn_skill1" -> renderGrid(
                listOf(
                    ".......oo.......",
                    "...o..oWWo...o..",
                    "..oWo.oWWo..oWo.",
                    "...o..oCCo...o..",
                    ".....oCWCCo.....",
                    "....oCCWWCCo....",
                    ".oooCCCWWCCCooo.",
                    "oWWCCCCWWCCCCWWo",
                    "oCCCCCCWWCCCCCCo",
                    ".oooCCCDDCCDooo.",
                    "....oCCDDCCo....",
                    ".....oCDCCo.....",
                    "..o...oCCo...o..",
                    ".oCo..oDDo..oCo.",
                    "..o...oDDo...o..",
                    ".......oo......."
                ),
                mapOf(
                    'o' to o,
                    'W' to 0xFFFFFFFF.toInt(),
                    'C' to 0xFF00F0FF.toInt(),
                    'D' to 0xFF0284C7.toInt()
                )
            )
            "btn_skill2" -> renderGrid(
                listOf(
                    ".......oo.......",
                    "......oYYo......",
                    ".....oYGGo..o...",
                    "..o..oGGRo.oYo..",
                    ".oYo.oGRRo.oGRo.",
                    ".oGo.oRGGooGRRo.",
                    ".oGRooRYYGGGRRo.",
                    "oRGRRRYYWWGGGRRo",
                    "oRGGGRYYWWYYGRRo",
                    "oRGGGYWWWWYYGRRo",
                    ".oRGGYWWWWYGGRo.",
                    ".oDGGYWWWWYGGDo.",
                    "..oDGGYYYYGGDo..",
                    "...oDGGGGGGDo...",
                    "....ooDDDDoo....",
                    "......oooo......"
                ),
                mapOf(
                    'o' to o,
                    'W' to 0xFFFFFBEB.toInt(),
                    'Y' to 0xFFFEF08A.toInt(),
                    'G' to 0xFFFFB830.toInt(),
                    'R' to 0xFFFF4D6D.toInt(),
                    'D' to 0xFFB45309.toInt()
                )
            )
            "energy" -> renderGrid(
                listOf(
                    "......oo......",
                    ".....oCCo.....",
                    "....oCWWCo....",
                    "...oCWCCCo....",
                    "..oCWCCCCCo...",
                    ".oCWCCCCCCDo..",
                    "oCCWCCCCCCCDo.",
                    ".oCCCCCCCCDo..",
                    "..oCCCCCCDo...",
                    "...oCCCCDo....",
                    "....oCCDo.....",
                    ".....oDo......",
                    "......oo......"
                ),
                mapOf('o' to o, 'C' to 0xFF00D8FF.toInt(), 'W' to 0xFFE0F9FF.toInt(), 'D' to 0xFF0284C7.toInt())
            )
            "coin" -> renderGrid(
                listOf(
                    "...oooooo...",
                    "..oGGGGGGoo.",
                    ".oGLLGGGGDGo",
                    "oGLGYYYYGGDo",
                    "oGGGYWWYGGDo",
                    "oGGGYWWYGGDo",
                    "oGGGYWWYGGDo",
                    "oGGGYYYYGGDo",
                    ".oGGGGGGDDo.",
                    "..ooDDDDoo..",
                    "....oooo...."
                ),
                mapOf('o' to o, 'G' to 0xFFFFB830.toInt(), 'L' to 0xFFFFF3B0.toInt(), 'Y' to 0xFFF59E0B.toInt(), 'W' to 0xFFFFFBEB.toInt(), 'D' to 0xFFB45309.toInt())
            )
            "shard" -> renderGrid(
                listOf(
                    ".....oo.....",
                    "....oPPo....",
                    "...oPWWPo...",
                    "..oPWPPDPo..",
                    ".oPWPPPPDPo.",
                    "oPPPPPPPPDDo",
                    ".oPPPPPPDDo.",
                    "..oPPPPDDo..",
                    "...oPPDDo...",
                    "....oDDo....",
                    ".....oo....."
                ),
                mapOf('o' to o, 'P' to 0xFFC084FC.toInt(), 'W' to 0xFFF5D0FE.toInt(), 'D' to 0xFF7E22CE.toInt())
            )
            "bag" -> renderGrid(
                listOf(
                    "....oooo....",
                    "...oD..Do...",
                    "..ooLLLLoo..",
                    ".oBBBBBBBBo.",
                    "oBBLBBBBBBDo",
                    "oBBBBGGBBBDo",
                    "oBBBBYYBBBDo",
                    "oBDDDGGDDDDo",
                    "oBBBBBBBBBDo",
                    ".oBDDDDDDDo.",
                    "..oooooooo.."
                ),
                mapOf('o' to o, 'B' to 0xFF64748B.toInt(), 'L' to 0xFF94A3B8.toInt(), 'D' to 0xFF334155.toInt(), 'G' to 0xFFB45309.toInt(), 'Y' to 0xFFE5C07B.toInt())
            )
            "mystery_box" -> renderGrid(
                listOf(
                    "..oooooooooo..",
                    ".oGGGGGGGGGGoo",
                    "oGLLLLPPPPPPGo",
                    "oGPPPPPPWWWWGo",
                    "oGDDDDGGPPPGGo",
                    "oGDDDDGYYYYGDo",
                    "oGPPPPGYYYYGDo",
                    "oGPPPPGGPPPGDo",
                    "oGDDDDPPPPPDDo",
                    "oGDDDDDDDDDDDo",
                    ".oGGGGGGGGGGoo",
                    "..oooooooooo.."
                ),
                mapOf('o' to o, 'G' to 0xFFF59E0B.toInt(), 'L' to 0xFFFDE68A.toInt(), 'Y' to 0xFFFEF08A.toInt(), 'P' to 0xFF9333EA.toInt(), 'W' to 0xFFF0ABFC.toInt(), 'D' to 0xFF4C1D95.toInt())
            )
            "anvil_icon" -> renderGrid(
                listOf(
                    ".oooooooooo.",
                    "oLLLLLLLLLLo",
                    "oSSSSCCSSSSo",
                    ".ooSSSSSSoo.",
                    "...oSSSSo...",
                    "...oSSSSo...",
                    "..oLSSSSLoo.",
                    ".oSSSSSSSSSo",
                    ".ooooooooooo"
                ),
                mapOf('o' to o, 'S' to 0xFF475569.toInt(), 'L' to 0xFF94A3B8.toInt(), 'C' to 0xFF38BDF8.toInt())
            )
            "merchant_icon" -> renderGrid(
                listOf(
                    "....oooo....",
                    "...oGGGGoo..",
                    "..ooDDDDoo..",
                    ".oEELLLLEEo.",
                    "oEEGGYYGGEDo",
                    "oEGGGGGGGGDo",
                    "oEGYYGGYYGDo",
                    ".oGGGGGGGGDo",
                    "..oDDDDDDDo.",
                    "...ooooooo.."
                ),
                mapOf('o' to o, 'E' to 0xFF10B981.toInt(), 'L' to 0xFF6EE7B7.toInt(), 'G' to 0xFFF59E0B.toInt(), 'Y' to 0xFFFEF08A.toInt(), 'D' to 0xFF065F46.toInt())
            )
            "pause_icon" -> renderGrid(
                listOf(
                    ".ooo..ooo.",
                    "oWGGooGGWo",
                    "oGGGooGGGo",
                    "oGGGooGGGo",
                    "oGGGooGGGo",
                    "oGGGooGGGo",
                    "oDDDooDDDo",
                    ".ooo..ooo."
                ),
                mapOf('o' to o, 'W' to 0xFFFEF08A.toInt(), 'G' to 0xFFFFB830.toInt(), 'D' to 0xFFB45309.toInt())
            )
            else -> renderGrid(
                listOf(
                    "...oooooo...",
                    "..oGGGGGGoo.",
                    "..oGo..oGoo.",
                    ".ooGooooGoo.",
                    "oGGLLLLLLGGo",
                    "oGGGGooGGGDo",
                    "oGGGGooGGDDo",
                    "oGGGGGGGGDDo",
                    "oDDDDDDDDDDo",
                    ".oooooooooo."
                ),
                mapOf('o' to o, 'G' to 0xFFFFB830.toInt(), 'L' to 0xFFFFF3B0.toInt(), 'D' to 0xFFB45309.toInt())
            )
        }
    }

    private fun renderGrid(rows: List<String>, colorMap: Map<Char, Int>): ImageBitmap {
        val h = rows.size
        val w = rows.first().length
        val pixels = IntArray(w * h)
        for (y in 0 until h) {
            val row = rows[y]
            for (x in 0 until w) {
                pixels[y * w + x] = colorMap[row[x]] ?: 0x00000000
            }
        }
        return Bitmap.createBitmap(pixels, w, h, Bitmap.Config.ARGB_8888).asImageBitmap()
    }

    /** Generates 3 crisp 16x16 pixel-art floor tile variants for each of the 6 biomes (cached once). */
    fun biomeFloorTiles(biomeId: String): List<ImageBitmap> {
        synchronized(biomeFloorCache) {
            biomeFloorCache[biomeId]?.let { return it }
            val tiles = buildBiomeFloorTiles(biomeId)
            biomeFloorCache[biomeId] = tiles
            return tiles
        }
    }

    /** Generates a crisp 16x20 2.5D beveled pixel pillar/obstacle sprite per biome (cached once). */
    fun biomeObstacleTile(biomeId: String): ImageBitmap {
        synchronized(biomeObstacleCache) {
            biomeObstacleCache[biomeId]?.let { return it }
            val bmp = buildBiomeObstacleTile(biomeId)
            biomeObstacleCache[biomeId] = bmp
            return bmp
        }
    }

    private fun buildBiomeFloorTiles(biomeId: String): List<ImageBitmap> {
        val (base, alt, grout, hi, acc) = when (biomeId) {
            "crimson_spire" -> intArrayOf(0xFF1E0D1B.toInt(), 0xFF281223.toInt(), 0xFF11070F.toInt(), 0xFF3A1A32.toInt(), 0xFFFF2E63.toInt())
            "void_foundry" -> intArrayOf(0xFF1B150E.toInt(), 0xFF251D13.toInt(), 0xFF0E0B07.toInt(), 0xFF382C1D.toInt(), 0xFFFFB830.toInt())
            "frost_sanctum" -> intArrayOf(0xFF0D202E.toInt(), 0xFF132D40.toInt(), 0xFF061119.toInt(), 0xFF1E445E.toInt(), 0xFF67E8F9.toInt())
            "venom_crypt" -> intArrayOf(0xFF0D2118.toInt(), 0xFF142E21.toInt(), 0xFF06120C.toInt(), 0xFF204533.toInt(), 0xFF2EE59D.toInt())
            "astral_core" -> intArrayOf(0xFF150C2E.toInt(), 0xFF1F1240.toInt(), 0xFF0A0619.toInt(), 0xFF2F1D5E.toInt(), 0xFFC084FC.toInt())
            else -> intArrayOf(0xFF121126.toInt(), 0xFF191733.toInt(), 0xFF090814.toInt(), 0xFF25234A.toInt(), 0xFF00F0FF.toInt())
        }.let { c -> listOf(c[0], c[1], c[2], c[3], c[4]) }
        val palette = mapOf('.' to base, ',' to alt, 'g' to grout, 'h' to hi, 'a' to acc)
        val v0 = renderGrid(
            listOf(
                "hhhhhhhhhhhhhhhg",
                "h..............g",
                "h.,..........,.,",
                "h...,........,,g",
                "h.......g......g",
                "h...,,.,g......g",
                "h......ggg.....g",
                "h..,,,,...,,,..g",
                "h.........,....g",
                "h...,........,,g",
                "h......,.......g",
                "h..g........g..g",
                "h.,...........,g",
                "h......,,,.....g",
                "h..............g",
                "gggggggggggggggg"
            ),
            palette
        )
        val v1 = renderGrid(
            listOf(
                "hhhhhhhhhhhhhhhg",
                "h.,.,.,.,.,.,.,g",
                "h,..,,,,,,,,..,g",
                "h..,...,,...,..g",
                "h..,........,..g",
                "h..,...,,...,..g",
                "h..,..a..a..,..g",
                "h..,...aa...,..g",
                "h..,...aa...,..g",
                "h..,..a..a..,..g",
                "h..,...,,...,..g",
                "h..,........,..g",
                "h..,...,,...,..g",
                "h,..,,,,,,,,..,g",
                "h.,.,.,.,.,.,.,g",
                "gggggggggggggggg"
            ),
            palette
        )
        val v2 = renderGrid(
            listOf(
                "hhhhhhhhhhhhhhhg",
                "h...g......g...g",
                "h...g..aa..g...g",
                "h...g......g...g",
                "hgggg......ggggg",
                "h..............g",
                "h..,..,,,,..,..g",
                "h..,.,....,.a..g",
                "h..a.,....,...,g",
                "h..,..,,,,..,..g",
                "h..............g",
                "hgggg......ggggg",
                "h...g......g...g",
                "h...g..,,..g...g",
                "h...g......g...g",
                "gggggggggggggggg"
            ),
            palette
        )
        return listOf(v0, v1, v2)
    }

    private fun buildBiomeObstacleTile(biomeId: String): ImageBitmap {
        val c = when (biomeId) {
            "crimson_spire" -> intArrayOf(0xFF4B1C36.toInt(), 0xFF70284E.toInt(), 0xFF2B0F1F.toInt(), 0xFF1A0813.toInt(), 0xFF8C3662.toInt(), 0xFFFF2E63.toInt(), 0xFF0A040A.toInt())
            "void_foundry" -> intArrayOf(0xFF4A3A25.toInt(), 0xFF6B5336.toInt(), 0xFF2D2216.toInt(), 0xFF1C150D.toInt(), 0xFF8F6E3E.toInt(), 0xFFFFB830.toInt(), 0xFF0B0805.toInt())
            "frost_sanctum" -> intArrayOf(0xFF234D6B.toInt(), 0xFF3E779E.toInt(), 0xFF122C40.toInt(), 0xFF0A1A26.toInt(), 0xFF7DD3FC.toInt(), 0xFF67E8F9.toInt(), 0xFF050E16.toInt())
            "venom_crypt" -> intArrayOf(0xFF244F39.toInt(), 0xFF387555.toInt(), 0xFF143022.toInt(), 0xFF0B1C13.toInt(), 0xFF4EA879.toInt(), 0xFF2EE59D.toInt(), 0xFF040D08.toInt())
            "astral_core" -> intArrayOf(0xFF3B2475.toInt(), 0xFF5A38AD.toInt(), 0xFF211347.toInt(), 0xFF130B2B.toInt(), 0xFF936BFF.toInt(), 0xFFC084FC.toInt(), 0xFF070412.toInt())
            else -> intArrayOf(0xFF2E2A59.toInt(), 0xFF484385.toInt(), 0xFF1B1838.toInt(), 0xFF100E24.toInt(), 0xFF645EB0.toInt(), 0xFF00F0FF.toInt(), 0xFF070612.toInt())
        }
        val palette = mapOf('T' to c[0], 'H' to c[1], 'F' to c[2], 'D' to c[3], 'R' to c[4], 'A' to c[5], 'o' to c[6])
        return renderGrid(
            listOf(
                "oooooooooooooooo",
                "oHHHHHHHHHHHHHHo",
                "oHTTTTTTTTTTTTHo",
                "oHTRRTTTTTTRRTHo",
                "oHTRAAATTTAAARTo",
                "oHTRTTTTTTTTARTo",
                "oHTTRTTTTTTRRTTo",
                "oHTTTTTTTTTTTTHo",
                "oRRRRRRRRRRRRRRo",
                "oFFFFFFFFFFFFFFo",
                "oFFAAFFFFFFAAFFo",
                "oFFAAFFFFFFAAFFo",
                "oFFFFFFAAFFFFFFo",
                "oFFFFFFAAFFFFFFo",
                "oFDFFFFFFFFFFDFo",
                "oFDFFAAAAAAFFDFo",
                "oFDDDDDDDDDDDDFo",
                "oDDDDDDDDDDDDDDo",
                "oDDDDDDDDDDDDDDo",
                "oooooooooooooooo"
            ),
            palette
        )
    }

    private fun buildPropSprite(propKey: String): ImageBitmap {
        val outline = 0xFF0A0814.toInt()
        val gold = 0xFFFFB830.toInt()
        val goldLight = 0xFFFFE58F.toInt()
        val wood = 0xFF6B3E26.toInt()
        val woodDark = 0xFF422416.toInt()
        val cyan = 0xFF00F0FF.toInt()
        val purple = 0xFFB366FF.toInt()
        val stone = 0xFF46425E.toInt()
        val stoneLight = 0xFF706B94.toInt()
        return when (propKey) {
            "chest" -> renderGrid(
                listOf(
                    "...oooooooooooooooo..",
                    "..oGGGGGGGGGGGGGGGGoo",
                    ".oGLLWWWWWWWWWWWWLLGo",
                    ".oGWWGGGGGGGGGGGGWWGo",
                    ".oGGGGGGGGLLGGGGGGGGo",
                    ".oGDDDDGGCCCCGGDDDDGo",
                    ".oGDDDDGGCCCCGGDDDDGo",
                    ".oGDDDDGGGGGGGGDDDDGo",
                    ".oGWWWWDDDDDDDDWWWWGo",
                    ".oGDDDDDDDDDDDDDDDDGo",
                    "..oGGGGGGGGGGGGGGGGo.",
                    "...oooooooooooooooo.."
                ),
                mapOf('o' to outline, 'G' to gold, 'L' to goldLight, 'W' to wood, 'D' to woodDark, 'C' to cyan)
            )
            "anvil" -> renderGrid(
                listOf(
                    "..oooooooooooooooo..",
                    ".oLLLLLLLLLLLLLLLLo.",
                    ".oSSSSCCCCCCCCSSSSo.",
                    "..ooSSSSSSSSSSSSoo..",
                    "....ooSSSSSSSSoo....",
                    ".....oSSSSSSSSo.....",
                    "....oSSSSSSSSSSo....",
                    "...oLLSSSSSSSSLLo...",
                    "..oSSSSSSSSSSSSSSo..",
                    "..oooooooooooooooo.."
                ),
                mapOf('o' to outline, 'S' to stone, 'L' to stoneLight, 'C' to cyan)
            )
            "merchant" -> renderGrid(
                listOf(
                    "......oooooo......",
                    "....ooEEEEEEoo....",
                    "...oEELLLLLLEEo...",
                    "..oEELDDDDDDLEEo..",
                    "..oEEDDoCCoDDEEo..",
                    "..oEEDDDDDDDDEEo..",
                    "...ooEPPPPPPEoo...",
                    "..oPPPPGGGGPPPPo..",
                    ".oPPPPGBBBBGPPPPo.",
                    ".oPPPGWWGGWBGPPGo.",
                    "oPPPPGGGGGGGGPPLLo",
                    "oPPDDPPPPPPPPDLLLo",
                    ".oDDDDDDDDDDDDLLo.",
                    "..oooooooooooooo.."
                ),
                mapOf(
                    'o' to outline,
                    'E' to 0xFF0E6B52.toInt(),
                    'L' to 0xFF2EE59D.toInt(),
                    'D' to 0xFF082A24.toInt(),
                    'C' to 0xFFFFE58F.toInt(),
                    'P' to 0xFF4C2A6B.toInt(),
                    'G' to gold,
                    'B' to wood,
                    'W' to goldLight
                )
            )
            else -> renderGrid(
                listOf(
                    "......oooooo......",
                    ".....oPPPPPPo.....",
                    "....oPPCCCCPPo....",
                    "....oPPCCCCPPo....",
                    ".....oPPPPPPo.....",
                    "...oooSSSSSSooo...",
                    "..oLLSSSSSSSSLLo..",
                    "..oSSPPCCCCPPSSo..",
                    "..oSSSSSSSSSSSSo..",
                    ".oLLSSSSSSSSSSLLo.",
                    ".oSSSSSSSSSSSSSSo.",
                    ".oooooooooooooooo."
                ),
                mapOf('o' to outline, 'S' to stone, 'L' to stoneLight, 'P' to purple, 'C' to cyan)
            )
        }
    }
}
