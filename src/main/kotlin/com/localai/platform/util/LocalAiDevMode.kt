package com.localai.platform.util

/**
 * Matches `-Dlocal.ai.dev.mode=true` from [com.localai.platform] runIde JVM args in `build.gradle.kts`.
 */
object LocalAiDevMode {
    fun isEnabled(): Boolean =
        "true".equals(System.getProperty("local.ai.dev.mode"), ignoreCase = true)
}
