package com.promyth74.armax.economy

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "player_profile")
data class PlayerProfileEntity(
    @PrimaryKey val id: Int = 1,
    val callsign: String = "OPERATOR_74",
    val coins: Int = 4500,
    val diamonds: Int = 450,
    val tokens: Int = 120,
    val playerLevel: Int = 12,
    val playerXp: Int = 1850,
    val passTier: Int = 6,
    val passXp: Int = 1420,
    val passXpPerTier: Int = 2500,
    val elitePassUnlocked: Boolean = false,
    val matchesPlayed: Int = 18,
    val wins: Int = 7,
    val kills: Int = 142,
    val headshots: Int = 38,
    val deaths: Int = 41,
    val equippedPrimaryId: String = "ar_m416",
    val equippedSidearmId: String = "pt_deagle",
    val equippedBlasterId: String = "ar_m416",
    val equippedSkinId: String = "skin_obsidian",
    val equippedCharmId: String = "charm_wing",
    val equippedTagCardId: String = "tag_promyth74",
)

@Entity(tableName = "owned_items")
data class OwnedItemEntity(
    @PrimaryKey val itemId: String,
    val category: String,
    val rarity: String,
    val unlockedAtEpochMs: Long = System.currentTimeMillis(),
)

@Entity(tableName = "challenge_progress")
data class ChallengeProgressEntity(
    @PrimaryKey val challengeId: String,
    val period: String,
    val title: String,
    val progress: Int,
    val target: Int,
    val rewardXp: Int,
    val rewardCoins: Int,
    val rewardTokens: Int,
    val claimed: Boolean = false,
)

@Entity(tableName = "pass_claims", primaryKeys = ["tier", "track"])
data class PassClaimEntity(
    val tier: Int,
    val track: String,
    val claimedAtEpochMs: Long = System.currentTimeMillis(),
)

@Dao
interface ArmaxEconomyDao {
    @Query("SELECT * FROM player_profile WHERE id = 1")
    fun observeProfile(): Flow<PlayerProfileEntity?>

    @Query("SELECT * FROM player_profile WHERE id = 1")
    suspend fun getProfileOnce(): PlayerProfileEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertProfile(profile: PlayerProfileEntity)

    @Query("SELECT * FROM owned_items")
    fun observeOwnedItems(): Flow<List<OwnedItemEntity>>

    @Query("SELECT itemId FROM owned_items")
    suspend fun getOwnedItemIdsOnce(): List<String>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertOwnedItem(item: OwnedItemEntity)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertOwnedItems(items: List<OwnedItemEntity>)

    @Query("SELECT * FROM challenge_progress")
    fun observeChallenges(): Flow<List<ChallengeProgressEntity>>

    @Query("SELECT * FROM challenge_progress WHERE challengeId = :id")
    suspend fun getChallengeOnce(id: String): ChallengeProgressEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertChallenge(challenge: ChallengeProgressEntity)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertChallenges(challenges: List<ChallengeProgressEntity>)

    @Query("SELECT * FROM pass_claims")
    fun observePassClaims(): Flow<List<PassClaimEntity>>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertPassClaim(claim: PassClaimEntity)

    @Query("SELECT COUNT(*) FROM pass_claims WHERE tier = :tier AND track = :track")
    suspend fun isTierClaimed(tier: Int, track: String): Int
}

@Database(
    entities = [
        PlayerProfileEntity::class,
        OwnedItemEntity::class,
        ChallengeProgressEntity::class,
        PassClaimEntity::class,
    ],
    version = 1,
    exportSchema = false,
)
abstract class ArmaxDatabase : RoomDatabase() {
    abstract fun economyDao(): ArmaxEconomyDao

    companion object {
        @Volatile
        private var instance: ArmaxDatabase? = null

        fun getInstance(context: Context): ArmaxDatabase {
            return instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    ArmaxDatabase::class.java,
                    "armax_offline_economy.db",
                ).fallbackToDestructiveMigration().build().also { instance = it }
            }
        }
    }
}
