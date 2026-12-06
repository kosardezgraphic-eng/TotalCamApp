package com.totalstation.sim.ui

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.totalstation.engine.*
import com.totalstation.sim.domain.*
import kotlin.math.*

@Composable fun ToolsScreen(s: UiState,vm: SimulatorViewModel) {
    SectionTitle(text(s,"Survey tools","ابزارهای نقشه‌برداری"),text(s,"Local plane coordinates · meters / degrees","مختصات صفحه محلی · متر / درجه"))
    var a by remember { mutableIntStateOf(0) }; var b by remember { mutableIntStateOf(1) }
    Text(text(s,"Point A","نقطه اول"))
    Row(Modifier.horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(6.dp)) { s.points.forEachIndexed { i,p -> FilterChip(selected=i==a,onClick={ a=i },label={ Text(p.name) }) } }
    Text(text(s,"Point B / stakeout destination","نقطه دوم / مقصد پیاده‌سازی"))
    Row(Modifier.horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(6.dp)) { s.points.forEachIndexed { i,p -> FilterChip(selected=i==b,onClick={ b=i },label={ Text(p.name) }) } }
    fun pair(): Pair<Point,Point> { require(s.points.size>=2) { "At least two recorded points / حداقل دو نقطه ثبت کنید" }; return s.points[a.coerceIn(s.points.indices)].coordinate to s.points[b.coerceIn(s.points.indices)].coordinate }
    Row(Modifier.horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(8.dp)) {
        Button(onClick={ vm.tool { val (p,q)=pair(); val inv=Survey.inverse(p,q); "HD ${number(inv.first)} m\nAz ${number(degrees(inv.second),6)}°\nΔH ${number(q.h-p.h)} m\nSD ${number(hypot(inv.first,q.h-p.h))} m" } }) { Text(text(s,"Inverse / Missing line","معکوس / خط گمشده")) }
        OutlinedButton(onClick={ vm.tool { "Area = ${number(Survey.area(it.points.map { p -> p.coordinate }))} m²\n"+text(s,"Boundary follows point-list order.","مرز به ترتیب فهرست نقاط محاسبه شد.") } }) { Text(text(s,"Area","مساحت")) }
    }
    Button(onClick={ vm.tool { val (p,q)=pair(); val setup=requireNotNull(it.setup) { "Station required / استقرار لازم است" }; val r=Survey.stakeout(setup,q,it.hz,p); "Turn ${number(degrees(r.turn),5)}°\nForward ${number(r.forward)} m\nRight ${number(r.right)} m\nFill (+) / Cut (−) ${number(r.cutFill)} m" } }) { Text(text(s,"Point stakeout: A → B","پیاده‌سازی نقطه: اول به دوم")) }
    Text(text(s,"Stakeout assumes point A is the current prism position. Signs are relative to the telescope direction.","در پیاده‌سازی، نقطه اول محل فعلی منشور است. علامت‌ها نسبت به جهت تلسکوپ هستند."),style=MaterialTheme.typography.bodySmall)
    var along by remember { mutableStateOf("10") }; var offset by remember { mutableStateOf("0") }
    Field(text(s,"Line chainage (m)","فاصله طولی روی خط (متر)"),along,{ along=it },true)
    Field(text(s,"Right offset (m)","آفست راست (متر)"),offset,{ offset=it },true)
    OutlinedButton(onClick={ vm.tool { val (p,q)=pair(); val az=Survey.inverse(p,q).second; val d=parse(along); val o=parse(offset); "Line target\nE ${number(p.e+d*sin(az)+o*cos(az))}\nN ${number(p.n+d*cos(az)-o*sin(az))}\nH ${number(p.h)}" } }) { Text(text(s,"Line stakeout target","محاسبه هدف پیاده‌سازی خط")) }
    var radius by remember { mutableStateOf("20") }; var startAz by remember { mutableStateOf("0") }; var sweep by remember { mutableStateOf("45") }
    Text(text(s,"Arc: A = center; azimuth clockwise from north","قوس: نقطه اول مرکز؛ آزیموت ساعت‌گرد از شمال"),style=MaterialTheme.typography.labelMedium)
    Field(text(s,"Radius (m)","شعاع (متر)"),radius,{ radius=it },true)
    Field(text(s,"Start azimuth (°)","آزیموت شروع (درجه)"),startAz,{ startAz=it },true)
    Field(text(s,"Sweep (°)","زاویه پیمایش (درجه)"),sweep,{ sweep=it },true)
    OutlinedButton(onClick={ vm.tool { val (p,_)=pair(); val r=parse(radius); require(r>0); val az=radians(parse(startAz)+parse(sweep)); "Arc target\nE ${number(p.e+r*sin(az))}\nN ${number(p.n+r*cos(az))}\nArc length ${number(abs(r*radians(parse(sweep))))} m" } }) { Text(text(s,"Arc stakeout target","محاسبه هدف پیاده‌سازی قوس")) }
    OutlinedButton(onClick={ vm.tool { val (p,q)=pair(); val hit=Survey.intersection(p,radians(parse(startAz)),q,radians(parse(sweep))); "Intersection\nE ${number(hit.e)}\nN ${number(hit.n)}" } }) { Text(text(s,"Intersection: A/start az; B/sweep as az","تقاطع: اول/آزیموت شروع؛ دوم/زاویه پیمایش به‌عنوان آزیموت")) }
    HorizontalDivider()
    Text(text(s,"Traverse / Bowditch","ترابری / بودیچ"),style=MaterialTheme.typography.titleMedium)
    var legs by remember { mutableStateOf("100,0;100,90;100,180;100.02,270") }
    Field(text(s,"Legs: length,azimuth; ...","اضلاع: طول,آزیموت; ..."),legs,{ legs=it })
    Button(onClick={ vm.tool { val (p,q)=pair(); val values=legs.split(';').filter { x -> x.isNotBlank() }.map { x -> val v=x.split(','); require(v.size==2); Leg(parse(v[0]),radians(parse(v[1]))) }; val r=Survey.bowditch(p,q,values); "Closure E ${number(r.closureE)} N ${number(r.closureN)}\nf ${number(r.closure)} m; perimeter ${number(r.perimeter)} m\n"+r.points.mapIndexed { i,t -> "$i: ${number(t.e)}, ${number(t.n)}" }.joinToString("\n") } }) { Text(text(s,"Adjust A → B","سرشکنی از اول به دوم")) }
    HorizontalDivider()
    Text(text(s,"Observation sets / free station","مجموعه مشاهدات / ایستگاه آزاد"),style=MaterialTheme.typography.titleMedium)
    OutlinedButton(onClick=vm::beginFreeStation,enabled=s.jobId!=null) { Text(text(s,"Start provisional free station","شروع استقرار موقت ایستگاه آزاد")) }
    Text(text(s,"Collected controls: ${s.controls.size} · set readings: ${s.setReadings.size}","کنترل‌های جمع‌شده: ${s.controls.size} · قرائت‌های مجموعه: ${s.setReadings.size}"))
    OutlinedButton(onClick=vm::addControl,enabled=s.measurement!=null) { Text(text(s,"Add current observation as known control","افزودن مشاهده فعلی به‌عنوان کنترل معلوم")) }
    Text(text(s,"Control coordinates come from the selected scenario. Measure three non-collinear controls before solving. This solver uses distances for position and directions for orientation.","مختصات کنترل از سناریو گرفته می‌شود. سه کنترل غیرهم‌خط را اندازه بگیرید. این حل‌گر مکان را از فاصله‌ها و جهت‌یابی را از قرائت‌های افقی تعیین می‌کند."),style=MaterialTheme.typography.bodySmall)
    Row(horizontalArrangement=Arrangement.spacedBy(8.dp)) {
        Button(onClick=vm::solveResection) { Text(text(s,"Solve / save resection","حل و ذخیره ایستگاه آزاد")) }
        TextButton(onClick=vm::clearControls) { Text(text(s,"Clear controls","پاک کردن کنترل‌ها")) }
    }
    OutlinedButton(onClick=vm::addSet,enabled=s.measurement!=null) { Text(text(s,"Add to Face I/II set","افزودن به مجموعه دو وضعیتی")) }
    Row(horizontalArrangement=Arrangement.spacedBy(8.dp)) {
        Button(onClick=vm::averageSet) { Text(text(s,"Mean set","میانگین مجموعه")) }
        TextButton(onClick=vm::clearSet) { Text(text(s,"Clear set","پاک کردن مجموعه")) }
    }
    OutlinedButton(onClick={ vm.tool {
        val m=requireNotNull(it.lastObservation) { "Measure the object base first / ابتدا پای شیء را اندازه بگیرید" }
        val v=if(it.face==Face.I) it.v else TAU-it.v
        val hz=if(it.face==Face.I) it.hz else wrap(it.hz-PI)
        require(abs(signed(hz-m.reading.faceOne().hz))<radians(0.05)) { "Keep the base horizontal direction / امتداد افقی پای شیء را حفظ کنید" }
        require(abs(sin(v))>1e-5)
        val h=m.setup.point.h+m.setup.hi+m.reduced.hd/tan(v)
        "Remote object elevation H ${number(h)} m\n"+text(s,"Uses last measured base distance and current telescope V.","با فاصله افقی آخرین اندازه‌گیری و زاویه قائم فعلی.")
    } }) { Text(text(s,"Remote object height","ارتفاع شیء دوردست")) }
    if(s.toolResult.isNotEmpty()) SelectionResult(s.toolResult)
    HorizontalDivider()
    TutorialCard(s)
    Text(text(s,"Recorded exercise history","تاریخچه ارزیابی تمرین"),style=MaterialTheme.typography.titleMedium)
    s.attempts.take(20).forEach { attempt -> OutlinedCard(Modifier.fillMaxWidth()) { Column(Modifier.padding(12.dp)) { Text("${attempt.score}/100 · ${attempt.scenario}"); Text("3D error ${number(attempt.errorMeters)} m · ${attempt.seconds} s"); Text(if(s.preferences.persian) attempt.feedbackFa else attempt.feedbackEn); Text(formatDate(attempt.created,s.preferences.persian),style=MaterialTheme.typography.labelSmall) } } }
}
@Composable private fun SelectionResult(result: String) { androidx.compose.foundation.text.selection.SelectionContainer { ElevatedCard(Modifier.fillMaxWidth()) { Text(result,modifier=Modifier.padding(16.dp)) } } }
