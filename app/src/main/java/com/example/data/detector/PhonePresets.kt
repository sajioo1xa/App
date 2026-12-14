package com.example.data.detector

import com.example.data.local.PhoneProfileEntity
import kotlin.random.Random

object PhonePresets {

  fun defaultProfiles(): List<PhoneProfileEntity> =
    listOf(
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
      ),
    )

  fun buildUserAgent(brand: String, model: String, osVersion: String): String {
    val cleanOs = osVersion.trim()
    val cleanModel = model.trim().ifEmpty { "SM-A546B" }
    val chromeMajor = Random.nextInt(126, 134)
    val chromePatch = Random.nextInt(50, 210)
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
      Triple("Samsung", "SM-A556E", 384 to 854),
      Triple("Samsung", "SM-S918B", 412 to 915),
      Triple("Xiaomi", "23049PCD8G", 393 to 873),
      Triple("Redmi", "2312DRA50G", 393 to 851),
      Triple("Realme", "RMX3840", 360 to 800),
      Triple("Infinix", "X6833B", 360 to 800),
      Triple("Vivo", "V2322", 384 to 854),
      Triple("Oppo", "CPH2591", 360 to 800),
      Triple("Google", "Pixel 8a", 412 to 915),
      Triple("Motorola", "moto g84 5G", 393 to 873),
      Triple("Apple", "iPhone 15", 393 to 852),
      Triple("Apple", "iPhone 14 Pro", 393 to 852),
      Triple("OnePlus", "NE2215", 412 to 915),
      Triple("Nothing", "A065", 412 to 915),
    )

  private val locales = listOf("en-US", "en-GB", "en-PK", "en-IN", "en-CA", "en-AU")
  private val androidVersions = listOf("Android 12", "Android 13", "Android 14", "Android 15")

  fun generateBatchProfiles(count: Int, startingNumber: Int): List<PhoneProfileEntity> {
    return List(count) { idx ->
      val num = startingNumber + idx + 1
      val (brand, model, dims) = deviceTemplates[(startingNumber + idx) % deviceTemplates.size]
      val os =
        if (brand == "Apple") {
          listOf("iOS 17.5", "iOS 18.0", "iOS 18.2").random()
        } else {
          androidVersions.random()
        }
      val locale = locales.random()
      PhoneProfileEntity(
        label = "$brand $model #$num",
        brand = brand,
        model = model,
        osVersion = os,
        userAgent = buildUserAgent(brand, model, os),
        viewportWidth = dims.first,
        viewportHeight = dims.second,
        locale = locale,
        cleanSession = true,
        isActive = false,
        isPreset = false,
      )
    }
  }
}
