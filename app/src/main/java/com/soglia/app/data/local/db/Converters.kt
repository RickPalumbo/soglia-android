package com.soglia.app.data.local.db

import androidx.room.TypeConverter
import com.soglia.app.core.model.AppGroupPreset
import com.soglia.app.core.model.ProtectionLevel
import com.soglia.app.core.model.RuleType
import com.soglia.app.core.model.UnlockSource
import com.soglia.app.core.model.WellnessReminderIcon
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

class SogliaTypeConverters {
    private val json = Json { ignoreUnknownKeys = true }

    @TypeConverter
    fun fromProtectionLevel(value: ProtectionLevel): String = value.name

    @TypeConverter
    fun toProtectionLevel(value: String): ProtectionLevel =
        runCatching { ProtectionLevel.valueOf(value) }.getOrDefault(ProtectionLevel.STANDARD)

    @TypeConverter
    fun fromRuleType(value: RuleType): String = value.name

    @TypeConverter
    fun toRuleType(value: String): RuleType =
        runCatching { RuleType.valueOf(value) }.getOrDefault(RuleType.SCHEDULE)

    @TypeConverter
    fun fromAppGroupPreset(value: AppGroupPreset): String = value.name

    @TypeConverter
    fun toAppGroupPreset(value: String): AppGroupPreset =
        runCatching { AppGroupPreset.valueOf(value) }.getOrDefault(AppGroupPreset.CUSTOM)

    @TypeConverter
    fun fromUnlockSource(value: UnlockSource): String = value.name

    @TypeConverter
    fun toUnlockSource(value: String): UnlockSource =
        runCatching { UnlockSource.valueOf(value) }.getOrDefault(UnlockSource.LIGHT_PAUSE)

    @TypeConverter
    fun fromWellnessIcon(value: WellnessReminderIcon): String = value.name

    @TypeConverter
    fun toWellnessIcon(value: String): WellnessReminderIcon =
        runCatching { WellnessReminderIcon.valueOf(value) }.getOrDefault(WellnessReminderIcon.CUSTOM)

    @TypeConverter
    fun fromStringSet(value: Set<String>): String = json.encodeToString(value.toList())

    @TypeConverter
    fun toStringSet(value: String): Set<String> =
        runCatching { json.decodeFromString<List<String>>(value).toSet() }.getOrDefault(emptySet())
}
