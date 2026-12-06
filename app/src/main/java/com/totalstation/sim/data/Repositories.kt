package com.totalstation.sim.data

import android.content.Context
import androidx.datastore.preferences.core.*
import androidx.datastore.preferences.preferencesDataStore
import androidx.room.withTransaction
import com.totalstation.engine.*
import com.totalstation.sim.domain.*
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.*
import java.io.IOException
import org.json.JSONObject
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class RoomSurveyRepository @Inject constructor(private val db: SurveyDatabase): SurveyRepository {
    private val dao=db.dao()
    override val jobs=dao.jobs().map { rows -> rows.map { Job(it.id,it.name,it.description,it.created) } }
    override fun points(jobId: Long)=dao.points(jobId).map { rows -> rows.map { StoredPoint(it.id,it.jobId,it.name,Point(it.e,it.n,it.h),it.code,it.description,it.created) } }
    override suspend fun createJob(name: String,description: String): Long { require(name.isNotBlank()); return dao.insertJob(JobEntity(name=name.trim(),description=description,created=System.currentTimeMillis())) }
    override suspend fun updateJob(job: Job) { require(job.name.isNotBlank()); dao.editJob(job.id,job.name.trim(),job.description) }
    override suspend fun deleteJob(id: Long)=dao.deleteJob(id)
    override suspend fun savePoint(point: StoredPoint,measurement: Measurement?): Long = db.withTransaction {
        require(point.name.isNotBlank())
        val p=point.coordinate
        val entity=PointEntity(point.id,point.jobId,point.name.trim(),p.e,p.n,p.h,point.code,point.description,point.created)
        val id=if(point.id==0L) dao.insertPoint(entity) else { dao.updatePoint(entity); point.id }
        measurement?.let { m ->
            val s=m.setup; val c=m.settings; val e=c.errors
            dao.insertObservation(ObservationEntity(pointId=id,hz=m.reading.hz,v=m.reading.v,sd=m.reading.sd,hd=m.reduced.hd,vd=m.reduced.vd,face=m.reading.face.name,stationE=s.point.e,stationN=s.point.n,stationH=s.point.h,hi=s.hi,orientation=s.orientation,hr=m.hr,model=m.model.name,edm=c.edm.name,prismMeters=c.prismMeters,ppm=c.ppm,curvature=c.curvature,refraction=c.refraction,noise=c.noise,angleSeconds=c.angleSeconds,collimation=e.collimation,tiltingAxis=e.tiltingAxis,indexError=e.index,tiltE=e.tiltE,tiltN=e.tiltN,compensate=e.compensate,seed=m.seed,target=m.targetName,created=m.created))
        }
        id
    }
    override suspend fun deletePoint(id: Long)=dao.deletePoint(id)
    override suspend fun saveSetup(jobId: Long,setup: Setup)=dao.saveSetup(SetupEntity(jobId,setup.point.e,setup.point.n,setup.point.h,setup.hi,setup.orientation))
    override fun attempts(jobId: Long)=dao.attempts(jobId).map { rows -> rows.map { PracticeAttempt(it.id,it.jobId,it.scenario,it.score,it.errorMeters,it.seconds,it.feedbackEn,it.feedbackFa,it.created) } }
    override suspend fun saveAttempt(attempt: PracticeAttempt) { dao.saveAttempt(AttemptEntity(jobId=attempt.jobId,scenario=attempt.scenario,score=attempt.score,errorMeters=attempt.errorMeters,seconds=attempt.seconds,feedbackEn=attempt.feedbackEn,feedbackFa=attempt.feedbackFa,created=attempt.created)) }
    override suspend fun saveScene(jobId: Long,scenario: Scenario,hi: Double) {
        val json=SceneCodec.encode(scenario,hi)
        db.withTransaction { dao.saveScene(jobId,json); dao.clearSetup(jobId) }
    }
    override suspend fun loadScene(jobId: Long): Pair<Scenario,Double>? = dao.scene(jobId)?.let(SceneCodec::decode)
    override suspend fun loadSetup(jobId: Long): Setup?=dao.setup(jobId)?.let { Setup(Point(it.e,it.n,it.h),it.hi,it.orientation) }
}
private val Context.preferences by preferencesDataStore("instrument_settings")
@Singleton
class DataStoreSettings @Inject constructor(@ApplicationContext private val context: Context): SettingsRepository {
    private val model=stringPreferencesKey("model"); private val persian=booleanPreferencesKey("persian"); private val dark=booleanPreferencesKey("dark"); private val sound=booleanPreferencesKey("sound"); private val haptic=booleanPreferencesKey("haptic")
    private val hr=doublePreferencesKey("entered_hr")
    private val instruments=stringPreferencesKey("instruments_v1")
    override val settings=context.preferences.data.catch { if(it is IOException) emit(emptyPreferences()) else throw it }.map { p -> UserSettings(Model.entries.find { it.name==p[model] } ?: Model.TS06,p[persian]?:true,p[dark]?:true,p[sound]?:true,p[haptic]?:true,decodeInstruments(p[instruments]),p[hr]?.takeIf { it.isFinite() && it>=0 } ?: 1.5) }
    override suspend fun save(settings: UserSettings) { context.preferences.edit { it[model]=settings.model.name; it[persian]=settings.persian; it[dark]=settings.dark; it[sound]=settings.sound; it[haptic]=settings.haptic; it[instruments]=encodeInstruments(settings.instruments); it[hr]=settings.prismHeight } }
}

private fun encodeInstruments(settings: Map<Model,Settings>): String = JSONObject().apply {
    settings.forEach { (model,s) -> put(model.name,JSONObject().apply {
        put("edm",s.edm.name); put("prism",s.prismMeters); put("ppm",s.ppm); put("curve",s.curvature); put("k",s.refraction); put("noise",s.noise); put("angle",s.angleSeconds)
        val e=s.errors
        put("collimation",e.collimation); put("axis",e.tiltingAxis); put("index",e.index); put("east",e.tiltE); put("north",e.tiltN); put("compensate",e.compensate)
    }) }
}.toString()
private fun decodeInstruments(value: String?): Map<Model,Settings> = Model.entries.associateWith { model ->
    runCatching {
        val p=JSONObject(value ?: "{}").getJSONObject(model.name)
        Settings(Edm.valueOf(p.getString("edm")),p.getDouble("prism"),p.getDouble("ppm"),p.getBoolean("curve"),p.getDouble("k"),p.getBoolean("noise"),p.getDouble("angle"),InstrumentErrors(p.getDouble("collimation"),p.getDouble("axis"),p.getDouble("index"),p.getDouble("east"),p.getDouble("north"),p.getBoolean("compensate")))
    }.getOrElse { Settings(angleSeconds=Profile.of(model).angleSeconds) }
}
