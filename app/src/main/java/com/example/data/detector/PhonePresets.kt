package com.example.data.detector

import com.example.data.local.PhoneProfileEntity
import kotlin.random.Random

object PhonePresets {

  fun defaultProfiles(): List<PhoneProfileEntity> {
    val baseTime = System.currentTimeMillis()
    return listOf(
      PhoneProfileEntity(
        label = "Samsung Galaxy S24 Ultra",
        brand = "Samsung",
        model = "SM-S928B",
        osVersion = "Android 14",
        userAgent =
          "Mozilla/5.0 (Linux; Android 14; SM-S928B) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.6778.135 Mobile Safari/537.36",
        viewportWidth = 412,
        viewportHeight = 915,
        locale = "en-US",
        cleanSession = true,
        isActive = true,
        isPreset = true,
        createdAt = baseTime,
      ),
      PhoneProfileEntity(
        label = "Google Pixel 9 Pro",
        brand = "Google",
        model = "Pixel 9 Pro",
        osVersion = "Android 15",
        userAgent =
          "Mozilla/5.0 (Linux; Android 15; Pixel 9 Pro) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/132.0.6834.79 Mobile Safari/537.36",
        viewportWidth = 412,
        viewportHeight = 915,
        locale = "en-US",
        cleanSession = true,
        isActive = false,
        isPreset = true,
        createdAt = baseTime - 1L,
      ),
      PhoneProfileEntity(
        label = "iPhone 16 Pro (Safari)",
        brand = "Apple",
        model = "iPhone 16 Pro",
        osVersion = "iOS 18.2",
        userAgent =
          "Mozilla/5.0 (iPhone; CPU iPhone OS 18_2 like Mac OS X) AppleWebKit/605.1.15 (KHTML, like Gecko) Version/18.2 Mobile/15E148 Safari/604.1",
        viewportWidth = 402,
        viewportHeight = 874,
        locale = "en-US",
        cleanSession = true,
        isActive = false,
        isPreset = true,
        createdAt = baseTime - 2L,
      ),
      PhoneProfileEntity(
        label = "Xiaomi 14 (Chrome)",
        brand = "Xiaomi",
        model = "23127PN0CG",
        osVersion = "Android 14",
        userAgent =
          "Mozilla/5.0 (Linux; Android 14; 23127PN0CG) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/130.0.6723.107 Mobile Safari/537.36",
        viewportWidth = 393,
        viewportHeight = 873,
        locale = "en-GB",
        cleanSession = true,
        isActive = false,
        isPreset = true,
        createdAt = baseTime - 3L,
      ),
      PhoneProfileEntity(
        label = "Oppo Reno 12",
        brand = "Oppo",
        model = "CPH2625",
        osVersion = "Android 14",
        userAgent =
          "Mozilla/5.0 (Linux; Android 14; CPH2625) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/129.0.6668.100 Mobile Safari/537.36",
        viewportWidth = 360,
        viewportHeight = 800,
        locale = "en-PK",
        cleanSession = true,
        isActive = false,
        isPreset = true,
        createdAt = baseTime - 4L,
      ),
      PhoneProfileEntity(
        label = "Vivo V30 Pro",
        brand = "Vivo",
        model = "V2319",
        osVersion = "Android 14",
        userAgent =
          "Mozilla/5.0 (Linux; Android 14; V2319) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/128.0.6613.146 Mobile Safari/537.36",
        viewportWidth = 384,
        viewportHeight = 854,
        locale = "en-IN",
        cleanSession = true,
        isActive = false,
        isPreset = true,
        createdAt = baseTime - 5L,
      ),
      PhoneProfileEntity(
        label = "OnePlus 12",
        brand = "OnePlus",
        model = "CPH2581",
        osVersion = "Android 14",
        userAgent =
          "Mozilla/5.0 (Linux; Android 14; CPH2581) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.6778.81 Mobile Safari/537.36",
        viewportWidth = 412,
        viewportHeight = 919,
        locale = "en-US",
        cleanSession = true,
        isActive = false,
        isPreset = true,
        createdAt = baseTime - 6L,
      ),
      PhoneProfileEntity(
        label = "Tecno Spark 20 (Compact)",
        brand = "Tecno",
        model = "KJ5n",
        osVersion = "Android 13",
        userAgent =
          "Mozilla/5.0 (Linux; Android 13; KJ5n) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0.6478.186 Mobile Safari/537.36",
        viewportWidth = 360,
        viewportHeight = 780,
        locale = "en-PK",
        cleanSession = true,
        isActive = false,
        isPreset = true,
        createdAt = baseTime - 7L,
      ),
    )
  }

  fun buildUserAgent(
    brand: String,
    model: String,
    osVersion: String,
    seed: Int = -1,
  ): String {
    val cleanOs = osVersion.trim()
    val cleanModel = model.trim().ifEmpty { "SM-A546B" }
    val chromeMajor =
      if (seed >= 0) 125 + (seed % 10) else Random.nextInt(125, 135)
    val chromePatch =
      if (seed >= 0) 40 + ((seed * 17) % 180) else Random.nextInt(40, 220)
    return if (cleanOs.startsWith("iOS", ignoreCase = true) ||
      brand.equals("Apple", ignoreCase = true)
    ) {
      val iosNum = cleanOs.replace("iOS", "", ignoreCase = true).trim().ifEmpty { "18_1" }
        .replace(".", "_")
      val iosMajor = iosNum.substringBefore("_")
      "Mozilla/5.0 (iPhone; CPU iPhone OS $iosNum like Mac OS X) AppleWebKit/605.1.15 (KHTML, like Gecko) Version/$iosMajor.0 Mobile/15E148 Safari/604.1"
    } else {
      val androidVer = cleanOs.replace("Android", "", ignoreCase = true).trim().ifEmpty { "14" }
      "Mozilla/5.0 (Linux; Android $androidVer; $cleanModel) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/$chromeMajor.0.0.$chromePatch Mobile Safari/537.36"
    }
  }

  private val deviceTemplates =
    listOf(
      // Samsung
      Triple("Samsung", "SM-A556E", 384 to 854),
      Triple("Samsung", "SM-S918B", 412 to 915),
      Triple("Samsung", "SM-A356B", 360 to 800),
      Triple("Samsung", "SM-A155F", 360 to 780),
      Triple("Samsung", "SM-S921B", 384 to 854),
      // Apple
      Triple("Apple", "iPhone 16", 393 to 852),
      Triple("Apple", "iPhone 15 Pro Max", 430 to 932),
      Triple("Apple", "iPhone 14", 390 to 844),
      Triple("Apple", "iPhone 13", 390 to 844),
      Triple("Apple", "iPhone SE", 375 to 667),
      // Xiaomi / Redmi / Poco
      Triple("Xiaomi", "23049PCD8G", 393 to 873),
      Triple("Xiaomi", "24030PN60G", 412 to 915),
      Triple("Redmi", "2312DRA50G", 393 to 851),
      Triple("Redmi", "23117RA68G", 360 to 800),
      Triple("Poco", "2311DRK48G", 393 to 873),
      Triple("Poco", "24069PC21G", 412 to 915),
      // Google
      Triple("Google", "Pixel 9", 412 to 915),
      Triple("Google", "Pixel 8a", 412 to 915),
      Triple("Google", "Pixel 7 Pro", 412 to 892),
      // Oppo / Vivo / Realme / OnePlus
      Triple("Oppo", "CPH2591", 360 to 800),
      Triple("Oppo", "CPH2607", 384 to 854),
      Triple("Vivo", "V2322", 384 to 854),
      Triple("Vivo", "V2337", 393 to 873),
      Triple("Realme", "RMX3840", 360 to 800),
      Triple("Realme", "RMX3890", 393 to 873),
      Triple("OnePlus", "NE2215", 412 to 915),
      Triple("OnePlus", "CPH2611", 412 to 919),
      // Tecno / Infinix / Itel
      Triple("Tecno", "CL6", 360 to 800),
      Triple("Tecno", "BG7", 360 to 780),
      Triple("Infinix", "X6833B", 360 to 800),
      Triple("Infinix", "X6851", 384 to 854),
      Triple("Itel", "A665L", 360 to 780),
      // Huawei / Honor
      Triple("Huawei", "ALN-LX9", 393 to 873),
      Triple("Huawei", "FOA-LX9", 360 to 800),
      Triple("Honor", "BVL-N49", 412 to 915),
      Triple("Honor", "ALI-NX1", 393 to 873),
      // Motorola / Nokia / Sony / Asus / Nothing / ZTE / Lenovo
      Triple("Motorola", "moto g84 5G", 393 to 873),
      Triple("Motorola", "XT2403-2", 412 to 915),
      Triple("Nokia", "TA-1582", 360 to 800),
      Triple("Sony", "XQ-DQ72", 384 to 854),
      Triple("Asus", "AI2401", 412 to 915),
      Triple("Nothing", "A065", 412 to 915),
      Triple("Nothing", "A142", 393 to 873),
      Triple("ZTE", "Z2350", 384 to 854),
      Triple("Lenovo", "TB350FU", 412 to 915),
    )

  private val locales =
    listOf("en-US", "en-GB", "en-PK", "en-IN", "en-CA", "en-AU", "de-DE", "fr-FR", "es-ES", "pt-BR", "id-ID", "ar-AE")
  private val androidVersions =
    listOf("Android 11", "Android 12", "Android 13", "Android 14", "Android 15")
  private val iosVersions =
    listOf("iOS 16.7", "iOS 17.5", "iOS 17.6", "iOS 18.0", "iOS 18.2")

  fun generateBatchProfiles(count: Int, startingNumber: Int): List<PhoneProfileEntity> {
    if (count <= 0) return emptyList()
    val baseTime = System.currentTimeMillis() - 10_000L
    val templateSize = deviceTemplates.size
    val localeSize = locales.size
    val androidSize = androidVersions.size
    val iosSize = iosVersions.size

    return List(count) { idx ->
      val num = startingNumber + idx + 1
      val (brand, model, dims) = deviceTemplates[(startingNumber + idx) % templateSize]
      val os =
        if (brand == "Apple") {
          iosVersions[(startingNumber + idx) % iosSize]
        } else {
          androidVersions[(startingNumber + idx) % androidSize]
        }
      val locale = locales[(startingNumber + idx * 3) % localeSize]
      PhoneProfileEntity(
        label = "$brand $model #$num",
        brand = brand,
        model = model,
        osVersion = os,
        userAgent = buildUserAgent(brand, model, os, seed = num),
        viewportWidth = dims.first,
        viewportHeight = dims.second,
        locale = locale,
        cleanSession = true,
        isActive = false,
        isPreset = false,
        createdAt = baseTime - idx.toLong(),
      )
    }
  }
}
