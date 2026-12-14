package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface WebsiteDao {
  @Query("SELECT * FROM websites ORDER BY createdAt DESC")
  fun observeAll(): Flow<List<WebsiteEntity>>

  @Query("SELECT * FROM websites WHERE id = :id LIMIT 1")
  suspend fun getById(id: Long): WebsiteEntity?

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun insert(website: WebsiteEntity): Long

  @Update
  suspend fun update(website: WebsiteEntity)

  @Query("DELETE FROM websites WHERE id = :id")
  suspend fun deleteById(id: Long)
}

@Dao
interface PhoneProfileDao {
  @Query("SELECT * FROM phone_profiles ORDER BY isActive DESC, createdAt DESC")
  fun observeAll(): Flow<List<PhoneProfileEntity>>

  @Query("SELECT * FROM phone_profiles WHERE isActive = 1 LIMIT 1")
  fun observeActive(): Flow<PhoneProfileEntity?>

  @Query("SELECT * FROM phone_profiles WHERE isActive = 1 LIMIT 1")
  suspend fun getActive(): PhoneProfileEntity?

  @Query("SELECT COUNT(*) FROM phone_profiles")
  suspend fun count(): Int

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun insert(profile: PhoneProfileEntity): Long

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun insertAll(profiles: List<PhoneProfileEntity>)

  @Update
  suspend fun update(profile: PhoneProfileEntity)

  @Query("UPDATE phone_profiles SET isActive = 0")
  suspend fun clearActive()

  @Query("UPDATE phone_profiles SET isActive = 1 WHERE id = :id")
  suspend fun markActive(id: Long)

  @Transaction
  suspend fun setActive(id: Long) {
    clearActive()
    markActive(id)
  }

  @Query("DELETE FROM phone_profiles WHERE id = :id")
  suspend fun deleteById(id: Long)
}

@Dao
interface ScanLogDao {
  @Query("SELECT * FROM scan_logs ORDER BY checkedAt DESC LIMIT 200")
  fun observeAll(): Flow<List<ScanLogEntity>>

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun insert(log: ScanLogEntity): Long

  @Query("DELETE FROM scan_logs")
  suspend fun clearAll()

  @Query("DELETE FROM scan_logs WHERE id = :id")
  suspend fun deleteById(id: Long)
}
