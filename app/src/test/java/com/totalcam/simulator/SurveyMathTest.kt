package com.totalcam.simulator

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SurveyMathTest {
    @Test fun polarObservationProducesGridCoordinates() {
        val p=SurveyMath.polarToPoint(
            Point3("S1",100.0,200.0,10.0),
            PolarObservation(10.0,90.0,0.0),
            "P1"
        )
        assertEquals(110.0,p.e,1e-6)
        assertEquals(200.0,p.n,1e-6)
        assertEquals(10.0,p.z,1e-6)
    }

    @Test fun stakeoutReturnsCorrectDeltaAndAzimuth() {
        val d=SurveyMath.stakeout(Point3("S",100.0,100.0,5.0),Point3("T",103.0,104.0,6.0))
        assertEquals(3.0,d.deltaE,1e-6)
        assertEquals(4.0,d.deltaN,1e-6)
        assertEquals(1.0,d.deltaZ,1e-6)
        assertEquals(5.0,d.horizontalDistance,1e-6)
        assertEquals(36.869897,d.azimuthDeg,1e-5)
    }

    @Test fun backsightOrientationUsesKnownAzimuth() {
        val correction=SurveyMath.orientationCorrection(
            Point3("S",0.0,0.0),Point3("B",0.0,100.0),25.0
        )
        assertEquals(335.0,correction,1e-6)
    }

    @Test fun bowditchBalancesClosedTraverse() {
        val result=SurveyMath.bowditch(
            Point3("S",0.0,0.0),
            listOf(
                TraverseLeg("P1",10.0,90.0),
                TraverseLeg("P2",10.0,0.0),
                TraverseLeg("S-close",sqrtOf200(),225.0)
            )
        )
        assertTrue(result.linearMisclosure < 1e-6)
        assertTrue(SurveyMath.closure(result.points) < 1e-6)
    }

    private fun sqrtOf200()=kotlin.math.sqrt(200.0)
}
