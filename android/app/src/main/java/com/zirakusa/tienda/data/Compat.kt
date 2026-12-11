package com.zirakusa.tienda.data

/** This phone: its Android API level and the ABIs it runs, best first (Build.SUPPORTED_ABIS). */
data class Device(val sdk: Int, val abis: List<String>)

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
