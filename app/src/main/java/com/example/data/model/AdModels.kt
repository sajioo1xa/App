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
