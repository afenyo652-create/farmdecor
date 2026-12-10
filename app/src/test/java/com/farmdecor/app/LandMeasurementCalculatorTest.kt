package com.farmdecor.app

import org.junit.Assert.*
import org.junit.Test

class LandMeasurementCalculatorTest {
    @Test fun rectangleUsesMetricInternally() {
        val result = LandMeasurementCalculator.rectangle(50.0, 30.0, LandLengthUnit.METRES)
        assertEquals(1500.0, result.areaSquareMetres, 1e-8)
        assertEquals(160.0, result.perimeterMetres, 1e-8)
        assertEquals(1500.0 / 4046.8564224, result.area(LandAreaUnit.ACRES), 1e-8)
        assertEquals(0.15, result.area(LandAreaUnit.HECTARES), 1e-8)
    }

    @Test fun squareAndFeetConvertCorrectly() {
        val result = LandMeasurementCalculator.square(20.0, LandLengthUnit.METRES)
        assertEquals(400.0, result.areaSquareMetres, 1e-8)
        assertEquals(80.0, result.perimeterMetres, 1e-8)
        val feet = LandMeasurementCalculator.rectangle(10.0, 10.0, LandLengthUnit.FEET)
        assertEquals(9.290304, feet.areaSquareMetres, 1e-6)
    }

    @Test fun triangleUsesHeronFormula() {
        val result = LandMeasurementCalculator.triangle(3.0, 4.0, 5.0, LandLengthUnit.METRES)
        assertEquals(6.0, result.areaSquareMetres, 1e-8)
        assertEquals(12.0, result.perimeterMetres, 1e-8)
    }

    @Test fun triangleRejectsImpossibleDimensions() {
        assertThrows(IllegalArgumentException::class.java) {
            LandMeasurementCalculator.triangle(1.0, 2.0, 5.0, LandLengthUnit.METRES)
        }
    }

    @Test fun geographicPolygonCalculatesAreaAndPerimeter() {
        val points = listOf(
            GeoPoint(0.0, 0.0), GeoPoint(0.0, 0.001),
            GeoPoint(0.001, 0.001), GeoPoint(0.001, 0.0)
        )
        val result = LandMeasurementCalculator.polygon(points)
        assertTrue(result.areaSquareMetres in 12_000.0..12_500.0)
        assertTrue(result.perimeterMetres in 440.0..450.0)
    }

    @Test fun polygonRejectsTooFewDuplicateAndSelfCrossingPoints() {
        assertThrows(IllegalArgumentException::class.java) {
            LandMeasurementCalculator.polygon(listOf(GeoPoint(0.0, 0.0), GeoPoint(0.0, 0.001)))
        }
        assertThrows(IllegalArgumentException::class.java) {
            LandMeasurementCalculator.polygon(listOf(GeoPoint(0.0, 0.0), GeoPoint(0.0, 0.001), GeoPoint(0.0, 0.001)))
        }
        assertThrows(IllegalArgumentException::class.java) {
            LandMeasurementCalculator.polygon(listOf(
                GeoPoint(0.0, 0.0), GeoPoint(0.001, 0.001),
                GeoPoint(0.0, 0.001), GeoPoint(0.001, 0.0)
            ))
        }
    }

    @Test fun invalidDimensionsAreRejected() {
        assertThrows(IllegalArgumentException::class.java) {
            LandMeasurementCalculator.rectangle(Double.NaN, 10.0, LandLengthUnit.METRES)
        }
    }
}
