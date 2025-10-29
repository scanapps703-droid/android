package com.example.autoclicker.models

import android.os.Parcelable
import kotlinx.parcelize.Parcelize

@Parcelize
data class ClickStep(
    val stepName: String,
    val targetText: String,
    val delayBeforeClick: Long = 1000, // delay sebelum click (ms)
    val maxWaitTime: Long = 30000, // maksimal waktu tunggu (ms)
    val retryInterval: Long = 1000 // interval retry (ms)
) : Parcelable

data class AutoClickConfig(
    val steps: List<ClickStep>,
    val loopInfinitely: Boolean = true,
    val stopOnFailure: Boolean = false
)