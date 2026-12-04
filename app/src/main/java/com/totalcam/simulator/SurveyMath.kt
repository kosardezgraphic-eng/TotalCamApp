package com.totalcam.simulator

import kotlin.math.*
data class Point3(val name:String,val e:Double,val n:Double,val z:Double=0.0)
data class PolarObservation(val horizontalDistance:Double,val azimuthDeg:Double,val verticalAngleDeg:Double=0.0)
object SurveyMath {
 fun polarToPoint(station:Point3,obs:PolarObservation,name:String):Point3 { val a=Math.toRadians(obs.azimuthDeg); val v=Math.toRadians(obs.verticalAngleDeg); val h=obs.horizontalDistance*cos(v); return Point3(name,station.e+h*sin(a),station.n+h*cos(a),station.z+obs.horizontalDistance*sin(v)) }
 fun distance(a:Point3,b:Point3)=hypot(b.e-a.e,b.n-a.n)
 fun azimuthDeg(a:Point3,b:Point3)=(Math.toDegrees(atan2(b.e-a.e,b.n-a.n))+360.0)%360.0
 fun closure(points:List<Point3>):Double { if(points.size<2)return 0.0; val a=points.first(); val b=points.last(); return hypot(b.e-a.e,b.n-a.n) }
}
