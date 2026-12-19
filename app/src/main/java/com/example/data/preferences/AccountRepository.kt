package com.example.data.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.accountDataStore: DataStore<Preferences> by
  preferencesDataStore(name = "pulsemacro_account")

const val TWO_DAYS_MILLIS: Long = 2L * 24L * 60L * 60L * 1000L

enum class AccountRoleType(val label: String, val subtitle: String) {
  PERSONAL("Personal Automator", "Daily device routines, battery & focus macros"),
  POWER_USER("Power Developer", "Screen action recorder, UI taps & PulseScript"),
}

enum class PremiumPackage(
  val title: String,
  val price: String,
  val billingCycle: String,
  val description: String,
  val badge: String? = null,
) {
  LIFETIME(
    title = "Lifetime Pro",
    price = "$9.99",
    billingCycle = "one-time",
    description = "Pay once, own PulseDroid Pro forever",
    badge = "BEST VALUE",
  ),
  MONTHLY(
    title = "Monthly Pro",
    price = "$2.99",
    billingCycle = "/ month",
    description = "Flexible monthly access, cancel anytime",
    badge = null,
  ),
}

enum class AccountPlanStatus(val badgeText: String) {
  FREE_TRIAL("2-Day Free Trial"),
  TRIAL_EXPIRED("Trial Expired"),
  PREMIUM("Pro Active"),
}

data class AccountProfile(
  val hasAccount: Boolean = false,
  val fullName: String = "Guest Automator",
  val email: String = "",
  val roleType: AccountRoleType = AccountRoleType.PERSONAL,
  val trialStartedAtMs: Long = System.currentTimeMillis(),
  val isPremium: Boolean = false,
  val premiumPackageLabel: String? = null,
  val premiumPurchasedAtMs: Long? = null,
) {
  fun trialEndsAtMs(): Long = trialStartedAtMs + TWO_DAYS_MILLIS

  fun remainingTrialMs(nowMs: Long = System.currentTimeMillis()): Long =
    (trialEndsAtMs() - nowMs).coerceAtLeast(0L)

  fun isTrialExpired(nowMs: Long = System.currentTimeMillis()): Boolean =
    !isPremium && remainingTrialMs(nowMs) <= 0L

  fun status(nowMs: Long = System.currentTimeMillis()): AccountPlanStatus =
    when {
      isPremium -> AccountPlanStatus.PREMIUM
      isTrialExpired(nowMs) -> AccountPlanStatus.TRIAL_EXPIRED
      else -> AccountPlanStatus.FREE_TRIAL
    }

  fun formattedTrialCountdown(nowMs: Long = System.currentTimeMillis()): String {
    if (isPremium) return premiumPackageLabel ?: "Unlocked Forever"
    val rem = remainingTrialMs(nowMs)
    if (rem <= 0L) return "2-day free trial ended"
    val totalMinutes = rem / 60_000L
    val days = totalMinutes / (24L * 60L)
    val hours = (totalMinutes % (24L * 60L)) / 60L
    val minutes = totalMinutes % 60L
    return when {
      days > 0L -> "${days}d ${hours}h ${minutes}m left free"
      hours > 0L -> "${hours}h ${minutes}m left free"
      else -> "${minutes.coerceAtLeast(1L)}m left free"
    }
  }

  fun trialProgressFraction(nowMs: Long = System.currentTimeMillis()): Float {
    if (isPremium) return 1f
    val rem = remainingTrialMs(nowMs).toFloat()
    return (rem / TWO_DAYS_MILLIS.toFloat()).coerceIn(0f, 1f)
  }
}

class AccountRepository(private val context: Context) {
  private object Keys {
    val HAS_ACCOUNT = booleanPreferencesKey("has_account")
    val FULL_NAME = stringPreferencesKey("full_name")
    val EMAIL = stringPreferencesKey("email")
    val ROLE_TYPE = stringPreferencesKey("role_type")
    val TRIAL_STARTED_AT = longPreferencesKey("trial_started_at")
    val IS_PREMIUM = booleanPreferencesKey("is_premium")
    val PREMIUM_PACKAGE = stringPreferencesKey("premium_package")
    val PREMIUM_PURCHASED_AT = longPreferencesKey("premium_purchased_at")
  }

  @Volatile private var cachedProfile: AccountProfile? = null

  val accountFlow: Flow<AccountProfile> =
    context.accountDataStore.data.map { prefs ->
      val now = System.currentTimeMillis()
      val role =
        runCatching { AccountRoleType.valueOf(prefs[Keys.ROLE_TYPE] ?: AccountRoleType.PERSONAL.name) }
          .getOrDefault(AccountRoleType.PERSONAL)
      AccountProfile(
        hasAccount = prefs[Keys.HAS_ACCOUNT] ?: false,
        fullName = prefs[Keys.FULL_NAME] ?: "Guest Automator",
        email = prefs[Keys.EMAIL] ?: "",
        roleType = role,
        trialStartedAtMs = prefs[Keys.TRIAL_STARTED_AT] ?: now,
        isPremium = prefs[Keys.IS_PREMIUM] ?: false,
        premiumPackageLabel = prefs[Keys.PREMIUM_PACKAGE],
        premiumPurchasedAtMs = prefs[Keys.PREMIUM_PURCHASED_AT],
      ).also { cachedProfile = it }
    }

  suspend fun hasProAccess(nowMs: Long = System.currentTimeMillis()): Boolean =
    !accountFlow.first().isTrialExpired(nowMs)

  fun hasCachedProAccess(nowMs: Long = System.currentTimeMillis()): Boolean =
    cachedProfile?.let { !it.isTrialExpired(nowMs) } ?: true

  suspend fun ensureTrialInitialized() {
    context.accountDataStore.edit { prefs ->
      if (prefs[Keys.TRIAL_STARTED_AT] == null) {
        prefs[Keys.TRIAL_STARTED_AT] = System.currentTimeMillis()
      }
    }
  }

  suspend fun createOrUpdateAccount(
    fullName: String,
    email: String,
    roleType: AccountRoleType,
  ) {
    val cleanName = fullName.trim().ifBlank { "PulseDroid User" }
    val cleanEmail = email.trim()
    context.accountDataStore.edit { prefs ->
      val hadAccount = prefs[Keys.HAS_ACCOUNT] ?: false
      prefs[Keys.HAS_ACCOUNT] = true
      prefs[Keys.FULL_NAME] = cleanName
      prefs[Keys.EMAIL] = cleanEmail
      prefs[Keys.ROLE_TYPE] = roleType.name
      if (!hadAccount && prefs[Keys.TRIAL_STARTED_AT] == null) {
        prefs[Keys.TRIAL_STARTED_AT] = System.currentTimeMillis()
      }
    }
  }

  suspend fun purchasePremium(pkg: PremiumPackage) {
    context.accountDataStore.edit { prefs ->
      prefs[Keys.HAS_ACCOUNT] = true
      if ((prefs[Keys.FULL_NAME] ?: "").isBlank()) {
        prefs[Keys.FULL_NAME] = "PulseDroid Pro Member"
      }
      prefs[Keys.IS_PREMIUM] = true
      prefs[Keys.PREMIUM_PACKAGE] = "${pkg.title} • ${pkg.price} ${pkg.billingCycle}"
      prefs[Keys.PREMIUM_PURCHASED_AT] = System.currentTimeMillis()
    }
  }

  suspend fun simulateTrialExpired() {
    context.accountDataStore.edit { prefs ->
      prefs[Keys.IS_PREMIUM] = false
      prefs.remove(Keys.PREMIUM_PACKAGE)
      prefs.remove(Keys.PREMIUM_PURCHASED_AT)
      prefs[Keys.TRIAL_STARTED_AT] = System.currentTimeMillis() - TWO_DAYS_MILLIS - 60_000L
    }
  }

  suspend fun resetTwoDayTrial() {
    context.accountDataStore.edit { prefs ->
      prefs[Keys.IS_PREMIUM] = false
      prefs.remove(Keys.PREMIUM_PACKAGE)
      prefs.remove(Keys.PREMIUM_PURCHASED_AT)
      prefs[Keys.TRIAL_STARTED_AT] = System.currentTimeMillis()
    }
  }

  suspend fun signOutAccount() {
    context.accountDataStore.edit { prefs ->
      prefs[Keys.HAS_ACCOUNT] = false
      prefs[Keys.FULL_NAME] = "Guest Automator"
      prefs[Keys.EMAIL] = ""
      prefs[Keys.IS_PREMIUM] = false
      prefs.remove(Keys.PREMIUM_PACKAGE)
      prefs.remove(Keys.PREMIUM_PURCHASED_AT)
      prefs[Keys.TRIAL_STARTED_AT] = System.currentTimeMillis()
    }
  }
}
