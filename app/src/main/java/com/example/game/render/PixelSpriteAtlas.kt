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
import com.example.game.catalog.HeroCatalog
import com.example.game.catalog.PetSpec
import com.example.game.catalog.WeaponTemplate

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
    ELITE_VALKYRIE,
    BOSS_OVERLORD,
    BOSS_CRIMSON_EMPRESS,
    BOSS_VOID_ARCHITECT
}

enum class HeroAnimPose(val frameIndex: Int) {
    IDLE(0),
    WALK(1),
    RUN(2),
    ATTACK(3)
}

/**
 * Loads and caches high-detail transparent pixel-art PNG sprites (all 12 custom-outfit unarmed heroine skins
 * with 4-pose IDLE/WALK/RUN/ATTACK animation strips, 4 anime-girl pets, 17+ weapons, and 16 enemies/bosses)
 * with zero per-frame allocations.
 */
object PixelSpriteAtlas {
    @Volatile
    private var appResources: Resources? = null

    private val drawableCache = HashMap<Int, ImageBitmap>()
    private val animFramesCache = HashMap<Int, List<ImageBitmap>>()
    private val propCache = HashMap<String, ImageBitmap>()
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
            val frameCount = 4
            val fw = (sheet.width / frameCount).coerceAtLeast(1)
            val fh = sheet.height.coerceAtLeast(1)
            val frames = List(frameCount) { idx ->
                val x = (idx * fw).coerceIn(0, (sheet.width - fw).coerceAtLeast(0))
                Bitmap.createBitmap(sheet, x, 0, fw, fh).asImageBitmap()
            }
            animFramesCache[sheetResId] = frames
            return frames
        }
    }

    /** Returns the specific unarmed animation pose (IDLE, WALK, RUN, ATTACK) for the equipped heroine & skin. */
    fun heroineAnimFrame(heroId: String, skinId: String = "", pose: HeroAnimPose = HeroAnimPose.IDLE): ImageBitmap {
        val skin = if (skinId.isNotBlank()) {
            HeroCatalog.skins.firstOrNull { it.id == skinId }
        } else null
        val resolvedSkin = skin ?: HeroCatalog.defaultSkinForHero(heroId)
        val frames = loadAnimFrames(resolvedSkin.animSheetRes)
        return frames[pose.frameIndex.coerceIn(0, frames.lastIndex)]
    }

    /** Loads the unarmed portrait sprite for the equipped skin (for Lobby/HUD avatars). */
    fun heroineSprite(heroId: String, skinId: String = "", @Suppress("UNUSED_PARAMETER") frame: Int = 0): ImageBitmap {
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

    fun petSprite(pet: PetSpec): ImageBitmap = loadDrawable(pet.spriteRes)

    fun weaponSprite(template: WeaponTemplate): ImageBitmap = loadDrawable(template.spriteRes)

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

    fun enemySprite(kind: EnemyKind): ImageBitmap {
        val resId = when (kind) {
            EnemyKind.SPIRE_CULTIST -> R.drawable.sprite_enemy_cultist
            EnemyKind.CYBER_DRONE, EnemyKind.CRIMSON_SLIME -> R.drawable.sprite_enemy_wraith
            EnemyKind.RAIL_SNIPER, EnemyKind.VOID_KNIGHT -> R.drawable.sprite_enemy_knight
            EnemyKind.FROST_ELEMENTAL -> R.drawable.sprite_enemy_frost
            EnemyKind.VENOM_SPIDER -> R.drawable.sprite_enemy_spider
            EnemyKind.MECHA_TURRET -> R.drawable.sprite_enemy_turret
            EnemyKind.SHADOW_ASSASSIN -> R.drawable.sprite_enemy_assassin
            EnemyKind.GOBLIN_BOMBER -> R.drawable.sprite_enemy_bomber
            EnemyKind.ABYSS_NECROMANCER -> R.drawable.sprite_enemy_necromancer
            EnemyKind.SHIELD_JUGGERNAUT -> R.drawable.sprite_enemy_juggernaut
            EnemyKind.ELITE_VALKYRIE, EnemyKind.BOSS_OVERLORD -> R.drawable.sprite_enemy_boss
            EnemyKind.BOSS_CRIMSON_EMPRESS -> R.drawable.sprite_boss_empress
            EnemyKind.BOSS_VOID_ARCHITECT -> R.drawable.sprite_boss_architect
        }
        return loadDrawable(resId)
    }

    /** Every skin now has its own bespoke costume artwork, so no color tint override is needed. */
    fun skinColorFilter(@Suppress("UNUSED_PARAMETER") skinId: String): ColorFilter? = null

    fun enemyColorFilter(kind: EnemyKind): ColorFilter? {
        return enemyFilterCache.getOrPut(kind) {
            when (kind) {
                EnemyKind.CRIMSON_SLIME -> ColorFilter.colorMatrix(
                    ColorMatrix(
                        floatArrayOf(
                            1.35f, 0f, 0f, 0f, 36f,
                            0f, 0.58f, 0f, 0f, 0f,
                            0f, 0f, 0.85f, 0f, 14f,
                            0f, 0f, 0f, 1f, 0f
                        )
                    )
                )
                EnemyKind.RAIL_SNIPER -> ColorFilter.colorMatrix(
                    ColorMatrix(
                        floatArrayOf(
                            0.72f, 0f, 0f, 0f, 0f,
                            0f, 1.08f, 0f, 0f, 12f,
                            0f, 0f, 1.32f, 0f, 28f,
                            0f, 0f, 0f, 1f, 0f
                        )
                    )
                )
                EnemyKind.ELITE_VALKYRIE -> ColorFilter.colorMatrix(
                    ColorMatrix(
                        floatArrayOf(
                            1.18f, 0f, 0f, 0f, 22f,
                            0f, 0.98f, 0f, 0f, 14f,
                            0f, 0f, 0.72f, 0f, 0f,
                            0f, 0f, 0f, 1f, 0f
                        )
                    )
                )
                else -> null
            }
        }
    }

    fun propSprite(propKey: String): ImageBitmap {
        return propCache.getOrPut(propKey) { buildPropSprite(propKey) }
    }

    /** Crisp pixel-art HUD icons (heart, shield, mana, coin, shard, lock) rendered with FilterQuality.None. */
    fun hudIcon(iconKey: String): ImageBitmap {
        return propCache.getOrPut("hud_$iconKey") { buildHudIcon(iconKey) }
    }

    private fun buildHudIcon(key: String): ImageBitmap {
        val o = 0xFF0A0714.toInt()
        val w = 0xFFFFFFFF.toInt()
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
                    "....oooooo....",
                    "..ooGGGGGGoo..",
                    ".oGLLGGGGGGGo.",
                    "oGLLGGGGGGGDGo",
                    "oGLGGGGGGGDGGo",
                    "oGGGGCCCCGGGDo",
                    "oGGGGCCCCGGDDo",
                    ".oGGGCCCCGDDo.",
                    ".oGGGGGGGDDo..",
                    "..oGGGGGDDo...",
                    "...oGGGDDo....",
                    "....ooDoo.....",
                    "......oo......"
                ),
                mapOf('o' to o, 'G' to 0xFFF59E0B.toInt(), 'L' to 0xFFFDE68A.toInt(), 'D' to 0xFFB45309.toInt(), 'C' to 0xFF38BDF8.toInt())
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
                mapOf('o' to o, 'G' to 0xFFFFB830.toInt(), 'L' to 0xFFFFF3B0.toInt(), 'D' to 0xFFB45309.toInt(), 'W' to w)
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
