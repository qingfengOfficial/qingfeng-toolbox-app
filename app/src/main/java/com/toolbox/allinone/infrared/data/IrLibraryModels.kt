package com.toolbox.allinone.infrared.data

data class OnlineRemoteSummary(
    val path: String,
    val name: String,
    val category: String,
    val brand: String,
)

data class OnlineRemoteButton(
    val name: String,
    val carrierFrequency: Int,
    val rawTimings: IntArray,
    val sourcePath: String,
)

data class OnlineRemote(
    val name: String,
    val category: String,
    val brand: String,
    val sourcePath: String,
    val buttons: List<OnlineRemoteButton>,
)
