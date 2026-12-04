package com.thearkspa.owner

import org.json.JSONObject

/** Permanent default and temporary manual price policy for one website menu item. */
internal fun effectiveRate(permanentDefault: String, manualRate: String, rateMode: String): String =
    if (rateMode.equals("Manual", ignoreCase = true) && manualRate.isNotBlank()) manualRate
    else permanentDefault

internal fun savePermanentDefault(service: JSONObject, value: String) {
    require(value.isNotBlank()) { "Permanent Default Rate cannot be empty." }
    service.put("defaultRate", value)
    if (!service.optString("rateMode", "Default").equals("Manual", ignoreCase = true)) {
        service.put("rate", value)
    }
}

internal fun saveManualRate(service: JSONObject, value: String) {
    service.put("manualRate", value)
    if (service.optString("rateMode", "Default").equals("Manual", ignoreCase = true)) {
        service.put("rate", value)
    }
}

internal fun setRateMode(service: JSONObject, manual: Boolean) {
    val permanentDefault = service.optString("defaultRate").ifBlank { service.optString("rate") }
    service.put("defaultRate", permanentDefault)
    if (manual) {
        require(service.optString("manualRate").isNotBlank()) { "Enter a Manual Rate before enabling Manual mode." }
        service.put("rateMode", "Manual")
        service.put("rate", service.optString("manualRate"))
    } else {
        service.put("rateMode", "Default")
        service.put("rate", permanentDefault)
        service.remove("manualRate")
    }
}
