package com.example.shortcuts

import com.example.data.MediaEventLog
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.atomic.AtomicLong

object MediaButtonLogStore {

    private val idGenerator = AtomicLong(1L)
    private val timeFormat = SimpleDateFormat("HH:mm:ss", Locale.getDefault())

    private val _logs = MutableStateFlow<List<MediaEventLog>>(emptyList())
    val logs: StateFlow<List<MediaEventLog>> = _logs.asStateFlow()

    fun append(keyEventName: String, actionTaken: String, resultDetail: String) {
        val entry = MediaEventLog(
            id = idGenerator.getAndIncrement(),
            timestampLabel = timeFormat.format(Date()),
            keyEventName = keyEventName,
            actionTaken = actionTaken,
            resultDetail = resultDetail
        )
        _logs.update { current ->
            (listOf(entry) + current).take(50)
        }
    }

    fun clear() {
        _logs.value = emptyList()
    }
}
