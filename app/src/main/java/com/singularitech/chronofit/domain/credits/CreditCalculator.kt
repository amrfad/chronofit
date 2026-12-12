package com.singularitech.chronofit.domain.credits

object CreditCalculator {

    fun secondsEarned(reps: Int, minutesPerPushUp: Int): Long {
        if (reps <= 0 || minutesPerPushUp <= 0) return 0L
        return reps.toLong() * minutesPerPushUp.toLong() * 60L
    }

    fun deductSeconds(currentSeconds: Long, elapsedSeconds: Long): Long {
        if (elapsedSeconds <= 0L) return currentSeconds.coerceAtLeast(0L)
        return (currentSeconds - elapsedSeconds).coerceAtLeast(0L)
    }

    fun formatDuration(totalSeconds: Long): String {
        val safe = totalSeconds.coerceAtLeast(0L)
        val hours = safe / 3600L
        val minutes = (safe % 3600L) / 60L
        val seconds = safe % 60L
        return when {
            hours > 0L && minutes > 0L -> "${hours}h ${minutes}m"
            hours > 0L -> "${hours}h"
            minutes > 0L && seconds > 0L && totalSeconds < 300L -> "${minutes}m ${seconds}s"
            minutes > 0L -> "${minutes}m"
            else -> "${seconds}s"
        }
    }
}
