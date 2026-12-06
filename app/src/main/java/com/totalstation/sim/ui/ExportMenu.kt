package com.totalstation.sim.ui

import android.icu.text.DateFormat
import android.icu.util.ULocale
import androidx.compose.foundation.layout.Box
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalContext
import com.totalstation.engine.Profile
import com.totalstation.sim.data.ExportService
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Date

internal fun formatDate(time: Long,persian: Boolean): String = DateFormat.getDateInstance(DateFormat.MEDIUM,ULocale(if(persian) "fa_IR@calendar=persian" else "en_US")).format(Date(time))
@Composable fun ExportMenu(s: UiState) {
    var expanded by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    val context=LocalContext.current; val scope=rememberCoroutineScope()
    Box {
        OutlinedButton(onClick={ expanded=true },enabled=!busy && s.jobId!=null) { Text(text(s,if(busy) "Exporting…" else "Export / Share",if(busy) "در حال خروجی…" else "خروجی / اشتراک")) }
        DropdownMenu(expanded=expanded,onDismissRequest={ expanded=false }) {
            listOf("csv","txt","dxf","gsi","pdf").forEach { format -> DropdownMenuItem(text={ Text(format.uppercase()) },onClick={
                expanded=false; busy=true
                scope.launch {
                    try { val file=withContext(Dispatchers.IO) { ExportService.create(context,format,s.points,s.jobs.find { it.id==s.jobId },s.setup,Profile.of(s.preferences.model).copy(angleSeconds=s.settings.angleSeconds)) }; ExportService.share(context,file) }
                    catch(e: Exception) { error=e.message }
                    finally { busy=false }
                }
            }) }
        }
    }
    error?.let { AlertDialog(onDismissRequest={ error=null },title={ Text(text(s,"Export failed","خطا در خروجی")) },text={ Text(it) },confirmButton={ TextButton(onClick={ error=null }) { Text("OK") } }) }
}
