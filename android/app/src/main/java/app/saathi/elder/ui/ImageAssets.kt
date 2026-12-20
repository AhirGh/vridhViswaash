package app.saathi.elder.ui

import android.content.Context
import android.graphics.BitmapFactory
import androidx.compose.foundation.Image
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext

/**
 * Labeled image slots backed by `<repo>/app_images/`, bundled automatically via APK assets.
 * Swapping a `.png` file for `.jpg`, `.jpeg`, or `.webp` with the same numbered prefix works automatically.
 */
enum class AppImageSlot(val baseName: String, val description: String) {
    LOGO("01_saathi_logo", "Saathi brand logo"),
    LOADING_HERO("02_loading_screen_placeholder", "Saathi loading screen hero image"),
    ONBOARDING_BANNER("03_onboarding_banner_placeholder", "Saathi onboarding welcome illustration"),
    USER_AVATAR("04_user_profile_avatar_placeholder", "Saathi user profile avatar"),
}

object AppImageResolver {
    private val EXTENSIONS = listOf("png", "jpg", "jpeg", "webp")

    fun resolveAssetFilename(assetEntries: Array<String>?, slot: AppImageSlot): String? {
        if (assetEntries.isNullOrEmpty()) return null
        val lowerMap = assetEntries.associateBy { it.lowercase() }
        for (ext in EXTENSIONS) {
            val candidate = "${slot.baseName}.$ext"
            lowerMap[candidate]?.let { return it }
        }
        return assetEntries.firstOrNull { name ->
            val low = name.lowercase()
            low.startsWith("${slot.baseName}.") && EXTENSIONS.any { low.endsWith(".$it") }
        }
    }

    fun loadBitmap(context: Context, slot: AppImageSlot): ImageBitmap? {
        val entries = runCatching { context.assets.list("") }.getOrNull()
        val file = resolveAssetFilename(entries, slot) ?: return null
        return runCatching {
            context.assets.open(file).use { stream ->
                BitmapFactory.decodeStream(stream)?.asImageBitmap()
            }
        }.getOrNull()
    }
}

/** Displays an image from `<repo>/app_images/` when present, otherwise invokes [fallback]. */
@Composable
fun SaathiSlotImage(
    slot: AppImageSlot,
    modifier: Modifier = Modifier,
    contentDescription: String? = slot.description,
    contentScale: ContentScale = ContentScale.Crop,
    fallback: @Composable () -> Unit = {},
) {
    val context = LocalContext.current
    val bmp = remember(slot.baseName) { AppImageResolver.loadBitmap(context, slot) }
    if (bmp != null) {
        Image(
            bitmap = bmp,
            contentDescription = contentDescription,
            contentScale = contentScale,
            modifier = modifier,
        )
    } else {
        fallback()
    }
}
