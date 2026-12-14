package com.toolbox.allinone.infrared.domain

import com.toolbox.allinone.infrared.RemoteKeyEntity

interface IrTransmitter {
    val supported: Boolean
    fun carrierRanges(): List<IrCarrierRange>
    fun transmit(controllerId: Long?, key: RemoteKeyEntity): Result<Unit>
}

data class IrCarrierRange(val minFrequency: Int, val maxFrequency: Int)
