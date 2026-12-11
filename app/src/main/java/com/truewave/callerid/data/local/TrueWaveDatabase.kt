package com.truewave.callerid.data.local

import androidx.room.*
import kotlinx.coroutines.flow.Flow
import kotlinx.serialization.Serializable

@Entity(tableName = "caller_cache")
@Serializable
data class CallerCacheEntity(
    @PrimaryKey val normalizedNumber: String,
    val displayName: String,
    val altName: String = "",
    val spamScore: Int = 0,
    val spamReportsCount: Int = 0,
    val spamType: String = "",
    val carrier: String = "",
    val region: String = "",
    val numberType: String = "UNKNOWN",
    val tagsCsv: String = "",
    val isVerified: Boolean = false,
    val isBusiness: Boolean = false,
    val email: String = "",
    val avatarUrl: String = "",
    val source: String = "CACHE",
    val verdict: String = "SAFE",
    val fetchedAtEpochMs: Long = System.currentTimeMillis()
)

@Entity(tableName = "custom_tags")
@Serializable
data class CustomTagEntity(
    @PrimaryKey val normalizedNumber: String,
    val customNickname: String = "",
    val customNote: String = "",
    val isBlocked: Boolean = false,
    val isVip: Boolean = false,
    val markedSpamOverride: Boolean? = null, // true = forced spam, false = forced safe, null = none
    val updatedAtMs: Long = System.currentTimeMillis()
)

@Entity(tableName = "block_rules")
@Serializable
data class BlockRuleEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val pattern: String,
    val matchType: String,
    val action: String,
    val label: String = "",
    val enabled: Boolean = true,
    val createdAtMs: Long = System.currentTimeMillis()
)

@Entity(tableName = "call_insights")
@Serializable
data class CallInsightEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val normalizedNumber: String,
    val displayLabel: String,
    val timestampMs: Long,
    val wasBlocked: Boolean,
    val wasSpam: Boolean,
    val wasCacheHit: Boolean,
    val simSlot: Int = 0,
    val reason: String = ""
)

@Entity(tableName = "search_history")
data class SearchHistoryEntity(
    @PrimaryKey val normalizedNumber: String,
    val displayName: String,
    val searchedAtMs: Long = System.currentTimeMillis()
)

@Dao
interface CallerCacheDao {
    @Query("SELECT * FROM caller_cache WHERE normalizedNumber = :number LIMIT 1")
    suspend fun get(number: String): CallerCacheEntity?

    @Query("SELECT * FROM caller_cache ORDER BY fetchedAtEpochMs DESC")
    fun observeAll(): Flow<List<CallerCacheEntity>>

    @Query("SELECT * FROM caller_cache")
    suspend fun getAll(): List<CallerCacheEntity>

    @Query("SELECT COUNT(*) FROM caller_cache")
    fun observeCount(): Flow<Int>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: CallerCacheEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(entities: List<CallerCacheEntity>)

    @Query("DELETE FROM caller_cache")
    suspend fun clearAll()

    @Query("DELETE FROM caller_cache WHERE fetchedAtEpochMs < :cutoffMs")
    suspend fun deleteOlderThan(cutoffMs: Long)
}

@Dao
interface CustomTagDao {
    @Query("SELECT * FROM custom_tags WHERE normalizedNumber = :number LIMIT 1")
    suspend fun get(number: String): CustomTagEntity?

    @Query("SELECT * FROM custom_tags ORDER BY updatedAtMs DESC")
    fun observeAll(): Flow<List<CustomTagEntity>>

    @Query("SELECT * FROM custom_tags")
    suspend fun getAll(): List<CustomTagEntity>

    @Query("SELECT * FROM custom_tags WHERE isBlocked = 1 ORDER BY updatedAtMs DESC")
    fun observeBlocked(): Flow<List<CustomTagEntity>>

    @Query("SELECT * FROM custom_tags WHERE isVip = 1 ORDER BY updatedAtMs DESC")
    fun observeVip(): Flow<List<CustomTagEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: CustomTagEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(entities: List<CustomTagEntity>)

    @Query("DELETE FROM custom_tags WHERE normalizedNumber = :number")
    suspend fun delete(number: String)
}

@Dao
interface BlockRuleDao {
    @Query("SELECT * FROM block_rules ORDER BY createdAtMs DESC")
    fun observeAll(): Flow<List<BlockRuleEntity>>

    @Query("SELECT * FROM block_rules WHERE enabled = 1")
    suspend fun getEnabled(): List<BlockRuleEntity>

    @Query("SELECT * FROM block_rules")
    suspend fun getAll(): List<BlockRuleEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entity: BlockRuleEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(entities: List<BlockRuleEntity>)

    @Query("UPDATE block_rules SET enabled = :enabled WHERE id = :id")
    suspend fun setEnabled(id: Long, enabled: Boolean)

    @Query("DELETE FROM block_rules WHERE id = :id")
    suspend fun delete(id: Long)

    @Query("DELETE FROM block_rules")
    suspend fun clearAll()
}

@Dao
interface CallInsightDao {
    @Query("SELECT * FROM call_insights ORDER BY timestampMs DESC LIMIT 200")
    fun observeRecent(): Flow<List<CallInsightEntity>>

    @Query("SELECT * FROM call_insights WHERE wasBlocked = 1 ORDER BY timestampMs DESC LIMIT 100")
    fun observeBlockedLog(): Flow<List<CallInsightEntity>>

    @Insert
    suspend fun insert(entity: CallInsightEntity)

    @Query("DELETE FROM call_insights")
    suspend fun clearAll()
}

@Dao
interface SearchHistoryDao {
    @Query("SELECT * FROM search_history ORDER BY searchedAtMs DESC LIMIT 20")
    fun observeRecent(): Flow<List<SearchHistoryEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: SearchHistoryEntity)

    @Query("DELETE FROM search_history")
    suspend fun clearAll()
}

@Database(
    entities = [
        CallerCacheEntity::class,
        CustomTagEntity::class,
        BlockRuleEntity::class,
        CallInsightEntity::class,
        SearchHistoryEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class TrueWaveDatabase : RoomDatabase() {
    abstract fun callerCacheDao(): CallerCacheDao
    abstract fun customTagDao(): CustomTagDao
    abstract fun blockRuleDao(): BlockRuleDao
    abstract fun callInsightDao(): CallInsightDao
    abstract fun searchHistoryDao(): SearchHistoryDao
}
