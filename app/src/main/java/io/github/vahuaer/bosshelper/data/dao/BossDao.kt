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
}
