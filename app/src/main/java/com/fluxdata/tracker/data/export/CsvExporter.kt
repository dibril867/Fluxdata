package com.fluxdata.tracker.data.export

import android.content.Context
import android.content.Intent
import androidx.core.content.FileProvider
import com.fluxdata.tracker.data.local.UsageDao
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class CsvExporter(private val context: Context, private val dao: UsageDao) {

    suspend fun exportHistoryAndShare(): Result<File> = runCatching {
        val snapshots = dao.getAllSnapshotsForExport()
        val appsByPkg = dao.getAllCachedApps().associateBy { it.packageName }

        val dir = File(context.cacheDir, "exports").apply { mkdirs() }
        val stamp = SimpleDateFormat("yyyyMMdd_HHmm", Locale.US).format(Date())
        val file = File(dir, "fluxdata_historique_$stamp.csv")
        val dateFmt = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US)

        file.bufferedWriter().use { writer ->
            writer.appendLine("date,uid,package_name,app_name,network_type,sub_id,rx_bytes,tx_bytes,fg_bytes,bg_bytes,total_bytes")
            for (s in snapshots) {
                val appName = (appsByPkg[s.packageName]?.appName ?: s.packageName)
                    .replace("\"", "\"\"")
                val total = s.rxBytes + s.txBytes
                writer.appendLine(
                    "${dateFmt.format(Date(s.timestampMs))},${s.uid},${s.packageName},\"$appName\",${s.networkType},${s.subId},${s.rxBytes},${s.txBytes},${s.fgBytes},${s.bgBytes},$total"
                )
            }
        }

        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            file
        )
        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            type = "text/csv"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, "Historique FluxData (CSV)")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(Intent.createChooser(shareIntent, "Exporter l'historique CSV").apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        })

        file
    }
}
