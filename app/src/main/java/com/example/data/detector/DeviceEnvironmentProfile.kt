package com.example.data.detector

import com.example.data.local.PhoneProfileEntity
import java.util.Locale
import java.util.TimeZone
import kotlin.math.abs
import kotlin.random.Random

data class DeviceEnvironment(
  val timezoneId: String,
  val jsTimezoneOffsetMinutes: Int,
  val localeTag: String,
  val acceptLanguage: String,
  val platform: String,
  val vendor: String,
  val isApple: Boolean,
  val viewportWidth: Int,
  val viewportHeight: Int,
  val devicePixelRatio: Int,
  val hardwareConcurrency: Int,
  val deviceMemoryGb: Int,
  val maxTouchPoints: Int,
  val webglVendor: String,
  val webglRenderer: String,
  val noiseSeed: Int,
  val isDesktop: Boolean = false,
  val osFamily: String = "Android",
  val browserBrand: String = "Google Chrome",
  val browserMajorVersion: Int = 132,
  val availWidth: Int = viewportWidth,
  val availHeight: Int = viewportHeight,
  val colorDepth: Int = 24,
  val connectionEffectiveType: String = "4g",
  val connectionDownlinkMbps: Double = 14.2,
  val connectionRttMs: Int = 45,
  val batteryLevel: Double = 0.84,
  val batteryCharging: Boolean = false,
  val canvasNoiseSeed: Int = noiseSeed,
  val audioNoiseSeed: Int = noiseSeed,
  val clientRectsNoise: Double = 0.00012,
  val mediaDeviceHash: String = "adp0001",
  val speechVoices: List<Pair<String, String>> = emptyList(),
)

object DeviceEnvironmentProfile {

  private fun nextSessionSeed(): Long =
    Random.nextLong() xor System.nanoTime()

  fun buildForPhone(
    phone: PhoneProfileEntity,
    proxyCountry: String? = null,
    nowMillis: Long = System.currentTimeMillis(),
    sessionSeed: Long = nextSessionSeed(),
  ): DeviceEnvironment {
    val cleanCountry = proxyCountry?.trim().orEmpty()
    val localeTag = resolveLocaleForRegion(cleanCountry, phone.locale)
    val timezoneId = resolveTimezoneId(cleanCountry, localeTag, phone.id)
    val tz = TimeZone.getTimeZone(timezoneId)
    // JavaScript Date.getTimezoneOffset() is (UTC - local) in minutes.
    val jsOffsetMinutes = -(tz.getOffset(nowMillis) / 60_000)

    val rng = Random(sessionSeed xor (phone.id * 31_337L))
    val isDesktop = PhonePresets.isDesktopProfile(phone)
    val lowerUa = phone.userAgent.lowercase()
    val lowerOs = phone.osVersion.lowercase()
    val lowerBrand = phone.brand.lowercase()

    val osFamily =
      when {
        isDesktop && (lowerOs.startsWith("windows") || lowerBrand == "windows" || lowerUa.contains("windows nt")) ->
          "Windows"
        isDesktop && (lowerOs.startsWith("macos") || lowerOs.startsWith("mac os") || lowerBrand == "macos" || lowerUa.contains("macintosh")) ->
          "macOS"
        isDesktop -> "Linux"
        lowerOs.startsWith("ios") || lowerBrand == "apple" || lowerUa.contains("iphone") -> "iOS"
        else -> "Android"
      }

    val isApple = osFamily == "iOS" || osFamily == "macOS"
    val isFirefox = lowerUa.contains("firefox/")
    val isEdge = lowerUa.contains("edg/")
    val isSafari = !lowerUa.contains("chrome/") && lowerUa.contains("safari/")

    val browserBrand =
      when {
        isEdge -> "Microsoft Edge"
        isFirefox -> "Firefox"
        isSafari -> "Safari"
        else -> "Google Chrome"
      }
    val browserMajorVersion =
      Regex("""(?:Chrome|Edg|Firefox|Version)/(\d+)""")
        .find(phone.userAgent)
        ?.groupValues
        ?.getOrNull(1)
        ?.toIntOrNull()
        ?: 132

    val platform =
      when (osFamily) {
        "Windows" -> "Win32"
        "macOS" -> "MacIntel"
        "Linux" -> "Linux x86_64"
        "iOS" -> "iPhone"
        else -> "Linux armv8l"
      }
    val vendor =
      when {
        isFirefox -> ""
        isApple -> "Apple Computer, Inc."
        else -> "Google Inc."
      }

    val dpr =
      when (osFamily) {
        "macOS" -> if (phone.viewportWidth >= 1500) 2 else listOf(1, 2)[rng.nextInt(2)]
        "Windows", "Linux" -> if (phone.viewportWidth >= 2560) 2 else 1
        "iOS" -> 3
        else -> if (phone.viewportWidth >= 390) 3 else 2
      }
    val cores =
      when {
        isDesktop -> listOf(4, 6, 8, 12, 16)[rng.nextInt(5)]
        osFamily == "iOS" -> listOf(6, 6, 8)[rng.nextInt(3)]
        else -> listOf(6, 8, 8)[rng.nextInt(3)]
      }
    val memGb =
      when {
        isDesktop -> listOf(8, 16, 16, 32)[rng.nextInt(4)]
        osFamily == "iOS" -> listOf(6, 8)[rng.nextInt(2)]
        phone.viewportWidth >= 400 -> listOf(8, 12)[rng.nextInt(2)]
        phone.viewportWidth >= 380 -> 6
        else -> 4
      }
    val maxTouchPoints = if (isDesktop) 0 else 5
    val availHeight =
      when (osFamily) {
        "Windows" -> (phone.viewportHeight - 40).coerceAtLeast(600)
        "macOS" -> (phone.viewportHeight - 25).coerceAtLeast(600)
        "Linux" -> (phone.viewportHeight - 27).coerceAtLeast(600)
        else -> phone.viewportHeight
      }

    val (glVendor, glRenderer) =
      resolveGpuForProfile(
        osFamily = osFamily,
        brand = phone.brand,
        isApple = isApple,
        variantIndex = abs(rng.nextInt()),
      )
    val baseLang = localeTag.substringBefore("-")
    val acceptLang = "$localeTag,$baseLang;q=0.9,en;q=0.8"

    val noiseSeed = (abs(rng.nextInt()) % 899_999) + 100_000
    val canvasNoiseSeed = (abs(rng.nextInt()) % 899_999) + 100_000
    val audioNoiseSeed = (abs(rng.nextInt()) % 899_999) + 100_000
    val clientRectsNoise = (1 + rng.nextInt(99)) * 0.00001
    val downlink = ((if (isDesktop) rng.nextInt(18, 95) else rng.nextInt(6, 48)) + rng.nextDouble()).let {
      (it * 10.0).toInt() / 10.0
    }
    val rtt = if (isDesktop) rng.nextInt(20, 65) else rng.nextInt(35, 110)
    val batteryLevel =
      if (isDesktop && rng.nextInt(100) < 70) 1.0
      else ((rng.nextInt(28, 99)) / 100.0)
    val batteryCharging = if (isDesktop) batteryLevel >= 0.99 || rng.nextBoolean() else rng.nextInt(100) < 25
    val mediaDeviceHash =
      Integer.toHexString(rng.nextInt(0x100000, 0xFFFFFF)) +
        Integer.toHexString(rng.nextInt(0x1000, 0xFFFF))
    val voices = resolveSpeechVoices(osFamily, localeTag, rng)

    return DeviceEnvironment(
      timezoneId = timezoneId,
      jsTimezoneOffsetMinutes = jsOffsetMinutes,
      localeTag = localeTag,
      acceptLanguage = acceptLang,
      platform = platform,
      vendor = vendor,
      isApple = isApple,
      viewportWidth = phone.viewportWidth,
      viewportHeight = phone.viewportHeight,
      devicePixelRatio = dpr,
      hardwareConcurrency = cores,
      deviceMemoryGb = memGb,
      maxTouchPoints = maxTouchPoints,
      webglVendor = glVendor,
      webglRenderer = glRenderer,
      noiseSeed = noiseSeed,
      isDesktop = isDesktop,
      osFamily = osFamily,
      browserBrand = browserBrand,
      browserMajorVersion = browserMajorVersion,
      availWidth = phone.viewportWidth,
      availHeight = availHeight,
      colorDepth = if (isDesktop && osFamily == "macOS") 30 else 24,
      connectionEffectiveType = "4g",
      connectionDownlinkMbps = downlink,
      connectionRttMs = rtt,
      batteryLevel = batteryLevel,
      batteryCharging = batteryCharging,
      canvasNoiseSeed = canvasNoiseSeed,
      audioNoiseSeed = audioNoiseSeed,
      clientRectsNoise = clientRectsNoise,
      mediaDeviceHash = mediaDeviceHash,
      speechVoices = voices,
    )
  }

  fun resolveLocaleForRegion(country: String, fallbackLocale: String): String {
    val c = country.lowercase()
    return when {
      c.contains("united states") || c == "us" || c == "usa" -> "en-US"
      c.contains("united kingdom") || c == "uk" || c == "gb" -> "en-GB"
      c.contains("pakistan") || c == "pk" -> "en-PK"
      c.contains("india") || c == "in" -> "en-IN"
      c.contains("canada") || c == "ca" -> "en-CA"
      c.contains("australia") || c == "au" -> "en-AU"
      c.contains("germany") || c == "de" -> "de-DE"
      c.contains("france") || c == "fr" -> "fr-FR"
      c.contains("spain") || c == "es" -> "es-ES"
      c.contains("brazil") || c == "br" -> "pt-BR"
      c.contains("indonesia") || c == "id" -> "id-ID"
      c.contains("emirates") || c == "ae" || c == "uae" -> "ar-AE"
      c.contains("singapore") || c == "sg" -> "en-SG"
      c.contains("japan") || c == "jp" -> "ja-JP"
      c.contains("netherlands") || c == "nl" -> "nl-NL"
      else -> fallbackLocale.ifBlank { "en-US" }
    }
  }

  fun resolveTimezoneId(country: String, localeTag: String, phoneId: Long = 0L): String {
    val c = country.lowercase()
    return when {
      c.contains("united states") || c == "us" || c == "usa" -> {
        val usZones = listOf("America/New_York", "America/Chicago", "America/Los_Angeles")
        usZones[(phoneId % usZones.size).toInt().coerceAtLeast(0)]
      }
      c.contains("united kingdom") || c == "uk" || c == "gb" -> "Europe/London"
      c.contains("pakistan") || c == "pk" -> "Asia/Karachi"
      c.contains("india") || c == "in" -> "Asia/Kolkata"
      c.contains("canada") || c == "ca" -> "America/Toronto"
      c.contains("australia") || c == "au" -> "Australia/Sydney"
      c.contains("germany") || c == "de" -> "Europe/Berlin"
      c.contains("france") || c == "fr" -> "Europe/Paris"
      c.contains("spain") || c == "es" -> "Europe/Madrid"
      c.contains("brazil") || c == "br" -> "America/Sao_Paulo"
      c.contains("indonesia") || c == "id" -> "Asia/Jakarta"
      c.contains("emirates") || c == "ae" || c == "uae" -> "Asia/Dubai"
      c.contains("singapore") || c == "sg" -> "Asia/Singapore"
      c.contains("japan") || c == "jp" -> "Asia/Tokyo"
      c.contains("netherlands") || c == "nl" -> "Europe/Amsterdam"
      else -> {
        when (localeTag.lowercase()) {
          "en-pk" -> "Asia/Karachi"
          "en-gb" -> "Europe/London"
          "en-in" -> "Asia/Kolkata"
          "en-ca" -> "America/Toronto"
          "en-au" -> "Australia/Sydney"
          "de-de" -> "Europe/Berlin"
          "fr-fr" -> "Europe/Paris"
          "es-es" -> "Europe/Madrid"
          "pt-br" -> "America/Sao_Paulo"
          "id-id" -> "Asia/Jakarta"
          "ar-ae" -> "Asia/Dubai"
          "en-sg" -> "Asia/Singapore"
          "ja-jp" -> "Asia/Tokyo"
          "nl-nl" -> "Europe/Amsterdam"
          else -> "America/New_York"
        }
      }
    }
  }

  private fun resolveGpuForProfile(
    osFamily: String,
    brand: String,
    isApple: Boolean,
    variantIndex: Int,
  ): Pair<String, String> {
    if (osFamily == "macOS") {
      val macGpus =
        listOf(
          "Apple Inc." to "Apple M3 Pro",
          "Apple Inc." to "Apple M2",
          "Apple Inc." to "Apple M1 Max",
          "ATI Technologies Inc." to "AMD Radeon Pro 5500M OpenGL Engine",
        )
      return macGpus[variantIndex % macGpus.size]
    }
    if (osFamily == "Windows") {
      val winGpus =
        listOf(
          "Google Inc. (NVIDIA)" to "ANGLE (NVIDIA, NVIDIA GeForce RTX 4060 Direct3D11 vs_5_0 ps_5_0, D3D11)",
          "Google Inc. (NVIDIA)" to "ANGLE (NVIDIA, NVIDIA GeForce GTX 1660 SUPER Direct3D11 vs_5_0 ps_5_0, D3D11)",
          "Google Inc. (Intel)" to "ANGLE (Intel, Intel(R) Iris(R) Xe Graphics Direct3D11 vs_5_0 ps_5_0, D3D11)",
          "Google Inc. (AMD)" to "ANGLE (AMD, AMD Radeon RX 6700 XT Direct3D11 vs_5_0 ps_5_0, D3D11)",
          "Google Inc. (Intel)" to "ANGLE (Intel, Intel(R) UHD Graphics 770 Direct3D11 vs_5_0 ps_5_0, D3D11)",
        )
      return winGpus[variantIndex % winGpus.size]
    }
    if (osFamily == "Linux") {
      val linuxGpus =
        listOf(
          "Intel" to "Mesa Intel(R) UHD Graphics 630 (CFL GT2)",
          "AMD" to "AMD Radeon Graphics (renoir, LLVM 16.0.6, DRM 3.54)",
          "NVIDIA Corporation" to "NVIDIA GeForce RTX 3060/PCIe/SSE2",
        )
      return linuxGpus[variantIndex % linuxGpus.size]
    }
    if (isApple) return "Apple Inc." to "Apple GPU"
    val b = brand.lowercase()
    return when {
      b in listOf("google", "tecno", "infinix", "itel", "honor") -> {
        val malis = listOf("Mali-G715 MC7", "Mali-G610 MC6", "Mali-G57 MC2")
        "ARM" to malis[variantIndex % malis.size]
      }
      b in listOf("oppo", "vivo", "realme") && variantIndex % 2 == 0 ->
        "ARM" to "Mali-G615 MC6"
      else -> {
        val adrenos = listOf("Adreno (TM) 750", "Adreno (TM) 740", "Adreno (TM) 730", "Adreno (TM) 660")
        "Qualcomm" to adrenos[variantIndex % adrenos.size]
      }
    }
  }

  private fun resolveSpeechVoices(
    osFamily: String,
    localeTag: String,
    rng: Random,
  ): List<Pair<String, String>> {
    val allPool =
      when (osFamily) {
        "Windows" ->
          listOf(
            "Microsoft David - English (United States)" to "en-US",
            "Microsoft Zira - English (United States)" to "en-US",
            "Microsoft Mark - English (United States)" to "en-US",
            "Microsoft Hazel - English (Great Britain)" to "en-GB",
            "Google US English" to "en-US",
          )
        "macOS" ->
          listOf(
            "Samantha" to "en-US",
            "Alex" to "en-US",
            "Daniel" to "en-GB",
            "Karen" to "en-AU",
            "Fred" to "en-US",
          )
        "Linux" ->
          listOf(
            "English (America)" to "en-US",
            "English (Great Britain)" to "en-GB",
            "Google US English" to "en-US",
          )
        "iOS" ->
          listOf(
            "Samantha" to "en-US",
            "Daniel" to "en-GB",
            "Moira" to "en-IE",
            "Rishi" to "en-IN",
          )
        else ->
          listOf(
            "Android Speech Services en-us-x-sfg-local" to "en-US",
            "Android Speech Services en-gb-x-gba-local" to "en-GB",
            "Google US English" to localeTag,
          )
      }
    val takeCount = (2 + rng.nextInt(allPool.size - 1)).coerceIn(1, allPool.size)
    return allPool.shuffled(rng).take(takeCount)
  }

  fun buildEnvironmentInitJs(env: DeviceEnvironment): String {
    val safeTz = env.timezoneId.replace("'", "")
    val safeLocale = env.localeTag.replace("'", "")
    val safeLang = safeLocale.substringBefore("-")
    val safePlatform = env.platform.replace("'", "")
    val safeVendor = env.vendor.replace("'", "")
    val safeGlVendor = env.webglVendor.replace("'", "")
    val safeGlRenderer = env.webglRenderer.replace("'", "")
    val safeOsFamily = env.osFamily.replace("'", "")
    val safeBrowserBrand = env.browserBrand.replace("'", "")
    val safeConnType = env.connectionEffectiveType.replace("'", "")
    val safeMediaHash = env.mediaDeviceHash.replace("'", "")
    val supportsUaData = env.browserBrand == "Google Chrome" || env.browserBrand == "Microsoft Edge"
    val voicesJsArray =
      env.speechVoices.joinToString(",") { (name, lang) ->
        val n = name.replace("'", "")
        val l = lang.replace("'", "")
        "{name:'$n',lang:'$l',localService:true,default:${lang.equals(safeLocale, ignoreCase = true)},voiceURI:'$n'}"
      }
    val downlinkFormatted = String.format(Locale.US, "%.1f", env.connectionDownlinkMbps)
    val batteryFormatted = String.format(Locale.US, "%.2f", env.batteryLevel)
    val rectJitterFormatted = String.format(Locale.US, "%.6f", env.clientRectsNoise)

    return """
      (function() {
        try {
          if (window.__adpulseEnvApplied) return;
          window.__adpulseEnvApplied = true;

          var def = function(obj, prop, getter) {
            try {
              Object.defineProperty(obj, prop, { get: getter, configurable: true });
            } catch (e) {}
          };

          def(navigator, 'webdriver', function() { return false; });
          def(navigator, 'platform', function() { return '$safePlatform'; });
          def(navigator, 'vendor', function() { return '$safeVendor'; });
          def(navigator, 'language', function() { return '$safeLocale'; });
          def(navigator, 'languages', function() { return ['$safeLocale', '$safeLang', 'en']; });
          def(navigator, 'hardwareConcurrency', function() { return ${env.hardwareConcurrency}; });
          def(navigator, 'deviceMemory', function() { return ${env.deviceMemoryGb}; });
          def(navigator, 'maxTouchPoints', function() { return ${env.maxTouchPoints}; });

          if ($supportsUaData) {
            var uaBrands = [
              { brand: 'Not A(Brand', version: '8' },
              { brand: 'Chromium', version: '${env.browserMajorVersion}' },
              { brand: '$safeBrowserBrand', version: '${env.browserMajorVersion}' }
            ];
            var uaDataObj = {
              brands: uaBrands,
              mobile: ${!env.isDesktop},
              platform: '$safeOsFamily',
              getHighEntropyValues: function(hints) {
                return Promise.resolve({
                  brands: uaBrands,
                  mobile: ${!env.isDesktop},
                  platform: '$safeOsFamily',
                  platformVersion: '${if (safeOsFamily == "Windows") "15.0.0" else if (safeOsFamily == "macOS") "15.2.0" else "14.0.0"}',
                  architecture: '${if (env.isDesktop) "x86" else "arm"}',
                  bitness: '64',
                  model: '${if (env.isDesktop) "" else "Mobile"}',
                  uaFullVersion: '${env.browserMajorVersion}.0.0.0'
                });
              },
              toJSON: function() {
                return { brands: uaBrands, mobile: ${!env.isDesktop}, platform: '$safeOsFamily' };
              }
            };
            def(navigator, 'userAgentData', function() { return uaDataObj; });
          } else {
            def(navigator, 'userAgentData', function() { return undefined; });
          }

          var fakeConn = {
            effectiveType: '$safeConnType',
            downlink: $downlinkFormatted,
            rtt: ${env.connectionRttMs},
            saveData: false
          };
          def(navigator, 'connection', function() { return fakeConn; });

          navigator.getBattery = function() {
            return Promise.resolve({
              charging: ${env.batteryCharging},
              chargingTime: ${if (env.batteryCharging) 1800 else "Infinity"},
              dischargingTime: ${if (env.batteryCharging) "Infinity" else 14400},
              level: $batteryFormatted
            });
          };

          if (navigator.mediaDevices && navigator.mediaDevices.enumerateDevices) {
            var fakeDevices = [
              { deviceId: 'default', kind: 'audioinput', label: '', groupId: 'grp_${safeMediaHash}_1' },
              { deviceId: 'mic_${safeMediaHash}', kind: 'audioinput', label: '', groupId: 'grp_${safeMediaHash}_1' },
              { deviceId: 'cam_${safeMediaHash}', kind: 'videoinput', label: '', groupId: 'grp_${safeMediaHash}_2' }
            ];
            if (${!env.isDesktop}) {
              fakeDevices.push({ deviceId: 'cam2_${safeMediaHash}', kind: 'videoinput', label: '', groupId: 'grp_${safeMediaHash}_3' });
            }
            navigator.mediaDevices.enumerateDevices = function() {
              return Promise.resolve(fakeDevices);
            };
          }

          if (window.speechSynthesis && window.speechSynthesis.getVoices) {
            var fakeVoices = [$voicesJsArray];
            window.speechSynthesis.getVoices = function() { return fakeVoices; };
          }

          def(window, 'devicePixelRatio', function() { return ${env.devicePixelRatio}; });
          if (${env.isDesktop}) {
            def(window, 'outerWidth', function() { return ${env.viewportWidth}; });
            def(window, 'outerHeight', function() { return ${env.viewportHeight}; });
          }
          if (window.screen) {
            def(screen, 'width', function() { return ${env.viewportWidth}; });
            def(screen, 'height', function() { return ${env.viewportHeight}; });
            def(screen, 'availWidth', function() { return ${env.availWidth}; });
            def(screen, 'availHeight', function() { return ${env.availHeight}; });
            def(screen, 'colorDepth', function() { return ${env.colorDepth}; });
            def(screen, 'pixelDepth', function() { return ${env.colorDepth}; });
          }

          if (window.matchMedia) {
            var origMatchMedia = window.matchMedia.bind(window);
            window.matchMedia = function(q) {
              var res = origMatchMedia(q);
              try {
                var low = String(q || '').toLowerCase();
                var overrideVal = null;
                if (${env.isDesktop}) {
                  if (low.indexOf('pointer: fine') !== -1 || low.indexOf('any-pointer: fine') !== -1 ||
                      low.indexOf('hover: hover') !== -1 || low.indexOf('any-hover: hover') !== -1) {
                    overrideVal = true;
                  } else if (low.indexOf('pointer: coarse') !== -1 || low.indexOf('hover: none') !== -1) {
                    overrideVal = false;
                  }
                } else {
                  if (low.indexOf('pointer: coarse') !== -1 || low.indexOf('hover: none') !== -1) {
                    overrideVal = true;
                  } else if (low.indexOf('pointer: fine') !== -1 || low.indexOf('hover: hover') !== -1) {
                    overrideVal = false;
                  }
                }
                if (overrideVal !== null) {
                  return {
                    matches: overrideVal,
                    media: q,
                    onchange: null,
                    addListener: function() {},
                    removeListener: function() {},
                    addEventListener: function() {},
                    removeEventListener: function() {},
                    dispatchEvent: function() { return false; }
                  };
                }
              } catch (e) {}
              return res;
            };
          }

          Date.prototype.getTimezoneOffset = function() {
            return ${env.jsTimezoneOffsetMinutes};
          };

          if (window.Intl && Intl.DateTimeFormat) {
            var origResolved = Intl.DateTimeFormat.prototype.resolvedOptions;
            Intl.DateTimeFormat.prototype.resolvedOptions = function() {
              var opts = origResolved.apply(this, arguments);
              opts.timeZone = '$safeTz';
              return opts;
            };
          }

          var glNoise = (${env.noiseSeed} % 7) + 1;
          var patchWebGL = function(proto) {
            if (!proto) return;
            if (proto.getParameter) {
              var origGetParam = proto.getParameter;
              proto.getParameter = function(param) {
                if (param === 37445) return '$safeGlVendor';
                if (param === 37446) return '$safeGlRenderer';
                return origGetParam.apply(this, arguments);
              };
            }
            if (proto.readPixels) {
              var origReadPixels = proto.readPixels;
              proto.readPixels = function() {
                origReadPixels.apply(this, arguments);
                try {
                  var buf = arguments[6];
                  if (buf && buf.length > 3) {
                    buf[0] = (buf[0] ^ (glNoise & 1)) & 255;
                    buf[3] = (buf[3] ^ ((glNoise >> 1) & 1)) & 255;
                  }
                } catch (e) {}
              };
            }
          };
          if (window.WebGLRenderingContext) patchWebGL(WebGLRenderingContext.prototype);
          if (window.WebGL2RenderingContext) patchWebGL(WebGL2RenderingContext.prototype);

          var canvasSeed = ${env.canvasNoiseSeed};
          var applyCanvasSalt = function(canvas) {
            try {
              var ctx = canvas.getContext('2d');
              if (ctx && canvas.width > 0 && canvas.height > 0) {
                var sx = canvasSeed % Math.max(1, canvas.width);
                var sy = (canvasSeed >> 3) % Math.max(1, canvas.height);
                var img = ctx.getImageData(sx, sy, 1, 1);
                img.data[0] = (img.data[0] ^ (canvasSeed & 1)) & 255;
                img.data[1] = (img.data[1] ^ ((canvasSeed >> 1) & 1)) & 255;
                img.data[3] = (img.data[3] ^ ((canvasSeed >> 2) & 1)) & 255;
                ctx.putImageData(img, sx, sy);
              }
            } catch (e) {}
          };
          if (window.HTMLCanvasElement && HTMLCanvasElement.prototype.toDataURL) {
            var origToDataURL = HTMLCanvasElement.prototype.toDataURL;
            HTMLCanvasElement.prototype.toDataURL = function() {
              applyCanvasSalt(this);
              return origToDataURL.apply(this, arguments);
            };
          }
          if (window.HTMLCanvasElement && HTMLCanvasElement.prototype.toBlob) {
            var origToBlob = HTMLCanvasElement.prototype.toBlob;
            HTMLCanvasElement.prototype.toBlob = function() {
              applyCanvasSalt(this);
              return origToBlob.apply(this, arguments);
            };
          }

          var audioSeed = ${env.audioNoiseSeed};
          if (window.AudioBuffer && AudioBuffer.prototype.getChannelData) {
            var origChannel = AudioBuffer.prototype.getChannelData;
            AudioBuffer.prototype.getChannelData = function() {
              var data = origChannel.apply(this, arguments);
              if (data && data.length > 0 && !data.__adpulsePatched) {
                data.__adpulsePatched = true;
                var idx = audioSeed % data.length;
                data[idx] = data[idx] + ((audioSeed % 97) * 1e-7);
              }
              return data;
            };
          }
          if (window.AnalyserNode && AnalyserNode.prototype.getFloatFrequencyData) {
            var origFreq = AnalyserNode.prototype.getFloatFrequencyData;
            AnalyserNode.prototype.getFloatFrequencyData = function(arr) {
              origFreq.apply(this, arguments);
              try {
                if (arr && arr.length > 0) {
                  arr[0] = arr[0] + ((audioSeed % 13) * 1e-5);
                }
              } catch (e) {}
            };
          }

          var rectNoise = $rectJitterFormatted;
          if (window.Element && Element.prototype.getBoundingClientRect) {
            var origRect = Element.prototype.getBoundingClientRect;
            Element.prototype.getBoundingClientRect = function() {
              var r = origRect.apply(this, arguments);
              try {
                return new DOMRect(r.x + rectNoise, r.y + rectNoise, r.width, r.height);
              } catch (e) {
                return r;
              }
            };
          }

          if (window.RTCPeerConnection) {
            var OrigRTC = window.RTCPeerConnection;
            window.RTCPeerConnection = function(cfg) {
              if (cfg && cfg.iceServers) {
                cfg = Object.assign({}, cfg, { iceTransportPolicy: 'relay' });
              }
              return new OrigRTC(cfg);
            };
            window.RTCPeerConnection.prototype = OrigRTC.prototype;
          }
        } catch (err) {}
      })();
    """.trimIndent()
  }
}
