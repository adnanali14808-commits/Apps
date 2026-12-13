package com.example.service

object ShieldSessionManager {
    @Volatile
    private var temporarilyAllowedPackage: String? = null

    @Volatile
    private var allowTimestampMs: Long = 0L

    @Volatile
    private var lastInterceptedPackage: String? = null

    @Volatile
    private var lastInterceptTimestampMs: Long = 0L

    fun allowSession(packageName: String) {
        temporarilyAllowedPackage = packageName
        allowTimestampMs = System.currentTimeMillis()
        if (lastInterceptedPackage == packageName) {
            lastInterceptedPackage = null
        }
    }

    fun clearSessions() {
        temporarilyAllowedPackage = null
        allowTimestampMs = 0L
        lastInterceptedPackage = null
        lastInterceptTimestampMs = 0L
    }

    fun isAllowed(packageName: String): Boolean = temporarilyAllowedPackage == packageName

    fun onForegroundPackageObserved(currentPackage: String, selfPackage: String) {
        if (currentPackage == selfPackage) {
            if (temporarilyAllowedPackage != null &&
                System.currentTimeMillis() - allowTimestampMs > 2500L
            ) {
                temporarilyAllowedPackage = null
                lastInterceptedPackage = null
            }
        } else if (currentPackage != temporarilyAllowedPackage) {
            temporarilyAllowedPackage = null
            if (lastInterceptedPackage != currentPackage) {
                lastInterceptedPackage = null
            }
        }
    }

    fun tryAcquireIntercept(
        targetPackage: String,
        nowMs: Long = System.currentTimeMillis()
    ): Boolean {
        if (targetPackage == temporarilyAllowedPackage) {
            return false
        }
        if (targetPackage == lastInterceptedPackage &&
            (nowMs - lastInterceptTimestampMs) < 1500L
        ) {
            return false
        }
        lastInterceptedPackage = targetPackage
        lastInterceptTimestampMs = nowMs
        return true
    }
}
