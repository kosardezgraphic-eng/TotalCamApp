package com.totalstation.sim.data

import androidx.room.*
import kotlinx.coroutines.flow.Flow

@Entity(tableName="jobs")
data class JobEntity(@PrimaryKey(autoGenerate=true) val id: Long=0,val name: String,val description: String,val created: Long,val sceneJson: String?=null)
@Entity(tableName="points",foreignKeys=[ForeignKey(entity=JobEntity::class,parentColumns=["id"],childColumns=["jobId"],onDelete=ForeignKey.CASCADE)],indices=[Index(value=["jobId","name"],unique=true)])
data class PointEntity(@PrimaryKey(autoGenerate=true) val id: Long=0,val jobId: Long,val name: String,val e: Double,val n: Double,val h: Double,val code: String,val description: String,val created: Long)
@Entity(tableName="observations",foreignKeys=[ForeignKey(entity=PointEntity::class,parentColumns=["id"],childColumns=["pointId"],onDelete=ForeignKey.CASCADE)],indices=[Index("pointId")])
data class ObservationEntity(@PrimaryKey(autoGenerate=true) val id: Long=0,val pointId: Long,val hz: Double,val v: Double,val sd: Double,val hd: Double,val vd: Double,val face: String,val stationE: Double,val stationN: Double,val stationH: Double,val hi: Double,val orientation: Double,val hr: Double,val model: String,val edm: String,val prismMeters: Double,val ppm: Double,val curvature: Boolean,val refraction: Double,val noise: Boolean,val angleSeconds: Double,val collimation: Double,val tiltingAxis: Double,val indexError: Double,val tiltE: Double,val tiltN: Double,val compensate: Boolean,val seed: Int,val target: String,val created: Long)
@Entity(tableName="setups",foreignKeys=[ForeignKey(entity=JobEntity::class,parentColumns=["id"],childColumns=["jobId"],onDelete=ForeignKey.CASCADE)])
data class SetupEntity(@PrimaryKey val jobId: Long,val e: Double,val n: Double,val h: Double,val hi: Double,val orientation: Double)
@Entity(tableName="attempts",foreignKeys=[ForeignKey(entity=JobEntity::class,parentColumns=["id"],childColumns=["jobId"],onDelete=ForeignKey.CASCADE)],indices=[Index("jobId")])
data class AttemptEntity(@PrimaryKey(autoGenerate=true) val id: Long=0,val jobId: Long,val scenario: String,val score: Int,val errorMeters: Double,val seconds: Long,val feedbackEn: String,val feedbackFa: String,val created: Long)
@Dao
interface SurveyDao {
    @Query("SELECT * FROM jobs ORDER BY created DESC") fun jobs(): Flow<List<JobEntity>>
    @Insert suspend fun insertJob(job: JobEntity): Long
    @Update suspend fun updateJob(job: JobEntity)
    @Query("UPDATE jobs SET name=:name, description=:description WHERE id=:id") suspend fun editJob(id: Long,name: String,description: String)
    @Query("UPDATE jobs SET sceneJson=:json WHERE id=:id") suspend fun saveScene(id: Long,json: String)
    @Query("SELECT sceneJson FROM jobs WHERE id=:id") suspend fun scene(id: Long): String?
    @Query("DELETE FROM setups WHERE jobId=:id") suspend fun clearSetup(id: Long)
    @Query("DELETE FROM jobs WHERE id=:id") suspend fun deleteJob(id: Long)
    @Query("SELECT * FROM points WHERE jobId=:jobId ORDER BY name COLLATE NOCASE") fun points(jobId: Long): Flow<List<PointEntity>>
    @Insert suspend fun insertPoint(point: PointEntity): Long
    @Update suspend fun updatePoint(point: PointEntity)
    @Query("DELETE FROM points WHERE id=:id") suspend fun deletePoint(id: Long)
    @Insert suspend fun insertObservation(observation: ObservationEntity)
    @Upsert suspend fun saveSetup(setup: SetupEntity)
    @Query("SELECT * FROM attempts WHERE jobId=:id ORDER BY created DESC") fun attempts(id: Long): Flow<List<AttemptEntity>>
    @Insert suspend fun saveAttempt(attempt: AttemptEntity)
    @Query("SELECT * FROM setups WHERE jobId=:id") suspend fun setup(id: Long): SetupEntity?
}
@Database(entities=[JobEntity::class,PointEntity::class,ObservationEntity::class,SetupEntity::class,AttemptEntity::class],version=1,exportSchema=true)
abstract class SurveyDatabase: RoomDatabase() { abstract fun dao(): SurveyDao }
