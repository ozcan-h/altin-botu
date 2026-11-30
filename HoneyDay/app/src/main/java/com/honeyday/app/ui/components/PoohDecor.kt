package com.honeyday.app.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.honeyday.app.R
import com.honeyday.app.settings.HeaderImageStore
import com.honeyday.app.ui.theme.HoneyColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.time.LocalDate

/** Kullanıcının seçtiği görseli (sürüm değiştikçe yeniden) yükler. */
@Composable
fun rememberHeaderImage(version: Long?): ImageBitmap? {
    val context = LocalContext.current
    val image by produceState<ImageBitmap?>(null, version) {
        value = if (version == null) null else withContext(Dispatchers.IO) { HeaderImageStore.load(context)?.asImageBitmap() }
    }
    return image
}

/** Kullanıcı görseli varsa onu, yoksa özgün bal kavanozlu ayıcık çizimini gösterir. */
@Composable
fun PoohPicture(version: Long?, size: Dp, modifier: Modifier = Modifier) {
    val custom = rememberHeaderImage(version)
    if (custom != null) {
        Image(
            custom, null, contentScale = ContentScale.Crop,
            modifier = modifier.size(size).clip(RoundedCornerShape(size / 4)).border(3.dp, Color.White, RoundedCornerShape(size / 4)),
        )
    } else {
        Image(painterResource(R.drawable.art_pooh_bear), null, modifier.size(size))
    }
}

/** Kartların üst kenarından akan bal damlaları. */
@Composable
fun HoneyDrip(modifier: Modifier = Modifier, color: Color = HoneyColors.HoneyDeep, height: Dp = 22.dp) {
    Canvas(modifier.fillMaxWidth().height(height)) {
        val w = size.width; val h = size.height
        val path = Path().apply {
            moveTo(0f, 0f); lineTo(w, 0f); lineTo(w, h * 0.30f)
            val drips = listOf(0.92f to 0.55f, 0.78f to 0.95f, 0.62f to 0.45f, 0.47f to 0.80f, 0.30f to 0.50f, 0.14f to 1.0f)
            var x = w
            drips.forEach { (cx, depth) ->
                val center = w * cx
                val r = w * 0.028f
                quadraticTo((x + center) / 2, h * 0.36f, center + r, h * 0.30f)
                lineTo(center + r, h * depth - r)
                cubicTo(center + r, h * depth + r * 0.6f, center - r, h * depth + r * 0.6f, center - r, h * depth - r)
                lineTo(center - r, h * 0.30f)
                x = center - r
            }
            quadraticTo(x / 2, h * 0.36f, 0f, h * 0.30f)
            close()
        }
        drawPath(path, color)
    }
}

/** Hundred Acre Wood havasında günlük, özgün karşılama mesajları. */
object PoohMessages {
    private val lines = listOf(
        "Bugün biraz bal, biraz da birikim zamanı! 🍯",
        "Küçük adımlar da kavanozu doldurur. 🐝",
        "Orman sakin, bütçen de öyle olsun. 🌳",
        "Bir kavanoz bal ve düzenli bir bütçe: harika bir gün!",
        "Arılar çalışkan, sen de harikasın. 🐝",
        "Balonun gibi hafif bir gün dilerim! 🎈",
        "Kavanozdaki her damla bir hedefe yaklaştırır. 🍯",
        "Dostlarla paylaşılan bal daha tatlıdır. 💛",
    )
    fun forDay(date: LocalDate = LocalDate.now()): String = lines[date.dayOfYear % lines.size]
}
