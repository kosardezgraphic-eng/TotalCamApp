package com.totalstation.sim.data

import com.totalstation.engine.*
import com.totalstation.sim.domain.*
import org.json.JSONArray
import org.json.JSONObject

internal object SceneCodec {
    private fun point(p: Point)=JSONArray().put(p.e).put(p.n).put(p.h)
    private fun point(a: JSONArray)=Point(a.getDouble(0),a.getDouble(1),a.getDouble(2))
    fun encode(scene: Scenario,hi: Double): String = JSONObject().apply {
        put("version",1); put("id",scene.id); put("en",scene.nameEn); put("fa",scene.nameFa); put("station",point(scene.station)); put("hi",hi)
        put("targets",JSONArray().apply { scene.targets.forEach { put(JSONObject().put("name",it.name).put("point",point(it.point)).put("hr",it.hr).put("constant",it.prismConstantMeters)) } })
        put("temperature",scene.atmosphere.temperatureC); put("pressure",scene.atmosphere.pressureHpa); put("humidity",scene.atmosphere.humidityPercent)
        put("obstacles",JSONArray().apply { scene.obstacles.forEach { put(JSONObject().put("min",point(it.min)).put("max",point(it.max))) } })
    }.toString()
    fun decode(value: String): Pair<Scenario,Double> {
        val obj=JSONObject(value); require(obj.getInt("version")==1)
        val targets=obj.getJSONArray("targets")
        val obstacles=obj.getJSONArray("obstacles")
        val scene=Scenario(obj.getInt("id"),obj.getString("en"),obj.getString("fa"),point(obj.getJSONArray("station")),(0 until targets.length()).map { val t=targets.getJSONObject(it); SceneTarget(t.getString("name"),point(t.getJSONArray("point")),t.getDouble("hr"),t.optDouble("constant",0.0)) },(0 until obstacles.length()).map { val o=obstacles.getJSONObject(it); Obstacle(point(o.getJSONArray("min")),point(o.getJSONArray("max"))) },Atmosphere(obj.optDouble("temperature",20.0),obj.optDouble("pressure",1013.25),obj.optDouble("humidity",0.0)))
        require(scene.targets.isNotEmpty())
        return scene to obj.getDouble("hi").also { require(it.isFinite() && it>=0) }
    }
}
