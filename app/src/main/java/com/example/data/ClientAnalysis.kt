package com.example.data

import androidx.room.Entity
import androidx.room.PrimaryKey
import androidx.room.TypeConverter
import com.squareup.moshi.Moshi
import com.squareup.moshi.Types
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory

@Entity(tableName = "client_analysis")
data class ClientAnalysis(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val clientName: String,
    val clientType: String, // "ANTIGO_EMPRESTIMO", "NOVO_EMPRESTIMO", "MOVEIS", "APOSENTADO_MOVEIS", "MEI"
    val timestamp: Long = System.currentTimeMillis(),
    val checklistItemsJson: String, // List<ChecklistItem> serialized
    val exceptionsText: String = "",
    val hasException: Boolean = false,
    val finalStatus: String = "PENDENTE", // "APROVADO", "PENDENTE", "APROVADO_COM_EXCECAO", "REPROVADO_EMBACADO"
    val generatedReport: String = "",
    val rawInputText: String = "",
    val attachedFilesJson: String? = "[]" // metadata of attached files
)

data class AttachedFile(
    val name: String,
    val size: String,
    val type: String, // "pdf", "image", "other"
    val uriString: String = ""
)

data class ChecklistItem(
    val name: String,
    val status: String, // "PENDING", "APPROVED_VISIBLE", "BLURRY", "EXCEPTION"
    val note: String = "",
    val mockImageAttached: Boolean = false,
    val isBlurryCheck: Boolean = false, // user marked or scanned as blurry
    val isCurrentOrPrevMonth: Boolean = true // true if documented is of current or previous month
)

class Converters {
    private val moshi = Moshi.Builder()
        .add(KotlinJsonAdapterFactory())
        .build()
    private val type = Types.newParameterizedType(List::class.java, ChecklistItem::class.java)
    private val adapter = moshi.adapter<List<ChecklistItem>>(type)

    @TypeConverter
    fun fromString(value: String): List<ChecklistItem>? {
        return try {
            adapter.fromJson(value)
        } catch (e: Exception) {
            emptyList()
        }
    }

    @TypeConverter
    fun fromList(list: List<ChecklistItem>): String {
        return try {
            adapter.toJson(list)
        } catch (e: Exception) {
            "[]"
        }
    }
}
