package com.z4gauges.app.data

import androidx.annotation.DrawableRes
import com.z4gauges.app.R

/** Cars to choose from in the settings. The first one is the default. */
enum class Car(val plate: String, val color: String, @DrawableRes val picture: Int) {
    BLACK("BORRE", "Black Z4", R.drawable.z4_car_black),
    RED("TOMMI", "Red Z4", R.drawable.z4_car_red);

    companion object {
        /** The car saved under [name], or the default when nothing usable is saved. */
        fun named(name: String?) = entries.firstOrNull { it.name == name } ?: entries.first()
    }
}
