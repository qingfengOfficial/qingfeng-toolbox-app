package com.toolbox.allinone.core

import android.content.Context
import com.toolbox.allinone.infrared.InfraredService

/** Android/system capability composition root. Instances are lazy and never hold an Activity Context. */
class SystemContainer(context: Context) {
    private val appContext = context.applicationContext

    val infrared: InfraredService by lazy(LazyThreadSafetyMode.SYNCHRONIZED) {
        InfraredService(appContext)
    }
}
