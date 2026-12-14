package com.toolbox.allinone.domain.health

import android.content.Context
import com.toolbox.allinone.health.StepCounterService
import com.toolbox.allinone.domain.StepGateway

class StepUseCases(context: Context) : StepGateway {
    private val app = context.applicationContext
    override fun start() = StepCounterService.start(app)
    override fun stop() = StepCounterService.stop(app)
}
