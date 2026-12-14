package com.example.data.model

enum class AdStatus(val label: String) {
  LIVE("Ads Live"),
  PARTIAL("Script Only"),
  NOT_FOUND("No Ads Found"),
  ERROR("Load Error"),
  UNCHECKED("Not Checked");

  companion object {
    fun fromName(name: String): AdStatus =
      entries.firstOrNull { it.name == name } ?: UNCHECKED
  }
}

enum class AdFormat(val label: String) {
  BANNER("Banner"),
  NATIVE("Native Banner"),
  SOCIAL_BAR("Social Bar"),
  POPUNDER("Popunder"),
  DIRECT_LINK("Direct Link"),
}

enum class ProxyMode(val label: String) {
  ROTATING("Rotating"),
  STICKY("Sticky");

  companion object {
    fun fromName(name: String): ProxyMode =
      entries.firstOrNull { it.name == name } ?: ROTATING
  }
}

enum class ProxyProtocol(val label: String, val scheme: String) {
  HTTP("HTTP", "http"),
  HTTPS("HTTPS", "https"),
  SOCKS5("SOCKS5", "socks5");

  companion object {
    fun fromName(name: String): ProxyProtocol =
      entries.firstOrNull { it.name == name } ?: HTTP
  }
}
