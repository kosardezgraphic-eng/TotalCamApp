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
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class RoomSurveyRepository @Inject constructor(private val db: SurveyDatabase): SurveyRepository {
    private val dao=db.dao()
    override val jobs=dao.jobs().map { rows -> rows.map { Job(it.id,it.name,it.description,it.created) } }
    override fun points(jobId: Long)=dao.points(jobId).map { rows -> rows.map { StoredPoint(it.id,it.jobId,it.name,Point(it.e,it.n,it.h),it.code,it.description,it.created) } }
    override suspend fun createJob(name: String,description: String): Long { require(name.isNotBlank()); return dao.insertJob(JobEntity(name=name.trim(),description=description,created=System.currentTimeMillis())) }
    override suspend fun updateJob(job: Job) { require(job.name.isNotBlank()); dao.updateJob(JobEntity(job.id,job.name.trim(),job.description,job.created)) }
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
    override suspend fun loadSetup(jobId: Long): Setup?=dao.setup(jobId)?.let { Setup(Point(it.e,it.n,it.h),it.hi,it.orientation) }
}
private val Context.preferences by preferencesDataStore("instrument_settings")
@Singleton
class DataStoreSettings @Inject constructor(@ApplicationContext private val context: Context): SettingsRepository {
    private val model=stringPreferencesKey("model"); private val persian=booleanPreferencesKey("persian"); private val dark=booleanPreferencesKey("dark"); private val sound=booleanPreferencesKey("sound"); private val haptic=booleanPreferencesKey("haptic")
    override val settings=context.preferences.data.catch { if(it is IOException) emit(emptyPreferences()) else throw it }.map { p -> UserSettings(Model.entries.find { it.name==p[model] } ?: Model.TS06,p[persian]?:true,p[dark]?:true,p[sound]?:true,p[haptic]?:true) }
    override suspend fun save(settings: UserSettings) { context.preferences.edit { it[model]=settings.model.name; it[persian]=settings.persian; it[dark]=settings.dark; it[sound]=settings.sound; it[haptic]=settings.haptic } }
}
