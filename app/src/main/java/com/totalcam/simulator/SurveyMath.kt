package com.totalcam.simulator

import kotlin.math.*

/** Local-grid survey calculations. Azimuth is clockwise from grid north; vertical angle is from the horizontal plane. */
data class Point3(val name:String,val e:Double,val n:Double,val z:Double=0.0)
data class PolarObservation(val horizontalDistance:Double,val azimuthDeg:Double,val verticalAngleDeg:Double=0.0)
data class StakeoutDelta(val deltaE:Double,val deltaN:Double,val deltaZ:Double,val horizontalDistance:Double,val azimuthDeg:Double)
data class TraverseLeg(val name:String,val distance:Double,val azimuthDeg:Double)
data class TraverseResult(val points:List<Point3>,val misclosureE:Double,val misclosureN:Double,val linearMisclosure:Double,val perimeter:Double,val relativePrecision:String)

object SurveyMath {
    private fun validateDistance(distance:Double) { require(distance.isFinite() && distance >= 0.0) { "Distance must be finite and non-negative" } }
    private fun normalizeAzimuth(degrees:Double):Double { require(degrees.isFinite()); return ((degrees % 360.0) + 360.0) % 360.0 }

    /** Computes a target coordinate from a slope-distance observation. */
    fun polarToPoint(station:Point3,obs:PolarObservation,name:String):Point3 {
        validateDistance(obs.horizontalDistance)
        require(obs.azimuthDeg.isFinite() && obs.verticalAngleDeg.isFinite())
        require(abs(obs.verticalAngleDeg) <= 90.0) { "Vertical angle must be between -90 and +90 degrees" }
        val az=Math.toRadians(normalizeAzimuth(obs.azimuthDeg))
        val v=Math.toRadians(obs.verticalAngleDeg)
        val horizontal=obs.horizontalDistance*cos(v)
        return Point3(name,station.e+horizontal*sin(az),station.n+horizontal*cos(az),station.z+obs.horizontalDistance*sin(v))
    }

    fun distance(a:Point3,b:Point3):Double = hypot(b.e-a.e,b.n-a.n)
    fun spatialDistance(a:Point3,b:Point3):Double = sqrt((b.e-a.e).pow(2)+(b.n-a.n).pow(2)+(b.z-a.z).pow(2))
    fun azimuthDeg(a:Point3,b:Point3):Double = normalizeAzimuth(Math.toDegrees(atan2(b.e-a.e,b.n-a.n)))

    /** Horizontal and vertical corrections from the occupied station to a design point. */
    fun stakeout(station:Point3,target:Point3):StakeoutDelta {
        val de=target.e-station.e; val dn=target.n-station.n; val dz=target.z-station.z
        return StakeoutDelta(de,dn,dz,hypot(de,dn),normalizeAzimuth(Math.toDegrees(atan2(de,dn))))
    }

    /** Orientation constant: backsight azimuth minus observed horizontal-circle reading. */
    fun orientationCorrection(knownStation:Point3,knownBacksight:Point3,observedCircleDeg:Double):Double =
        normalizeAzimuth(azimuthDeg(knownStation,knownBacksight)-normalizeAzimuth(observedCircleDeg))

    /** Bowditch (compass-rule) adjustment for a closed traverse. */
    fun bowditch(start:Point3,legs:List<TraverseLeg>):TraverseResult {
        require(legs.isNotEmpty()) { "Traverse requires at least one leg" }
        legs.forEach { validateDistance(it.distance); require(it.azimuthDeg.isFinite()) }
        val perimeter=legs.sumOf { it.distance }
        require(perimeter > 0.0) { "Traverse perimeter must be greater than zero" }
        val increments=legs.map {
            val a=Math.toRadians(normalizeAzimuth(it.azimuthDeg))
            Pair(it.distance*sin(a),it.distance*cos(a))
        }
        val sumE=increments.sumOf{it.first}; val sumN=increments.sumOf{it.second}
        val misclosure=hypot(sumE,sumN)
        var current=start
        val out=mutableListOf(start)
        legs.forEachIndexed { index,leg ->
            val ratio=leg.distance/perimeter
            val correctedE=increments[index].first-sumE*ratio
            val correctedN=increments[index].second-sumN*ratio
            current=Point3(leg.name,current.e+correctedE,current.n+correctedN,current.z)
            out.add(current)
        }
        val precision=if(misclosure==0.0) "1:∞" else "1:${"%.0f".format(java.util.Locale.US,perimeter/misclosure)}"
        return TraverseResult(out,-sumE,-sumN,misclosure,perimeter,precision)
    }

    fun closure(points:List<Point3>):Double {
        if(points.size<2) return 0.0
        return distance(points.first(),points.last())
    }
}
