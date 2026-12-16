package dev.jesusmolano.alisio.core.lock

/** Grace window after biometric unlock so the launcher transition frame does not relock immediately. */
const val FOREGROUND_UNLOCK_GRACE_MILLIS = 2_500L

/** System UI packages that appear briefly over any app and must not relock the active session. */
val DEFAULT_IGNORED_PACKAGES: Set<String> =
    setOf(
        "com.android.systemui",
        "android",
        "com.google.android.permissioncontroller",
        "com.android.permissioncontroller",
        "com.samsung.android.biometrics.app.setting",
        "com.samsung.android.biometrics.service"
    )

/**
 * Pure state machine for tracking foreground app changes from the Accessibility window monitor so
 * switching into a locked app from Android Recents still requires biometric authentication.
 */
data class ForegroundGuardState(
    val activeUnlockedPackage: String? = null,
    val unlockGraceUntilMillis: Long = 0L,
    val lastForegroundPackage: String? = null,
    val gateActivePackage: String? = null
)

/**
 * Updates [state] when [packageName] enters foreground and returns the package to gate, or `null`.
 */
fun onWindowPackage(
    state: ForegroundGuardState,
    packageName: String,
    ownPackage: String,
    lockedPackages: Set<String>,
    nowMillis: Long,
    ignoredPackages: Set<String> = DEFAULT_IGNORED_PACKAGES
): Pair<ForegroundGuardState, String?> {
    if (packageName.isBlank() || packageName in ignoredPackages) return state to null

    if (packageName == ownPackage) {
        if (state.gateActivePackage != null || nowMillis < state.unlockGraceUntilMillis) {
            return state to null
        }
        return state.copy(
            activeUnlockedPackage = null,
            unlockGraceUntilMillis = 0L,
            lastForegroundPackage = ownPackage
        ) to null
    }

    if (packageName == state.gateActivePackage) return state to null

    // Clear grace once another app takes foreground so leaving it via Home/Recents locks immediately.
    val nextUnlocked = if (packageName == state.activeUnlockedPackage) state.activeUnlockedPackage else null

    if (packageName in lockedPackages && packageName != nextUnlocked) {
        return ForegroundGuardState(
            activeUnlockedPackage = null,
            unlockGraceUntilMillis = 0L,
            lastForegroundPackage = packageName,
            gateActivePackage = packageName
        ) to packageName
    }

    return ForegroundGuardState(
        activeUnlockedPackage = nextUnlocked,
        unlockGraceUntilMillis = 0L,
        lastForegroundPackage = packageName,
        gateActivePackage = null
    ) to null
}

/** Marks [packageName] unlocked in foreground with a short launcher-transition grace window. */
fun onForegroundUnlocked(state: ForegroundGuardState, packageName: String, nowMillis: Long): ForegroundGuardState =
    state.copy(
        activeUnlockedPackage = packageName,
        unlockGraceUntilMillis = nowMillis + FOREGROUND_UNLOCK_GRACE_MILLIS,
        gateActivePackage = state.gateActivePackage.takeIf { it != packageName }
    )

/** Clears an active gate dialog marker when [AppLockGateActivity] closes or cancels. */
fun onGateClosed(state: ForegroundGuardState, packageName: String? = null): ForegroundGuardState =
    if (packageName == null || state.gateActivePackage == packageName) {
        state.copy(gateActivePackage = null)
    } else {
        state
    }

/** Clears the unlocked foreground session when the screen turns off, keeping last foreground package. */
fun onScreenOff(state: ForegroundGuardState): ForegroundGuardState =
    state.copy(activeUnlockedPackage = null, unlockGraceUntilMillis = 0L, gateActivePackage = null)

/** Re-gates the last foreground app when the device unlocks if that app is locked. */
fun onUserPresent(state: ForegroundGuardState, lockedPackages: Set<String>): Pair<ForegroundGuardState, String?> {
    val pkg = state.lastForegroundPackage
    if (pkg != null && pkg in lockedPackages && pkg != state.activeUnlockedPackage && state.gateActivePackage == null) {
        return state.copy(gateActivePackage = pkg) to pkg
    }
    return state to null
}
