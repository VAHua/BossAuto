package io.github.vahuaer.bosshelper.data.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "delivery_logs")
data class DeliveryLogEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val timestamp: Long,
    val type: String, // INFO, SUCCESS, WARN, ERROR, SKIP
    val message: String
)

@Entity(tableName = "stats")
data class StatsEntity(
    @PrimaryKey val id: Int = 1,
    val scanCount: Int = 0,
    val matchCount: Int = 0,
    val successCount: Int = 0,
    val skipCount: Int = 0,
    val failCount: Int = 0,
    val todaySuccessCount: Int = 0,
    val lastResetDate: String = ""
)

@Entity(tableName = "black_companies")
data class BlackCompanyEntity(
    @PrimaryKey val companyName: String
)

@Entity(tableName = "delivered_jobs")
data class DeliveredJobEntity(
    @PrimaryKey val jobKey: String,
    val jobTitle: String,
    val companyName: String,
    val salary: String,
    val region: String,
    val timestamp: Long
)

@Entity(tableName = "config_profiles")
data class ConfigProfileEntity(
    @PrimaryKey val profileName: String,
    val includeKeywords: String,
    val excludeKeywords: String,
    val detailIncludeKeywords: String,
    val detailExcludeKeywords: String,
    val targetRegions: String,
    val minSalary: String,
    val maxSalary: String,
    val maxDaily: String,
    val minDelayMs: String,
    val maxDelayMs: String,
    val recruiterStatuses: String = ""
)

@Entity(tableName = "resumes")
data class ResumeEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val fileName: String = "",
    val fileType: String = "",
    val rawText: String,
    val coreSkills: String = "",
    val workExperience: String = "",
    val education: String = "",
    val summary: String = "",
    val targetJobKeywords: String = "",
    val isDefault: Boolean = false,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "delivery_records")
data class DeliveryRecordEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val jobKey: String,
    val jobTitle: String,
    val companyName: String,
    val salary: String = "",
    val region: String = "",
    val timestamp: Long = System.currentTimeMillis(),
    val status: String = "delivered", // delivered, rejected, declined, interview, send_resume, replied
    val note: String = "",
    val resumeName: String = "",
    val friendId: String = "",
    val jobId: String = "",
    val statusUpdatedAt: Long = 0L
)

@Entity(tableName = "chat_messages")
data class ChatMessageEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val friendId: String = "",
    val companyName: String = "",
    val jobTitle: String = "",
    val role: String, // me / hr
    val content: String,
    val timestamp: Long = System.currentTimeMillis()
)
