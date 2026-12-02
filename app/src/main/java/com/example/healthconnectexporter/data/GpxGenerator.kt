package com.example.healthconnectexporter.data

import androidx.health.connect.client.records.ExerciseRoute
import androidx.health.connect.client.units.Length
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

object GpxGenerator {
    fun generateGpx(route: ExerciseRoute, workoutStartTime: Long, workoutTitle: String): String {
        val sdf = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.US)
        sdf.timeZone = TimeZone.getTimeZone("UTC")

        val builder = StringBuilder()
        builder.appendLine("<?xml version=\"1.0\" encoding=\"UTF-8\"?>")
        builder.appendLine("<gpx version=\"1.1\" creator=\"HealthConnectToSimpla\" xmlns=\"http://www.topografix.com/GPX/1/1\">")
        builder.appendLine("  <metadata>")
        builder.appendLine("    <name>${escapeXml(workoutTitle)}</name>")
        builder.appendLine("    <time>${sdf.format(Date(workoutStartTime))}</time>")
        builder.appendLine("  </metadata>")
        builder.appendLine("  <trk>")
        builder.appendLine("    <name>${escapeXml(workoutTitle)}</name>")
        builder.appendLine("    <trkseg>")
        
        for (location in route.route) {
            val timeStr = sdf.format(Date(location.time.toEpochMilli()))
            val lat = location.latitude
            val lon = location.longitude
            
            builder.appendLine("      <trkpt lat=\"$lat\" lon=\"$lon\">")
            
            // Правильное свойство для получения метров в этой версии: .inMeters
            val altMeters = location.altitude?.inMeters
            if (altMeters != null) {
                builder.appendLine("        <ele>$altMeters</ele>")
            }
            
            builder.appendLine("        <time>$timeStr</time>")
            builder.appendLine("      </trkpt>")
        }
        
        builder.appendLine("    </trkseg>")
        builder.appendLine("  </trk>")
        builder.appendLine("</gpx>")
        
        return builder.toString()
    }
    
    private fun escapeXml(unsafe: String): String {
        return unsafe.replace("&", "&amp;")
                    .replace("<", "&lt;")
                    .replace(">", "&gt;")
                    .replace("\"", "&quot;")
                    .replace("'", "&apos;")
    }
}
