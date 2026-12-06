package com.totalstation.sim.ui

import android.media.AudioManager
import android.media.ToneGenerator
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.totalstation.engine.*
import com.totalstation.sim.domain.*
import kotlin.math.PI

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SimulatorApp(vm: SimulatorViewModel) {
    val s by vm.state.collectAsStateWithLifecycle()
    val colors=if(s.preferences.dark) darkColorScheme(primary=Teal,secondary=Color(0xFFE8BE74),background=Color(0xFF0A131B),surface=Color(0xFF13212C)) else lightColorScheme(primary=Color(0xFF006C59),secondary=Color(0xFF785900))
    val haptic=LocalHapticFeedback.current
    val snackbar=remember { SnackbarHostState() }
    var jobsDialog by remember { mutableStateOf(false) }
    var sceneDialog by remember { mutableStateOf(false) }
    var recordDialog by remember { mutableStateOf(false) }
    val tone=remember { runCatching { ToneGenerator(AudioManager.STREAM_NOTIFICATION,55) }.getOrNull() }
    DisposableEffect(Unit) { onDispose { tone?.release() } }
    LaunchedEffect(s.message) { s.message?.let { snackbar.showSnackbar(it); vm.clearMessage() } }
    LaunchedEffect(s.successCount) { if(s.successCount>0) { if(s.preferences.sound) tone?.startTone(ToneGenerator.TONE_PROP_BEEP,100); if(s.preferences.haptic) haptic.performHapticFeedback(HapticFeedbackType.LongPress) } }
    MaterialTheme(colorScheme=colors) {
        CompositionLocalProvider(LocalLayoutDirection provides if(s.preferences.persian) LayoutDirection.Rtl else LayoutDirection.Ltr) {
            if(!s.modelChosen) {
                Surface(Modifier.fillMaxSize()) {
                    Column(Modifier.safeDrawingPadding().padding(24.dp).verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.Center,horizontalAlignment=Alignment.CenterHorizontally) {
                        Text("FIELD / STATION",style=MaterialTheme.typography.headlineLarge,color=MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.height(12.dp)); Text(text(s,"Offline surveying simulator","شبیه‌ساز آفلاین توتال استیشن"))
                        Spacer(Modifier.height(32.dp))
                        Model.entries.forEach { model ->
                            ElevatedCard(onClick={ vm.chooseModel(model) },modifier=Modifier.fillMaxWidth().padding(vertical=8.dp)) {
                                Column(Modifier.padding(24.dp)) { Text(model.name,style=MaterialTheme.typography.headlineMedium); Text(if(model==Model.TS06) text(s,"Classic · Essential survey workflows","کلاسیک · عملیات پایه نقشه‌برداری") else text(s,"Advanced · Faster EDM · Graphic field","پیشرفته · اندازه‌گیری سریع‌تر · نقشه گرافیکی")); Text(text(s,"Educational profile — not manufacturer specifications","پروفایل آموزشی — نه مشخصات رسمی سازنده"),style=MaterialTheme.typography.labelSmall) }
                            }
                        }
                        TextButton(onClick={ vm.savePreferences(s.preferences.copy(persian=!s.preferences.persian)) }) { Text("فارسی / English") }
                    }
                }
            } else Scaffold(
                snackbarHost={ SnackbarHost(snackbar) },
                topBar={ TopAppBar(title={ Column { Text("FIELD STATION / ${s.preferences.model}",style=MaterialTheme.typography.titleMedium); Text(s.jobs.find { it.id==s.jobId }?.name ?: text(s,"No job open","پروژه‌ای باز نیست"),style=MaterialTheme.typography.labelSmall) } },actions={ TextButton(onClick={ jobsDialog=true }) { Text(text(s,"Jobs","پروژه‌ها")) } }) },
                bottomBar={ Surface(tonalElevation=4.dp) {
                    Column(Modifier.navigationBarsPadding()) {
                        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.SpaceEvenly) {
                            Page.entries.forEach { page -> TextButton(onClick={ vm.page(page) }) { Text(pageLabel(s,page),color=if(page==s.page) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant) } }
                        }
                        Row(Modifier.fillMaxWidth().padding(horizontal=8.dp),horizontalArrangement=Arrangement.SpaceEvenly) {
                            listOf("F1" to text(s,"Measure","اندازه‌گیری"),"F2" to text(s,"Record","ثبت"),"F3" to "I / II","F4" to text(s,"Setup","استقرار")).forEachIndexed { i,item ->
                                OutlinedButton(onClick={ when(i) { 0 -> vm.measure(); 1 -> recordDialog=true; 2 -> vm.face(); else -> vm.page(Page.SETUP) } },enabled=!s.busy,contentPadding=PaddingValues(horizontal=10.dp,vertical=4.dp)) { Column(horizontalAlignment=Alignment.CenterHorizontally) { Text(item.first,style=MaterialTheme.typography.labelMedium); Text(item.second,style=MaterialTheme.typography.labelSmall) } }
                            }
                        }
                    }
                } }
            ) { padding ->
                Column(Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(16.dp),verticalArrangement=Arrangement.spacedBy(14.dp)) {
                    if(s.busy) LinearProgressIndicator(Modifier.fillMaxWidth())
                    when(s.page) {
                        Page.FIELD -> {
                            SectionTitle(text(s,"Virtual field","محیط مجازی"),text(s,"Independent coordinates · no hardware","مختصات مستقل · بدون سخت‌افزار"))
                            Row(Modifier.horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(8.dp)) { Scenarios.all.forEach { scene -> FilterChip(selected=s.scenario.id==scene.id,onClick={ vm.scenario(scene.id) },label={ Text(if(s.preferences.persian) scene.nameFa else scene.nameEn) }) } }
                            if(s.preferences.model==Model.TS09) {
                                Row(horizontalArrangement=Arrangement.spacedBy(8.dp)) {
                                    FilledTonalButton(onClick=vm::rapidSurvey,enabled=!s.busy && s.setup!=null) { Text(text(s,"▦ Quick survey","▦ برداشت سریع")) }
                                    FilledTonalButton(onClick={ vm.page(Page.TOOLS) }) { Text(text(s,"◇ Applications","◇ برنامه‌ها")) }
                                }
                                Text(text(s,"Quick survey auto-aims at visible scenario prisms; not a surface scanner.","برداشت سریع به منشورهای قابل دید سناریو نشانه می‌رود؛ اسکن سطح نیست."),style=MaterialTheme.typography.labelSmall)
                            } else {
                                OutlinedCard(Modifier.fillMaxWidth()) { Column(Modifier.padding(12.dp)) { Text("TS06 / "+text(s,"CLASSIC MENU","منوی کلاسیک")); TextButton(onClick={ vm.page(Page.SETUP) }) { Text(text(s,"1. Station setup","۱. استقرار")) }; TextButton(onClick={ vm.page(Page.TELESCOPE) }) { Text(text(s,"2. Measure & record","۲. اندازه‌گیری و ثبت")) } } }
                            }
                            FieldMap(s,Modifier.fillMaxWidth().height(310.dp))
                            Text(text(s,"White: station · Green: target · Blue: recorded · Gray: obstacle","سفید: ایستگاه · سبز: هدف · آبی: ثبت‌شده · خاکستری: مانع"),style=MaterialTheme.typography.labelSmall)
                            TargetSelector(s,vm)
                            OutlinedButton(onClick={ sceneDialog=true }) { Text(text(s,"Edit virtual station / selected target","ویرایش ایستگاه واقعی و هدف انتخابی")) }
                            TutorialCard(s)
                            Button(onClick={ vm.page(if(s.setup==null) Page.SETUP else Page.TELESCOPE) },modifier=Modifier.fillMaxWidth()) { Text(text(s,if(s.setup==null) "Set up instrument" else "Open telescope",if(s.setup==null) "استقرار دستگاه" else "ورود به تلسکوپ")) }
                        }
                        Page.TELESCOPE -> {
                            Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween) { Text(text(s,"TELESCOPE","تلسکوپ"),style=MaterialTheme.typography.titleLarge); Text("FACE ${s.face}",color=MaterialTheme.colorScheme.primary) }
                            TargetSelector(s,vm)
                            var hrText by remember(s.preferences.prismHeight) { mutableStateOf(number(s.preferences.prismHeight)) }
                            var hrError by remember { mutableStateOf<String?>(null) }
                            Field(text(s,"Entered prism height HR (m)","ارتفاع واردشده منشور HR (متر)"),hrText,{ hrText=it },true)
                            TextButton(onClick={ try { vm.prismHeight(parse(hrText)); hrError=null } catch(e: Exception) { hrError=e.message } }) { Text(text(s,"Apply HR","اعمال ارتفاع منشور")) }
                            hrError?.let { Text(it,color=MaterialTheme.colorScheme.error) }
                            BoxWithConstraints {
                                if(maxWidth>700.dp) Row(horizontalArrangement=Arrangement.spacedBy(12.dp)) { Telescope(s,vm,Modifier.weight(2f).height(350.dp)); FieldMap(s,Modifier.weight(1f).height(350.dp)) }
                                else Telescope(s,vm,Modifier.fillMaxWidth().height(300.dp))
                            }
                            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                                Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween) { Metric("Hz",number(degrees(s.hz),5)+"°"); Metric("V",number(degrees(s.v),5)+"°"); Metric("EDM",s.settings.edm.name) }
                            }
                            Text(text(s,"Zoom / Focus","بزرگ‌نمایی / فوکوس"),style=MaterialTheme.typography.labelMedium)
                            Slider(value=s.zoom.toFloat(),onValueChange={ vm.optics(it.toDouble(),s.focus) },valueRange=1f..12f)
                            Slider(value=s.focus.toFloat(),onValueChange={ vm.optics(s.zoom,it.toDouble()) },valueRange=0f..1f)
                            Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceEvenly) {
                                OutlinedButton(onClick={ vm.move(-arcSeconds(10.0),0.0) }) { Text("◀") }
                                OutlinedButton(onClick={ vm.move(0.0,-arcSeconds(10.0)) }) { Text("▲") }
                                OutlinedButton(onClick={ vm.move(0.0,arcSeconds(10.0)) }) { Text("▼") }
                                OutlinedButton(onClick={ vm.move(arcSeconds(10.0),0.0) }) { Text("▶") }
                            }
                            Row(horizontalArrangement=Arrangement.spacedBy(8.dp)) {
                                OutlinedButton(onClick=vm::aim,enabled=!s.busy) { Text(text(s,"Training: auto aim","کمک آموزشی: نشانه‌روی")) }
                                OutlinedButton(onClick={ vm.move(radians(5.0),0.0) }) { Text("+5°") }
                            }
                            Bubble(s)
                            s.measurement?.let { m -> MeasurementCard(s,m) }
                            Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(12.dp)) {
                                Button(onClick=vm::measure,enabled=!s.busy,modifier=Modifier.weight(1f)) { Text(text(s,"ENTER · Measure","ENTER · اندازه‌گیری")) }
                                OutlinedButton(onClick={ vm.page(Page.FIELD) }) { Text("ESC") }
                            }
                        }
                        Page.SETUP -> SetupScreen(s,vm)
                        Page.POINTS -> PointsScreen(s,vm)
                        Page.TOOLS -> ToolsScreen(s,vm)
                        Page.SETTINGS -> SettingsScreen(s,vm)
                    }
                    Spacer(Modifier.height(8.dp))
                }
            }
            if(jobsDialog) JobsDialog(s,vm) { jobsDialog=false }
            if(sceneDialog) SceneDialog(s,vm) { sceneDialog=false }
            if(recordDialog) RecordDialog(s,vm) { recordDialog=false }
        }
    }
}
@Composable internal fun SectionTitle(title: String,subtitle: String) { Column { Text(title,style=MaterialTheme.typography.headlineSmall); Text(subtitle,style=MaterialTheme.typography.bodySmall,color=MaterialTheme.colorScheme.onSurfaceVariant) } }
@Composable internal fun Metric(label: String,value: String) { Column { Text(label,style=MaterialTheme.typography.labelSmall); Text(value,style=MaterialTheme.typography.titleSmall,fontFamily=FontFamily.Monospace) } }
internal fun pageLabel(s: UiState,p: Page)=when(p) { Page.FIELD -> text(s,"Field","محیط"); Page.TELESCOPE -> text(s,"Scope","تلسکوپ"); Page.SETUP -> text(s,"Setup","استقرار"); Page.POINTS -> text(s,"Points","نقاط"); Page.TOOLS -> text(s,"Tools","ابزارها"); Page.SETTINGS -> text(s,"Settings","تنظیمات") }
@Composable internal fun TargetSelector(s: UiState,vm: SimulatorViewModel) { Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(6.dp)) { s.scenario.targets.forEachIndexed { i,t -> FilterChip(selected=i==s.targetIndex,onClick={ vm.target(i) },label={ Text("${t.name} · HR ${number(t.hr,2)}") }) } } }
@Composable internal fun MeasurementCard(s: UiState,m: Measurement) {
    ElevatedCard(Modifier.fillMaxWidth()) { Column(Modifier.padding(16.dp),verticalArrangement=Arrangement.spacedBy(8.dp)) {
        Text(text(s,"Observation ready to record","مشاهده آماده ثبت است"),color=MaterialTheme.colorScheme.primary)
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
            Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween) { Metric("SD",number(m.reading.sd)+" m"); Metric("HD",number(m.reduced.hd)+" m"); Metric("VD",number(m.reduced.vd)+" m") }
            Text("E ${number(m.reduced.point.e)}\nN ${number(m.reduced.point.n)}\nH ${number(m.reduced.point.h)}",fontFamily=FontFamily.Monospace)
        }
    } }
}
@Composable internal fun TutorialCard(s: UiState) {
    val steps=if(s.preferences.persian) listOf("۱. پروژه بسازید و استقرار و پشت‌دید را وارد کنید.","۲. تلسکوپ را باز کنید و منشور را نشانه بروید.","۳. اندازه‌گیری کنید و مختصات را بررسی کنید.","۴. نام و کد نقطه را وارد و ثبت کنید.") else listOf("1. Create a job; configure station and backsight.","2. Open telescope and aim at the prism.","3. Measure and inspect the coordinates.","4. Enter a point name and code; record.")
    OutlinedCard { Column(Modifier.padding(16.dp),verticalArrangement=Arrangement.spacedBy(6.dp)) { Text(text(s,"Guided practice","تمرین راهنما"),style=MaterialTheme.typography.titleMedium); steps.forEachIndexed { i,line -> Text((if(i<s.tutorialStep) "✓ " else "")+line,color=if(i==s.tutorialStep) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant) } } }
}
