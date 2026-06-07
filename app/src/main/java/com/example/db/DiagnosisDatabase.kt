package com.example.db

import androidx.room.*
import kotlinx.coroutines.flow.Flow

// --- Room Entity (Data Model) ---

@Entity(tableName = "diagnoses")
data class DiagnosisRecord(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val symptomsText: String,
    val timestamp: Long = System.currentTimeMillis(),
    val urgencyLevel: String, // "error" | "warning" | "success"
    val recommendationTitle: String,
    val recommendationText: String,
    val conditionsJson: String // Serialized JSON string of matching conditions
)

// --- Room DAO (Data Access Object) ---

@Dao
interface DiagnosisDao {
    @Query("SELECT * FROM diagnoses ORDER BY timestamp DESC")
    fun getAllDiagnoses(): Flow<List<DiagnosisRecord>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertDiagnosis(record: DiagnosisRecord)

    @Query("DELETE FROM diagnoses WHERE id = :id")
    suspend fun deleteDiagnosisById(id: Int)

    @Query("DELETE FROM diagnoses")
    suspend fun clearHistory()
}

// --- Room Database ---

@Database(entities = [DiagnosisRecord::class], version = 1, exportSchema = false)
abstract class AppDatabase : RoomDatabase() {
    abstract fun diagnosisDao(): DiagnosisDao
}

// --- Diagnosis Repository ---

class DiagnosisRepository(private val diagnosisDao: DiagnosisDao) {
    val allDiagnoses: Flow<List<DiagnosisRecord>> = diagnosisDao.getAllDiagnoses()

    suspend fun insert(record: DiagnosisRecord) {
        diagnosisDao.insertDiagnosis(record)
    }

    suspend fun deleteById(id: Int) {
        diagnosisDao.deleteDiagnosisById(id)
    }

    suspend fun clearAll() {
        diagnosisDao.clearHistory()
    }
}
