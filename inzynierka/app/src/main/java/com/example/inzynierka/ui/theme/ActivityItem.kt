package com.example.inzynierka.ui.theme

data class ActivityItem (
    val id: String = "",
    val title: String = "",
    val userName: String = "",
    val distanceMeters: Double = 0.0,
    val durationSeconds: Long = 0L,
    val averagePace: Double = 0.0,
    val startTime: String = ""
)