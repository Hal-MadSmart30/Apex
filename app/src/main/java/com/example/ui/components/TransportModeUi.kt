package com.example.ui.components

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.DirectionsBike
import androidx.compose.material.icons.automirrored.rounded.DirectionsWalk
import androidx.compose.material.icons.rounded.DirectionsCar
import androidx.compose.material.icons.rounded.Flight
import androidx.compose.material.icons.rounded.Train
import androidx.compose.material.icons.rounded.TwoWheeler
import androidx.compose.ui.graphics.vector.ImageVector
import com.example.R
import com.example.engine.TransportMode

fun TransportMode.iconVector(): ImageVector = when (this) {
    TransportMode.WALK -> Icons.AutoMirrored.Rounded.DirectionsWalk
    TransportMode.BICYCLE -> Icons.AutoMirrored.Rounded.DirectionsBike
    TransportMode.MOTORBIKE -> Icons.Rounded.TwoWheeler
    TransportMode.CAR -> Icons.Rounded.DirectionsCar
    TransportMode.TRAIN -> Icons.Rounded.Train
    TransportMode.FLIGHT -> Icons.Rounded.Flight
}

fun TransportMode.labelRes(): Int = when (this) {
    TransportMode.WALK -> R.string.transport_walk
    TransportMode.BICYCLE -> R.string.transport_bicycle
    TransportMode.MOTORBIKE -> R.string.transport_motorbike
    TransportMode.CAR -> R.string.transport_car
    TransportMode.TRAIN -> R.string.transport_train
    TransportMode.FLIGHT -> R.string.transport_flight
}

fun TransportMode.trackerBadgeRes(): Int = when (this) {
    TransportMode.WALK -> R.string.route_tracker_walk_badge
    TransportMode.BICYCLE -> R.string.route_tracker_bicycle_badge
    TransportMode.MOTORBIKE -> R.string.route_tracker_motorbike_badge
    TransportMode.CAR -> R.string.route_tracker_car_badge
    TransportMode.TRAIN -> R.string.route_tracker_train_badge
    TransportMode.FLIGHT -> R.string.route_tracker_flight_badge
}

/**
 * Only top-down icons (Flight) should rotate continuously to match compass bearing.
 * Side/front silhouettes (Walk, Bicycle, Bike, Car, Train) stay upright for instant legibility,
 * while a directional radar cone rotates around the puck to indicate live travel heading.
 */
fun TransportMode.rotatesWithBearing(): Boolean = this == TransportMode.FLIGHT
