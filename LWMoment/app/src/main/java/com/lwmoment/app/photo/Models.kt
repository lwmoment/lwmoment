package com.lwmoment.app.photo

import android.graphics.ColorMatrix

data class PhotoFilter(
    val id: String,
    val name: String,
    val type: FilterType,
    val intensity: Float = 1.0f,
    val thumbnailRes: Int = 0,
    val customPath: String = ""
) {
    enum class FilterType {
        NONE,
        GRAYSCALE,
        SEPIA,
        VINTAGE,
        COOL,
        WARM,
        BRIGHT,
        DRAMATIC,
        SOFT,
        FADE
    }

    fun getColorMatrix(): ColorMatrix {
        val cm = ColorMatrix()
        when (type) {
            FilterType.NONE -> { /* no-op */ }

            FilterType.GRAYSCALE -> cm.setSaturation(0f)

            FilterType.SEPIA -> cm.set(floatArrayOf(
                0.393f, 0.769f, 0.189f, 0f, 0f,
                0.349f, 0.686f, 0.168f, 0f, 0f,
                0.272f, 0.534f, 0.131f, 0f, 0f,
                0f,     0f,     0f,     1f, 0f
            ))

            FilterType.VINTAGE -> cm.set(floatArrayOf(
                0.9f,  0.05f, 0.05f, 0f, 20f,
                0.05f, 0.85f, 0.05f, 0f, 10f,
                0.05f, 0.05f, 0.7f,  0f, -10f,
                0f,    0f,    0f,    1f, 0f
            ))

            FilterType.COOL -> cm.set(floatArrayOf(
                0.8f, 0f,   0f,   0f, 0f,
                0f,   0.9f, 0f,   0f, 0f,
                0f,   0f,   1.2f, 0f, 20f,
                0f,   0f,   0f,   1f, 0f
            ))

            FilterType.WARM -> cm.set(floatArrayOf(
                1.2f, 0f,   0f,   0f, 20f,
                0f,   1.0f, 0f,   0f, 5f,
                0f,   0f,   0.8f, 0f, -10f,
                0f,   0f,   0f,   1f, 0f
            ))

            FilterType.BRIGHT -> cm.set(floatArrayOf(
                1.2f, 0f,   0f,   0f, 30f,
                0f,   1.2f, 0f,   0f, 30f,
                0f,   0f,   1.2f, 0f, 30f,
                0f,   0f,   0f,   1f, 0f
            ))

            FilterType.DRAMATIC -> cm.set(floatArrayOf(
                1.4f,  -0.1f, -0.1f, 0f, -20f,
                -0.1f, 1.3f,  -0.1f, 0f, -20f,
                -0.1f, -0.1f, 1.2f,  0f, -20f,
                0f,    0f,    0f,    1f, 0f
            ))

            FilterType.SOFT -> {
                cm.setSaturation(0.8f)
                val bright = ColorMatrix()
                bright.set(floatArrayOf(
                    1.0f, 0f, 0f, 0f, 15f,
                    0f, 1.0f, 0f, 0f, 15f,
                    0f, 0f, 1.0f, 0f, 15f,
                    0f, 0f, 0f,   1f, 0f
                ))
                cm.postConcat(bright)
            }

            FilterType.FADE -> cm.set(floatArrayOf(
                0.9f, 0f,   0f,   0f, 30f,
                0f,   0.9f, 0f,   0f, 30f,
                0f,   0f,   0.9f, 0f, 30f,
                0f,   0f,   0f,   1f, 0f
            ))
        }
        return cm
    }
}

data class PhotoFrame(
    val id: String,
    val name: String,
    val thumbnailPath: String = "",
    val framePath: String = "",  // path ke file PNG frame (transparent center)
    val isBuiltIn: Boolean = true,
    val builtInRes: Int = 0
)

data class PhotoSession(
    val photos: MutableList<ByteArray> = mutableListOf(),
    var selectedFilter: PhotoFilter? = null,
    var selectedFrame: PhotoFrame? = null,
    var finalImagePath: String = ""
)

// Default filters bawaan
val DEFAULT_FILTERS = listOf(
    PhotoFilter("none",     "Original",  PhotoFilter.FilterType.NONE),
    PhotoFilter("bw",       "B&W",       PhotoFilter.FilterType.GRAYSCALE),
    PhotoFilter("sepia",    "Sepia",     PhotoFilter.FilterType.SEPIA),
    PhotoFilter("vintage",  "Vintage",   PhotoFilter.FilterType.VINTAGE),
    PhotoFilter("cool",     "Cool",      PhotoFilter.FilterType.COOL),
    PhotoFilter("warm",     "Warm",      PhotoFilter.FilterType.WARM),
    PhotoFilter("bright",   "Bright",    PhotoFilter.FilterType.BRIGHT),
    PhotoFilter("dramatic", "Dramatic",  PhotoFilter.FilterType.DRAMATIC),
    PhotoFilter("soft",     "Soft",      PhotoFilter.FilterType.SOFT),
    PhotoFilter("fade",     "Fade",      PhotoFilter.FilterType.FADE),
)
