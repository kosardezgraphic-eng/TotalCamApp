package com.totalstation.sim.domain

import com.totalstation.engine.*
import org.junit.jupiter.api.Test
import kotlin.test.*
import kotlin.math.*

class MeasureTargetTest {
    private val truth=Setup(Point(1000.0,1000.0,100.0))
    private val target=SceneTarget("C1",Point(1010.0,1100.0,102.0))
    private val settings=Settings(noise=false)
    private fun measure(user: Setup=truth,hzOffset: Double=0.0,obstacles: List<Obstacle> = emptyList()): Measurement {
        val ideal=Survey.ideal(truth,target.point,target.hr)
        return MeasureTarget()(truth,user,target,Face.I,Profile.of(Model.TS06),settings,42,ideal.hz+hzOffset,ideal.v,obstacles)
    }
    @Test fun perfectSetupRecoversTarget() { val p=measure().reduced.point; assertEquals(target.point.e,p.e,1e-8); assertEquals(target.point.n,p.n,1e-8); assertEquals(target.point.h,p.h,1e-8) }
    @Test fun incorrectStationIsNotSilentlyCorrected() { val p=measure(truth.copy(point=truth.point.copy(e=1001.0))).reduced.point; assertEquals(target.point.e+1,p.e,1e-8) }
    @Test fun wrongHiBiasesElevation() { assertEquals(target.point.h+0.3,measure(truth.copy(hi=1.8)).reduced.point.h,1e-8) }
    @Test fun pointingErrorAffectsEncoder() { val ideal=Survey.ideal(truth,target.point,target.hr); assertEquals(arcSeconds(5.0),signed(measure(hzOffset=arcSeconds(5.0)).reading.hz-ideal.hz),1e-10) }
    @Test fun missesPrism() { assertFailsWith<IllegalArgumentException> { measure(hzOffset=radians(1.0)) } }
    @Test fun obstructedSight() { assertFailsWith<IllegalArgumentException> { measure(obstacles=listOf(Obstacle(Point(1000.0,1040.0,90.0),Point(1010.0,1060.0,120.0)))) } }
    @Test fun incorrectPrismHeightBiasesResult() {
        val ideal=Survey.ideal(truth,target.point,target.hr)
        val m=MeasureTarget()(truth,truth,target,Face.I,Profile.of(Model.TS06),settings,42,ideal.hz,ideal.v,emptyList(),enteredHr=1.8)
        assertEquals(target.point.h-0.3,m.reduced.point.h,1e-8)
    }

}
