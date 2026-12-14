package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "websites")
data class WebsiteEntity(
  @PrimaryKey(autoGenerate = true) val id: Long = 0,
  val name: String,
  val url: String,
  val expectedFormats: String = "Banner,Native Banner",
  val expectedZoneKey: String = "",
  val lastStatus: String = "UNCHECKED",
  val lastDetectedCount: Int = 0,
  val lastSummary: String = "Tap Quick Scan or Open & Check Live",
  val lastCheckedAt: Long? = null,
  val createdAt: Long = System.currentTimeMillis(),
)

@Entity(tableName = "phone_profiles")
data class PhoneProfileEntity(
  @PrimaryKey(autoGenerate = true) val id: Long = 0,
  val label: String,
  val brand: String,
  val model: String,
  val osVersion: String,
  val userAgent: String,
  val viewportWidth: Int,
  val viewportHeight: Int,
  val locale: String = "en-US",
  val cleanSession: Boolean = true,
  val isActive: Boolean = false,
  val isPreset: Boolean = false,
  val assignedProxyId: Long? = null,
  val createdAt: Long = System.currentTimeMillis(),
)

@Entity(tableName = "proxies")
data class ProxyEntity(
  @PrimaryKey(autoGenerate = true) val id: Long = 0,
  val label: String,
  val mode: String = "ROTATING",
  val protocol: String = "HTTP",
  val host: String,
  val port: Int,
  val username: String = "",
  val password: String = "",
  val stickyDuration: String = "10 min",
  val stickySessionId: String = "",
  val isActive: Boolean = false,
  val isUsed: Boolean = false,
  val usedAt: Long? = null,
  val usedByPhoneLabel: String = "",
  val lastVerifiedIp: String = "",
  val lastCountry: String = "",
  val lastLatencyMs: Long = 0L,
  val lastTestError: String = "",
  val lastTestedAt: Long? = null,
  val createdAt: Long = System.currentTimeMillis(),
)

@Entity(tableName = "scan_logs")
data class ScanLogEntity(
  @PrimaryKey(autoGenerate = true) val id: Long = 0,
  val websiteId: Long? = null,
  val websiteUrl: String,
  val phoneLabel: String,
  val userAgentUsed: String,
  val status: String,
  val scanMode: String,
  val httpCode: Int,
  val loadTimeMs: Long,
  val detectedCount: Int,
  val detectedDetails: String,
  val checkedAt: Long = System.currentTimeMillis(),
  val proxyLabel: String = "Direct",
)
