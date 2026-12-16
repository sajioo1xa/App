package com.example.data.detector

import com.example.data.local.PhoneProfileEntity
import kotlin.random.Random

object PhonePresets {

  fun isDesktopProfile(phone: PhoneProfileEntity): Boolean =
    isDesktopOsOrUa(
      osVersion = phone.osVersion,
      userAgent = phone.userAgent,
      viewportWidth = phone.viewportWidth,
    )

  fun isDesktopOsOrUa(
    osVersion: String,
    userAgent: String,
    viewportWidth: Int = 0,
  ): Boolean {
    val os = osVersion.lowercase()
    val ua = userAgent.lowercase()
    return viewportWidth >= 1024 ||
      os.startsWith("windows") ||
      os.startsWith("macos") ||
      os.startsWith("mac os") ||
      os.startsWith("linux") ||
      os.startsWith("chromeos") ||
      ua.contains("windows nt") ||
      ua.contains("macintosh") ||
      ua.contains("x11; linux")
  }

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
        label = "Windows 11 Desktop (Chrome)",
        brand = "Windows",
        model = "Desktop Chrome",
        osVersion = "Windows 11",
        userAgent =
          "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/133.0.6943.127 Safari/537.36",
        viewportWidth = 1920,
        viewportHeight = 1080,
        locale = "en-US",
        cleanSession = true,
        isActive = false,
        isPreset = true,
        createdAt = baseTime - 1L,
      ),
      PhoneProfileEntity(
        label = "MacBook Pro (Safari)",
        brand = "macOS",
        model = "MacBook Pro M3",
        osVersion = "macOS 15.2",
        userAgent =
          "Mozilla/5.0 (Macintosh; Intel Mac OS X 10_15_7) AppleWebKit/605.1.15 (KHTML, like Gecko) Version/18.2 Safari/605.1.15",
        viewportWidth = 1512,
        viewportHeight = 982,
        locale = "en-US",
        cleanSession = true,
        isActive = false,
        isPreset = true,
        createdAt = baseTime - 2L,
      ),
      PhoneProfileEntity(
        label = "Windows 10 PC (Edge)",
        brand = "Windows",
        model = "Desktop Edge",
        osVersion = "Windows 10",
        userAgent =
          "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/132.0.0.0 Safari/537.36 Edg/132.0.2957.140",
        viewportWidth = 1366,
        viewportHeight = 768,
        locale = "en-GB",
        cleanSession = true,
        isActive = false,
        isPreset = true,
        createdAt = baseTime - 3L,
      ),
      PhoneProfileEntity(
        label = "Linux Desktop (Firefox)",
        brand = "Linux",
        model = "Ubuntu Firefox",
        osVersion = "Linux x86_64",
        userAgent =
          "Mozilla/5.0 (X11; Linux x86_64; rv:135.0) Gecko/20100101 Firefox/135.0",
        viewportWidth = 1920,
        viewportHeight = 1080,
        locale = "en-US",
        cleanSession = true,
        isActive = false,
        isPreset = true,
        createdAt = baseTime - 4L,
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
        createdAt = baseTime - 5L,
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
        createdAt = baseTime - 6L,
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
        createdAt = baseTime - 7L,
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
        createdAt = baseTime - 8L,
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
        createdAt = baseTime - 9L,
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
        createdAt = baseTime - 10L,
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
        createdAt = baseTime - 11L,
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
    val cleanBrand = brand.trim()
    val cleanModel = model.trim().ifEmpty { "SM-A546B" }
    val s = if (seed >= 0) seed else Random.nextInt(1, 999_999)
    val chromeMajor = 120 + (s % 17) // 120..136
    val chromeBuild = 6100 + ((s * 37) % 997) // prime modulus -> huge period
    val chromePatch = 1 + ((s * 19) % 251) // prime modulus -> coprime with 997
    val firefoxVer = 124 + (s % 13) // 124..136
    val firefoxMinor = (s / 13) % 10
    val safariVer = listOf("16.6", "17.1", "17.3", "17.5", "17.6", "18.0", "18.1", "18.2", "18.3")[s % 9]

    val lowerOs = cleanOs.lowercase()
    val lowerModel = cleanModel.lowercase()
    val lowerBrand = cleanBrand.lowercase()

    if (lowerOs.startsWith("windows") || lowerBrand == "windows") {
      val winToken = "Windows NT 10.0; Win64; x64"
      return when {
        lowerModel.contains("edge") ->
          "Mozilla/5.0 ($winToken) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/$chromeMajor.0.$chromeBuild.$chromePatch Safari/537.36 Edg/$chromeMajor.0.${2600 + ((s * 29) % 499)}.$chromePatch"
        lowerModel.contains("firefox") && s % 3 != 0 ->
          "Mozilla/5.0 ($winToken; rv:$firefoxVer.$firefoxMinor) Gecko/20100101 Firefox/$firefoxVer.$firefoxMinor"
        else ->
          "Mozilla/5.0 ($winToken) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/$chromeMajor.0.$chromeBuild.$chromePatch Safari/537.36"
      }
    }

    if (lowerOs.startsWith("macos") || lowerOs.startsWith("mac os") || lowerBrand == "macos") {
      val macOsToken =
        listOf(
          "Macintosh; Intel Mac OS X 10_15_7",
          "Macintosh; Intel Mac OS X 14_6_1",
          "Macintosh; Intel Mac OS X 14_7_2",
          "Macintosh; Intel Mac OS X 13_6_9",
          "Macintosh; Intel Mac OS X 15_1_0",
          "Macintosh; Intel Mac OS X 15_2_0",
        )[s % 6]
      return when {
        lowerModel.contains("safari") && s % 4 == 0 ->
          "Mozilla/5.0 ($macOsToken) AppleWebKit/605.1.${15 + ((s / 6) % 35)} (KHTML, like Gecko) Version/$safariVer Safari/605.1.${15 + ((s / 6) % 35)}"
        lowerModel.contains("firefox") && s % 3 == 0 ->
          "Mozilla/5.0 ($macOsToken; rv:$firefoxVer.$firefoxMinor) Gecko/20100101 Firefox/$firefoxVer.$firefoxMinor"
        else ->
          "Mozilla/5.0 ($macOsToken) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/$chromeMajor.0.$chromeBuild.$chromePatch Safari/537.36"
      }
    }

    if (lowerOs.startsWith("linux") || lowerBrand == "linux") {
      val linuxToken =
        listOf("X11; Linux x86_64", "X11; Ubuntu; Linux x86_64", "X11; Fedora; Linux x86_64")[s % 3]
      return if (lowerModel.contains("firefox") && s % 3 != 0) {
        "Mozilla/5.0 ($linuxToken; rv:$firefoxVer.$firefoxMinor) Gecko/20100101 Firefox/$firefoxVer.$firefoxMinor"
      } else {
        "Mozilla/5.0 ($linuxToken) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/$chromeMajor.0.$chromeBuild.$chromePatch Safari/537.36"
      }
    }

    return if (lowerOs.startsWith("ios") || cleanBrand.equals("Apple", ignoreCase = true)) {
      val iosNum = cleanOs.replace("iOS", "", ignoreCase = true).trim().ifEmpty { "18_2" }
        .replace(".", "_")
      val iosMajor = iosNum.substringBefore("_")
      if (s % 2 == 0) {
        "Mozilla/5.0 (iPhone; CPU iPhone OS $iosNum like Mac OS X) AppleWebKit/605.1.15 (KHTML, like Gecko) CriOS/$chromeMajor.0.$chromeBuild.$chromePatch Mobile/15E148 Safari/604.1"
      } else {
        val webkitSub = 100 + ((s * 43) % 899)
        "Mozilla/5.0 (iPhone; CPU iPhone OS $iosNum like Mac OS X) AppleWebKit/605.1.15 (KHTML, like Gecko) Version/$iosMajor.${s % 5} Mobile/15E$webkitSub Safari/604.1"
      }
    } else {
      val androidVer = cleanOs.replace("Android", "", ignoreCase = true).trim().ifEmpty { "14" }
      "Mozilla/5.0 (Linux; Android $androidVer; $cleanModel) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/$chromeMajor.0.$chromeBuild.$chromePatch Mobile Safari/537.36"
    }
  }

  /**
   * Produces a fresh per-session User-Agent variation for the given profile so every automation
   * session or inspector run receives a unique browser build/patch signature while preserving its
   * device class (Mobile vs Desktop), OS, and browser family.
   */
  fun withUniqueSessionUserAgent(
    profile: PhoneProfileEntity,
    random: Random = Random,
  ): PhoneProfileEntity {
    val ua = profile.userAgent
    val updatedUa =
      when {
        ua.contains("Chrome/") -> {
          val build = random.nextInt(6260, 7050)
          val patch = random.nextInt(12, 245)
          val replacedChrome =
            ua.replace(Regex("""Chrome/(\d+)\.\d+\.\d+\.\d+""")) { match ->
              "Chrome/${match.groupValues[1]}.0.$build.$patch"
            }
          if (replacedChrome.contains("Edg/")) {
            replacedChrome.replace(Regex("""Edg/(\d+)\.\d+\.\d+\.\d+""")) { match ->
              "Edg/${match.groupValues[1]}.0.${random.nextInt(2700, 3050)}.${random.nextInt(15, 210)}"
            }
          } else {
            replacedChrome
          }
        }
        ua.contains("Firefox/") -> {
          val ffVer = random.nextInt(127, 137)
          val minor = random.nextInt(0, 4)
          ua
            .replace(Regex("""rv:\d+\.\d+"""), "rv:$ffVer.0")
            .replace(Regex("""Firefox/\d+\.\d+"""), "Firefox/$ffVer.$minor")
        }
        ua.contains("Mobile/") -> {
          ua.replace(Regex("""Mobile/15E\d+"""), "Mobile/15E${random.nextInt(140, 198)}")
        }
        else -> ua
      }
    return profile.copy(userAgent = updatedUa)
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

  private val desktopTemplates =
    listOf(
      // Windows Chrome / Edge / Firefox
      Triple("Windows", "Win11 Chrome PC", 1920 to 1080),
      Triple("Windows", "Win11 Edge Laptop", 1536 to 864),
      Triple("Windows", "Win10 Chrome PC", 1366 to 768),
      Triple("Windows", "Win11 Firefox PC", 1920 to 1080),
      Triple("Windows", "ThinkPad Chrome", 1440 to 900),
      Triple("Windows", "Dell XPS Edge", 2560 to 1440),
      Triple("Windows", "Win10 Firefox PC", 1280 to 720),
      // macOS Safari / Chrome / Firefox
      Triple("macOS", "MacBook Pro Safari", 1512 to 982),
      Triple("macOS", "MacBook Air Chrome", 1440 to 900),
      Triple("macOS", "iMac 24 Safari", 2560 to 1440),
      Triple("macOS", "Mac Mini Chrome", 1920 to 1080),
      Triple("macOS", "MacBook Pro Firefox", 1728 to 1117),
      // Linux Chrome / Firefox
      Triple("Linux", "Ubuntu Chrome PC", 1920 to 1080),
      Triple("Linux", "Ubuntu Firefox PC", 1600 to 900),
      Triple("Linux", "Fedora Chrome Workstation", 1366 to 768),
      Triple("Linux", "Debian Firefox Desktop", 1280 to 800),
    )

  private val locales =
    listOf("en-US", "en-GB", "en-PK", "en-IN", "en-CA", "en-AU", "de-DE", "fr-FR", "es-ES", "pt-BR", "id-ID", "ar-AE")
  private val androidVersions =
    listOf("Android 11", "Android 12", "Android 13", "Android 14", "Android 15")
  private val iosVersions =
    listOf("iOS 16.7", "iOS 17.5", "iOS 17.6", "iOS 18.0", "iOS 18.2")
  private val windowsVersions = listOf("Windows 10", "Windows 11")
  private val macOsVersions = listOf("macOS 13.6", "macOS 14.7", "macOS 15.2")
  private val linuxVersions = listOf("Linux x86_64", "Linux Ubuntu")

  fun generateBatchProfiles(count: Int, startingNumber: Int): List<PhoneProfileEntity> {
    if (count <= 0) return emptyList()
    val baseTime = System.currentTimeMillis() - 10_000L
    val mobileSize = deviceTemplates.size
    val desktopSize = desktopTemplates.size
    val localeSize = locales.size

    return List(count) { idx ->
      val num = startingNumber + idx + 1
      // Mix ~70% Mobile + ~30% Desktop profiles across generated pool
      val spawnDesktop = ((startingNumber + idx) % 10) in listOf(2, 5, 8)
      val (brand, model, dims) =
        if (spawnDesktop) {
          desktopTemplates[(startingNumber + idx) % desktopSize]
        } else {
          deviceTemplates[(startingNumber + idx) % mobileSize]
        }
      val os =
        when (brand) {
          "Apple" -> iosVersions[(startingNumber + idx) % iosVersions.size]
          "Windows" -> windowsVersions[(startingNumber + idx) % windowsVersions.size]
          "macOS" -> macOsVersions[(startingNumber + idx) % macOsVersions.size]
          "Linux" -> linuxVersions[(startingNumber + idx) % linuxVersions.size]
          else -> androidVersions[(startingNumber + idx) % androidVersions.size]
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

  fun generateDesktopProfiles(count: Int, startingNumber: Int): List<PhoneProfileEntity> {
    if (count <= 0) return emptyList()
    val baseTime = System.currentTimeMillis() - 20_000L
    val desktopSize = desktopTemplates.size
    val localeSize = locales.size
    return List(count) { idx ->
      val num = startingNumber + idx + 1
      val (brand, model, dims) = desktopTemplates[(startingNumber + idx) % desktopSize]
      val os =
        when (brand) {
          "Windows" -> windowsVersions[(startingNumber + idx) % windowsVersions.size]
          "macOS" -> macOsVersions[(startingNumber + idx) % macOsVersions.size]
          else -> linuxVersions[(startingNumber + idx) % linuxVersions.size]
        }
      val locale = locales[(startingNumber + idx * 5) % localeSize]
      PhoneProfileEntity(
        label = "$brand $model #$num",
        brand = brand,
        model = model,
        osVersion = os,
        userAgent = buildUserAgent(brand, model, os, seed = num * 7 + idx),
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
