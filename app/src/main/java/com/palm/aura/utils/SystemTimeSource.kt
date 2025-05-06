package com.palm.aura.utils

import com.palm.aura.encryption.TimeSource

class SystemTimeSource : TimeSource {
    override fun currentTimeSeconds() = System.currentTimeMillis() / 1000
}