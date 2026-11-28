package com.example.platform

import com.example.domain.model.CapturedNotification
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

object NotificationRepository {
    private val _notifications = MutableStateFlow<List<CapturedNotification>>(emptyList())
    val notifications: StateFlow<List<CapturedNotification>> = _notifications.asStateFlow()

    fun upsertNotification(item: CapturedNotification) {
        _notifications.update { current ->
            val filtered = current.filterNot { it.key == item.key }
            (listOf(item) + filtered).take(25)
        }
    }

    fun removeByKey(key: String) {
        _notifications.update { current -> current.filterNot { it.key == key } }
    }

    fun replaceAll(items: List<CapturedNotification>) {
        _notifications.value = items.take(25)
    }

    fun clearAll() {
        _notifications.value = emptyList()
    }
}
