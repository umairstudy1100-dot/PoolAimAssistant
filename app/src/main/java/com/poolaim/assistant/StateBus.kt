package com.poolaim.assistant

import com.poolaim.assistant.cv.AimFrame

object StateBus {
    @Volatile var latestFrame: AimFrame? = null
}
