package com.example.viewmodel

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.BuildConfig
import com.example.api.*
import com.example.db.DiagnosisRecord
import com.example.db.DiagnosisRepository
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream

sealed interface AnalysisUiState {
    object Idle : AnalysisUiState
    object Loading : AnalysisUiState
    data class Success(val response: DiagnosisResponse) : AnalysisUiState
    data class Error(val message: String) : AnalysisUiState
}

data class FileAttachment(
    val uri: Uri,
    val name: String,
    val sizeKb: Double,
    val isPdf: Boolean
)

const val SYSTEM_PROMPT = """
You are Care.ai, an expert medical AI assistant.

You analyze:
- symptoms
- uploaded images
- uploaded medical reports

You provide only preliminary informational analysis.

RULES:
1. Consider all inputs together.
2. Analyze PDFs if provided.
3. Give 2-5 possible conditions.
4. Say whether doctor consultation is needed.
5. Respond ONLY in valid JSON matches the exact format specified below.

OUTPUT FORMAT (Respond with exact valid JSON):
{
  "urgencyLevel": "error" | "warning" | "success",
  "recommendationTitle": "Short title",
  "recommendationText": "Detailed explanation",
  "conditions": [
    {
      "name": "Condition",
      "prob": "XX%",
      "desc": "Explanation"
    }
  ]
}
"""

class DiagnosisViewModel(private val repository: DiagnosisRepository) : ViewModel() {

    // --- Inputs State ---
    private val _symptomsText = MutableStateFlow("")
    val symptomsText: StateFlow<String> = _symptomsText.asStateFlow()

    private val _attachedRawImages = MutableStateFlow<List<Uri>>(emptyList())
    val attachedRawImages: StateFlow<List<Uri>> = _attachedRawImages.asStateFlow()

    private val _attachedReports = MutableStateFlow<List<FileAttachment>>(emptyList())
    val attachedReports: StateFlow<List<FileAttachment>> = _attachedReports.asStateFlow()

    // --- Status and UI state ---
    private val _analysisState = MutableStateFlow<AnalysisUiState>(AnalysisUiState.Idle)
    val analysisState: StateFlow<AnalysisUiState> = _analysisState.asStateFlow()

    // --- SQLite Reactive Diagnosis History ---
    val diagnosticHistory: StateFlow<List<DiagnosisRecord>> = repository.allDiagnoses
        .stateIn(
            scope = viewModelScope,
            started = kotlinx.coroutines.flow.SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    private val moshi = Moshi.Builder()
        .addLast(KotlinJsonAdapterFactory())
        .build()

    fun updateSymptoms(text: String) {
        _symptomsText.value = text
    }

    fun attachImage(uri: Uri) {
        if (_attachedRawImages.value.size >= 5) return
        _attachedRawImages.value = _attachedRawImages.value + uri
    }

    fun removeImage(uri: Uri) {
        _attachedRawImages.value = _attachedRawImages.value.filter { it != uri }
    }

    fun attachReport(context: Context, uri: Uri) {
        if (_attachedReports.value.size >= 3) return
        val name = getUriFileName(context, uri)
        val sizeKb = getUriFileSizeKb(context, uri)
        val mime = context.contentResolver.getType(uri) ?: ""
        val isPdf = mime.contains("pdf", ignoreCase = true) || name.endsWith(".pdf", ignoreCase = true)
        
        val attachment = FileAttachment(uri, name, sizeKb, isPdf)
        _attachedReports.value = _attachedReports.value + attachment
    }

    fun removeReport(attachment: FileAttachment) {
        _attachedReports.value = _attachedReports.value.filter { it != attachment }
    }

    fun resetState() {
        _symptomsText.value = ""
        _attachedRawImages.value = emptyList()
        _attachedReports.value = emptyList()
        _analysisState.value = AnalysisUiState.Idle
    }

    fun deleteHistoryItem(id: Int) {
        viewModelScope.launch {
            repository.deleteById(id)
        }
    }

    fun clearAllHistory() {
        viewModelScope.launch {
            repository.clearAll()
        }
    }

    fun performAiAnalysis(context: Context) {
        val apiKey = BuildConfig.GEMINI_API_KEY
        if (apiKey.isEmpty() || apiKey == "MY_GEMINI_API_KEY") {
            _analysisState.value = AnalysisUiState.Error(
                "Gemini API Key is missing. " +
                "Please configure GEMINI_API_KEY securely in the Secrets panel of Google AI Studio."
            )
            return
        }

        val symptoms = _symptomsText.value.trim()
        val images = _attachedRawImages.value
        val reports = _attachedReports.value

        if (symptoms.isEmpty() && images.isEmpty() && reports.isEmpty()) {
            _analysisState.value = AnalysisUiState.Error("Please describe symptoms, select pictures, or attach medical reports before analyzing.")
            return
        }

        _analysisState.value = AnalysisUiState.Loading

        viewModelScope.launch {
            try {
                val contentsList = withContext(Dispatchers.IO) {
                    val userTextParts = mutableListOf<Part>()
                    userTextParts.add(Part(text = "Patient Symptoms:\n$symptoms"))

                    // Convert and compress selected raw images to Base64
                    images.forEach { uri ->
                        val base64 = compressAndEncodeImage(context, uri)
                        if (base64 != null) {
                            userTextParts.add(Part(inlineData = InlineData(mimeType = "image/jpeg", data = base64)))
                        }
                    }

                    // Convert medical reports (JPEG / PNG / PDF) to Base64
                    reports.forEach { report ->
                        val base64 = if (report.isPdf) {
                            encodePdfToBase64(context, report.uri)
                        } else {
                            compressAndEncodeImage(context, report.uri)
                        }
                        if (base64 != null) {
                            val mimeType = if (report.isPdf) "application/pdf" else "image/jpeg"
                            userTextParts.add(Part(inlineData = InlineData(mimeType = mimeType, data = base64)))
                        }
                    }

                    listOf(Content(parts = userTextParts))
                }

                val request = GenerateContentRequest(
                    contents = contentsList,
                    generationConfig = GenerationConfig(
                        responseMimeType = "application/json",
                        temperature = 0.2f
                    ),
                    systemInstruction = Content(
                        parts = listOf(Part(text = SYSTEM_PROMPT))
                    )
                )

                // Perform REST request to Gemini
                val response = withContext(Dispatchers.IO) {
                    RetrofitClient.service.generateContent(apiKey, request)
                }

                val rawResultText = response.candidates?.firstOrNull()?.content?.parts?.firstOrNull()?.text
                if (rawResultText.isNullOrEmpty()) {
                    _analysisState.value = AnalysisUiState.Error("API call succeeded but returned an empty assessment response.")
                    return@launch
                }

                val cleanedJson = sanitizeJsonResponse(rawResultText)
                Log.d("DiagnosisVM", "Cleaned JSON output: $cleanedJson")

                val diagnosisResponse = parseDiagnosisResponse(cleanedJson)
                if (diagnosisResponse == null) {
                    _analysisState.value = AnalysisUiState.Error("Failed to parse diagnosis data structure. Received response: $rawResultText")
                    return@launch
                }

                // API Success - Save result to local database persistence reactively!
                saveToLocalDb(symptoms, diagnosisResponse)

                _analysisState.value = AnalysisUiState.Success(diagnosisResponse)

            } catch (e: retrofit2.HttpException) {
                val errorBody = e.response()?.errorBody()?.string()
                Log.e("DiagnosisVM", "HTTP failure: $errorBody", e)
                val cleanMsg = when {
                    errorBody?.contains("API_KEY_INVALID", ignoreCase = true) == true -> {
                        "Invalid Gemini API Key. Please verify that your key is correctly entered in the Secrets panel."
                    }
                    errorBody?.contains("RESOURCE_EXHAUSTED", ignoreCase = true) == true -> {
                        "Rate limit exceeded. Please wait a moment and try again."
                    }
                    else -> {
                        "AI request failed (HTTP ${e.code()}). Details: ${errorBody ?: e.message()}"
                    }
                }
                _analysisState.value = AnalysisUiState.Error(cleanMsg)
            } catch (e: Exception) {
                Log.e("DiagnosisVM", "Error during API execution or parsing: ", e)
                _analysisState.value = AnalysisUiState.Error("Failed to run diagnosis: ${e.localizedMessage ?: "Unknown network error"}")
            }
        }
    }

    private suspend fun saveToLocalDb(symptoms: String, response: DiagnosisResponse) {
        withContext(Dispatchers.IO) {
            try {
                val conditionsJsonAdapter = moshi.adapter(List::class.java)
                // Map to a list of maps for moshi encoding
                val condMaps = response.conditions.map {
                    mapOf("name" to it.name, "prob" to it.prob, "desc" to it.desc)
                }
                val serializedConditions = conditionsJsonAdapter.toJson(condMaps) ?: "[]"

                val record = DiagnosisRecord(
                    symptomsText = if (symptoms.isEmpty()) "Analysed with image/report attachment(s)" else symptoms,
                    urgencyLevel = response.urgencyLevel,
                    recommendationTitle = response.recommendationTitle,
                    recommendationText = response.recommendationText,
                    conditionsJson = serializedConditions
                )
                repository.insert(record)
            } catch (dbEx: Exception) {
                Log.e("DiagnosisVM", "Failed to preserve record to SQLite: ", dbEx)
            }
        }
    }

    // Parses JSON safely to Moshi objects
    private fun parseDiagnosisResponse(json: String): DiagnosisResponse? {
        return try {
            val adapter = moshi.adapter(DiagnosisResponse::class.java)
            adapter.fromJson(json)
        } catch (ex: Exception) {
            null
        }
    }

    private fun sanitizeJsonResponse(rawText: String): String {
        var cleaned = rawText.trim()
        if (cleaned.startsWith("```json")) {
            cleaned = cleaned.substringAfter("```json")
        } else if (cleaned.startsWith("```")) {
            cleaned = cleaned.substringAfter("```")
        }
        if (cleaned.endsWith("```")) {
            cleaned = cleaned.substringBeforeLast("```")
        }
        return cleaned.trim()
    }

    // --- Helpers for resolving selected Files & Media ---

    private fun compressAndEncodeImage(context: Context, uri: Uri): String? {
        return try {
            val contentResolver = context.contentResolver
            val inputStream = contentResolver.openInputStream(uri) ?: return null
            val originalBitmap = android.graphics.BitmapFactory.decodeStream(inputStream)
            inputStream.close()

            if (originalBitmap == null) return null

            // Scale down if too large (e.g. max 1024 width or height) for latency constraints
            val maxDimension = 1024
            val scaledBitmap = if (originalBitmap.width > maxDimension || originalBitmap.height > maxDimension) {
                val ratio = originalBitmap.width.toFloat() / originalBitmap.height.toFloat()
                val (newWidth, newHeight) = if (ratio > 1) {
                    Pair(maxDimension, (maxDimension / ratio).toInt())
                } else {
                    Pair((maxDimension * ratio).toInt(), maxDimension)
                }
                android.graphics.Bitmap.createScaledBitmap(originalBitmap, newWidth, newHeight, true)
            } else {
                originalBitmap
            }

            val outputStream = ByteArrayOutputStream()
            scaledBitmap.compress(android.graphics.Bitmap.CompressFormat.JPEG, 80, outputStream)
            val byteArray = outputStream.toByteArray()
            android.util.Base64.encodeToString(byteArray, android.util.Base64.NO_WRAP)
        } catch (e: Exception) {
            e.printStackTrace()
            null
        }
    }

    private fun encodePdfToBase64(context: Context, uri: Uri): String? {
        return try {
            context.contentResolver.openInputStream(uri)?.use { inputStream ->
                val bytes = inputStream.readBytes()
                android.util.Base64.encodeToString(bytes, android.util.Base64.NO_WRAP)
            }
        } catch (e: Exception) {
            e.printStackTrace()
            null
        }
    }

    private fun getUriFileName(context: Context, uri: Uri): String {
        var result: String? = null
        if (uri.scheme == "content") {
            val cursor = context.contentResolver.query(uri, null, null, null, null)
            try {
                if (cursor != null && cursor.moveToFirst()) {
                    val index = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (index != -1) {
                        result = cursor.getString(index)
                    }
                }
            } finally {
                cursor?.close()
            }
        }
        if (result == null) {
            result = uri.path
            val cut = result?.lastIndexOf('/') ?: -1
            if (cut != -1) {
                result = result?.substring(cut + 1)
            }
        }
        return result ?: "Medical_Report.pdf"
    }

    private fun getUriFileSizeKb(context: Context, uri: Uri): Double {
        var sizeBytes: Long = 0
        if (uri.scheme == "content") {
            val cursor = context.contentResolver.query(uri, null, null, null, null)
            try {
                if (cursor != null && cursor.moveToFirst()) {
                    val index = cursor.getColumnIndex(OpenableColumns.SIZE)
                    if (index != -1) {
                        sizeBytes = cursor.getLong(index)
                    }
                }
            } finally {
                cursor?.close()
            }
        }
        return (sizeBytes / 1024.0)
    }
}
