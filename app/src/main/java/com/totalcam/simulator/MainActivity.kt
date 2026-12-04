package com.totalcam.simulator

import android.content.ContentValues
import android.os.Build
import android.os.Bundle
import android.os.Environment
import android.provider.MediaStore
import android.widget.Toast
import java.io.File
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs

private data class Mission(val id:Int,val fa:String,val en:String,val detail:String,val level:String)
private val missions=listOf(
 Mission(1,"آشنایی با دستگاه","Instrument basics","انتخاب مدل، واحدها، ثابت منشور و حالت اندازه‌گیری","مقدماتی"),
 Mission(2,"استقرار و تراز","Setup & leveling","تعریف مختصات ایستگاه، ارتفاع دستگاه و تراز","مقدماتی"),
 Mission(3,"اندازه‌گیری زاویه و فاصله","Angles & distance","قرائت زاویه افقی، قائم و فاصله شیب‌دار","متوسط"),
 Mission(4,"توجیه و پشت‌دید","Orientation & backsight","محاسبه آزیموت دستگاه از نقطه پشت‌دید معلوم","متوسط"),
 Mission(5,"برداشت توپوگرافی","Topographic survey","ثبت نقاط برداشت با کد عارضه","متوسط"),
 Mission(6,"پیاده‌سازی نقاط","Stakeout","محاسبه اختلاف مختصات و راهنمای رسیدن به نقطه","پیشرفته"),
 Mission(7,"عملیات مسیر","Road & alignment","محاسبه آفست و اختلاف ایستگاه/مقطع","پیشرفته"),
 Mission(8,"پیمایش و کنترل کیفیت","Traverse & QC","کنترل خطای بست و گزارش کیفیت برداشت","تخصصی")
)
private data class SurveyPoint(val name:String,val e:Double,val n:Double,val z:Double,val code:String,val distance:Double,val azimuth:Double)

class MainActivity:ComponentActivity(){
 override fun onCreate(savedInstanceState:Bundle?){super.onCreate(savedInstanceState);setContent{TotalCamApp()}}
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable private fun TotalCamApp(){
 val context= LocalContext.current
 val prefs= remember { context.getSharedPreferences("totalcam-project",0) }
 var model by remember { mutableStateOf(prefs.getString("model","TS06") ?: "TS06") }
 var english by remember { mutableStateOf(false) }
 var tab by remember { mutableIntStateOf(0) }
 var stationName by remember { mutableStateOf(prefs.getString("station","S1") ?: "S1") }
 var e0 by remember { mutableStateOf(prefs.getString("e0","1000.000") ?: "1000.000") }
 var n0 by remember { mutableStateOf(prefs.getString("n0","1000.000") ?: "1000.000") }
 var z0 by remember { mutableStateOf(prefs.getString("z0","100.000") ?: "100.000") }
 var ih by remember { mutableStateOf(prefs.getString("ih","1.500") ?: "1.500") }
 var prism by remember { mutableStateOf("1.800") }
 var distance by remember { mutableStateOf("25.000") }
 var azimuth by remember { mutableStateOf("45.000") }
 var vertical by remember { mutableStateOf("0.000") }
 var pointName by remember { mutableStateOf("P001") }
 var pointCode by remember { mutableStateOf("TOPO") }
 var targetE by remember { mutableStateOf("1017.678") }
 var targetN by remember { mutableStateOf("1017.678") }
 var targetZ by remember { mutableStateOf("100.000") }
 var selectedMission by remember { mutableIntStateOf(1) }
 var orientCorrection by remember { mutableDoubleStateOf(prefs.getFloat("orientation",0f).toDouble()) }
 var challenge by remember { mutableStateOf("برای دریافت سناریوی تمرینی، دکمه چالش تصادفی را بزنید.") }
 var status by remember { mutableStateOf("") }
 val points= remember { mutableStateListOf<SurveyPoint>().apply {
   val saved=prefs.getString("points","") ?: ""
   saved.lines().filter{it.isNotBlank()}.forEach { line -> val a=line.split("|"); if(a.size==7) runCatching { add(SurveyPoint(a[0],a[1].toDouble(),a[2].toDouble(),a[3].toDouble(),a[4],a[5].toDouble(),a[6].toDouble())) } }
 } }
 fun persist(){
   prefs.edit().putString("model",model).putString("station",stationName).putString("e0",e0).putString("n0",n0).putString("z0",z0).putString("ih",ih)
    .putString("points",points.joinToString("\n"){"${it.name}|${it.e}|${it.n}|${it.z}|${it.code}|${it.distance}|${it.azimuth}"}).apply()
 }
 fun exportCsv(){
   val header="Name,Easting,Northing,Elevation,Code,HorizontalDistance,Azimuth\n"
   val body=points.joinToString("\n"){"${it.name},${it.e},${it.n},${it.z},${it.code},${it.distance},${it.azimuth}"}
   val values=ContentValues().apply {
     put(MediaStore.Downloads.DISPLAY_NAME,"TotalCam_${stationName}_report.csv")
     put(MediaStore.Downloads.MIME_TYPE,"text/csv")
     if(Build.VERSION.SDK_INT>=Build.VERSION_CODES.Q) put(MediaStore.Downloads.RELATIVE_PATH,Environment.DIRECTORY_DOWNLOADS+"/TotalCam")
   }
   runCatching {
     if(Build.VERSION.SDK_INT>=Build.VERSION_CODES.Q) {
       val uri=context.contentResolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI,values) ?: error("Cannot create report")
       context.contentResolver.openOutputStream(uri)?.bufferedWriter()?.use{it.write(header+body)} ?: error("Cannot write report")
     } else {
       val dir=context.getExternalFilesDir(Environment.DIRECTORY_DOCUMENTS) ?: error("Storage unavailable")
       File(dir,"TotalCam_${stationName}_report.csv").writeText(header+body)
     }
     Toast.makeText(context,if(english)"CSV report exported" else "گزارش CSV ذخیره شد",Toast.LENGTH_LONG).show()
   }.onFailure { Toast.makeText(context,it.message ?: "Export failed",Toast.LENGTH_LONG).show() }
 }
 MaterialTheme(colorScheme=darkColorScheme()){
  Scaffold(topBar={ TopAppBar(title={Column{Text("TOTALCAM",fontWeight=FontWeight.Bold);Text(if(english)"TS06 / TS09 Survey Simulator" else "شبیه‌ساز نقشه‌برداری TS06 / TS09",style=MaterialTheme.typography.labelSmall)}},actions={TextButton(onClick={english=!english}){Text(if(english)"FA" else "EN")}}) },
   bottomBar={ NavigationBar { listOf(if(english)"Instrument" else "دستگاه",if(english)"Survey" else "برداشت",if(english)"Stakeout" else "پیاده‌سازی",if(english)"Missions" else "مأموریت",if(english)"Traverse" else "پیمایش",if(english)"Reports" else "گزارش").forEachIndexed{i,label->NavigationBarItem(selected=tab==i,onClick={tab=i},icon={},label={Text(label)})} } }
  ){ padding ->
   Column(Modifier.fillMaxSize().padding(padding).padding(horizontal=14.dp)) {
    when(tab){
     0 -> InstrumentScreen(model,{model=it;persist()},stationName,{stationName=it;persist()},e0,{e0=it;persist()},n0,{n0=it;persist()},z0,{z0=it;persist()},ih,{ih=it;persist()},english,{orientCorrection=it;prefs.edit().putFloat("orientation",it.toFloat()).apply()})
     1 -> SurveyScreen(distance,{distance=it},azimuth,{azimuth=it},vertical,{vertical=it},pointName,{pointName=it},pointCode,{pointCode=it},prism,{prism=it},e0,n0,z0,ih,orientCorrection,points,{points.add(it);persist();status=if(english)"Point stored" else "نقطه ثبت شد"},status,english)
     2 -> StakeoutScreen(targetE,{targetE=it},targetN,{targetN=it},targetZ,{targetZ=it},e0,n0,z0,english)
     3 -> MissionsScreen(selectedMission,{selectedMission=it},challenge,{challenge=it},english)
     4 -> TraverseScreen(e0,n0,z0,english)
     else -> ReportsScreen(points,stationName,model,english,{exportCsv()}, { if(points.size>=2) SurveyMath.closure(points.map{Point3(it.name,it.e,it.n,it.z)}) else 0.0 })
    }
   }
  }
 }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable private fun InstrumentScreen(model:String,onModel:(String)->Unit,station:String,onStation:(String)->Unit,e:String,onE:(String)->Unit,n:String,onN:(String)->Unit,z:String,onZ:(String)->Unit,ih:String,onIh:(String)->Unit,en:Boolean,onOrientation:(Double)->Unit){
 Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(12.dp)){
  Text(if(en)"Instrument configuration" else "تنظیمات دستگاه و ایستگاه",style=MaterialTheme.typography.titleLarge)
  Row(horizontalArrangement=Arrangement.spacedBy(8.dp)){FilterChip(selected=model=="TS06",onClick={onModel("TS06")},label={Text("Leica TS06")});FilterChip(selected=model=="TS09",onClick={onModel("TS09")},label={Text("Leica TS09")})}
  Text(if(en)"Instrument profile: training simulation only" else "پروفایل آموزشی؛ بدون اتصال به سخت‌افزار واقعی",style=MaterialTheme.typography.bodySmall)
  OutlinedTextField(station,onStation,label={Text(if(en)"Station ID" else "شناسه ایستگاه")},modifier=Modifier.fillMaxWidth(),singleLine=true)
  Row(horizontalArrangement=Arrangement.spacedBy(8.dp)){NumberField(e,onE,if(en)"Easting (m)" else "مختصات E (متر)",Modifier.weight(1f));NumberField(n,onN,if(en)"Northing (m)" else "مختصات N (متر)",Modifier.weight(1f))}
  Row(horizontalArrangement=Arrangement.spacedBy(8.dp)){NumberField(z,onZ,if(en)"Elevation (m)" else "ارتفاع Z (متر)",Modifier.weight(1f));NumberField(ih,onIh,if(en)"Instrument height (m)" else "ارتفاع دستگاه (متر)",Modifier.weight(1f))}
  Text(if(en)"Field view" else "نمای محیط برداشت",style=MaterialTheme.typography.titleMedium)
  val context= LocalContext.current
  AndroidView(factory={FieldScene(context)},modifier=Modifier.fillMaxWidth().height(190.dp))
  var backE by remember { mutableStateOf("1100.000") }
  var backN by remember { mutableStateOf("1000.000") }
  var circle by remember { mutableStateOf("0.000") }
  var computed by remember { mutableStateOf<Double?>(null) }
  Text(if(en)"Backsight orientation" else "توجیه دستگاه با پشت‌دید",style=MaterialTheme.typography.titleMedium)
  Row(horizontalArrangement=Arrangement.spacedBy(8.dp)){NumberField(backE,{backE=it},if(en)"Backsight E" else "مختصات E پشت‌دید",Modifier.weight(1f));NumberField(backN,{backN=it},if(en)"Backsight N" else "مختصات N پشت‌دید",Modifier.weight(1f))}
  NumberField(circle,{circle=it},if(en)"Observed circle reading °" else "قرائت دایره افقی روی پشت‌دید (درجه)")
  Button(onClick={val se=e.toDoubleOrNull();val sn=n.toDoubleOrNull();val be=backE.toDoubleOrNull();val bn=backN.toDoubleOrNull();val cr=circle.toDoubleOrNull();if(se!=null&&sn!=null&&be!=null&&bn!=null&&cr!=null){computed=SurveyMath.orientationCorrection(Point3("ST",se,sn),Point3("BS",be,bn),cr);computed?.let(onOrientation)}},modifier=Modifier.fillMaxWidth()){Text(if(en)"Calculate and apply orientation" else "محاسبه و اعمال توجیه")}
  computed?.let{Text((if(en)"Orientation correction: " else "تصحیح توجیه: ")+ "%.4f°".format(Locale.US,it),color=MaterialTheme.colorScheme.primary)}
  Card { Column(Modifier.padding(14.dp)){Text(if(en)"Instrument keys / workflow" else "گردش‌کار کلیدهای دستگاه",fontWeight=FontWeight.Bold);Text("MENU → JOB → SETUP → STATION → ORIENT → MEASURE → DATA") ;Text(if(en)"TS06 and TS09 profiles share generic surveying math; real firmware menus vary by model and firmware." else "پروفایل‌ها از موتور محاسبات مشترک استفاده می‌کنند؛ منوهای واقعی ممکن است با مدل و نسخه Firmware تفاوت داشته باشند.")} }
 }
}

@Composable private fun SurveyScreen(distance:String,onDistance:(String)->Unit,az:String,onAz:(String)->Unit,vert:String,onVert:(String)->Unit,name:String,onName:(String)->Unit,code:String,onCode:(String)->Unit,prism:String,onPrism:(String)->Unit,e:String,n:String,z:String,ih:String,orientation:Double,points:List<SurveyPoint>,onSave:(SurveyPoint)->Unit,status:String,en:Boolean){
 var result by remember { mutableStateOf<SurveyPoint?>(null) }
 Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(10.dp)){
  Text(if(en)"Observation / measure" else "اندازه‌گیری و برداشت نقطه",style=MaterialTheme.typography.titleLarge)
  Row(horizontalArrangement=Arrangement.spacedBy(8.dp)){NumberField(distance,onDistance,if(en)"Slope distance (m)" else "فاصله شیب‌دار (متر)",Modifier.weight(1f));NumberField(az,onAz,if(en)"Azimuth °" else "آزیموت (درجه)",Modifier.weight(1f))}
  Row(horizontalArrangement=Arrangement.spacedBy(8.dp)){NumberField(vert,onVert,if(en)"Vertical angle °" else "زاویه قائم (درجه)",Modifier.weight(1f));NumberField(prism,onPrism,if(en)"Prism height (m)" else "ارتفاع منشور (متر)",Modifier.weight(1f))}
  Row(horizontalArrangement=Arrangement.spacedBy(8.dp)){OutlinedTextField(name,onName,label={Text(if(en)"Point ID" else "نام نقطه")},modifier=Modifier.weight(1f));OutlinedTextField(code,onCode,label={Text(if(en)"Code" else "کد عارضه")},modifier=Modifier.weight(1f))}
  Button(onClick={
   val d=distance.toDoubleOrNull();val a=az.toDoubleOrNull();val v=vert.toDoubleOrNull();val stE=e.toDoubleOrNull();val stN=n.toDoubleOrNull();val stZ=z.toDoubleOrNull();val inst=ih.toDoubleOrNull();val ph=prism.toDoubleOrNull()
   if(d==null||a==null||v==null||stE==null||stN==null||stZ==null||inst==null||ph==null||d<=0||name.isBlank()) result=null
   else {val p=SurveyMath.polarToPoint(Point3("ST",stE,stN,stZ+inst),PolarObservation(d,a+orientation,v),name);result=SurveyPoint(name,p.e,p.n,p.z-ph,code,d,a)}
  },modifier=Modifier.fillMaxWidth()){Text(if(en)"Calculate observation" else "محاسبه قرائت")}
  result?.let{p->Card { Column(Modifier.padding(12.dp)){Text("E = ${"%.4f".format(Locale.US,p.e)} m");Text("N = ${"%.4f".format(Locale.US,p.n)} m");Text("Z = ${"%.4f".format(Locale.US,p.z)} m");Button(onClick={onSave(p);result=null},modifier=Modifier.fillMaxWidth()){Text(if(en)"Save point" else "ذخیره نقطه")}}} }
  if(status.isNotBlank()) Text(status,color=MaterialTheme.colorScheme.primary)
  Text(if(en)"Stored points: ${points.size}" else "تعداد نقاط ذخیره‌شده: ${points.size}")
  points.takeLast(5).reversed().forEach{Text("${it.name}  E ${"%.3f".format(Locale.US,it.e)}  N ${"%.3f".format(Locale.US,it.n)}")}
 }
}

@Composable private fun StakeoutScreen(e:String,onE:(String)->Unit,n:String,onN:(String)->Unit,z:String,onZ:(String)->Unit,se:String,sn:String,sz:String,en:Boolean){
 val result= remember(e,n,z,se,sn,sz){ val te=e.toDoubleOrNull();val tn=n.toDoubleOrNull();val tz=z.toDoubleOrNull();val ce=se.toDoubleOrNull();val cn=sn.toDoubleOrNull();val cz=sz.toDoubleOrNull(); if(te!=null&&tn!=null&&tz!=null&&ce!=null&&cn!=null&&cz!=null) Triple(te-ce,tn-cn,tz-cz) else null }
 Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(12.dp)){
  Text(if(en)"Stakeout target" else "پیاده‌سازی نقطه طراحی",style=MaterialTheme.typography.titleLarge)
  NumberField(e,onE,if(en)"Target E" else "مختصات طراحی E")
  NumberField(n,onN,if(en)"Target N" else "مختصات طراحی N")
  NumberField(z,onZ,if(en)"Target Z" else "ارتفاع طراحی Z")
  result?.let{(de,dn,dz)->Card { Column(Modifier.padding(16.dp),verticalArrangement=Arrangement.spacedBy(6.dp)){Text(if(en)"Move from station to target" else "مقادیر حرکت از ایستگاه تا نقطه هدف",fontWeight=FontWeight.Bold);Text("ΔE = ${"%.3f".format(Locale.US,de)} m");Text("ΔN = ${"%.3f".format(Locale.US,dn)} m");Text("ΔZ = ${"%.3f".format(Locale.US,dz)} m");Text("HD = ${"%.3f".format(Locale.US,kotlin.math.hypot(de,dn))} m");Text("Azimuth = ${"%.4f".format(Locale.US,SurveyMath.azimuthDeg(Point3("S",0.0,0.0),Point3("T",de,dn)))}°");Text(if(en)"Positive ΔE: east; positive ΔN: north." else "ΔE مثبت: شرق؛ ΔN مثبت: شمال.")} } }
 }
}

@Composable private fun MissionsScreen(selected:Int,onSelected:(Int)->Unit,challenge:String,onChallenge:(String)->Unit,en:Boolean){
 val options=listOf("ارتفاع منشور ۲۰ سانتی‌متر اشتباه ثبت شده است؛ اثر آن بر Z را پیدا کن.","پشت‌دید با مختصات اشتباه انتخاب شده؛ یک کنترل مستقل پیشنهاد بده.","مانع دید بین دستگاه و منشور قرار گرفته؛ محل استقرار جایگزین انتخاب کن.","دو نقطه با شناسه تکراری ثبت شده‌اند؛ خطای داده را اصلاح کن.","خطای بست پیمایش از حد مجاز بیشتر است؛ کدام مشاهدات را بازبینی می‌کنی؟","تراز دستگاه از محدوده خارج شده است؛ قبل از ادامه چه کاری لازم است؟")
 Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(10.dp)){
  Text(if(en)"Progressive training missions" else "مأموریت‌های آموزشی با سختی تدریجی",style=MaterialTheme.typography.titleLarge)
  missions.forEach{m->ElevatedCard(onClick={onSelected(m.id)},modifier=Modifier.fillMaxWidth()){Column(Modifier.padding(12.dp)){Text("${m.id}. "+if(en)m.en else m.fa,fontWeight=FontWeight.Bold);Text(m.detail);Text(m.level,color=MaterialTheme.colorScheme.primary);if(selected==m.id)Text(if(en)"CURRENT MISSION" else "مأموریت انتخاب‌شده")}}}
  Button(onClick={onChallenge(options.random())},modifier=Modifier.fillMaxWidth()){Text(if(en)"Generate random challenge" else "ساخت چالش تصادفی")}
  Card { Text(challenge,Modifier.padding(14.dp)) }
 }
}

@Composable private fun TraverseScreen(e0:String,n0:String,z0:String,en:Boolean){
 var legName by remember { mutableStateOf("L1") }
 var legDistance by remember { mutableStateOf("100.000") }
 var legAzimuth by remember { mutableStateOf("90.000") }
 val legs= remember { mutableStateListOf<TraverseLeg>() }
 var result by remember { mutableStateOf<TraverseResult?>(null) }
 Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(10.dp)){
  Text(if(en)"Closed traverse adjustment" else "محاسبه و تعدیل پیمایش بسته",style=MaterialTheme.typography.titleLarge)
  Text(if(en)"Start point: E $e0 / N $n0" else "نقطه شروع: E $e0 / N $n0")
  OutlinedTextField(legName,{legName=it},label={Text(if(en)"Next point name" else "نام رأس بعدی")},modifier=Modifier.fillMaxWidth())
  Row(horizontalArrangement=Arrangement.spacedBy(8.dp)){NumberField(legDistance,{legDistance=it},if(en)"Distance (m)" else "طول ضلع (متر)",Modifier.weight(1f));NumberField(legAzimuth,{legAzimuth=it},if(en)"Azimuth °" else "آزیموت (درجه)",Modifier.weight(1f))}
  Button(onClick={val d=legDistance.toDoubleOrNull();val a=legAzimuth.toDoubleOrNull();if(d!=null&&a!=null&&d>0&&legName.isNotBlank()){legs.add(TraverseLeg(legName,d,a));legName="L${legs.size+1}";result=null}},modifier=Modifier.fillMaxWidth()){Text(if(en)"Add traverse leg" else "افزودن ضلع پیمایش")}
  Text(if(en)"Legs: ${legs.size}" else "تعداد اضلاع: ${legs.size}")
  legs.forEachIndexed{i,l->Text("${i+1}. ${l.name} | ${l.distance} m | Az ${l.azimuthDeg}°")}
  Button(onClick={val se=e0.toDoubleOrNull();val sn=n0.toDoubleOrNull();val sz=z0.toDoubleOrNull();if(se!=null&&sn!=null&&sz!=null&&legs.isNotEmpty())result=runCatching{SurveyMath.bowditch(Point3("START",se,sn,sz),legs.toList())}.getOrNull()},enabled=legs.size>=2,modifier=Modifier.fillMaxWidth()){Text(if(en)"Adjust closed traverse (Bowditch)" else "تعدیل پیمایش بسته (Bowditch)")}
  result?.let{r->Card{Column(Modifier.padding(12.dp),verticalArrangement=Arrangement.spacedBy(4.dp)){Text("Linear misclosure: ${"%.4f".format(Locale.US,r.linearMisclosure)} m");Text("Perimeter: ${"%.3f".format(Locale.US,r.perimeter)} m");Text("Relative precision: ${r.relativePrecision}");r.points.forEach{p->Text("${p.name}: E ${"%.4f".format(Locale.US,p.e)}  N ${"%.4f".format(Locale.US,p.n)}")}}}}
  OutlinedButton(onClick={legs.clear();result=null},enabled=legs.isNotEmpty(),modifier=Modifier.fillMaxWidth()){Text(if(en)"Clear traverse" else "پاک‌کردن پیمایش")}
 }
}

@Composable private fun ReportsScreen(points:List<SurveyPoint>,station:String,model:String,en:Boolean,onExport:()->Unit,closure:()->Double){
 Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(12.dp)){
  Text(if(en)"Project report" else "گزارش پروژه",style=MaterialTheme.typography.titleLarge)
  Card { Column(Modifier.padding(14.dp),verticalArrangement=Arrangement.spacedBy(6.dp)){Text("Instrument: Leica $model");Text("Station: $station");Text("Points: ${points.size}");Text("First-to-last point separation: ${"%.4f".format(Locale.US,closure())} m");Text(if(points.isEmpty())if(en)"No points recorded yet." else "هنوز نقطه‌ای ثبت نشده است." else if(en)"Point list is available below." else "فهرست نقاط در ادامه آمده است.")} }
  Button(onClick=onExport,enabled=points.isNotEmpty(),modifier=Modifier.fillMaxWidth()){Text(if(en)"Export CSV to Downloads" else "خروجی CSV در پوشه دانلود")}
  points.forEach{p->Text("${p.name} | ${p.code} | E ${"%.3f".format(Locale.US,p.e)} | N ${"%.3f".format(Locale.US,p.n)} | Z ${"%.3f".format(Locale.US,p.z)}")}
 }
}

@Composable private fun NumberField(value:String,onValue:(String)->Unit,label:String,modifier:Modifier=Modifier){
 OutlinedTextField(value=value,onValueChange=onValue,label={Text(label)},modifier=modifier,singleLine=true)
}
