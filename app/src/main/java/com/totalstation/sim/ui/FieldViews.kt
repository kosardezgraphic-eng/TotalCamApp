package com.totalstation.sim.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.Alignment
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import com.totalstation.engine.*
import kotlin.math.*

internal val Teal=Color(0xFF3DE1C0)
internal fun text(s: UiState,en: String,fa: String)=if(s.preferences.persian) fa else en
internal fun number(d: Double,decimals: Int=3)=String.format(java.util.Locale.US,"%.${decimals}f",d)

@Composable
fun FieldMap(s: UiState,modifier: Modifier=Modifier) {
    Column(modifier.background(Color(0xFF101F29),RoundedCornerShape(16.dp)).padding(12.dp)) {
        Text(text(s,"VIRTUAL FIELD · PLAN","محیط مجازی · نمای افقی"),color=Teal,style=MaterialTheme.typography.labelMedium)
        Canvas(Modifier.fillMaxSize().padding(16.dp)) {
            val all=s.scenario.targets.map { it.point }+s.truth.point+s.points.map { it.coordinate }
            val minE=all.minOf { it.e }-20; val maxE=all.maxOf { it.e }+20
            val minN=all.minOf { it.n }-20; val maxN=all.maxOf { it.n }+20
            val scale=min(size.width/(maxE-minE),size.height/(maxN-minN)).toFloat()
            fun p(e: Double,n: Double)=Offset(size.width/2+((e-(minE+maxE)/2)*scale).toFloat(),size.height/2-((n-(minN+maxN)/2)*scale).toFloat())
            repeat(11) { i -> val x=size.width*i/10; val y=size.height*i/10; drawLine(Color(0xFF213640),Offset(x,0f),Offset(x,size.height)); drawLine(Color(0xFF213640),Offset(0f,y),Offset(size.width,y)) }
            s.scenario.obstacles.forEach { o -> val a=p(o.min.e,o.max.n); val b=p(o.max.e,o.min.n); drawRect(Color(0xFF64747C),a,Size(b.x-a.x,b.y-a.y)) }
            val st=p(s.truth.point.e,s.truth.point.n)
            val az=s.hz+s.truth.orientation+(if(s.face==Face.II) PI else 0.0)
            drawLine(Teal.copy(alpha=0.6f),st,st+Offset((sin(az)*150).toFloat(),(-cos(az)*150).toFloat()),2f)
            s.scenario.targets.forEachIndexed { i,t -> val q=p(t.point.e,t.point.n); drawCircle(if(i==s.targetIndex) Teal else Color(0xFFEFC66D),if(i==s.targetIndex) 9f else 6f,q); if(i==s.targetIndex) drawLine(Teal.copy(alpha=0.3f),st,q) }
            s.points.forEach { val q=p(it.coordinate.e,it.coordinate.n); drawCircle(Color(0xFF78A7FF),5f,q) }
            val triangle=Path().apply { moveTo(st.x,st.y-11); lineTo(st.x-10,st.y+8); lineTo(st.x+10,st.y+8); close() }
            drawPath(triangle,Color.White)
        }
    }
}

@Composable
fun Telescope(s: UiState,vm: SimulatorViewModel,modifier: Modifier=Modifier) {
    val hz=s.hz; val zenith=s.v; val zoom=s.zoom; val focus=s.focus
    Box(modifier.background(Color(0xFF172B35),RoundedCornerShape(16.dp))) {
        Canvas(Modifier.fillMaxSize().pointerInput(zoom,s.face) {
            detectDragGestures { change,delta -> change.consume(); vm.move(-delta.x*0.0015/zoom,delta.y*0.0015/zoom) }
        }) {
            drawRect(Color(0xFF203944))
            val pitch=if(s.face==Face.I) s.v-PI/2 else TAU-s.v-PI/2
            val horizon=(size.height/2+pitch*size.height*zoom).toFloat()
            drawRect(Color(0xFF3F5549),Offset(0f,horizon.coerceIn(0f,size.height)),Size(size.width,size.height-horizon.coerceIn(0f,size.height)))
            if(horizon in 0f..size.height) drawLine(Color(0xFF93B5AB),Offset(0f,horizon),Offset(size.width,horizon),2f)
            val fov=radians(20.0)/zoom
            s.scenario.targets.forEachIndexed { i,t ->
                val ideal=runCatching { Survey.ideal(s.truth,t.point,t.hr,s.face) }.getOrNull() ?: return@forEachIndexed
                val dx=signed(ideal.hz-hz); val dy=signed(ideal.v-zenith)
                val x=size.width/2+(dx/fov*size.width).toFloat()
                val y=size.height/2+(dy/fov*size.width).toFloat()
                if(x in -50f..size.width+50 && y in -100f..size.height+100) {
                    val radius=(size.width*0.06*zoom/ideal.sd).toFloat().coerceIn(3f,22f)
                    val from=s.truth.point.copy(h=s.truth.point.h+s.truth.hi); val to=t.point.copy(h=t.point.h+t.hr)
                    val blocked=s.scenario.obstacles.any { it.blocks(from,to) }
                    val color=if(blocked) Color(0xFF62716E) else if(i==s.targetIndex) Teal else Color(0xFFFFD176)
                    val alpha=(0.2+0.8*focus).toFloat()
                    drawLine(Color.LightGray.copy(alpha=alpha),Offset(x,y),Offset(x,y+radius*8),2f)
                    val diamond=Path().apply { moveTo(x,y-radius); lineTo(x+radius,y); lineTo(x,y+radius); lineTo(x-radius,y); close() }
                    drawPath(diamond,color.copy(alpha=alpha)); drawCircle(Color.White.copy(alpha=alpha),2f,Offset(x,y))
                    if(focus<0.7) drawCircle(color.copy(alpha=(0.25*(1-focus)).toFloat()),radius*(2-focus).toFloat(),Offset(x,y))
                }
            }
            val cx=size.width/2; val cy=size.height/2
            drawCircle(Color.White.copy(alpha=0.6f),28f,Offset(cx,cy),style=androidx.compose.ui.graphics.drawscope.Stroke(1f))
            drawLine(Color.White.copy(alpha=0.85f),Offset(cx,0f),Offset(cx,size.height),1f)
            drawLine(Color.White.copy(alpha=0.85f),Offset(0f,cy),Offset(size.width,cy),1f)
            drawCircle(Teal,3f,Offset(cx,cy))
            repeat(4) { i -> val d=(i+1)*18f; drawLine(Color.White,Offset(cx-5,cy+d),Offset(cx+5,cy+d)); drawLine(Color.White,Offset(cx-5,cy-d),Offset(cx+5,cy-d)) }
        }
        Text("${s.face.name}   ${number(s.zoom,1)}×   ${s.target.name}",color=Teal,modifier=Modifier.align(Alignment.TopStart).padding(12.dp),style=MaterialTheme.typography.labelLarge)
        Text(text(s,"SIMULATED OPTICS · DRAG TO AIM","اپتیک مجازی · برای چرخش لمس کنید"),color=Color.White.copy(alpha=0.7f),modifier=Modifier.align(Alignment.BottomCenter).padding(10.dp),style=MaterialTheme.typography.labelSmall)
    }
}

@Composable
fun Bubble(s: UiState) {
    val e=s.settings.errors
    Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(12.dp)) {
        Canvas(Modifier.size(56.dp)) {
            val c=Offset(size.width/2,size.height/2)
            drawCircle(Teal.copy(alpha=0.15f)); drawCircle(Teal,size.width*0.35f,c,style=androidx.compose.ui.graphics.drawscope.Stroke(1f))
            drawLine(Teal,Offset(0f,c.y),Offset(size.width,c.y)); drawLine(Teal,Offset(c.x,0f),Offset(c.x,size.height))
            drawCircle(if(e.compensate) Teal else Color(0xFFFFBD69),5f,c+Offset((e.tiltE/arcSeconds(120.0)*18).toFloat().coerceIn(-22f,22f),(e.tiltN/arcSeconds(120.0)*18).toFloat().coerceIn(-22f,22f)))
        }
        Text(text(s,if(e.compensate) "Dual-axis compensator ON" else "Compensator OFF",if(e.compensate) "جبران‌ساز دو محوره روشن" else "جبران‌ساز خاموش"),style=MaterialTheme.typography.bodySmall)
    }
}
