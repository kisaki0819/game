package com.example.game.render

import android.graphics.Bitmap
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import com.example.game.catalog.HeroCatalog
import com.example.game.catalog.PetSpec
import com.example.game.catalog.SkinPalette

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
 * Generates crisp nearest-neighbor 16x16 & 24x24 2D pixel-art sprites for female heroines,
 * all 12 skins, pets, enemies, bosses, chests, and shrines. Cached in memory for zero GC churn at 120Hz+.
 */
object PixelSpriteAtlas {
    private val heroineCache = HashMap<String, ImageBitmap>()
    private val petCache = HashMap<String, ImageBitmap>()
    private val enemyCache = HashMap<EnemyKind, ImageBitmap>()
    private val propCache = HashMap<String, ImageBitmap>()
    private var lilithPortraitCache: ImageBitmap? = null

    fun heroineSprite(heroId: String, skinId: String, frame: Int): ImageBitmap {
        val key = "${heroId}_${skinId}_${frame % 2}"
        return heroineCache.getOrPut(key) {
            val palette = HeroCatalog.skinById(skinId).palette
            buildHeroineSprite(heroId, palette, frame % 2)
        }
    }

    fun lilithPixelPortrait(): ImageBitmap {
        lilithPortraitCache?.let { return it }
        val skin = HeroCatalog.defaultSkinForHero("lilith").palette
        val bmp = buildLilithPortrait(skin)
        lilithPortraitCache = bmp
        return bmp
    }

    fun petSprite(pet: PetSpec): ImageBitmap {
        return petCache.getOrPut(pet.id) { buildPetSprite(pet) }
    }

    fun enemySprite(kind: EnemyKind): ImageBitmap {
        return enemyCache.getOrPut(kind) { buildEnemySprite(kind) }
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
        val bitmap = Bitmap.createBitmap(pixels, w, h, Bitmap.Config.ARGB_8888)
        return bitmap.asImageBitmap()
    }

    private fun buildHeroineSprite(heroId: String, p: SkinPalette, frame: Int): ImageBitmap {
        val skin = 0xFFFFDFC4.toInt()
        val blush = 0xFFFFA6B8.toInt()
        val outline = 0xFF0A0814.toInt()
        val boot = 0xFF151226.toInt()

        val rows = when (heroId) {
            "lumina" -> listOf(
                "....oooooooo....",
                "..ooHHHHHHHHoo..",
                ".oHHhHHHHHHhHHo.",
                "oHHoHHHHHHHHoHHo",
                "oHoHSSSSSSSSHoHo",
                "oHoSEESSSSEESoHo",
                ".o.SBSSSSSSBS.o.",
                "...oTTTTTTTTTo..",
                "..oOOTTTTTTTOOo.",
                "..oOOOGGGGGOOOo.",
                "...oOOTTTTOOOo..",
                "...oOOoOOoOOo...",
                if (frame == 0) "....oBo..oBo...." else "...oBo....oBo...",
                if (frame == 0) "....oo....oo...." else "...oo......oo...",
                "................",
                "................"
            )
            "nova" -> listOf(
                "......oooo......",
                ".....oTTTTTo....",
                "....oOOOOOOo....",
                "..ooOOTTTTOOoo..",
                ".oOOoHHHHHHoOOo.",
                "..oHHSSSSSSHHo..",
                "..oHSEESSEESHo..",
                "..oHHSBSSBSHHo..",
                "..oOOTGGGGTOOo..",
                ".oOOOTTTTTTOOOo.",
                ".oOOTOOOOOOTOOo.",
                "..oOOTTTTTTOOo..",
                if (frame == 0) "...oBo....oBo..." else "....oBo..oBo....",
                "....oo....oo....",
                "................",
                "................"
            )
            "lilith" -> listOf(
                "...oo......oo...",
                "..oGGooooooGGo..",
                "..oHHHHHHHHHHo..",
                ".oHHhHHHHHHhHHo.",
                ".oHHSSSSSSSSHHo.",
                ".oHSEESSSSEESHo.",
                "..oHSBSSSSBSHo..",
                "..oOOTTTTTTOOo..",
                ".oOOGOTTTTOGOOo.",
                ".oOOOTTTTTTOOOo.",
                ".oOOTOOOOOOTOOo.",
                "..oOOoOOOOoOOo..",
                if (frame == 0) "...oBo....oBo..." else "....oBo..oBo....",
                "...oo......oo...",
                "................",
                "................"
            )
            else -> listOf( // Iceya - sleek bob cyber-blade heroine
                "....oooooooo....",
                "...oHHHHHHHHo...",
                "..oHHhHHHHhHHo..",
                "..oHHGGGGGGHHo..",
                "..oHSSSSSSSSHo..",
                "..oHSEESSEESHo..",
                "..oHSBSSSSBSHo..",
                "...oTTTTTTTTTo..",
                "..oOOGTTTTGOOo..",
                "..oOOOTTTTOOOo..",
                "...oOOTTTTOOo...",
                "...oOOo..oOOo...",
                if (frame == 0) "...oBo....oBo..." else "....oBo..oBo....",
                "...oo......oo...",
                "................",
                "................"
            )
        }

        val fixedRows = rows.mapIndexed { idx, row ->
            if (idx <= 7) row.replace('B', 'P') else row.replace('B', 'K')
        }
        return renderGrid(
            fixedRows,
            mapOf(
                'o' to outline,
                'H' to p.hair,
                'h' to p.hairHighlight,
                'S' to skin,
                'P' to blush,
                'E' to p.eye,
                'O' to p.outfitMain,
                'T' to p.outfitTrim,
                'G' to p.glow,
                'K' to boot
            )
        )
    }

    private fun buildLilithPortrait(p: SkinPalette): ImageBitmap {
        val rows = listOf(
            "........................",
            "....oo............oo....",
            "...oGGoo........ooGGo...",
            "...oGGGGooooooooGGGGo...",
            "....ooHHHHHHHHHHHHoo....",
            "...oHHhHHHHHHHHHHhHHo...",
            "..oHHHHhHHHHHHHHhHHHHo..",
            "..oHHHHHHHHHHHHHHHHHHo..",
            ".oHHHooSSSSSSSSSSooHHHo.",
            ".oHHHoSSSSSSSSSSSSoHHHo.",
            ".oHHoSSEEoSSSSoEESSHoHo.",
            ".oHHoSSEGoSSSSoGESSHoHo.",
            ".oHHoSSPPSSSSSSPPSSHoHo.",
            "..oHHoSSSSSooSSSSSoHHo..",
            "..oHHHoSSSSSSSSSSoHHHo..",
            "...oHHooTTTTTTTTooHHo...",
            "..oOOOOTGGGGGGGGTOOOOo..",
            ".oOOOTTOOOOOOOOOOTTOOOo.",
            ".oOOTTOOGGTTTTGGOOTTOOo.",
            "oOOTTOOOOTTTTTTOOOOTTOOo",
            "oOOTOOOOOTTTTTTOOOOOTOOo",
            "oOOOOOOOOTTTTTTOOOOOOOOo",
            "oOOOOOOOTTTTTTTTOOOOOOOo",
            "........................"
        )
        return renderGrid(
            rows,
            mapOf(
                'o' to 0xFF0A0814.toInt(),
                'H' to p.hair,
                'h' to p.hairHighlight,
                'S' to 0xFFFFE2CC.toInt(),
                'P' to 0xFFFF9BB0.toInt(),
                'E' to p.eye,
                'G' to p.glow,
                'O' to p.outfitMain,
                'T' to p.outfitTrim
            )
        )
    }

    private fun buildPetSprite(pet: PetSpec): ImageBitmap {
        val rows = listOf(
            "....oooo....",
            "..ooGGGGoo..",
            ".oGGPPPPGGoo",
            "oGPPPWWPPPG.",
            "oGPPEPPPEPG.",
            "oGPPPPPPPPG.",
            ".oGGPPPPGG..",
            "..ooGGGGoo..",
            "....oooo....",
            "............",
            "............",
            "............"
        )
        return renderGrid(
            rows,
            mapOf(
                'o' to 0xFF0A0814.toInt(),
                'P' to pet.primaryColor,
                'G' to pet.glowColor,
                'W' to 0xFFFFFFFF.toInt(),
                'E' to 0xFF0D0B1A.toInt()
            )
        )
    }

    private fun buildEnemySprite(kind: EnemyKind): ImageBitmap {
        return when (kind) {
            EnemyKind.CRIMSON_SLIME -> renderGrid(
                listOf(
                    "................",
                    ".....oooooo.....",
                    "...ooRRRRRRoo...",
                    "..oRRhRRRRRRRo..",
                    ".oRRhRRRRRRRRRo.",
                    ".oRREERRRREERRo.",
                    "oRRRERRRRRERRRRo",
                    "oRRRRRRRRRRRRRRo",
                    "oRRRRRRRRRRRRRRo",
                    ".oDDDDDDDDDDDDo.",
                    "..oooooooooooo..",
                    "................"
                ),
                mapOf(
                    'o' to 0xFF140812.toInt(),
                    'R' to 0xFFFF2E63.toInt(),
                    'h' to 0xFFFF94B2.toInt(),
                    'D' to 0xFF99123B.toInt(),
                    'E' to 0xFFFFE066.toInt()
                )
            )
            EnemyKind.CYBER_DRONE -> renderGrid(
                listOf(
                    ".....oooooo.....",
                    "...ooMMMMMMoo...",
                    "..oMMCCCCCMMMo..",
                    ".oMMCCWWWWCCMMo.",
                    "oMMMCCWCCWCCMMMo",
                    "oMMMMMMMMMMMMMMo",
                    ".oMMoCCCCCCoMMo.",
                    "..oo..oooo..oo..",
                    "....oo....oo....",
                    "................"
                ),
                mapOf(
                    'o' to 0xFF090B14.toInt(),
                    'M' to 0xFF3B4266.toInt(),
                    'C' to 0xFF00F0FF.toInt(),
                    'W' to 0xFFFFFFFF.toInt()
                )
            )
            EnemyKind.SPIRE_CULTIST -> renderGrid(
                listOf(
                    "......oooo......",
                    ".....oVVVVo.....",
                    "....oVVVVVVo....",
                    "...oVVooooVVo...",
                    "...oVoGooGoVo...",
                    "..oVVVooooVVVo..",
                    "..oVVVVGGVVVVo..",
                    ".oVVVVVGGVVVVVo.",
                    ".oVVVVVVVVVVVVo.",
                    "..oVVVVVVVVVVo..",
                    "...ooVV..VVoo...",
                    ".....oo..oo....."
                ),
                mapOf(
                    'o' to 0xFF0D061A.toInt(),
                    'V' to 0xFF5B21B6.toInt(),
                    'G' to 0xFFFFB830.toInt()
                )
            )
            EnemyKind.RAIL_SNIPER -> renderGrid(
                listOf(
                    "....oooooooo....",
                    "...oDDDDDDDDo...",
                    "..oDDAAAAAAADo..",
                    "..oDAoRRRRoADo..",
                    "..oDDDDDDDDDDo..",
                    ".oDDDDGGGGDDDDoo",
                    "oDDDDDGGGGDDDDDo",
                    ".oDDDDDDDDDDDDo.",
                    "..oDDo....oDDo..",
                    "..ooo......ooo.."
                ),
                mapOf(
                    'o' to 0xFF0A0814.toInt(),
                    'D' to 0xFF2C2A4A.toInt(),
                    'A' to 0xFF64748B.toInt(),
                    'R' to 0xFFFF2E63.toInt(),
                    'G' to 0xFFFFB830.toInt()
                )
            )
            EnemyKind.VOID_KNIGHT -> renderGrid(
                listOf(
                    "..oo........oo..",
                    ".oGGo..oo..oGGo.",
                    "..oGGooMMooGGo..",
                    "..oMMMMMMMMMMo..",
                    "..oMMoGooGoMMo..",
                    ".oMMMMMMMMMMMMo.",
                    ".oMMGGMMMMGGMMo.",
                    "oMMMMGGGGGGMMMMo",
                    "oMMMMMMGGMMMMMMo",
                    ".oMMMMMMMMMMMMo.",
                    "..oMMMo..oMMMo..",
                    "..oooo....oooo.."
                ),
                mapOf(
                    'o' to 0xFF080512.toInt(),
                    'M' to 0xFF332954.toInt(),
                    'G' to 0xFFB366FF.toInt()
                )
            )
            EnemyKind.ELITE_VALKYRIE -> renderGrid(
                listOf(
                    "oo............oo",
                    "oGoo..oooo..ooGo",
                    ".oGGooRRRRooGGo.",
                    "..oRRRRRRRRRRo..",
                    "..oRRoGooGoRRo..",
                    ".oRRRRRRRRRRRRo.",
                    "oGGGRRGGGGRRGGGo",
                    ".oGGRRRRRRRRGGo.",
                    "..oRRRRRRRRRRo..",
                    "...oRRo..oRRo...",
                    "...ooo....ooo...",
                    "................"
                ),
                mapOf(
                    'o' to 0xFF0A0814.toInt(),
                    'R' to 0xFF881337.toInt(),
                    'G' to 0xFFFFD166.toInt()
                )
            )
            EnemyKind.BOSS_OVERLORD -> renderGrid(
                listOf(
                    "..oo....oo....oo..",
                    ".oGGo..oGGo..oGGo.",
                    "..oGGooGGGGooGGo..",
                    ".oRRRRRRRRRRRRRRo.",
                    "oRRRRGGGGGGGGRRRRo",
                    "oRRRRoCCooCCoRRRRo",
                    "oRRRRoCWooWCoRRRRo",
                    "oRRRRRooooooRRRRRo",
                    ".oRRGGRRRRRRGGRRo.",
                    "oRRGGGRRGGGRRGGGRo",
                    "oRRRRRGGGGGGGRRRRo",
                    "oRRRRRRRRRRRRRRRRo",
                    ".oRRRRRRRRRRRRRRo.",
                    "..oRRRRooooRRRRo..",
                    "...oooo....oooo..."
                ),
                mapOf(
                    'o' to 0xFF08040E.toInt(),
                    'R' to 0xFF7F1D1D.toInt(),
                    'G' to 0xFFFFB830.toInt(),
                    'C' to 0xFF00F0FF.toInt(),
                    'W' to 0xFFFFFFFF.toInt()
                )
            )
        }
    }

    private fun buildPropSprite(key: String): ImageBitmap {
        return when (key) {
            "chest" -> renderGrid(
                listOf(
                    "..oooooooooo..",
                    ".oGGGGGGGGGGoo",
                    "oGYYYYYYYYYYGo",
                    "oGooooooooooGo",
                    "oGYYYYGGYYYYGo",
                    "oGYYYYGGYYYYGo",
                    "oGYYYYYYYYYYGo",
                    ".oooooooooooo."
                ),
                mapOf(
                    'o' to 0xFF140D05.toInt(),
                    'G' to 0xFFFFB830.toInt(),
                    'Y' to 0xFF78350F.toInt()
                )
            )
            "shrine" -> renderGrid(
                listOf(
                    "....oooo....",
                    "...oCCCCo...",
                    "..oCCWWCCo..",
                    "..oCCCCCCo..",
                    "...oSSSSo...",
                    "..oSSCCSSo..",
                    ".oSSSSSSSSo.",
                    "oooooooooooo"
                ),
                mapOf(
                    'o' to 0xFF0B0818.toInt(),
                    'C' to 0xFFB366FF.toInt(),
                    'W' to 0xFFFFFFFF.toInt(),
                    'S' to 0xFF475569.toInt()
                )
            )
            else -> renderGrid( // anvil / forge
                listOf(
                    "oooooooooooo",
                    "oMMMMMMMMMMo",
                    ".ooMMMMMMoo.",
                    "...oCCCCo...",
                    "..oMMMMMMo..",
                    ".oMMMMMMMMo.",
                    "oooooooooooo"
                ),
                mapOf(
                    'o' to 0xFF0A0814.toInt(),
                    'M' to 0xFF64748B.toInt(),
                    'C' to 0xFF00F0FF.toInt()
                )
            )
        }
    }
}
