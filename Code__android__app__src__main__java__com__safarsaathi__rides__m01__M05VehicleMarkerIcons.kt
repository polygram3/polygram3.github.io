package com.safarsaathi.rides.m01

import com.google.android.gms.maps.model.BitmapDescriptor
import com.google.android.gms.maps.model.BitmapDescriptorFactory
import com.safarsaathi.rides.R

internal val RideVehicleType.drawable: Int get() = when (this) {
    RideVehicleType.TWO_WHEELER -> R.drawable.m05_map_two_wheeler
    RideVehicleType.AUTO_RICKSHAW -> R.drawable.m05_map_auto_rickshaw
    RideVehicleType.CAR -> R.drawable.m05_map_car
}

internal class M05VehicleMarkerIcons {
    private val icons = mutableMapOf<RideVehicleType, BitmapDescriptor>()

    fun icon(type: RideVehicleType): BitmapDescriptor = icons.getOrPut(type) {
        BitmapDescriptorFactory.fromResource(type.drawable)
    }
}
