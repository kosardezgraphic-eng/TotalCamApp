package com.totalstation.engine

import kotlin.math.*
import kotlin.random.Random

const val TAU = 2.0 * PI
fun wrap(a: Double): Double { require(a.isFinite()); return ((a % TAU) + TAU) % TAU }
fun signed(a: Double): Double = wrap(a + PI) - PI
fun radians(degrees: Double) = degrees * PI / 180.0
fun degrees(radians: Double) = radians * 180.0 / PI
fun arcSeconds(seconds: Double) = radians(seconds / 3600.0)

data class Point(val e: Double, val n: Double, val h: Double) {
    init { require(e.isFinite() && n.isFinite() && h.isFinite()) }
}
data class Setup(val point: Point, val hi: Double = 1.5, val orientation: Double = 0.0) {
    init { require(hi.isFinite() && hi >= 0 && orientation.isFinite()) }
}
enum class Face { I, II }
enum class Edm { PRISM, REFLECTORLESS, TAPE, LONG_RANGE }
enum class Model { TS06, TS09 }
data class Profile(val model: Model, val angleSeconds: Double, val mm: Double, val ppm: Double, val range: Double, val millis: Long) {
    companion object {
        fun of(model: Model) = if (model == Model.TS06) Profile(model, 5.0, 2.0, 2.0, 2000.0, 900) else Profile(model, 1.0, 1.0, 1.5, 4000.0, 400)
    }
    fun rangeFor(edm: Edm) = when(edm) { Edm.REFLECTORLESS -> range / 8; Edm.TAPE -> range / 4; Edm.LONG_RANGE -> range * 1.5; else -> range }
}
data class InstrumentErrors(val collimation: Double = 0.0, val tiltingAxis: Double = 0.0, val index: Double = 0.0, val tiltE: Double = 0.0, val tiltN: Double = 0.0, val compensate: Boolean = true) {
    init { require(listOf(collimation,tiltingAxis,index,tiltE,tiltN).all { it.isFinite() && abs(it)<=radians(1.0) }) { "Instrument errors must be within ±1 degree" } }
}
data class Settings(val edm: Edm = Edm.PRISM, val prismMeters: Double = 0.0, val ppm: Double = 0.0, val curvature: Boolean = false, val refraction: Double = 0.13, val noise: Boolean = true, val angleSeconds: Double = 5.0, val errors: InstrumentErrors = InstrumentErrors()) {
    init { require(prismMeters.isFinite() && ppm.isFinite() && abs(ppm) < 10000); require(refraction in 0.0..1.0 && angleSeconds > 0 && angleSeconds.isFinite()) }
}
data class Reading(val hz: Double, val v: Double, val sd: Double, val face: Face = Face.I) {
    init { require(hz.isFinite() && v.isFinite() && sd.isFinite() && sd >= 0) }
    fun faceOne() = if (face == Face.I) this else Reading(wrap(hz - PI), wrap(TAU - v), sd)
}
data class Reduced(val point: Point, val hd: Double, val vd: Double, val azimuth: Double)
data class Stakeout(val turn: Double, val forward: Double, val right: Double, val cutFill: Double)
data class Leg(val length: Double, val azimuth: Double) { init { require(length.isFinite() && length > 0 && azimuth.isFinite()) } }
data class TraverseResult(val points: List<Point>, val closureE: Double, val closureN: Double, val perimeter: Double) {
    val closure get() = hypot(closureE, closureN)
}
data class ControlObservation(val control: Point, val hz: Double, val hd: Double)
data class ResectionResult(val setup: Setup, val rmsMeters: Double, val iterations: Int)

object Survey {
    fun inverse(a: Point, b: Point): Pair<Double, Double> {
        val e = b.e - a.e; val n = b.n - a.n
        require(hypot(e, n) > 1e-9) { "Coincident horizontal coordinates" }
        return hypot(e, n) to wrap(atan2(e, n))
    }
    fun orientation(station: Point, backsight: Point, circle: Double): Double = wrap(inverse(station, backsight).second - circle)
    fun ideal(setup: Setup, target: Point, hr: Double, face: Face = Face.I): Reading {
        require(hr.isFinite() && hr >= 0)
        val de = target.e - setup.point.e; val dn = target.n - setup.point.n
        val dz = target.h + hr - setup.point.h - setup.hi
        val hd = hypot(de, dn); require(hd > 1e-8) { "Target is vertically above station" }
        val hz = wrap(atan2(de, dn) - setup.orientation); val v = atan2(hd, dz)
        return if (face == Face.I) Reading(hz, v, hypot(hd, dz)) else Reading(wrap(hz + PI), TAU - v, hypot(hd, dz), face)
    }
    fun reduce(setup: Setup, reading: Reading, hr: Double, settings: Settings = Settings()): Reduced {
        require(hr.isFinite() && hr >= 0)
        val r = reading.faceOne()
        val sd = reading.sd * (1 + settings.ppm * 1e-6) + settings.prismMeters
        require(sd >= 0)
        val hd = sd * sin(r.v); require(hd >= -1e-8) { "Invalid zenith angle" }
        val vd = sd * cos(r.v) + if (settings.curvature) (1 - settings.refraction) * hd * hd / (2 * 6371000.0) else 0.0
        val az = wrap(r.hz + setup.orientation)
        return Reduced(Point(setup.point.e + hd * sin(az), setup.point.n + hd * cos(az), setup.point.h + setup.hi + vd - hr), hd, vd, az)
    }
    /** Raw observations precede user corrections; a wrong correction intentionally biases coordinates. */
    fun simulate(setup: Setup, target: Point, hr: Double, face: Face, profile: Profile, settings: Settings, random: Random, atmosphere: Atmosphere = Atmosphere(), physicalPrismMeters: Double = 0.0): Reading {
        require(physicalPrismMeters.isFinite() && abs(physicalPrismMeters)<1)
        val r = ideal(setup, target, hr, face)
        require(r.sd <= profile.rangeFor(settings.edm)) { "Target outside EDM range" }
        val f = if (face == Face.I) 1.0 else -1.0
        val v1 = r.faceOne().v; val err = settings.errors
        require(!err.compensate || hypot(err.tiltE,err.tiltN)<=arcSeconds(240.0)) { "Compensator out of range (4 arcmin)" }
        require(abs(sin(v1)) > 1e-5) { "Zenith singularity" }
        val az = r.faceOne().hz + setup.orientation
        val tilt = if (err.compensate) 0.0 else err.tiltE * sin(az) + err.tiltN * cos(az)
        val hzError = f * (err.collimation / sin(v1) + err.tiltingAxis / tan(v1))
        val angularNoise = if (settings.noise) arcSeconds(settings.angleSeconds) else 0.0
        val sigma = if (settings.noise) profile.mm * 0.001 + r.sd * profile.ppm * 1e-6 else 0.0
        return Reading(wrap(r.hz + hzError + gaussian(random) * angularNoise), wrap(r.v + err.index + f * tilt + gaussian(random) * angularNoise), max(0.0, (r.sd-physicalPrismMeters)*atmosphere.refractiveIndex()/Atmosphere().refractiveIndex() + gaussian(random) * sigma), face)
    }
    fun mean(readings: List<Reading>): Reading {
        require(readings.isNotEmpty())
        val rs = readings.map { it.faceOne() }
        val x = rs.sumOf { cos(it.hz) }; val y = rs.sumOf { sin(it.hz) }
        require(hypot(x, y) > 1e-9) { "Undefined circular mean" }
        return Reading(wrap(atan2(y, x)), rs.map { it.v }.average(), rs.map { it.sd }.average())
    }
    fun stakeout(setup: Setup, target: Point, currentHz: Double, currentPosition: Point): Stakeout {
        val desired = ideal(setup, target, 0.0)
        val az = currentHz + setup.orientation
        val de = target.e - currentPosition.e; val dn = target.n - currentPosition.n
        return Stakeout(signed(desired.hz - currentHz), de * sin(az) + dn * cos(az), de * cos(az) - dn * sin(az), target.h - currentPosition.h)
    }
    fun area(points: List<Point>): Double {
        require(points.size >= 3)
        val origin = points.first()
        return abs(points.indices.sumOf { i ->
            val a = points[i]; val b = points[(i + 1) % points.size]
            (a.e - origin.e) * (b.n - origin.n) - (b.e - origin.e) * (a.n - origin.n)
        }) / 2
    }
    fun intersection(a: Point, azA: Double, b: Point, azB: Double): Point {
        val det = sin(azA - azB); require(abs(det) > 1e-9) { "Parallel sight lines" }
        val t = ((b.e - a.e) * cos(azB) - (b.n - a.n) * sin(azB)) / det
        require(t >= 0) { "Intersection behind first ray" }
        val p = Point(a.e + t * sin(azA), a.n + t * cos(azA), a.h)
        require((p.e - b.e) * sin(azB) + (p.n - b.n) * cos(azB) >= -1e-8) { "Intersection behind second ray" }
        return p
    }
    fun bowditch(start: Point, end: Point, legs: List<Leg>): TraverseResult {
        require(legs.isNotEmpty())
        val length = legs.sumOf { it.length }
        val fe = legs.sumOf { it.length * sin(it.azimuth) } - (end.e - start.e)
        val fn = legs.sumOf { it.length * cos(it.azimuth) } - (end.n - start.n)
        var p = start
        val points = mutableListOf(start)
        legs.forEach { leg ->
            p = Point(p.e + leg.length * sin(leg.azimuth) - fe * leg.length / length, p.n + leg.length * cos(leg.azimuth) - fn * leg.length / length, start.h)
            points += p
        }
        return TraverseResult(points, fe, fn, length)
    }
    /** Range-assisted horizontal resection, initialized by trilateration. Heights solved separately. */
    fun resection(observations: List<ControlObservation>, hi: Double = 1.5, height: Double = 0.0): ResectionResult {
        require(observations.size >= 3 && observations.all { it.hd.isFinite() && it.hd > 0 && it.hz.isFinite() })
        val first = observations.first()
        // Coordinates relative to first control avoid subtracting large geodetic squares.
        var aa = 0.0; var ab = 0.0; var bb = 0.0; var ar = 0.0; var br = 0.0
        observations.drop(1).forEach {
            val x = it.control.e - first.control.e; val y = it.control.n - first.control.n
            val rhs = (x*x + y*y + first.hd*first.hd - it.hd*it.hd)/2
            aa += x*x; ab += x*y; bb += y*y; ar += x*rhs; br += y*rhs
        }
        val det = aa*bb-ab*ab
        require(det > 1e-10 * (aa+bb).pow(2)) { "Degenerate control geometry" }
        var e = first.control.e + (ar*bb-br*ab)/det
        var n = first.control.n + (br*aa-ar*ab)/det
        var iterations = 0
        var converged = false
        for (i in 0 until 30) {
            aa=0.0; ab=0.0; bb=0.0; ar=0.0; br=0.0
            observations.forEach {
                val dx=e-it.control.e; val dy=n-it.control.n; val d=hypot(dx,dy)
                require(d>1e-8) { "Station coincides with control" }
                val x=dx/d; val y=dy/d; val r=it.hd-d
                aa+=x*x; ab+=x*y; bb+=y*y; ar+=x*r; br+=y*r
            }
            val determinant=aa*bb-ab*ab
            require(determinant > 1e-10) { "Singular normal matrix" }
            val de=(ar*bb-br*ab)/determinant; val dn=(br*aa-ar*ab)/determinant
            e+=de; n+=dn; iterations=i+1
            if(hypot(de,dn)<1e-8) { converged=true; break }
        }
        require(converged) { "Resection did not converge" }
        val station=Point(e,n,height)
        val directions=observations.map { wrap(inverse(station,it.control).second-it.hz) }
        val sx=directions.sumOf { cos(it) }; val sy=directions.sumOf { sin(it) }
        require(hypot(sx,sy) > observations.size*0.5) { "Inconsistent directions" }
        val orientation=wrap(atan2(sy,sx))
        val rms=sqrt(observations.sumOf { (inverse(station,it.control).first-it.hd).pow(2) }/observations.size)
        return ResectionResult(Setup(station,hi,orientation),rms,iterations)
    }
    private fun gaussian(random: Random): Double = sqrt(-2 * ln(random.nextDouble().coerceAtLeast(1e-15))) * cos(TAU * random.nextDouble())
}

/** Axis-aligned obstacle in local field coordinates. */
data class Obstacle(val min: Point, val max: Point) {
    init { require(min.e <= max.e && min.n <= max.n && min.h <= max.h) }
    fun blocks(from: Point, to: Point): Boolean {
        var low=0.0; var high=1.0
        val a=doubleArrayOf(from.e,from.n,from.h); val b=doubleArrayOf(to.e,to.n,to.h)
        val lo=doubleArrayOf(min.e,min.n,min.h); val hi=doubleArrayOf(max.e,max.n,max.h)
        for(i in 0..2) {
            val d=b[i]-a[i]
            if(abs(d)<1e-12) { if(a[i]<lo[i] || a[i]>hi[i]) return false }
            else { val t1=(lo[i]-a[i])/d; val t2=(hi[i]-a[i])/d; low=maxOf(low,minOf(t1,t2)); high=minOf(high,maxOf(t1,t2)); if(low>high) return false }
        }
        return high > 1e-6 && low < 1-1e-6
    }
}
