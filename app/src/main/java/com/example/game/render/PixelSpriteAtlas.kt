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
    ELITE_VALKYRIE,
    BOSS_OVERLORD
}

/**
 * Loads and caches high-detail transparent pixel-art PNG sprites (all 12 custom-outfit heroine skins,
 * 4 anime-girl pets, 8 weapon archetypes, and gothic dungeon enemies & bosses) with zero per-frame allocations.
 */
object PixelSpriteAtlas {
    @Volatile
    private var appResources: Resources? = null

    private val drawableCache = HashMap<Int, ImageBitmap>()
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

    /** Loads the genuine custom-outfit sprite for the equipped skin (no lazy color-swap!). */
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

    fun enemySprite(kind: EnemyKind): ImageBitmap {
        val resId = when (kind) {
            EnemyKind.SPIRE_CULTIST -> R.drawable.sprite_enemy_cultist
            EnemyKind.CYBER_DRONE, EnemyKind.CRIMSON_SLIME -> R.drawable.sprite_enemy_wraith
            EnemyKind.RAIL_SNIPER, EnemyKind.VOID_KNIGHT -> R.drawable.sprite_enemy_knight
            EnemyKind.ELITE_VALKYRIE, EnemyKind.BOSS_OVERLORD -> R.drawable.sprite_enemy_boss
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
