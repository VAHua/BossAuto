package io.github.vahuaer.bosshelper.data.dao

import androidx.room.*
import io.github.vahuaer.bosshelper.data.entity.*
import kotlinx.coroutines.flow.Flow

@Dao
interface BossDao {
    @Query("SELECT * FROM delivery_logs ORDER BY timestamp DESC LIMIT 300")
    fun getLogs(): Flow<List<DeliveryLogEntity>>

    @Query("SELECT * FROM delivery_logs ORDER BY timestamp DESC LIMIT 300")
    fun getLogsSync(): List<DeliveryLogEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertLog(log: DeliveryLogEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    fun insertLogSync(log: DeliveryLogEntity)

    @Query("DELETE FROM delivery_logs")
    suspend fun clearLogs()

    @Query("SELECT * FROM stats WHERE id = 1")
    fun getStats(): Flow<StatsEntity?>

    @Query("SELECT * FROM stats WHERE id = 1")
    fun getStatsSync(): StatsEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun updateStats(stats: StatsEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    fun updateStatsSync(stats: StatsEntity)

    @Query("SELECT companyName FROM black_companies")
    fun getBlackCompanies(): Flow<List<String>>

    @Query("SELECT companyName FROM black_companies")
    fun getBlackCompaniesSync(): List<String>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun addBlackCompany(company: BlackCompanyEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    fun addBlackCompanySync(company: BlackCompanyEntity)

    @Query("DELETE FROM black_companies WHERE companyName = :name")
    suspend fun removeBlackCompany(name: String)

    @Query("SELECT jobKey FROM delivered_jobs")
    fun getDeliveredJobKeysSync(): List<String>

    @Query("SELECT * FROM delivered_jobs ORDER BY timestamp DESC LIMIT 100")
    fun getDeliveredJobs(): Flow<List<DeliveredJobEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    fun insertDeliveredJobSync(job: DeliveredJobEntity)

    @Query("DELETE FROM delivered_jobs")
    suspend fun clearDeliveredJobs()

    @Query("SELECT * FROM config_profiles")
    fun getProfiles(): Flow<List<ConfigProfileEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun saveProfile(profile: ConfigProfileEntity)

    @Query("DELETE FROM config_profiles WHERE profileName = :name")
    suspend fun deleteProfile(name: String)

    // ==================== 简历 ====================
    @Query("SELECT * FROM resumes ORDER BY isDefault DESC, updatedAt DESC")
    fun getResumes(): Flow<List<ResumeEntity>>

    @Query("SELECT * FROM resumes ORDER BY isDefault DESC, updatedAt DESC")
    fun getResumesSync(): List<ResumeEntity>

    @Query("SELECT * FROM resumes WHERE id = :id LIMIT 1")
    fun getResumeByIdSync(id: Long): ResumeEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertResume(resume: ResumeEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    fun insertResumeSync(resume: ResumeEntity): Long

    @Query("UPDATE resumes SET isDefault = 0")
    fun clearDefaultResumeSync()

    @Query("UPDATE resumes SET isDefault = 1 WHERE id = :id")
    fun markDefaultResumeSync(id: Long)

    @Query("DELETE FROM resumes WHERE id = :id")
    suspend fun deleteResume(id: Long)

    // ==================== 投递记录 / 分析 ====================
    @Query("SELECT * FROM delivery_records ORDER BY timestamp DESC LIMIT 1000")
    fun getDeliveryRecords(): Flow<List<DeliveryRecordEntity>>

    @Query("SELECT * FROM delivery_records ORDER BY timestamp DESC LIMIT 1000")
    fun getDeliveryRecordsSync(): List<DeliveryRecordEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    fun insertDeliveryRecordSync(record: DeliveryRecordEntity): Long

    @Query(
        "UPDATE delivery_records SET status = :status, note = :note, statusUpdatedAt = :updatedAt " +
            "WHERE (:friendId != '' AND friendId = :friendId) " +
            "OR (:companyName != '' AND companyName = :companyName)"
    )
    fun updateDeliveryStatusSync(
        friendId: String,
        companyName: String,
        status: String,
        note: String,
        updatedAt: Long
    )

    @Query("SELECT DISTINCT companyName FROM delivered_jobs WHERE companyName != ''")
    fun getDeliveredCompanyNamesSync(): List<String>

    // ==================== 聊天记录 ====================
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    fun insertChatMessageSync(message: ChatMessageEntity): Long

    @Query(
        "SELECT * FROM chat_messages " +
            "WHERE (:friendId != '' AND friendId = :friendId) " +
            "OR (:companyName != '' AND companyName = :companyName) " +
            "ORDER BY timestamp DESC LIMIT :limit"
    )
    fun getRecentChatMessagesSync(
        friendId: String,
        companyName: String,
        limit: Int
    ): List<ChatMessageEntity>

    @Query(
        "DELETE FROM chat_messages WHERE id NOT IN " +
            "(SELECT id FROM chat_messages ORDER BY timestamp DESC LIMIT 500)"
    )
    fun trimChatMessagesSync()
}
