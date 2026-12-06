package com.totalstation.sim.domain

import com.totalstation.engine.*
import kotlinx.coroutines.flow.Flow

data class Job(val id: Long = 0, val name: String, val description: String = "", val created: Long = System.currentTimeMillis())
data class StoredPoint(val id: Long = 0, val jobId: Long, val name: String, val coordinate: Point, val code: String = "", val description: String = "", val created: Long = System.currentTimeMillis())
data class Measurement(val reading: Reading, val reduced: Reduced, val setup: Setup, val hr: Double, val settings: Settings, val model: Model, val targetName: String, val seed: Int, val created: Long = System.currentTimeMillis())
data class UserSettings(val model: Model = Model.TS06, val persian: Boolean = true, val dark: Boolean = true, val sound: Boolean = true, val haptic: Boolean = true, val instruments: Map<Model,Settings> = Model.entries.associateWith { Settings(angleSeconds=Profile.of(it).angleSeconds) }, val prismHeight: Double = 1.5)
data class SceneTarget(val name: String, val point: Point, val hr: Double = 1.5, val prismConstantMeters: Double = 0.0) {
    init { require(name.isNotBlank() && hr.isFinite() && hr>=0 && prismConstantMeters.isFinite() && kotlin.math.abs(prismConstantMeters)<1) }
}
data class Scenario(val id: Int, val nameEn: String, val nameFa: String, val station: Point, val targets: List<SceneTarget>, val obstacles: List<Obstacle> = emptyList(), val atmosphere: Atmosphere = Atmosphere()) {
    init { require(targets.isNotEmpty() && targets.map { it.name }.distinct().size==targets.size) { "Target names must be unique / نام اهداف باید یکتا باشد" } }
}
object Scenarios {
    val all = listOf(
        Scenario(0,"Detail survey","برداشت جزئیات",Point(1000.0,1000.0,100.0),listOf(SceneTarget("CP1",Point(1000.0,1100.0,100.0)),SceneTarget("P2",Point(1040.0,1080.0,102.0)),SceneTarget("P3",Point(970.0,1060.0,98.5)),SceneTarget("P4",Point(1060.0,1020.0,101.0))),listOf(Obstacle(Point(1015.0,1025.0,98.0),Point(1025.0,1040.0,108.0)))),
        Scenario(1,"Closed traverse","ترابری بسته",Point(1000.0,1000.0,100.0),listOf(SceneTarget("T1",Point(1000.0,1100.0,100.0)),SceneTarget("T2",Point(1100.0,1100.0,100.0)),SceneTarget("T3",Point(1100.0,1000.0,100.0)),SceneTarget("T4",Point(1000.0,1000.0,100.0)))),
        Scenario(2,"Stakeout grid","شبکه پیاده‌سازی",Point(1000.0,1000.0,100.0),(1..6).map { SceneTarget("S$it",Point(1000.0+(it%3)*20,1020.0+(it/3)*20,100.0)) }),
        Scenario(3,"Free station controls","کنترل‌های ایستگاه آزاد",Point(1000.0,1000.0,100.0),listOf(SceneTarget("C1",Point(950.0,1050.0,101.0)),SceneTarget("C2",Point(1080.0,1030.0,99.0)),SceneTarget("C3",Point(1020.0,920.0,102.0)))),
        Scenario(4,"Elevation profile","پروفیل ارتفاعی",Point(1000.0,1000.0,100.0),(1..8).map { SceneTarget("H$it",Point(1000.0+it*3,1000.0+it*15,100.0+it*0.8)) })
    )
}
data class KnownObservation(val name: String,val control: Point,val reading: Reading,val hr: Double,val hi: Double,val settings: Settings)
data class PracticeAttempt(val id: Long=0,val jobId: Long,val scenario: String,val score: Int,val errorMeters: Double,val seconds: Long,val feedbackEn: String,val feedbackFa: String,val created: Long=System.currentTimeMillis())
interface SurveyRepository {
    val jobs: Flow<List<Job>>
    fun points(jobId: Long): Flow<List<StoredPoint>>
    suspend fun createJob(name: String, description: String): Long
    suspend fun updateJob(job: Job)
    suspend fun deleteJob(id: Long)
    suspend fun savePoint(point: StoredPoint, measurement: Measurement?): Long
    suspend fun deletePoint(id: Long)
    suspend fun saveSetup(jobId: Long, setup: Setup)
    suspend fun loadSetup(jobId: Long): Setup?
    fun attempts(jobId: Long): Flow<List<PracticeAttempt>>
    suspend fun saveAttempt(attempt: PracticeAttempt)
    suspend fun saveScene(jobId: Long,scenario: Scenario,hi: Double)
    suspend fun loadScene(jobId: Long): Pair<Scenario,Double>?
}
interface SettingsRepository {
    val settings: Flow<UserSettings>
    suspend fun save(settings: UserSettings)
}
/** Keeps scene truth separate from the user's potentially incorrect station solution. */
class MeasureTarget {
    operator fun invoke(truth: Setup, user: Setup, target: SceneTarget, face: Face, profile: Profile, settings: Settings, seed: Int, hz: Double, v: Double, obstacles: List<Obstacle>,atmosphere: Atmosphere = Atmosphere(),enteredHr: Double = target.hr): Measurement {
        require(enteredHr.isFinite() && enteredHr>=0)
        val ideal = Survey.ideal(truth,target.point,target.hr,face)
        val hzTolerance = maxOf(arcSeconds(20.0),kotlin.math.atan2(0.12,ideal.sd))
        require(kotlin.math.abs(signed(ideal.hz-hz)) < hzTolerance && kotlin.math.abs(signed(ideal.v-v)) < hzTolerance) { "Aim at the prism / منشور را نشانه‌روی کنید" }
        val from=truth.point.copy(h=truth.point.h+truth.hi); val to=target.point.copy(h=target.point.h+target.hr)
        require(obstacles.none { it.blocks(from,to) }) { "Line of sight blocked / مسیر دید مسدود است" }
        val raw=Survey.simulate(truth,target.point,target.hr,face,profile,settings,kotlin.random.Random(seed),atmosphere,target.prismConstantMeters)
        // EDM locks onto the prism, but encoder angles still follow the actual aim.
        val reading=raw.copy(hz=wrap(raw.hz+signed(hz-ideal.hz)),v=wrap(raw.v+signed(v-ideal.v)))
        return Measurement(reading,Survey.reduce(user,reading,enteredHr,settings),user,enteredHr,settings,profile.model,target.name,seed)
    }
}
