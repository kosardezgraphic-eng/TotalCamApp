package com.totalstation.sim.ui

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.totalstation.engine.*
import com.totalstation.sim.domain.*

internal fun parse(value: String): Double {
    val normalized=value.trim().map { c -> when(c) { in '۰'..'۹' -> '0'+(c-'۰'); in '٠'..'٩' -> '0'+(c-'٠'); '٫' -> '.'; '−' -> '-'; else -> c } }.joinToString("")
    return requireNotNull(normalized.toDoubleOrNull()?.takeIf { it.isFinite() }) { "Invalid number / عدد نامعتبر: $value" }
}
@Composable internal fun Field(label: String,value: String,onChange: (String)->Unit,numeric: Boolean=false,modifier: Modifier=Modifier) {
    OutlinedTextField(value=value,onValueChange=onChange,label={ Text(label) },modifier=modifier.fillMaxWidth(),singleLine=true,keyboardOptions=KeyboardOptions(keyboardType=if(numeric) KeyboardType.Text else KeyboardType.Text))
}
@Composable internal fun FormDialog(title: String,labels: List<String>,initial: List<String>,onDismiss: ()->Unit,onSave: (List<String>)->Unit) {
    val values=remember { initial.toMutableStateList() }
    var error by remember { mutableStateOf<String?>(null) }
    AlertDialog(onDismissRequest=onDismiss,title={ Text(title) },text={
        Column(Modifier.heightIn(max=470.dp).verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(8.dp)) {
            labels.forEachIndexed { i,label -> Field(label,values[i],{ values[i]=it }) }
            error?.let { Text(it,color=MaterialTheme.colorScheme.error) }
        }
    },confirmButton={ TextButton(onClick={ try { onSave(values.toList()); onDismiss() } catch(e: Exception) { error=e.message } }) { Text("✓") } },dismissButton={ TextButton(onClick=onDismiss) { Text("ESC") } })
}

@Composable fun JobsDialog(s: UiState,vm: SimulatorViewModel,onDismiss: ()->Unit) {
    var create by remember { mutableStateOf(false) }
    var edit by remember { mutableStateOf<Job?>(null) }
    var deleting by remember { mutableStateOf<Job?>(null) }
    AlertDialog(onDismissRequest=onDismiss,title={ Text(text(s,"Jobs","پروژه‌ها")) },text={ Column(Modifier.heightIn(max=400.dp).verticalScroll(rememberScrollState())) {
        if(s.jobs.isEmpty()) Text(text(s,"Create your first offline job.","اولین پروژه آفلاین را بسازید."))
        s.jobs.forEach { job ->
            TextButton(onClick={ vm.selectJob(job.id); onDismiss() }) { Text((if(job.id==s.jobId) "● " else "")+job.name) }
            Text(formatDate(job.created,s.preferences.persian),style=MaterialTheme.typography.labelSmall)
            Row { TextButton(onClick={ edit=job }) { Text(text(s,"Edit","ویرایش")) }; TextButton(onClick={ deleting=job }) { Text(text(s,"Delete","حذف"),color=MaterialTheme.colorScheme.error) } }
            HorizontalDivider()
        }
    } },confirmButton={ TextButton(onClick={ create=true }) { Text(text(s,"New job","پروژه جدید")) } },dismissButton={ TextButton(onClick=onDismiss) { Text("ESC") } })
    if(create) FormDialog(text(s,"New job","پروژه جدید"),listOf(text(s,"Name","نام"),text(s,"Description","توضیح")),listOf("",""),{ create=false }) { require(it[0].isNotBlank()); vm.createJob(it[0],it[1]) }
    edit?.let { job -> FormDialog(text(s,"Edit job","ویرایش پروژه"),listOf(text(s,"Name","نام"),text(s,"Description","توضیح")),listOf(job.name,job.description),{ edit=null }) { require(it[0].isNotBlank()); vm.editJob(job.copy(name=it[0],description=it[1])) } }
    deleting?.let { job -> AlertDialog(onDismissRequest={ deleting=null },title={ Text(text(s,"Delete job and all its points?","پروژه و تمام نقاط آن حذف شوند؟")) },text={ Text(job.name) },confirmButton={ TextButton(onClick={ vm.deleteJob(job.id); deleting=null }) { Text(text(s,"Delete permanently","حذف دائمی")) } },dismissButton={ TextButton(onClick={ deleting=null }) { Text("ESC") } }) }
}

@Composable fun SetupScreen(s: UiState,vm: SimulatorViewModel) {
    SectionTitle(text(s,"Known station setup","استقرار روی نقطه معلوم"),text(s,"User values are independent of field truth.","مقادیر واردشده مستقل از مختصات واقعی محیط هستند."))
    val p=s.setup?.point ?: s.truth.point
    val b=s.scenario.targets.first().point
    val fields=remember(s.jobId,s.scenario,s.setup) { mutableStateListOf(number(p.e),number(p.n),number(p.h),number(s.setup?.hi ?: s.truth.hi),number(b.e),number(b.n),number(b.h),"0") }
    var error by remember { mutableStateOf<String?>(null) }
    val labels=listOf("Station E (m)","Station N (m)","Station H (m)","HI (m)","Backsight E (m)","Backsight N (m)","Backsight H (m)",text(s,"Backsight circle (degrees)","قرائت افقی پشت‌دید (درجه)"))
    labels.forEachIndexed { i,label -> Field(label,fields[i],{ fields[i]=it },true) }
    error?.let { Text(it,color=MaterialTheme.colorScheme.error) }
    Button(enabled=s.jobId!=null,onClick={ try { val d=fields.map(::parse); require(d[3]>=0); Survey.orientation(Point(d[0],d[1],d[2]),Point(d[4],d[5],d[6]),radians(d[7])); vm.setup(Point(d[0],d[1],d[2]),d[3],Point(d[4],d[5],d[6]),radians(d[7])); error=null } catch(e: Exception) { error=e.message } },modifier=Modifier.fillMaxWidth()) { Text(text(s,"Save station setup","ذخیره استقرار")) }
    if(s.jobId==null) Text(text(s,"Open Jobs and create a job first.","ابتدا از منوی پروژه‌ها یک پروژه بسازید."),color=MaterialTheme.colorScheme.error)
    s.setup?.let { Text("Orientation = ${number(degrees(it.orientation),5)}°"); Bubble(s) }
}

@Composable fun SceneDialog(s: UiState,vm: SimulatorViewModel,onDismiss: ()->Unit) {
    val p=s.truth.point; val t=s.target
    FormDialog(text(s,"Edit virtual field truth","ویرایش حقیقت محیط مجازی"),listOf("Station E","Station N","Station H","HI","Target name","Target E","Target N","Target H","HR",text(s,"True prism constant (mm)","ثابت واقعی منشور (میلی‌متر)"),text(s,"Field temperature (°C)","دمای واقعی محیط"),text(s,"Field pressure (hPa)","فشار واقعی محیط"),text(s,"Field humidity (%)","رطوبت واقعی محیط")),listOf(number(p.e),number(p.n),number(p.h),number(s.truth.hi),t.name,number(t.point.e),number(t.point.n),number(t.point.h),number(t.hr),number(t.prismConstantMeters*1000),number(s.scenario.atmosphere.temperatureC),number(s.scenario.atmosphere.pressureHpa),number(s.scenario.atmosphere.humidityPercent)),onDismiss) { v ->
        val station=Point(parse(v[0]),parse(v[1]),parse(v[2])); val hi=parse(v[3]); val hr=parse(v[8]); require(hi>=0 && hr>=0 && v[4].isNotBlank())
        val constant=parse(v[9])/1000; require(kotlin.math.abs(constant)<1)
        val target=t.copy(name=v[4],point=Point(parse(v[5]),parse(v[6]),parse(v[7])),hr=hr,prismConstantMeters=constant)
        vm.updateScene(station,hi,s.scenario.targets.mapIndexed { i,item -> if(i==s.targetIndex) target else item },Atmosphere(parse(v[10]),parse(v[11]),parse(v[12])))
    }
}
@Composable fun RecordDialog(s: UiState,vm: SimulatorViewModel,onDismiss: ()->Unit) {
    if(s.measurement==null) { AlertDialog(onDismissRequest=onDismiss,title={ Text(text(s,"Measure before recording","پیش از ثبت، اندازه‌گیری کنید")) },confirmButton={ TextButton(onClick=onDismiss) { Text("OK") } }); return }
    FormDialog(text(s,"Record measured point","ثبت نقطه اندازه‌گیری‌شده"),listOf(text(s,"Point name","نام نقطه"),text(s,"Code","کد"),text(s,"Description","توضیح")),listOf("P${s.points.size+1}","",""),onDismiss) { require(it[0].isNotBlank()); require(s.points.none { p -> p.name==it[0].trim() }) { "Duplicate point name / نام تکراری" }; vm.record(it[0],it[1],it[2]) }
}
@Composable fun PointsScreen(s: UiState,vm: SimulatorViewModel) {
    var query by remember { mutableStateOf("") }
    var edit by remember { mutableStateOf<StoredPoint?>(null) }
    var creating by remember { mutableStateOf(false) }
    var deleting by remember { mutableStateOf<StoredPoint?>(null) }
    SectionTitle(text(s,"Point list","فهرست نقاط"),"${s.points.size} "+text(s,"stored points","نقطه ذخیره‌شده"))
    Field(text(s,"Search name / code","جست‌وجوی نام / کد"),query,{ query=it })
    Row(horizontalArrangement=Arrangement.spacedBy(12.dp)) { Button(enabled=s.jobId!=null,onClick={ creating=true }) { Text(text(s,"Add point","افزودن نقطه")) }; ExportMenu(s) }
    s.points.filter { it.name.contains(query,true)||it.code.contains(query,true) }.forEach { p ->
        OutlinedCard(Modifier.fillMaxWidth()) { Column(Modifier.padding(12.dp)) {
            Text("${p.name} · ${p.code}",style=MaterialTheme.typography.titleMedium)
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) { Text("E ${number(p.coordinate.e)}   N ${number(p.coordinate.n)}\nH ${number(p.coordinate.h)}") }
            if(p.description.isNotBlank()) Text(p.description)
            Row { TextButton(onClick={ edit=p }) { Text(text(s,"Edit","ویرایش")) }; TextButton(onClick={ deleting=p }) { Text(text(s,"Delete","حذف")) } }
        } }
    }
    if(creating || edit!=null) {
        val p=edit
        FormDialog(text(s,"Point coordinates","مختصات نقطه"),listOf(text(s,"Name","نام"),"E","N","H",text(s,"Code","کد"),text(s,"Description","توضیح")),listOf(p?.name?:"",number(p?.coordinate?.e?:0.0),number(p?.coordinate?.n?:0.0),number(p?.coordinate?.h?:0.0),p?.code?:"",p?.description?:""),{ creating=false; edit=null }) { v ->
            require(v[0].isNotBlank()); require(s.points.none { it.id!=p?.id && it.name==v[0].trim() }) { "Duplicate point name / نام تکراری" }
            vm.saveManual(StoredPoint(p?.id?:0,requireNotNull(s.jobId),v[0],Point(parse(v[1]),parse(v[2]),parse(v[3])),v[4],v[5],p?.created?:System.currentTimeMillis()))
        }
    }
    deleting?.let { p -> AlertDialog(onDismissRequest={ deleting=null },title={ Text(text(s,"Delete point?","نقطه حذف شود؟")) },text={ Text(p.name) },confirmButton={ TextButton(onClick={ vm.deletePoint(p.id); deleting=null }) { Text(text(s,"Delete","حذف")) } },dismissButton={ TextButton(onClick={ deleting=null }) { Text("ESC") } }) }
}

@Composable fun SettingsScreen(s: UiState,vm: SimulatorViewModel) {
    SectionTitle(text(s,"Instrument settings","تنظیمات دستگاه"),text(s,"Explicit educational accuracy model","مدل دقت آموزشی با پارامترهای مشخص"))
    Row(horizontalArrangement=Arrangement.spacedBy(8.dp)) { Model.entries.forEach { m -> FilterChip(selected=s.preferences.model==m,onClick={ vm.chooseModel(m) },label={ Text(m.name) }) } }
    Toggle(text(s,"Persian language / RTL","زبان فارسی / راست به چپ"),s.preferences.persian) { vm.savePreferences(s.preferences.copy(persian=it)) }
    Toggle(text(s,"Dark theme","تم تیره"),s.preferences.dark) { vm.savePreferences(s.preferences.copy(dark=it)) }
    Toggle(text(s,"Measurement beep","بوق اندازه‌گیری"),s.preferences.sound) { vm.savePreferences(s.preferences.copy(sound=it)) }
    Toggle(text(s,"Haptic feedback","بازخورد لرزشی"),s.preferences.haptic) { vm.savePreferences(s.preferences.copy(haptic=it)) }
    HorizontalDivider()
    Row(Modifier.horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(8.dp)) { Edm.entries.forEach { edm -> FilterChip(selected=s.settings.edm==edm,onClick={ vm.configure(s.settings.copy(edm=edm)) },label={ Text(edmLabel(s,edm)) }) } }
    val values=remember(s.settings) { mutableStateListOf(number(s.settings.prismMeters*1000),number(s.settings.ppm),number(s.settings.angleSeconds,1),number(degrees(s.settings.errors.collimation)*3600,1),number(degrees(s.settings.errors.tiltingAxis)*3600,1),number(degrees(s.settings.errors.index)*3600,1),number(degrees(s.settings.errors.tiltE)*3600,1),number(degrees(s.settings.errors.tiltN)*3600,1)) }
    val labels=if(s.preferences.persian) listOf("ثابت منشور (میلی‌متر)","تصحیح جوی (ppm)","دقت زاویه‌ای (ثانیه)","کولیمیشن (ثانیه)","محور افقی (ثانیه)","اندکس (ثانیه)","عدم تراز شرقی (ثانیه)","عدم تراز شمالی (ثانیه)") else listOf("Prism constant (mm)","Atmospheric correction (ppm)","Angular accuracy (arcsec)","Collimation (arcsec)","Tilting axis (arcsec)","Index error (arcsec)","East tilt (arcsec)","North tilt (arcsec)")
    labels.forEachIndexed { i,label -> Field(label,values[i],{ values[i]=it },true) }
    var error by remember { mutableStateOf<String?>(null) }
    Button(onClick={ try { val d=values.map(::parse); vm.configure(s.settings.copy(prismMeters=d[0]/1000,ppm=d[1],angleSeconds=d[2],errors=s.settings.errors.copy(collimation=arcSeconds(d[3]),tiltingAxis=arcSeconds(d[4]),index=arcSeconds(d[5]),tiltE=arcSeconds(d[6]),tiltN=arcSeconds(d[7])))); error=null } catch(e: Exception) { error=e.message } }) { Text(text(s,"Apply numerical settings","اعمال تنظیمات عددی")) }
    error?.let { Text(it,color=MaterialTheme.colorScheme.error) }
    HorizontalDivider()
    Text(text(s,"Atmospheric ppm calculator (0.85 µm optical model)","محاسبه ppm جوی (مدل اپتیکی ۰٫۸۵ میکرومتر)"),style=MaterialTheme.typography.titleSmall)
    var temperature by remember { mutableStateOf("20") }; var pressure by remember { mutableStateOf("1013.25") }; var humidity by remember { mutableStateOf("0") }
    Field(text(s,"Temperature (°C)","دمای ورودی دستگاه"),temperature,{ temperature=it },true)
    Field(text(s,"Pressure (hPa)","فشار ورودی دستگاه"),pressure,{ pressure=it },true)
    Field(text(s,"Relative humidity (%)","رطوبت ورودی دستگاه"),humidity,{ humidity=it },true)
    OutlinedButton(onClick={ try { val ppm=Atmosphere(parse(temperature),parse(pressure),parse(humidity)).correctionPpm(); vm.configure(s.settings.copy(ppm=ppm)); error=null } catch(e: Exception) { error=e.message } }) { Text(text(s,"Calculate / apply ppm","محاسبه و اعمال ppm")) }
    Toggle(text(s,"Random measurement noise","نویز تصادفی اندازه‌گیری"),s.settings.noise) { vm.configure(s.settings.copy(noise=it)) }
    Toggle(text(s,"Curvature and refraction correction","تصحیح انحنا و انکسار"),s.settings.curvature) { vm.configure(s.settings.copy(curvature=it)) }
    Toggle(text(s,"Dual-axis compensator","جبران‌ساز دو محوره"),s.settings.errors.compensate) { vm.configure(s.settings.copy(errors=s.settings.errors.copy(compensate=it))) }
    Bubble(s)
    Text(text(s,"EDM accuracy: ${Profile.of(s.preferences.model).mm} mm + ${Profile.of(s.preferences.model).ppm} ppm. Refraction k = 0.13. Atmospheric ppm can be entered directly or calculated. No manufacturer affiliation.","دقت فاصله: ${Profile.of(s.preferences.model).mm} میلی‌متر + ${Profile.of(s.preferences.model).ppm} ppm. ضریب انکسار ۰٫۱۳؛ ppm جوی مستقیم یا با محاسبه‌گر وارد می‌شود. بدون وابستگی به سازنده رسمی."),style=MaterialTheme.typography.bodySmall)
}
@Composable internal fun Toggle(label: String,value: Boolean,change: (Boolean)->Unit) { Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween,verticalAlignment=androidx.compose.ui.Alignment.CenterVertically) { Text(label,modifier=Modifier.weight(1f)); Switch(value,change) } }
private fun edmLabel(s: UiState,e: Edm)=when(e) { Edm.PRISM -> text(s,"Prism","منشور"); Edm.REFLECTORLESS -> text(s,"Reflectorless","بدون منشور"); Edm.TAPE -> text(s,"Reflective tape","صفحه بازتابنده"); Edm.LONG_RANGE -> text(s,"Long range","برد بلند") }
