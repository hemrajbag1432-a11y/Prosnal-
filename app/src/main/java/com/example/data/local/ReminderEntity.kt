package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.example.domain.model.ReminderItem

@Entity(tableName = "reminders")
data class ReminderEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    val title: String,
    val triggerAtMillis: Long,
    val isCompleted: Boolean = false,
    val createdAtMillis: Long = System.currentTimeMillis()
) {
    fun toDomain(): ReminderItem = ReminderItem(
        id = id,
        title = title,
        triggerAtMillis = triggerAtMillis,
        isCompleted = isCompleted,
        createdAtMillis = createdAtMillis
    )
}
