package com.zirakusa.tienda.data

/** This phone: its Android API level, the ABIs it runs, best first (Build.SUPPORTED_ABIS), and its name («Infinix X6873»). */
data class Device(val sdk: Int, val abis: List<String>, val model: String = "") {
    companion object {
        /** «Infinix X6873» from Build.MANUFACTURER and Build.MODEL, without saying the brand twice. */
        fun name(manufacturer: String, model: String): String {
            val brand = manufacturer.trim().replaceFirstChar { it.uppercase() }
            val m = model.trim()
            return when {
                m.isEmpty() -> brand
                brand.isEmpty() || m.startsWith(brand, ignoreCase = true) -> m
                else -> "$brand $m"
            }
        }
    }
}

/** «Compatibilidad para este dispositivo». UNKNOWN when the catalog gives neither minSdk nor ABIs. */
enum class Compat { WORKS, OLD_ANDROID, WRONG_CPU, UNKNOWN }

object Compatibility {
    fun check(device: Device, minSdk: Int, abis: List<String>): Compat = when {
        minSdk > 0 && device.sdk < minSdk -> Compat.OLD_ANDROID
        abis.isNotEmpty() && abis.none { it in device.abis } -> Compat.WRONG_CPU
        minSdk == 0 && abis.isEmpty() -> Compat.UNKNOWN
        else -> Compat.WORKS
    }
}
