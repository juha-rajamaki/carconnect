package com.z4gauges.app.data

import androidx.annotation.DrawableRes
import com.z4gauges.app.R

/** The cars with a picture. The settings offer those that have the chosen engine. */
enum class Car(val plate: String, val color: String, val shortName: String, @DrawableRes val picture: Int) {
    BLACK("BORRE", "Black Z4", "Black Z4", R.drawable.z4_car_black),
    RED("TOMMI", "Red Z4", "Red Z4", R.drawable.z4_car_red),
    G20("BORRE", "Black 3 Series G20", "Black G20", R.drawable.g20_car_black);

    companion object {
        private val Z4S = listOf(BLACK, RED)
        /** The cars that can have [engine]. The first one is the default. */
        fun with(engine: Engine) = if (engine == Engine.B48) listOf(G20) else Z4S
        /** The Z4 saved under [name], or the default when nothing usable is saved. */
        fun named(name: String?) = Z4S.firstOrNull { it.name == name } ?: Z4S.first()
    }
}
