package com.senabar.pos.core.security

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Manages active staff sessions on shared bar/restaurant POS and KDS terminals with:
 * - Instant staff PIN quick-switch & quick-lock
 * - Role-aware inactivity timeouts (Waiter 5m, Supervisor 10m, Manager 15m, Chef/KDS 30m)
 * - Failed PIN attempt lockout with exponential backoff (30s -> 60s -> 120s -> 300s)
 */
class SessionManager(
  private val clock: () -> Long = { System.currentTimeMillis() },
  private val maxAttemptsBeforeLockout: Int = DEFAULT_MAX_FAILED_ATTEMPTS
) {
  companion object {
    const val DEFAULT_MAX_FAILED_ATTEMPTS = 5
    private const val BASE_LOCKOUT_MILLIS = 30_000L
    private const val MAX_LOCKOUT_MILLIS = 300_000L // 5 minutes cap
  }

  private val _currentUser = MutableStateFlow<AuthenticatedUser?>(null)
  val currentUser: StateFlow<AuthenticatedUser?> = _currentUser.asStateFlow()

  private val _lockoutState = MutableStateFlow(
    LockoutState(
      failedAttempts = 0,
      lockedUntilMillis = 0L,
      maxAttemptsBeforeLockout = maxAttemptsBeforeLockout
    )
  )
  val lockoutState: StateFlow<LockoutState> = _lockoutState.asStateFlow()

  private val _lastActivityMillis = MutableStateFlow(0L)
  val lastActivityMillis: StateFlow<Long> = _lastActivityMillis.asStateFlow()

  fun isLoginLocked(): Boolean = _lockoutState.value.isLocked(clock())

  fun remainingLockoutSeconds(): Long = _lockoutState.value.remainingLockSeconds(clock())

  /**
   * Records a failed PIN attempt and applies exponential backoff lockout once
   * [maxAttemptsBeforeLockout] consecutive failures are reached.
   */
  fun recordFailedLoginAttempt(): LockoutState {
    val now = clock()
    val nextAttempts = _lockoutState.value.failedAttempts + 1
    val lockDurationMillis = if (nextAttempts >= maxAttemptsBeforeLockout) {
      val exponent = (nextAttempts - maxAttemptsBeforeLockout).coerceAtMost(4)
      (BASE_LOCKOUT_MILLIS shl exponent).coerceAtMost(MAX_LOCKOUT_MILLIS)
    } else {
      0L
    }
    val updated = LockoutState(
      failedAttempts = nextAttempts,
      lockedUntilMillis = if (lockDurationMillis > 0L) now + lockDurationMillis else 0L,
      maxAttemptsBeforeLockout = maxAttemptsBeforeLockout
    )
    _lockoutState.value = updated
    return updated
  }

  fun resetFailedAttempts() {
    _lockoutState.value = LockoutState(
      failedAttempts = 0,
      lockedUntilMillis = 0L,
      maxAttemptsBeforeLockout = maxAttemptsBeforeLockout
    )
  }

  fun signIn(user: AuthenticatedUser) {
    require(user.isActive) { "Account '${user.fullName}' is deactivated and cannot sign in." }
    resetFailedAttempts()
    _currentUser.value = user
    _lastActivityMillis.value = clock()
  }

  /**
   * Instantly switches the active staff member on a shared counter device without
   * leaving residual permissions from the previous staff member.
   */
  fun quickSwitchUser(user: AuthenticatedUser) {
    signIn(user)
  }

  fun touchActivity() {
    if (_currentUser.value != null) {
      _lastActivityMillis.value = clock()
    }
  }

  fun isSessionExpired(): Boolean {
    val user = _currentUser.value ?: return false
    val lastActive = _lastActivityMillis.value
    if (lastActive <= 0L) return false
    val timeoutMillis = user.role.inactivityTimeoutMinutes * 60_000L
    return (clock() - lastActive) >= timeoutMillis
  }

  /**
   * Checks role-aware inactivity timeout; locks the session and returns true if expired.
   */
  fun enforceInactivityTimeout(): Boolean {
    if (isSessionExpired()) {
      lockSession()
      return true
    }
    return false
  }

  fun refreshUser(updated: AuthenticatedUser) {
    if (_currentUser.value?.id == updated.id) {
      if (updated.isActive) {
        _currentUser.value = updated
      } else {
        lockSession()
      }
    }
  }

  fun lockSession() {
    _currentUser.value = null
    _lastActivityMillis.value = 0L
  }
}
