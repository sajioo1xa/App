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
  @Query("SELECT * FROM phone_profiles ORDER BY isActive DESC, createdAt DESC, id ASC")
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

  @Transaction
  suspend fun insertAllChunked(profiles: List<PhoneProfileEntity>, chunkSize: Int = 500) {
    profiles.chunked(chunkSize).forEach { chunk ->
      insertAll(chunk)
    }
  }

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

  @Query("UPDATE phone_profiles SET assignedProxyId = :proxyId WHERE id = :phoneId")
  suspend fun assignProxyToPhone(phoneId: Long, proxyId: Long?)

  @Query("UPDATE phone_profiles SET assignedProxyId = NULL WHERE assignedProxyId = :proxyId")
  suspend fun clearAssignedProxy(proxyId: Long)

  @Query("DELETE FROM phone_profiles WHERE id = :id")
  suspend fun deleteById(id: Long)
}

@Dao
interface ProxyDao {
  @Query("SELECT * FROM proxies ORDER BY isActive DESC, createdAt DESC")
  fun observeAll(): Flow<List<ProxyEntity>>

  @Query("SELECT * FROM proxies WHERE isActive = 1 LIMIT 1")
  fun observeActive(): Flow<ProxyEntity?>

  @Query("SELECT * FROM proxies WHERE isActive = 1 LIMIT 1")
  suspend fun getActive(): ProxyEntity?

  @Query("SELECT * FROM proxies WHERE id = :id LIMIT 1")
  suspend fun getById(id: Long): ProxyEntity?

  @Query("SELECT * FROM proxies WHERE mode = :mode ORDER BY createdAt ASC")
  suspend fun getByMode(mode: String): List<ProxyEntity>

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun insert(proxy: ProxyEntity): Long

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun insertAll(proxies: List<ProxyEntity>)

  @Transaction
  suspend fun insertAllChunked(proxies: List<ProxyEntity>, chunkSize: Int = 500) {
    proxies.chunked(chunkSize).forEach { chunk ->
      insertAll(chunk)
    }
  }

  @Update
  suspend fun update(proxy: ProxyEntity)

  @Query("UPDATE proxies SET isActive = 0")
  suspend fun clearActive()

  @Query("UPDATE proxies SET isActive = 1 WHERE id = :id")
  suspend fun markActive(id: Long)

  @Transaction
  suspend fun setActive(id: Long) {
    clearActive()
    markActive(id)
  }

  @Query("UPDATE proxies SET isUsed = 1, usedAt = :usedAt, usedByPhoneLabel = :phoneLabel WHERE id = :proxyId")
  suspend fun markUsed(proxyId: Long, phoneLabel: String, usedAt: Long)

  @Query("DELETE FROM proxies WHERE id = :id")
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
