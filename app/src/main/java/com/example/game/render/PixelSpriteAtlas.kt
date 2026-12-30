package com.example.game.render

import android.content.Context
import android.content.res.Resources
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.annotation.DrawableRes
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
 * Loads and caches high-detail transparent pixel-art PNG sprites (256px heroines, 224px anime-girl pets,
 * 160px pixel weapons, and 192px–224px gothic dungeon enemies & bosses) with nearest-neighbor clarity
 * and zero per-frame allocations at 120Hz–240Hz.
 */
object PixelSpriteAtlas {
    @Volatile
    private var appResources: Resources? = null

    private val drawableCache = HashMap<Int, ImageBitmap>()
    private val propCache = HashMap<String, ImageBitmap>()
    private val skinFilterCache = HashMap<String, ColorFilter?>()
    private val enemyFilterCache = HashMap<EnemyKind, ColorFilter?>()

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

    fun heroineSprite(heroId: String, @Suppress("UNUSED_PARAMETER") skinId: String = "", @Suppress("UNUSED_PARAMETER") frame: Int = 0): ImageBitmap {
        val hero = HeroCatalog.heroById(heroId)
        return loadDrawable(hero.portraitRes)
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

    /**
     * Subtle palette tint for alternate heroine skins so all 12 skins look visibly distinct
     * while preserving 100% of the crisp high-detail pixel-art shading and outlines.
     */
    fun skinColorFilter(skinId: String): ColorFilter? {
        return skinFilterCache.getOrPut(skinId) {
            val skin = HeroCatalog.skinById(skinId)
            if (skin.isDefault) return@getOrPut null
            val c = skin.accentColor
            // Blend 28% skin hue tint while keeping contrast crisp
            val r = 0.78f + c.red * 0.34f
            val g = 0.78f + c.green * 0.34f
            val b = 0.78f + c.blue * 0.34f
            ColorFilter.colorMatrix(
                ColorMatrix(
                    floatArrayOf(
                        r, 0f, 0f, 0f, c.red * 22f,
                        0f, g, 0f, 0f, c.green * 22f,
                        0f, 0f, b, 0f, c.blue * 22f,
                        0f, 0f, 0f, 1f, 0f
                    )
                )
            )
        }
    }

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
            else -> renderGrid( // gothic spire relic shrine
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
