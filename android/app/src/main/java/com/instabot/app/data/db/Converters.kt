package com.instabot.app.data.db

import androidx.room.TypeConverter
import com.instabot.app.data.model.DayStatus
import com.instabot.app.data.model.GoalType
import com.instabot.app.data.model.InstagramSurface

class Converters {
    @TypeConverter
    fun fromGoalType(value: GoalType): String = value.name

    @TypeConverter
    fun toGoalType(value: String): GoalType = try {
        GoalType.valueOf(value)
    } catch (e: Exception) {
        GoalType.REELS_COUNT
    }

    @TypeConverter
    fun fromDayStatus(value: DayStatus): String = value.name

    @TypeConverter
    fun toDayStatus(value: String): DayStatus = try {
        DayStatus.valueOf(value)
    } catch (e: Exception) {
        DayStatus.ACTIVE
    }

    @TypeConverter
    fun fromSurface(value: InstagramSurface): String = value.name

    @TypeConverter
    fun toSurface(value: String): InstagramSurface = try {
        InstagramSurface.valueOf(value)
    } catch (e: Exception) {
        InstagramSurface.UNKNOWN
    }
}
