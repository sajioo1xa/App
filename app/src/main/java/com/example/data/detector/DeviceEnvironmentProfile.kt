package com.example.data.detector

import com.example.data.local.PhoneProfileEntity
import java.util.TimeZone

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
)

object DeviceEnvironmentProfile {

  fun buildForPhone(
    phone: PhoneProfileEntity,
    proxyCountry: String? = null,
    nowMillis: Long = System.currentTimeMillis(),
  ): DeviceEnvironment {
    val cleanCountry = proxyCountry?.trim().orEmpty()
    val localeTag = resolveLocaleForRegion(cleanCountry, phone.locale)
    val timezoneId = resolveTimezoneId(cleanCountry, localeTag, phone.id)
    val tz = TimeZone.getTimeZone(timezoneId)
    // JavaScript Date.getTimezoneOffset() is (UTC - local) in minutes.
    val jsOffsetMinutes = -(tz.getOffset(nowMillis) / 60_000)

    val isApple =
      phone.brand.equals("Apple", ignoreCase = true) ||
        phone.osVersion.startsWith("iOS", ignoreCase = true)
    val platform = if (isApple) "iPhone" else "Linux armv8l"
    val vendor = if (isApple) "Apple Computer, Inc." else "Google Inc."
    val dpr = if (isApple || phone.viewportWidth >= 390) 3 else 2
    val cores = if (isApple) 6 else 8
    val memGb =
      when {
        isApple -> 6
        phone.viewportWidth >= 400 -> 8
        phone.viewportWidth >= 380 -> 6
        else -> 4
      }
    val (glVendor, glRenderer) = resolveGpuForBrand(phone.brand, isApple, phone.id)
    val baseLang = localeTag.substringBefore("-")
    val acceptLang = "$localeTag,$baseLang;q=0.9,en;q=0.8"
    val seed = ((phone.id * 31L + 13L) % 97L).toInt().coerceAtLeast(1)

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
      maxTouchPoints = 5,
      webglVendor = glVendor,
      webglRenderer = glRenderer,
      noiseSeed = seed,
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

  private fun resolveGpuForBrand(brand: String, isApple: Boolean, phoneId: Long): Pair<String, String> {
    if (isApple) return "Apple Inc." to "Apple GPU"
    val b = brand.lowercase()
    return when {
      b in listOf("google", "tecno", "infinix", "itel", "honor") -> {
        val malis = listOf("Mali-G715 MC7", "Mali-G610 MC6", "Mali-G57 MC2")
        "ARM" to malis[(phoneId % malis.size).toInt().coerceAtLeast(0)]
      }
      b in listOf("oppo", "vivo", "realme") && phoneId % 2L == 0L ->
        "ARM" to "Mali-G615 MC6"
      else -> {
        val adrenos = listOf("Adreno (TM) 750", "Adreno (TM) 740", "Adreno (TM) 730", "Adreno (TM) 660")
        "Qualcomm" to adrenos[(phoneId % adrenos.size).toInt().coerceAtLeast(0)]
      }
    }
  }

  fun buildEnvironmentInitJs(env: DeviceEnvironment): String {
    val safeTz = env.timezoneId.replace("'", "")
    val safeLocale = env.localeTag.replace("'", "")
    val safeLang = safeLocale.substringBefore("-")
    val safePlatform = env.platform.replace("'", "")
    val safeVendor = env.vendor.replace("'", "")
    val safeGlVendor = env.webglVendor.replace("'", "")
    val safeGlRenderer = env.webglRenderer.replace("'", "")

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

          def(window, 'devicePixelRatio', function() { return ${env.devicePixelRatio}; });
          if (window.screen) {
            def(screen, 'width', function() { return ${env.viewportWidth}; });
            def(screen, 'height', function() { return ${env.viewportHeight}; });
            def(screen, 'availWidth', function() { return ${env.viewportWidth}; });
            def(screen, 'availHeight', function() { return ${env.viewportHeight}; });
            def(screen, 'colorDepth', function() { return 24; });
            def(screen, 'pixelDepth', function() { return 24; });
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

          var patchWebGL = function(proto) {
            if (!proto || !proto.getParameter) return;
            var origGetParam = proto.getParameter;
            proto.getParameter = function(param) {
              if (param === 37445) return '$safeGlVendor';
              if (param === 37446) return '$safeGlRenderer';
              return origGetParam.apply(this, arguments);
            };
          };
          if (window.WebGLRenderingContext) patchWebGL(WebGLRenderingContext.prototype);
          if (window.WebGL2RenderingContext) patchWebGL(WebGL2RenderingContext.prototype);

          var seed = ${env.noiseSeed};
          if (window.HTMLCanvasElement && HTMLCanvasElement.prototype.toDataURL) {
            var origToDataURL = HTMLCanvasElement.prototype.toDataURL;
            HTMLCanvasElement.prototype.toDataURL = function() {
              try {
                var ctx = this.getContext('2d');
                if (ctx && this.width > 0 && this.height > 0) {
                  var img = ctx.getImageData(0, 0, 1, 1);
                  img.data[3] = (img.data[3] ^ (seed & 1)) & 255;
                  ctx.putImageData(img, 0, 0);
                }
              } catch (e) {}
              return origToDataURL.apply(this, arguments);
            };
          }

          if (window.AudioBuffer && AudioBuffer.prototype.getChannelData) {
            var origChannel = AudioBuffer.prototype.getChannelData;
            AudioBuffer.prototype.getChannelData = function() {
              var data = origChannel.apply(this, arguments);
              if (data && data.length > 0 && !data.__adpulsePatched) {
                data.__adpulsePatched = true;
                data[0] = data[0] + (seed * 1e-7);
              }
              return data;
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
