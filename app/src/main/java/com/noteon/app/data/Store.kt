package com.noteon.app.data

import android.content.Context
import android.net.Uri
import android.util.Base64
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import java.io.File
import java.util.UUID
import java.util.concurrent.Executors

/** 앱 전체 데이터. 파일 하나(library.json)와 PDF 폴더에 저장한다. */
object Store {
    private lateinit var dir: File
    private lateinit var prefs: android.content.SharedPreferences
    private val writer = Executors.newSingleThreadExecutor()
    val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    val json = Json { ignoreUnknownKeys = true; encodeDefaults = false }

    var library by mutableStateOf(Library())
        private set

    /** 진행 중인 AI 작업: "자료id:종류" → true */
    val busy = mutableStateMapOf<String, Boolean>()

    /** 작업별 마지막 오류 메시지 */
    val errors = mutableStateMapOf<String, String>()

    var apiKey by mutableStateOf("")
        private set
    var model by mutableStateOf(com.noteon.app.ai.ClaudeClient.DEFAULT_MODEL)
        private set

    fun init(context: Context) {
        if (::dir.isInitialized) return
        dir = context.filesDir
        File(dir, "pdfs").mkdirs()
        prefs = context.getSharedPreferences("settings", Context.MODE_PRIVATE)
        apiKey = prefs.getString("apiKey", "") ?: ""
        model = prefs.getString("model", null) ?: com.noteon.app.ai.ClaudeClient.DEFAULT_MODEL
        val f = File(dir, "library.json")
        library = runCatching { json.decodeFromString<Library>(f.readText()) }.getOrElse { Library() }
    }

    fun saveApiKey(key: String) {
        apiKey = key.trim()
        prefs.edit().putString("apiKey", apiKey).apply()
    }

    fun saveModel(m: String) {
        model = m.trim().ifEmpty { com.noteon.app.ai.ClaudeClient.DEFAULT_MODEL }
        prefs.edit().putString("model", model).apply()
    }

    private fun save() {
        val snapshot = library
        writer.execute {
            val tmp = File(dir, "library.json.tmp")
            tmp.writeText(json.encodeToString(Library.serializer(), snapshot))
            tmp.renameTo(File(dir, "library.json"))
        }
    }

    private fun update(fn: (Library) -> Library) {
        library = fn(library)
        save()
    }

    fun newId(): String = UUID.randomUUID().toString()

    // ---------- 과목 ----------

    fun addSubject(name: String): Subject {
        val s = Subject(newId(), name.trim(), SubjectColors[library.subjects.size % SubjectColors.size], System.currentTimeMillis())
        update { it.copy(subjects = it.subjects + s) }
        return s
    }

    fun renameSubject(id: String, name: String, color: Long) =
        update { lib -> lib.copy(subjects = lib.subjects.map { if (it.id == id) it.copy(name = name.trim(), color = color) else it }) }

    fun deleteSubject(id: String) {
        library.materials.filter { it.subjectId == id }.forEach { m -> m.pdfFile?.let { File(dir, "pdfs/$it").delete() } }
        update { lib -> lib.copy(subjects = lib.subjects.filter { it.id != id }, materials = lib.materials.filter { it.subjectId != id }) }
    }

    // ---------- 자료 ----------

    fun material(id: String): Material? = library.materials.find { it.id == id }

    fun addMaterial(subjectId: String, kind: Kind, title: String, doc: RichDoc = RichDoc(), pdfFile: String? = null, youtubeUrl: String? = null): Material {
        val now = System.currentTimeMillis()
        val m = Material(newId(), subjectId, kind, title, now, now, doc, pdfFile, youtubeUrl)
        update { it.copy(materials = listOf(m) + it.materials) }
        return m
    }

    fun updateMaterial(id: String, fn: (Material) -> Material) =
        update { lib -> lib.copy(materials = lib.materials.map { if (it.id == id) fn(it) else it }) }

    fun saveDoc(id: String, doc: RichDoc) = updateMaterial(id) {
        if (it.doc == doc) it else it.copy(doc = doc, updatedAt = System.currentTimeMillis())
    }

    fun updateAi(id: String, fn: (AiResults) -> AiResults) = updateMaterial(id) { it.copy(ai = fn(it.ai)) }

    fun deleteMaterial(id: String) {
        material(id)?.pdfFile?.let { File(dir, "pdfs/$it").delete() }
        update { lib -> lib.copy(materials = lib.materials.filter { it.id != id }) }
    }

    fun moveMaterial(id: String, subjectId: String) = updateMaterial(id) { it.copy(subjectId = subjectId) }

    // ---------- PDF ----------

    fun pdfFile(name: String) = File(dir, "pdfs/$name")

    /** 공유받거나 고른 PDF를 앱 저장소로 복사하고 파일 이름을 돌려준다. */
    suspend fun importPdf(context: Context, uri: Uri): String = withContext(Dispatchers.IO) {
        val name = newId() + ".pdf"
        context.contentResolver.openInputStream(uri).use { input ->
            requireNotNull(input) { "파일을 열 수 없습니다" }
            pdfFile(name).outputStream().use { input.copyTo(it) }
        }
        name
    }

    fun pdfBase64(name: String): String = Base64.encodeToString(pdfFile(name).readBytes(), Base64.NO_WRAP)

    // ---------- 백업 ----------

    suspend fun exportBackup(context: Context, uri: Uri) = withContext(Dispatchers.IO) {
        val lib = library
        val pdfs = lib.materials.mapNotNull { it.pdfFile }.filter { pdfFile(it).exists() }.associateWith { pdfBase64(it) }
        context.contentResolver.openOutputStream(uri, "wt").use { out ->
            requireNotNull(out).write(json.encodeToString(Backup.serializer(), Backup(library = lib, pdfs = pdfs)).toByteArray())
        }
    }

    /** 백업을 불러와 지금 자료에 합친다(같은 id는 백업 쪽으로 덮어씀). */
    suspend fun importBackup(context: Context, uri: Uri): Int {
        val backup = withContext(Dispatchers.IO) {
            val text = context.contentResolver.openInputStream(uri).use { requireNotNull(it).readBytes().decodeToString() }
            val b = json.decodeFromString(Backup.serializer(), text)
            b.pdfs.forEach { (name, data) -> pdfFile(name).writeBytes(Base64.decode(data, Base64.NO_WRAP)) }
            b
        }
        update { lib ->
            val subjIds = backup.library.subjects.map { it.id }.toSet()
            val matIds = backup.library.materials.map { it.id }.toSet()
            lib.copy(
                subjects = lib.subjects.filter { it.id !in subjIds } + backup.library.subjects,
                materials = backup.library.materials + lib.materials.filter { it.id !in matIds },
            )
        }
        return backup.library.materials.size
    }

    // ---------- 백그라운드 작업 ----------

    /** 화면을 벗어나도 이어지는 작업. 같은 키의 작업은 한 번에 하나만. */
    fun launchJob(key: String, block: suspend () -> Unit) {
        if (busy[key] == true) return
        busy[key] = true
        errors.remove(key)
        scope.launch {
            try {
                block()
            } catch (e: Exception) {
                errors[key] = e.message ?: "알 수 없는 오류가 났습니다."
            } finally {
                busy.remove(key)
            }
        }
    }
}
