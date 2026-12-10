package com.farmdecor.app

import kotlin.math.*

/** Measurement values are kept in metres and square metres; conversion is presentation-only. */
enum class LandLengthUnit(val metres: Double, val label: String) {
    METRES(1.0, "m"),
    FEET(0.3048, "ft"),
    YARDS(0.9144, "yd")
}

enum class LandAreaUnit(val squareMetres: Double, val label: String) {
    SQUARE_METRES(1.0, "m²"),
    ACRES(4046.8564224, "ac"),
    HECTARES(10_000.0, "ha"),
    SQUARE_FEET(0.09290304, "ft²")
}

enum class LandShapeType { RECTANGLE, SQUARE, TRIANGLE, POLYGON }

data class LandMeasurement(
    val areaSquareMetres: Double,
    val perimeterMetres: Double
) {
    init {
        require(areaSquareMetres.isFinite() && areaSquareMetres > 0.0)
        require(perimeterMetres.isFinite() && perimeterMetres > 0.0)
    }

    fun area(unit: LandAreaUnit): Double = areaSquareMetres / unit.squareMetres
}

data class GeoPoint(
    val latitude: Double,
    val longitude: Double,
    val accuracyMetres: Double? = null,
    val timestamp: Long? = null
)

object LandMeasurementCalculator {
    private const val EARTH_RADIUS_METRES = 6_371_008.8
    private const val MIN_AREA_SQUARE_METRES = 0.01
    private const val COORDINATE_EPSILON = 1e-10

    fun toMetres(value: Double, unit: LandLengthUnit): Double {
        require(value.isFinite() && value > 0.0) { "Enter a dimension greater than zero." }
        return value * unit.metres
    }

    fun rectangle(length: Double, width: Double, unit: LandLengthUnit): LandMeasurement {
        val l = toMetres(length, unit)
        val w = toMetres(width, unit)
        return LandMeasurement(l * w, 2.0 * (l + w))
    }

    fun square(side: Double, unit: LandLengthUnit): LandMeasurement = rectangle(side, side, unit)

    /** Triangle sides are converted to metres and validated using the strict triangle inequality. */
    fun triangle(sideA: Double, sideB: Double, sideC: Double, unit: LandLengthUnit): LandMeasurement {
        val a = toMetres(sideA, unit)
        val b = toMetres(sideB, unit)
        val c = toMetres(sideC, unit)
        require(a + b > c && a + c > b && b + c > a) { "These dimensions cannot form a triangle." }
        val s = (a + b + c) / 2.0
        val area = sqrt((s * (s - a) * (s - b) * (s - c)).coerceAtLeast(0.0))
        require(area > MIN_AREA_SQUARE_METRES) { "The measured area is too small." }
        return LandMeasurement(area, a + b + c)
    }

    /** Spherical polygon area (small-plot approximation) and great-circle edge distances. */
    fun polygon(points: List<GeoPoint>): LandMeasurement {
        validatePolygon(points)
        var twiceArea = 0.0
        var perimeter = 0.0
        for (i in points.indices) {
            val current = points[i]
            val next = points[(i + 1) % points.size]
            val lat1 = Math.toRadians(current.latitude)
            val lat2 = Math.toRadians(next.latitude)
            val deltaLon = Math.toRadians(normalizeLongitudeDelta(next.longitude - current.longitude))
            twiceArea += deltaLon * (2.0 + sin(lat1) + sin(lat2))
            perimeter += distanceMetres(current, next)
        }
        val area = abs(twiceArea) * EARTH_RADIUS_METRES * EARTH_RADIUS_METRES / 2.0
        require(area.isFinite() && area > MIN_AREA_SQUARE_METRES) { "The boundary has no measurable area." }
        require(perimeter.isFinite() && perimeter > 0.0) { "The boundary perimeter is invalid." }
        return LandMeasurement(area, perimeter)
    }

    fun validatePolygon(points: List<GeoPoint>) {
        require(points.size >= 3) { "Add at least three boundary points." }
        points.forEach {
            require(it.latitude.isFinite() && it.latitude in -90.0..90.0 &&
                it.longitude.isFinite() && it.longitude in -180.0..180.0) { "A boundary point has invalid coordinates." }
            require(it.accuracyMetres == null || (it.accuracyMetres.isFinite() && it.accuracyMetres >= 0.0)) {
                "A boundary point has invalid GPS accuracy."
            }
        }
        for (i in points.indices) {
            val a = points[i]
            val b = points[(i + 1) % points.size]
            require(abs(a.latitude - b.latitude) > COORDINATE_EPSILON ||
                abs(normalizeLongitudeDelta(a.longitude - b.longitude)) > COORDINATE_EPSILON) {
                "Remove duplicate consecutive boundary points."
            }
        }
        val projected = projectLocally(points)
        for (i in projected.indices) {
            val iNext = (i + 1) % projected.size
            for (j in i + 1 until projected.size) {
                val jNext = (j + 1) % projected.size
                if (i == j || iNext == j || jNext == i) continue
                require(!segmentsIntersect(projected[i], projected[iNext], projected[j], projected[jNext])) {
                    "The boundary crosses itself. Move the points so the edges do not intersect."
                }
            }
        }
    }

    private data class XY(val x: Double, val y: Double)

    private fun projectLocally(points: List<GeoPoint>): List<XY> {
        val lat0 = Math.toRadians(points.map { it.latitude }.average())
        val lon0 = points.first().longitude
        return points.map {
            XY(
                Math.toRadians(normalizeLongitudeDelta(it.longitude - lon0)) * EARTH_RADIUS_METRES * cos(lat0),
                Math.toRadians(it.latitude) * EARTH_RADIUS_METRES
            )
        }
    }

    private fun segmentsIntersect(a: XY, b: XY, c: XY, d: XY): Boolean {
        fun orient(p: XY, q: XY, r: XY) =
            (q.x - p.x) * (r.y - p.y) - (q.y - p.y) * (r.x - p.x)
        fun onSegment(p: XY, q: XY, r: XY) =
            q.x <= max(p.x, r.x) + 1e-8 && q.x >= min(p.x, r.x) - 1e-8 &&
                q.y <= max(p.y, r.y) + 1e-8 && q.y >= min(p.y, r.y) - 1e-8
        val o1 = orient(a, b, c); val o2 = orient(a, b, d)
        val o3 = orient(c, d, a); val o4 = orient(c, d, b)
        if (((o1 > 0 && o2 < 0) || (o1 < 0 && o2 > 0)) &&
            ((o3 > 0 && o4 < 0) || (o3 < 0 && o4 > 0))) return true
        return (abs(o1) < 1e-8 && onSegment(a, c, b)) ||
            (abs(o2) < 1e-8 && onSegment(a, d, b)) ||
            (abs(o3) < 1e-8 && onSegment(c, a, d)) ||
            (abs(o4) < 1e-8 && onSegment(c, b, d))
    }

    private fun distanceMetres(a: GeoPoint, b: GeoPoint): Double {
        val lat1 = Math.toRadians(a.latitude)
        val lat2 = Math.toRadians(b.latitude)
        val dLat = lat2 - lat1
        val dLon = Math.toRadians(normalizeLongitudeDelta(b.longitude - a.longitude))
        val h = sin(dLat / 2).pow(2) + cos(lat1) * cos(lat2) * sin(dLon / 2).pow(2)
        return 2.0 * EARTH_RADIUS_METRES * asin(sqrt(h.coerceIn(0.0, 1.0)))
    }

    private fun normalizeLongitudeDelta(value: Double): Double {
        var result = value
        while (result > 180.0) result -= 360.0
        while (result < -180.0) result += 360.0
        return result
    }
}
