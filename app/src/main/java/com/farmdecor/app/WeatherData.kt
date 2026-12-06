package com.farmdecor.app
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

data class Day(val date: String, val max: Double, val min: Double, val rain: Double, val chance: Int)
data class Forecast(val temp: Double, val humidity: Int, val days: List<Day>)

val LOCATIONS: Map<String, Pair<Double, Double>> = linkedMapOf(
    "Ho" to (6.60 to 0.47), "Hohoe" to (7.15 to 0.47), "Kpando" to (6.99 to 0.30), "Sogakope" to (6.00 to 0.60),
    "Keta" to (5.92 to 0.99), "Aflao" to (6.12 to 1.19), "Accra" to (5.56 to -0.20), "Koforidua" to (6.09 to -0.26),
    "Cape Coast" to (5.11 to -1.25), "Takoradi" to (4.90 to -1.76), "Kumasi" to (6.69 to -1.62),
    "Sunyani" to (7.34 to -2.33), "Tamale" to (9.40 to -0.84))

/** Free Open-Meteo API (no key). Free tier is for non-commercial use. */
suspend fun fetchRaw(lat: Double, lon: Double): String = withContext(Dispatchers.IO) {
    val u = "https://api.open-meteo.com/v1/forecast?latitude=$lat&longitude=$lon&current=temperature_2m,relative_humidity_2m" +
        "&daily=temperature_2m_max,temperature_2m_min,precipitation_sum,precipitation_probability_max&timezone=auto&forecast_days=5"
    val c = URL(u).openConnection() as HttpURLConnection
    c.connectTimeout = 10000; c.readTimeout = 10000
    try { if (c.responseCode != 200) error("HTTP ${c.responseCode}"); c.inputStream.bufferedReader().readText() } finally { c.disconnect() }
}

fun parseForecast(raw: String): Forecast {
    val o = JSONObject(raw); val c = o.getJSONObject("current"); val d = o.getJSONObject("daily")
    val t = d.getJSONArray("time"); val mx = d.getJSONArray("temperature_2m_max"); val mn = d.getJSONArray("temperature_2m_min")
    val pr = d.getJSONArray("precipitation_sum"); val pp = d.getJSONArray("precipitation_probability_max")
    return Forecast(c.optDouble("temperature_2m", 0.0), c.optInt("relative_humidity_2m", 0),
        (0 until t.length()).map { Day(t.getString(it), mx.optDouble(it, 0.0), mn.optDouble(it, 0.0), pr.optDouble(it, 0.0), pp.optInt(it, 0)) })
}

/** Simple rule-based guidance. Forecasts can be wrong, so wording stays cautious. */
fun advice(types: List<String>, f: Forecast): List<Pair<String, String>> {
    val out = mutableListOf<Pair<String, String>>()
    val near = f.days.take(3)
    val hot = near.any { it.max >= 33 }; val wet = f.days.take(2).any { it.chance >= 60 || it.rain >= 10 }
    val heavy = near.any { it.rain >= 25 }; val dry = f.days.size >= 5 && f.days.all { it.rain < 1.0 }
    types.distinct().forEach { t ->
        val n = out.size
        fun add(s: String) { out.add(t to s) }
        when (t) {
            "Poultry" -> { if (hot) add("Hot days ahead: check ventilation, provide cool clean water and avoid crowding."); if (wet) add("Rain likely: keep litter dry and check the roof for leaks.") }
            "Livestock" -> { if (hot) add("Hot days ahead: make sure animals have shade and plenty of water."); if (wet) add("Rain likely: provide dry shelter, especially for young animals.") }
            "Fish" -> { if (heavy) add("Heavy rain possible: check pond banks and overflow, and watch your fish for stress."); if (hot) add("Hot days ahead: watch for fish gasping at the surface; avoid overfeeding.") }
            "Crops", "Garden" -> { if (dry) add("No meaningful rain forecast for 5 days: plan watering and delay planting if you cannot irrigate."); if (wet) add("Rain likely: a good time for planting or transplanting; avoid spraying chemicals before rain."); if (heavy) add("Heavy rain possible: check drainage to protect seedlings from waterlogging.") }
        }
        if (out.size == n) add("No special weather concerns in the next few days.")
    }
    return out
}
