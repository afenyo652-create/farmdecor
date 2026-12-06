package com.farmdecor.app
import android.content.Context
import android.content.Intent
import androidx.core.content.FileProvider
import java.io.File
import java.text.SimpleDateFormat
import java.util.*

/** v3 adds batch_closed. The importer still accepts the 11-column v2 files. */
const val CSV_HEADER = "activity,type,batch,date,kind,template_id,label,amount_GHS,quantity,unit,note,batch_closed"

/** kind == null means "batch only" row (a batch with no records yet); it restores the batch and its open/closed state. */
data class BackupRow(val activity: String, val type: ActivityType, val batch: String, val closed: Boolean, val date: Long, val kind: RecordKind?,
    val templateId: String?, val label: String, val amountPesewas: Long, val quantity: Double, val unit: String, val note: String)

fun toCsv(acts: List<FarmActivity>, batches: List<Batch>, recs: List<FarmRecord>): String {
    val df = SimpleDateFormat("yyyy-MM-dd", Locale.US)
    fun q(s: String) = "\"" + s.replace("\"", "\"\"").replace("\n", " ") + "\""
    val ba = batches.associateBy { it.id }; val aa = acts.associateBy { it.id }
    fun row(a: FarmActivity, b: Batch, date: Long, kind: String, tid: String, label: String, amt: String, qty: String, unit: String, note: String) =
        listOf(q(a.name), a.type.name, q(b.name), df.format(Date(date)), kind, tid, q(label), amt, qty, q(unit), q(note), if (b.closed) "1" else "0").joinToString(",")
    val lines = recs.sortedWith(RECORD_ORDER).mapNotNull { r ->
        val b = ba[r.batchId] ?: return@mapNotNull null; val a = aa[b.activityId] ?: return@mapNotNull null
        row(a, b, r.date, r.kind.name, r.templateId ?: "", r.label, plainMoney(r.amountPesewas), r.quantity.toString(), r.unit, r.note) }
    val withRecs = recs.map { it.batchId }.toSet()
    val empty = batches.filter { it.id !in withRecs }.mapNotNull { b -> aa[b.activityId]?.let { a -> row(a, b, b.startDate, "", "", "", "0.00", "0", "", "") } }
    return (listOf(CSV_HEADER) + lines + empty).joinToString("\n")
}

/** Pure parsing (no database), so it can be unit-tested. Returns valid rows and the number of invalid lines. */
fun parseBackup(text: String): Pair<List<BackupRow>, Int> {
    val rows = mutableListOf<BackupRow>(); var bad = 0
    for (line in text.lines().filter { it.isNotBlank() }) {
        val f = csvFields(line)
        if (f.size >= 2 && f[0].trim() == "activity" && f[1].trim() == "type") continue
        if (f.size < 11) { bad++; continue }
        val type = ActivityType.entries.find { it.name == f[1] }
        val date = parseIsoDateAtNoon(f[3])
        val batchOnly = f[4].isBlank()
        val kind = if (batchOnly) null else RecordKind.entries.find { it.name == f[4] }
        val amt = if (f[7].isBlank()) 0L else toPesewas(f[7]); val qty = f[8].toDoubleOrNull()
        if (type == null || date == null || f[0].isBlank() || (!batchOnly && (kind == null || amt == null || qty == null || !qty.isFinite() || qty < 0 || f[6].isBlank()))) { bad++; continue }
        rows.add(BackupRow(f[0], type, f[2].ifBlank { defaultBatchName(type) }, f.getOrNull(11) == "1", date, kind,
            f[5].ifBlank { null }, f[6], amt ?: 0L, qty ?: 0.0, f[9], f[10]))
    }
    return rows to bad
}

fun exportBackup(ctx: Context, csv: String) {
    val json = csv.trimStart().startsWith("{")
    val f = File(ctx.cacheDir, if (json) "farmdecor-full-backup.json" else "farmdecor-backup.csv"); f.writeText(csv)
    val uri = FileProvider.getUriForFile(ctx, "${ctx.packageName}.fileprovider", f)
    val i = Intent(Intent.ACTION_SEND).apply { type = if (json) "application/json" else "text/csv"; putExtra(Intent.EXTRA_STREAM, uri)
        putExtra(Intent.EXTRA_SUBJECT, "Farm Decor backup"); addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION) }
    ctx.startActivity(Intent.createChooser(i, "Save your backup file"))
}

fun csvFields(line: String): List<String> {
    val out = mutableListOf<String>(); val sb = StringBuilder(); var q = false; var i = 0
    while (i < line.length) { val c = line[i]
        when {
            q && c == '"' && i + 1 < line.length && line[i + 1] == '"' -> { sb.append('"'); i++ }
            c == '"' -> q = !q
            c == ',' && !q -> { out.add(sb.toString()); sb.clear() }
            else -> sb.append(c) }
        i++ }
    out.add(sb.toString()); return out
}
