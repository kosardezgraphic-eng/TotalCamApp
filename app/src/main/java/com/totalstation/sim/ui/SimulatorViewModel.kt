package com.totalstation.sim.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.totalstation.engine.*
import com.totalstation.sim.domain.*
import com.totalstation.sim.domain.Job
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*
import javax.inject.Inject
import kotlin.math.*

enum class Page { FIELD, TELESCOPE, SETUP, POINTS, TOOLS, SETTINGS }
data class UiState(
    val jobs: List<Job> = emptyList(), val jobId: Long? = null, val points: List<StoredPoint> = emptyList(),
    val preferences: UserSettings = UserSettings(), val modelChosen: Boolean = false,
    val page: Page = Page.FIELD, val scenario: Scenario = Scenarios.all.first(),
    val truth: Setup = Setup(Scenarios.all.first().station), val setup: Setup? = null,
    val targetIndex: Int = 0, val hz: Double = 0.0, val v: Double = Math.PI/2,
    val face: Face = Face.I, val zoom: Double = 2.0, val focus: Double = 0.8,
    val settings: Settings = Settings(), val measurement: Measurement? = null,
    val busy: Boolean = false, val message: String? = null, val successCount: Int = 0,
    val tutorialStep: Int = 0, val toolResult: String = "",
    val controls: List<KnownObservation> = emptyList(), val setReadings: List<Measurement> = emptyList(),
    val lastObservation: Measurement? = null, val attempts: List<PracticeAttempt> = emptyList()
) { val target get() = scenario.targets[targetIndex.coerceIn(scenario.targets.indices)] }
@HiltViewModel
class SimulatorViewModel @Inject constructor(private val repo: SurveyRepository,private val preferences: SettingsRepository,private val measureTarget: MeasureTarget): ViewModel() {
    private val mutable=MutableStateFlow(UiState())
    val state=mutable.asStateFlow()
    private var pointsCollector: kotlinx.coroutines.Job?=null
    private var operation: kotlinx.coroutines.Job?=null
    private var started=System.currentTimeMillis()
    init {
        viewModelScope.launch { preferences.settings.collect { pref -> mutable.update { it.copy(preferences=pref,settings=pref.instruments.getValue(pref.model)) } } }
        viewModelScope.launch { repo.jobs.collect { jobs ->
            mutable.update { it.copy(jobs=jobs) }
            val selected=state.value.jobId
            if(selected==null || jobs.none { it.id==selected }) {
                if(jobs.isNotEmpty()) selectJob(jobs.first().id)
                else { pointsCollector?.cancel(); mutable.update { it.copy(jobId=null,points=emptyList(),setup=null) } }
            }
        } }
    }
    private fun run(block: suspend () -> Unit) { viewModelScope.launch { try { block() } catch(e: CancellationException) { throw e } catch(e: Exception) { mutable.update { it.copy(busy=false,message=e.message ?: "Operation failed") } } } }
    fun clearMessage() { mutable.update { it.copy(message=null) } }
    fun page(page: Page) { mutable.update { it.copy(page=page) } }
    fun chooseModel(model: Model) {
        operation?.cancel(); mutable.update { it.copy(busy=false) }
        mutable.update { it.copy(modelChosen=true,settings=it.preferences.instruments.getValue(model),measurement=null) }
        savePreferences(state.value.preferences.copy(model=model))
    }
    fun savePreferences(settings: UserSettings) { mutable.update { it.copy(preferences=settings) }; run { preferences.save(settings) } }
    fun createJob(name: String,description: String) = run { val id=repo.createJob(name,description); selectJob(id) }
    fun editJob(job: Job)=run { repo.updateJob(job) }
    fun deleteJob(id: Long)=run { repo.deleteJob(id) }
    fun selectJob(id: Long) {
        operation?.cancel(); pointsCollector?.cancel()
        mutable.update { it.copy(jobId=id,setup=null,measurement=null,lastObservation=null,busy=false,points=emptyList(),attempts=emptyList(),controls=emptyList(),setReadings=emptyList()) }
        pointsCollector=viewModelScope.launch {
            try {
            val scene=repo.loadScene(id)
            val saved=repo.loadSetup(id)
            val scenario=scene?.first ?: Scenarios.all.first()
            mutable.update { it.copy(setup=saved,scenario=scenario,truth=Setup(scenario.station,scene?.second ?: 1.5),targetIndex=0,hz=0.0,v=PI/2,face=Face.I) }
            combine(repo.points(id),repo.attempts(id)) { points,attempts -> points to attempts }.collect { (points,attempts) -> mutable.update { it.copy(points=points,attempts=attempts) } }
            } catch(e: CancellationException) { throw e } catch(e: Exception) { mutable.update { it.copy(message=e.message) } }
        }
    }
    fun scenario(id: Int) {
        operation?.cancel()
        val scene=Scenarios.all.first { it.id==id }
        started=System.currentTimeMillis()
        mutable.update { it.copy(scenario=scene,truth=Setup(scene.station),setup=null,targetIndex=0,measurement=null,hz=0.0,v=PI/2,face=Face.I,busy=false,tutorialStep=0,controls=emptyList(),setReadings=emptyList(),lastObservation=null) }
        state.value.jobId?.let { id -> run { repo.saveScene(id,scene,1.5) } }
    }
    fun updateScene(station: Point,hi: Double,targets: List<SceneTarget>,atmosphere: Atmosphere) {
        require(targets.isNotEmpty())
        operation?.cancel()
        mutable.update { it.copy(scenario=it.scenario.copy(station=station,targets=targets,atmosphere=atmosphere),truth=Setup(station,hi),setup=null,measurement=null,lastObservation=null,busy=false,controls=emptyList(),setReadings=emptyList()) }
        val s=state.value
        s.jobId?.let { id -> run { repo.saveScene(id,s.scenario,hi) } }
    }
    fun target(index: Int) { if(state.value.busy) return; mutable.update { it.copy(targetIndex=index,measurement=null) } }
    fun move(hzDelta: Double,vDelta: Double) {
        if(state.value.busy) return
        mutable.update {
            val v=it.v+vDelta
            it.copy(hz=wrap(it.hz+hzDelta),v=if(it.face==Face.I) v.coerceIn(0.01,PI-0.01) else v.coerceIn(PI+0.01,TAU-0.01),measurement=null)
        }
    }
    fun aim() { val s=state.value; runCatching { Survey.ideal(s.truth,s.target.point,s.target.hr,s.face) }.onSuccess { r -> mutable.update { it.copy(hz=r.hz,v=r.v,measurement=null) } }.onFailure { e -> mutable.update { it.copy(message=e.message) } } }
    fun face() { if(state.value.busy) return; mutable.update { it.copy(face=if(it.face==Face.I) Face.II else Face.I,hz=wrap(it.hz+PI),v=wrap(TAU-it.v),measurement=null) } }
    fun optics(zoom: Double,focus: Double) { mutable.update { it.copy(zoom=zoom,focus=focus) } }
    fun configure(settings: Settings) {
        operation?.cancel()
        mutable.update { it.copy(settings=settings,measurement=null,busy=false) }
        val pref=state.value.preferences
        savePreferences(pref.copy(instruments=pref.instruments+(pref.model to settings)))
    }
    fun setup(point: Point,hi: Double,backsight: Point,circle: Double)=run {
        val id=requireNotNull(state.value.jobId) { "Create a job first / ابتدا پروژه بسازید" }
        operation?.cancel()
        mutable.update { it.copy(busy=false) }
        val setup=Setup(point,hi,Survey.orientation(point,backsight,circle))
        repo.saveSetup(id,setup)
        mutable.update { it.copy(setup=setup,measurement=null,tutorialStep=maxOf(it.tutorialStep,1),message="Station saved / استقرار ذخیره شد") }
    }
    fun measure() {
        val snapshot=state.value
        if(snapshot.busy) return
        operation=viewModelScope.launch {
            mutable.update { it.copy(busy=true,measurement=null) }
            try {
                val setup=requireNotNull(snapshot.setup) { "Set up station first / ابتدا استقرار را انجام دهید" }
                val profile=Profile.of(snapshot.preferences.model)
                delay(profile.millis)
                val seed=kotlin.random.Random.nextInt()
                val m=measureTarget(snapshot.truth,setup,snapshot.target,snapshot.face,profile,snapshot.settings,seed,snapshot.hz,snapshot.v,snapshot.scenario.obstacles,snapshot.scenario.atmosphere,snapshot.preferences.prismHeight)
                mutable.update { it.copy(busy=false,measurement=m,lastObservation=m,successCount=it.successCount+1,tutorialStep=maxOf(it.tutorialStep,2)) }
            } catch(e: CancellationException) { throw e } catch(e: Exception) { mutable.update { it.copy(busy=false,message=e.message) } }
        }
    }
    fun record(name: String,code: String,description: String)=run {
        val s=state.value; val m=requireNotNull(s.measurement) { "Measure first / ابتدا اندازه‌گیری کنید" }
        val id=requireNotNull(s.jobId)
        repo.savePoint(StoredPoint(jobId=id,name=name,coordinate=m.reduced.point,code=code,description=description),m)
        val truth=s.scenario.targets.firstOrNull { it.name==m.targetName }?.point
        if(truth!=null) {
            val p=m.reduced.point
            val error=sqrt((p.e-truth.e).pow(2)+(p.n-truth.n).pow(2)+(p.h-truth.h).pow(2))
            val seconds=((System.currentTimeMillis()-started)/1000).coerceAtLeast(0)
            val score=(90*exp(-error/0.03)+10*(1-seconds/600.0).coerceIn(0.0,1.0)).roundToInt().coerceIn(0,100)
            repo.saveAttempt(PracticeAttempt(jobId=id,scenario=s.scenario.nameEn,score=score,errorMeters=error,seconds=seconds,feedbackEn=if(error<0.02) "Good observation. Compare both faces to reduce instrument errors." else "Check station E/N/H, HI, HR, backsight orientation and EDM corrections.",feedbackFa=if(error<0.02) "مشاهده مناسب است. برای کاهش خطای ابزار دو وضعیت را مقایسه کنید." else "مختصات استقرار، ارتفاع دستگاه و منشور، جهت پشت‌دید و تصحیحات فاصله را بررسی کنید."))
        }
        mutable.update { it.copy(measurement=null,tutorialStep=3,message="Point recorded / نقطه ثبت شد") }
    }
    fun saveManual(point: StoredPoint)=run { repo.savePoint(point,null); mutable.update { it.copy(message="Point saved / نقطه ذخیره شد") } }
    fun deletePoint(id: Long)=run { repo.deletePoint(id) }
    fun tool(block: (UiState) -> String) { runCatching { block(state.value) }.onSuccess { text -> mutable.update { it.copy(toolResult=text) } }.onFailure { e -> mutable.update { it.copy(message=e.message) } } }
    fun applyResection(setup: Setup)=run { val id=requireNotNull(state.value.jobId); repo.saveSetup(id,setup); mutable.update { it.copy(setup=setup,message="Resection saved / ایستگاه آزاد ذخیره شد") } }
    fun addControl()=tool {
        val m=requireNotNull(it.measurement)
        val target=it.scenario.targets.first { t -> t.name==m.targetName }
        val control=KnownObservation(target.name,target.point,m.reading,m.hr,m.setup.hi,m.settings)
        mutable.update { s -> s.copy(controls=s.controls.filterNot { c -> c.name==control.name }+control) }
        "Control added / کنترل افزوده شد"
    }
    fun clearControls() { mutable.update { it.copy(controls=emptyList()) } }
    fun solveResection()=run {
        val s=state.value
        require(s.controls.size>=3) { "Measure 3 controls / سه کنترل اندازه بگیرید" }
        val data=s.controls.map {
            val r=it.reading.faceOne(); val d=r.sd*(1+it.settings.ppm*1e-6)+it.settings.prismMeters
            ControlObservation(it.control,r.hz,d*sin(r.v))
        }
        val hi=s.setup?.hi ?: s.truth.hi
        val heights=s.controls.map { val r=it.reading.faceOne(); val d=r.sd*(1+it.settings.ppm*1e-6)+it.settings.prismMeters; it.control.h+it.hr-hi-d*cos(r.v) }
        val solved=Survey.resection(data,hi,heights.average())
        val id=requireNotNull(s.jobId)
        repo.saveSetup(id,solved.setup)
        mutable.update { it.copy(setup=solved.setup,toolResult="Resection RMS ${number(solved.rmsMeters)} m; iterations ${solved.iterations}",message="Resection saved / ایستگاه آزاد ذخیره شد") }
    }
    fun addSet()=tool {
        val m=requireNotNull(it.measurement)
        val old=it.setReadings.firstOrNull()
        require(old==null || (old.targetName==m.targetName && old.setup==m.setup && old.hr==m.hr && old.settings==m.settings)) { "Use the same target, setup and settings / هدف، استقرار و تنظیمات باید یکسان باشند" }
        require(it.setReadings.none { r -> r.created==m.created }) { "Observation already added / مشاهده تکراری" }
        mutable.update { s -> s.copy(setReadings=s.setReadings+m) }
        "Observation added / مشاهده افزوده شد"
    }
    fun clearSet() { mutable.update { it.copy(setReadings=emptyList()) } }
    fun averageSet()=tool {
        require(it.setReadings.isNotEmpty())
        val m=it.setReadings.first(); val mean=Survey.mean(it.setReadings.map { r -> r.reading })
        val reduced=Survey.reduce(m.setup,mean,m.hr,m.settings)
        mutable.update { s -> s.copy(measurement=m.copy(reading=mean,reduced=reduced,created=System.currentTimeMillis())) }
        "Mean Hz ${number(degrees(mean.hz),6)}° V ${number(degrees(mean.v),6)}°\nSD ${number(mean.sd)} m\nE ${number(reduced.point.e)} N ${number(reduced.point.n)} H ${number(reduced.point.h)}"
    }

    fun beginFreeStation()=run {
        val s=state.value; val id=requireNotNull(s.jobId) { "Create a job first / ابتدا پروژه بسازید" }
        val provisional=Setup(Point(0.0,0.0,0.0),s.truth.hi)
        repo.saveSetup(id,provisional)
        mutable.update { it.copy(setup=provisional,controls=emptyList(),measurement=null,message="Provisional station: measure 3 known controls / استقرار موقت: سه کنترل معلوم را اندازه بگیرید") }
    }
    fun rapidSurvey() {
        val s=state.value
        if(s.busy) return
        operation=viewModelScope.launch {
            mutable.update { it.copy(busy=true,measurement=null) }
            try {
                require(s.preferences.model==Model.TS09)
                val setup=requireNotNull(s.setup) { "Station required / ابتدا استقرار" }; val id=requireNotNull(s.jobId)
                var count=0
                for((i,target) in s.scenario.targets.withIndex()) {
                    val ideal=runCatching { Survey.ideal(s.truth,target.point,target.hr,s.face) }.getOrNull() ?: continue
                    val from=s.truth.point.copy(h=s.truth.point.h+s.truth.hi); val to=target.point.copy(h=target.point.h+target.hr)
                    if(s.scenario.obstacles.any { it.blocks(from,to) } || ideal.sd>Profile.of(Model.TS09).rangeFor(s.settings.edm)) continue
                    mutable.update { it.copy(targetIndex=i,hz=ideal.hz,v=ideal.v) }
                    delay(Profile.of(Model.TS09).millis)
                    val seed=kotlin.random.Random.nextInt()
                    val m=measureTarget(s.truth,setup,target,s.face,Profile.of(Model.TS09),s.settings,seed,ideal.hz,ideal.v,s.scenario.obstacles,s.scenario.atmosphere,s.preferences.prismHeight)
                    repo.savePoint(StoredPoint(jobId=id,name="Q${System.currentTimeMillis()}-$i",coordinate=m.reduced.point,code="QUICK"),m)
                    count++
                    mutable.update { it.copy(lastObservation=m,successCount=it.successCount+1) }
                }
                mutable.update { it.copy(busy=false,message="Rapid survey: $count recorded / برداشت سریع: $count نقطه ثبت شد") }
            } catch(e: CancellationException) { throw e } catch(e: Exception) { mutable.update { it.copy(busy=false,message=e.message) } }
        }
    }

    fun prismHeight(height: Double) {
        require(height.isFinite() && height>=0)
        operation?.cancel()
        mutable.update { it.copy(measurement=null,busy=false) }
        savePreferences(state.value.preferences.copy(prismHeight=height))
    }

}
