package com.totalstation.engine

import org.junit.jupiter.api.Test
import kotlin.test.*
import kotlin.math.*
import kotlin.random.Random

class SurveyTest {
    private fun near(a: Double, b: Double, tolerance: Double = 1e-7) = assertEquals(a,b,tolerance)
    private fun point(a: Point, b: Point) { near(a.e,b.e); near(a.n,b.n); near(a.h,b.h) }
    @Test fun normalization() { near(350.0,degrees(wrap(radians(-10.0)))); near(2.0,degrees(signed(radians(2.0-360.0)))); near(0.0,wrap(TAU*8)) }
    @Test fun quadrants() {
        val origin=Point(0.0,0.0,0.0)
        listOf(Point(0.0,1.0,0.0),Point(1.0,0.0,0.0),Point(0.0,-1.0,0.0),Point(-1.0,0.0,0.0)).forEachIndexed { i,p -> near(i*90.0,degrees(Survey.inverse(origin,p).second)) }
        near(45.0,degrees(Survey.inverse(origin,Point(1.0,1.0,0.0)).second))
    }
    @Test fun slopeAndHeight() { val s=Setup(Point(0.0,0.0,100.0),1.5); val r=Survey.ideal(s,Point(3.0,4.0,105.0),1.5); near(sqrt(50.0),r.sd); near(45.0,degrees(r.v)) }
    @Test fun roundTripBothFaces() {
        val s=Setup(Point(500000.0,4000000.0,120.0),1.71,radians(37.0)); val target=Point(500039.0,4000050.0,125.2)
        Face.entries.forEach { point(target,Survey.reduce(s,Survey.ideal(s,target,1.85,it),1.85).point) }
    }
    @Test fun randomizedRoundTrips() { val rng=Random(882); repeat(500) { val s=Setup(Point(rng.nextDouble()*1e5,rng.nextDouble()*1e5,100.0),1.6,rng.nextDouble()*TAU); val t=Point(s.point.e+rng.nextDouble(1.0,1000.0),s.point.n+rng.nextDouble(-1000.0,1000.0),rng.nextDouble(0.0,300.0)); point(t,Survey.reduce(s,Survey.ideal(s,t,1.8),1.8).point) } }
    @Test fun backsight() { near(radians(80.0),Survey.orientation(Point(0.0,0.0,0.0),Point(10.0,0.0,0.0),radians(10.0))) }
    @Test fun circleMeanAcrossZero() { val r=Survey.mean(listOf(Reading(radians(359.0),PI/2,10.0),Reading(radians(1.0),PI/2,12.0))); near(0.0,signed(r.hz)); near(11.0,r.sd) }
    @Test fun twoFacesCancelIndex() { val s=Setup(Point(0.0,0.0,0.0)); val t=Point(20.0,30.0,4.0); val cfg=Settings(noise=false,errors=InstrumentErrors(index=arcSeconds(20.0))); val pair=Face.entries.map { Survey.simulate(s,t,1.5,it,Profile.of(Model.TS06),cfg,Random(1)) }; near(Survey.ideal(s,t,1.5).v,Survey.mean(pair).v) }
    @Test fun ppmAndPrism() { val r=Survey.reduce(Setup(Point(0.0,0.0,0.0),0.0),Reading(0.0,PI/2,1000.0),0.0,Settings(prismMeters=-0.03,ppm=20.0)); near(999.99,r.hd) }
    @Test fun deterministicNoise() { val s=Setup(Point(0.0,0.0,0.0)); val p=Point(20.0,50.0,0.0); assertEquals(Survey.simulate(s,p,1.5,Face.I,Profile.of(Model.TS06),Settings(),Random(42)),Survey.simulate(s,p,1.5,Face.I,Profile.of(Model.TS06),Settings(),Random(42))) }
    @Test fun rangeAndSingularity() { assertFailsWith<IllegalArgumentException> { Survey.ideal(Setup(Point(0.0,0.0,0.0)),Point(0.0,0.0,3.0),1.0) }; assertFailsWith<IllegalArgumentException> { Survey.simulate(Setup(Point(0.0,0.0,0.0)),Point(0.0,9000.0,0.0),1.5,Face.I,Profile.of(Model.TS06),Settings(),Random(1)) } }
    @Test fun bowditchClosed() { val s=Point(0.0,0.0,0.0); val result=Survey.bowditch(s,s,listOf(Leg(10.0,0.0),Leg(10.0,PI/2),Leg(10.0,PI),Leg(10.0,3*PI/2))); near(0.0,result.closure); point(s,result.points.last()) }
    @Test fun bowditchClosesError() { val s=Point(100.0,100.0,5.0); val end=Point(120.0,120.0,5.0); val r=Survey.bowditch(s,end,listOf(Leg(20.3,0.0),Leg(19.8,PI/2))); point(end,r.points.last()); near(hypot(0.2,0.3),r.closure) }
    @Test fun resectionExact() { val s=Setup(Point(20.0,30.0,10.0),1.5,radians(25.0)); val controls=listOf(Point(0.0,0.0,10.0),Point(100.0,0.0,10.0),Point(0.0,100.0,10.0),Point(100.0,100.0,10.0)); val obs=controls.map { val r=Survey.ideal(s,it,1.5); ControlObservation(it,r.hz,r.sd*sin(r.v)) }; val result=Survey.resection(obs,1.5,10.0); point(s.point,result.setup.point); near(s.orientation,result.setup.orientation); near(0.0,result.rmsMeters) }
    @Test fun resectionNoisy() { val s=Setup(Point(25.0,40.0,0.0),1.5,0.2); val controls=listOf(Point(0.0,0.0,0.0),Point(100.0,0.0,0.0),Point(0.0,100.0,0.0)); val obs=controls.mapIndexed { i,p -> val r=Survey.ideal(s,p,1.5); ControlObservation(p,r.hz,r.sd+(i-1)*0.002) }; val r=Survey.resection(obs); assertTrue(hypot(r.setup.point.e-25,r.setup.point.n-40)<0.01) }
    @Test fun rejectsCollinearResection() { assertFailsWith<IllegalArgumentException> { Survey.resection((1..3).map { ControlObservation(Point(it*10.0,0.0,0.0),0.0,20.0) }) } }
    @Test fun cogo() { val a=Point(0.0,0.0,0.0); near(100.0,Survey.area(listOf(a,Point(10.0,0.0,0.0),Point(10.0,10.0,0.0),Point(0.0,10.0,0.0)))); val p=Survey.intersection(a,PI/4,Point(10.0,0.0,0.0),7*PI/4); near(5.0,p.e); near(5.0,p.n) }
    @Test fun obstacleSlabs() { val o=Obstacle(Point(5.0,-2.0,0.0),Point(7.0,2.0,3.0)); assertTrue(o.blocks(Point(0.0,0.0,1.5),Point(10.0,0.0,1.5))); assertFalse(o.blocks(Point(0.0,0.0,5.0),Point(10.0,0.0,5.0))) }
    @Test fun stakeoutDirections() { val r=Survey.stakeout(Setup(Point(0.0,0.0,0.0)),Point(2.0,5.0,3.0),0.0,Point(0.0,0.0,1.0)); near(5.0,r.forward); near(2.0,r.right); near(2.0,r.cutFill) }
    @Test fun invalidValues() { assertFailsWith<IllegalArgumentException> { Point(Double.NaN,0.0,0.0) }; assertFailsWith<IllegalArgumentException> { Settings(ppm=Double.NaN) }; assertFailsWith<IllegalArgumentException> { Survey.mean(emptyList()) } }
    @Test fun atmosphereReference() { near(0.0,Atmosphere().correctionPpm()); assertTrue(Atmosphere(35.0,1013.25,0.0).correctionPpm()>0); assertTrue(Atmosphere(20.0,850.0,0.0).correctionPpm()>0) }
    @Test fun atmosphereAndPrismRoundTrip() {
        val s=Setup(Point(0.0,0.0,10.0)); val target=Point(200.0,400.0,12.0); val air=Atmosphere(32.0,880.0,55.0)
        val settings=Settings(prismMeters=-0.03,ppm=air.correctionPpm(),noise=false)
        val raw=Survey.simulate(s,target,1.5,Face.I,Profile.of(Model.TS09),settings,Random(1),air,-0.03)
        point(target,Survey.reduce(s,raw,1.5,settings).point)
    }
    @Test fun curvatureSign() {
        val r=Survey.reduce(Setup(Point(0.0,0.0,0.0),0.0),Reading(0.0,PI/2,1000.0),0.0,Settings(curvature=true))
        near(0.87*1e6/(2*6371000.0),r.point.h)
    }
    @Test fun compensatorRange() {
        assertFailsWith<IllegalArgumentException> { Survey.simulate(Setup(Point(0.0,0.0,0.0)),Point(50.0,50.0,0.0),1.5,Face.I,Profile.of(Model.TS06),Settings(errors=InstrumentErrors(tiltE=arcSeconds(300.0))),Random(1)) }
    }

}
