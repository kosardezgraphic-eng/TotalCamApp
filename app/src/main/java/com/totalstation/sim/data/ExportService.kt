package com.totalstation.sim.data

import android.content.Context
import android.content.Intent
import android.graphics.Paint
import android.graphics.pdf.PdfDocument
import androidx.core.content.FileProvider
import com.totalstation.sim.domain.*
import com.totalstation.engine.*
import java.io.File
import java.util.Locale

/** Offline interchange formats. GSI16 contains coordinate words only, not a proprietary job. */
object ExportService {
    private fun n(value: Double)=String.format(Locale.US,"%.3f",value)
    private fun csv(value: String): String {
        val safe=if(value.trimStart().firstOrNull() in listOf('=','+','-','@','\t','\r')) "'$value" else value
        return "\"${safe.replace("\"","\"\"") }\""
    }
    fun csv(points: List<StoredPoint>)="name,easting,northing,elevation,code,description\r\n"+points.joinToString("\r\n") { "${csv(it.name)},${n(it.coordinate.e)},${n(it.coordinate.n)},${n(it.coordinate.h)},${csv(it.code)},${csv(it.description)}" }
    fun txt(points: List<StoredPoint>)="ID\tE\tN\tH\tCODE\n"+points.joinToString("\n") { "${it.name.replace(Regex("[\\t\\r\\n]")," ")}\t${n(it.coordinate.e)}\t${n(it.coordinate.n)}\t${n(it.coordinate.h)}\t${it.code.replace(Regex("[\\t\\r\\n]")," ")}" }
    private fun dxfText(value: String)=value.replace(Regex("[\\r\\n]")," ").flatMap { c -> if(c.code in 32..126) listOf(c.toString()) else listOf("\\U+"+c.code.toString(16).uppercase().padStart(4,'0')) }.joinToString("")
    fun dxf(points: List<StoredPoint>): String=buildString {
        append("0\nSECTION\n2\nHEADER\n9\n\$ACADVER\n1\nAC1015\n9\n\$INSUNITS\n70\n6\n0\nENDSEC\n0\nSECTION\n2\nENTITIES\n")
        points.forEach { val p=it.coordinate
            append("0\nPOINT\n8\nSURVEY\n10\n${n(p.e)}\n20\n${n(p.n)}\n30\n${n(p.h)}\n")
            append("0\nTEXT\n8\nLABELS\n10\n${n(p.e+0.3)}\n20\n${n(p.n+0.3)}\n30\n${n(p.h)}\n40\n0.8\n1\n${dxfText(it.name)}\n")
        }
        append("0\nENDSEC\n0\nEOF\n")
    }
    fun gsi(points: List<StoredPoint>): String {
        fun word(id: String,value: Double): String {
            val mm=kotlin.math.round(value*1000).toLong()
            val digits=kotlin.math.abs(mm).toString(); require(digits.length<=16) { "GSI coordinate overflow" }
            return "$id${if(mm<0) '-' else '+'}${digits.padStart(16,'0')}"
        }
        return points.mapIndexed { i,p -> "*11....+${(i+1).toString().padStart(16,'0')} ${word("81..00",p.coordinate.e)} ${word("82..00",p.coordinate.n)} ${word("83..00",p.coordinate.h)}" }.joinToString("\r\n",postfix="\r\n")
    }
    fun create(context: Context,format: String,points: List<StoredPoint>,job: Job?,setup: Setup?,profile: Profile): File {
        val dir=File(context.cacheDir,"exports").apply { mkdirs() }
        val file=File(dir,"survey-${System.currentTimeMillis()}.$format")
        when(format) {
            "csv" -> file.writeText("\uFEFF"+csv(points))
            "txt" -> file.writeText(txt(points))
            "dxf" -> file.writeText(dxf(points))
            "gsi" -> file.writeText(gsi(points))
            "pdf" -> pdf(file,points,job,setup,profile)
            else -> error("Unsupported format")
        }
        return file
    }
    private fun pdf(file: File,points: List<StoredPoint>,job: Job?,setup: Setup?,profile: Profile) {
        val doc=PdfDocument()
        try {
            val chunks=points.chunked(35).ifEmpty { listOf(emptyList()) }
            chunks.forEachIndexed { index,chunk ->
                val page=doc.startPage(PdfDocument.PageInfo.Builder(595,842,index+1).create())
                val paint=Paint(Paint.ANTI_ALIAS_FLAG).apply { textSize=11f; color=android.graphics.Color.BLACK }
                var y=42f
                fun line(value: String) { page.canvas.drawText(value,32f,y,paint); y+=19f }
                line("FIELD STATION / Educational survey report")
                line("Job: ${job?.name ?: "-"}    Page ${index+1}/${chunks.size}")
                line("${profile.model}: ${profile.angleSeconds} arcsec; EDM ${profile.mm} mm + ${profile.ppm} ppm")
                setup?.let { line("Station E ${n(it.point.e)} N ${n(it.point.n)} H ${n(it.point.h)}"); line("HI ${n(it.hi)} m; orientation ${n(degrees(it.orientation))} deg") }
                line("ID                    EASTING          NORTHING        HEIGHT")
                chunk.forEach { line("${it.name.take(16)}    ${n(it.coordinate.e)}    ${n(it.coordinate.n)}    ${n(it.coordinate.h)}") }
                doc.finishPage(page)
            }
            file.outputStream().use(doc::writeTo)
        } finally { doc.close() }
    }
    fun share(context: Context,file: File) {
        val uri=FileProvider.getUriForFile(context,"${context.packageName}.files",file)
        val mime=when(file.extension) { "pdf"->"application/pdf"; "csv"->"text/csv"; "dxf"->"application/dxf"; else->"text/plain" }
        val intent=Intent(Intent.ACTION_SEND).apply { type=mime; putExtra(Intent.EXTRA_STREAM,uri); clipData=android.content.ClipData.newRawUri("Survey export",uri); addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION) }
        context.startActivity(Intent.createChooser(intent,"Export survey"))
    }
}
