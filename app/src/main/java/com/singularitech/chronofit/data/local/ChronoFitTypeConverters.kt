package com.singularitech.chronofit.data.local

import androidx.room.TypeConverter

class ChronoFitTypeConverters {
    @TypeConverter
    fun fromAppPolicyType(value: AppPolicyType): String = value.name

    @TypeConverter
    fun toAppPolicyType(value: String): AppPolicyType =
        runCatching { AppPolicyType.valueOf(value) }.getOrDefault(AppPolicyType.EARN_SCREEN_TIME)

    @TypeConverter
    fun fromUnlockStatus(value: UnlockStatus): String = value.name

    @TypeConverter
    fun toUnlockStatus(value: String): UnlockStatus =
        runCatching { UnlockStatus.valueOf(value) }.getOrDefault(UnlockStatus.EXPIRED)

    @TypeConverter
    fun fromSessionResult(value: SessionResult): String = value.name

    @TypeConverter
    fun toSessionResult(value: String): SessionResult =
        runCatching { SessionResult.valueOf(value) }.getOrDefault(SessionResult.INCOMPLETE)
}
