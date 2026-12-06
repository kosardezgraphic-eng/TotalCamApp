package com.totalstation.engine

import kotlin.math.pow

/**
 * Educational optical refractivity model: Edlen (1966) dry-air dispersion and
 * pressure/temperature density adjustment, with a water-vapour subtraction.
 * Wavelength is in micrometres, pressure in hPa, relative humidity in percent.
 * Not a manufacturer-specific EDM calibration or a meteorological standard.
 */
data class Atmosphere(val temperatureC: Double=20.0,val pressureHpa: Double=1013.25,val humidityPercent: Double=0.0) {
    init { require(temperatureC in -40.0..60.0 && pressureHpa in 300.0..1100.0 && humidityPercent in 0.0..100.0) }
    fun refractiveIndex(wavelengthMicrometers: Double=0.85): Double {
        require(wavelengthMicrometers in 0.4..1.1)
        val s2=(1/wavelengthMicrometers).pow(2)
        val standard=(8342.13+2406030/(130-s2)+15997/(38.9-s2))*1e-8
        val p=pressureHpa*100
        val dry=standard*(p/96095.43)*(1+p*(0.601-0.00972*temperatureC)*1e-8)/(1+0.0036610*temperatureC)
        // Magnus approximation for saturation vapour pressure over water.
        val saturation=610.94*kotlin.math.exp(17.625*temperatureC/(temperatureC+243.04))
        val vapour=saturation*humidityPercent/100
        return 1+dry-vapour*(3.7345-0.0401*s2)*1e-10
    }
    fun correctionPpm(reference: Atmosphere=Atmosphere(),wavelengthMicrometers: Double=0.85): Double = (reference.refractiveIndex(wavelengthMicrometers)/refractiveIndex(wavelengthMicrometers)-1)*1e6
}
