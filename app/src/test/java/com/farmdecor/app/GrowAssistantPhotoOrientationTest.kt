package com.farmdecor.app

import android.graphics.RectF
import androidx.exifinterface.media.ExifInterface
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class GrowAssistantPhotoOrientationTest {
    @Test
    fun normalAndUndefinedOrientationNeedNoTransform() {
        assertNull(growPhotoOrientationMatrix(ExifInterface.ORIENTATION_NORMAL))
        assertNull(growPhotoOrientationMatrix(ExifInterface.ORIENTATION_UNDEFINED))
    }

    @Test
    fun allSevenNonNormalExifOrientationsHaveTransforms() {
        listOf(
            ExifInterface.ORIENTATION_FLIP_HORIZONTAL,
            ExifInterface.ORIENTATION_ROTATE_180,
            ExifInterface.ORIENTATION_FLIP_VERTICAL,
            ExifInterface.ORIENTATION_TRANSPOSE,
            ExifInterface.ORIENTATION_ROTATE_90,
            ExifInterface.ORIENTATION_TRANSVERSE,
            ExifInterface.ORIENTATION_ROTATE_270
        ).forEach { orientation ->
            assertNotNull("Missing transform for EXIF orientation $orientation", growPhotoOrientationMatrix(orientation))
        }
    }

    @Test
    fun quarterTurnAndDiagonalOrientationsSwapImageDimensions() {
        val swappingOrientations = listOf(
            ExifInterface.ORIENTATION_TRANSPOSE,
            ExifInterface.ORIENTATION_ROTATE_90,
            ExifInterface.ORIENTATION_TRANSVERSE,
            ExifInterface.ORIENTATION_ROTATE_270
        )

        swappingOrientations.forEach { orientation ->
            val bounds = RectF(0f, 0f, 400f, 200f)
            growPhotoOrientationMatrix(orientation)!!.mapRect(bounds)
            assertEquals("Width for orientation $orientation", 200f, bounds.width(), 0.01f)
            assertEquals("Height for orientation $orientation", 400f, bounds.height(), 0.01f)
        }
    }

    @Test
    fun mirrorOrientationsPreserveImageDimensions() {
        val mirrorOrientations = listOf(
            ExifInterface.ORIENTATION_FLIP_HORIZONTAL,
            ExifInterface.ORIENTATION_FLIP_VERTICAL
        )

        mirrorOrientations.forEach { orientation ->
            val bounds = RectF(0f, 0f, 400f, 200f)
            growPhotoOrientationMatrix(orientation)!!.mapRect(bounds)
            assertEquals("Width for orientation $orientation", 400f, bounds.width(), 0.01f)
            assertEquals("Height for orientation $orientation", 200f, bounds.height(), 0.01f)
        }
    }
}
