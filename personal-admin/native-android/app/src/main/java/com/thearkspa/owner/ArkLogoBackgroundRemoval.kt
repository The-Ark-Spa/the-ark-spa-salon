package com.thearkspa.owner

import android.graphics.Bitmap
import coil.size.Size
import coil.transform.Transformation
import java.util.ArrayDeque
import kotlin.math.abs

/**
 * Removes only the cream background connected to the image edges.
 * Enclosed light/gold logo details are preserved.
 */
internal class ArkLogoBackgroundRemoval : Transformation {
    override val cacheKey: String = "ark-logo-cream-edge-background-v1"

    override suspend fun transform(input: Bitmap, size: Size): Bitmap {
        val width = input.width
        val height = input.height
        if (width == 0 || height == 0) return input

        val pixels = IntArray(width * height)
        input.getPixels(pixels, 0, width, 0, 0, width, height)
        val transparent = BooleanArray(pixels.size)
        val queue = ArrayDeque<Int>()

        fun isCreamBackground(color: Int): Boolean {
            val red = (color shr 16) and 0xff
            val green = (color shr 8) and 0xff
            val blue = color and 0xff
            return red >= 218 && green >= 205 && blue >= 180 &&
                abs(red - green) <= 48 && abs(green - blue) <= 68
        }

        fun enqueueIfBackground(index: Int) {
            if (!transparent[index] && isCreamBackground(pixels[index])) {
                transparent[index] = true
                queue.addLast(index)
            }
        }

        for (x in 0 until width) {
            enqueueIfBackground(x)
            enqueueIfBackground((height - 1) * width + x)
        }
        for (y in 0 until height) {
            enqueueIfBackground(y * width)
            enqueueIfBackground(y * width + width - 1)
        }

        while (queue.isNotEmpty()) {
            val index = queue.removeFirst()
            val x = index % width
            val y = index / width
            if (x > 0) enqueueIfBackground(index - 1)
            if (x + 1 < width) enqueueIfBackground(index + 1)
            if (y > 0) enqueueIfBackground(index - width)
            if (y + 1 < height) enqueueIfBackground(index + width)
        }

        var changed = false
        for (index in pixels.indices) {
            if (transparent[index]) {
                pixels[index] = pixels[index] and 0x00ffffff
                changed = true
            }
        }
        if (!changed) return input
        return Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888).also {
            it.setPixels(pixels, 0, width, 0, 0, width, height)
        }
    }
}
