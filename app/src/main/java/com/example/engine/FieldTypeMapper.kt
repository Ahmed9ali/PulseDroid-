package com.example.engine

import android.text.InputType
import com.example.data.preferences.DefaultDataProfile

/**
 * Field-type classification and profile value resolution ported from Onyx's FieldTypeMapper
 * for Android AccessibilityNodeInfo-based recording and replay.
 */
enum class FieldType(
  val key: String,
  val label: String,
  val chipLabel: String,
  val isSecret: Boolean = false,
  val profileLabels: List<String> = emptyList(),
  val keywords: List<String> = emptyList(),
) {
  EMAIL(
    key = "email",
    label = "Email",
    chipLabel = "Email",
    profileLabels = listOf("Email", "E-mail", "Recovery Email", "Email Address"),
    keywords = listOf("email", "e-mail", "mail", "user_email", "login_id"),
  ),
  PASSWORD(
    key = "password",
    label = "Password",
    chipLabel = "Password",
    isSecret = true,
    profileLabels = listOf("Password", "Passphrase", "Passcode"),
    keywords = listOf("password", "passwd", "passcode", "pwd", "secret"),
  ),
  CONFIRM_PASSWORD(
    key = "confirm_password",
    label = "Confirm Password",
    chipLabel = "Confirm Pwd",
    isSecret = true,
    profileLabels = listOf("Confirm Password", "Password"),
    keywords = listOf("confirm password", "confirm_password", "retype password", "repeat password", "verify password", "password2", "pwd_confirm"),
  ),
  PHONE(
    key = "phone",
    label = "Phone Number",
    chipLabel = "Phone",
    profileLabels = listOf("Phone Number", "Full Phone", "Phone", "Mobile", "Alternate Phone"),
    keywords = listOf("phone", "mobile", "tel", "telephone", "cell", "whatsapp", "contact_number"),
  ),
  FIRST_NAME(
    key = "firstname",
    label = "First Name",
    chipLabel = "First Name",
    profileLabels = listOf("First Name", "Given Name", "Forename"),
    keywords = listOf("first name", "firstname", "first_name", "fname", "given name", "given_name"),
  ),
  MIDDLE_NAME(
    key = "middlename",
    label = "Middle Name",
    chipLabel = "Middle Name",
    profileLabels = listOf("Middle Name"),
    keywords = listOf("middle name", "middlename", "middle_name", "mname"),
  ),
  LAST_NAME(
    key = "lastname",
    label = "Last Name",
    chipLabel = "Last Name",
    profileLabels = listOf("Last Name", "Surname", "Family Name"),
    keywords = listOf("last name", "lastname", "last_name", "lname", "surname", "family name", "family_name"),
  ),
  FULL_NAME(
    key = "fullname",
    label = "Full Name",
    chipLabel = "Full Name",
    profileLabels = listOf("Full Name", "Name"),
    keywords = listOf("full name", "fullname", "full_name", "your name", "display name", "display_name"),
  ),
  USERNAME(
    key = "username",
    label = "Username",
    chipLabel = "Username",
    profileLabels = listOf("Username", "User ID", "Handle"),
    keywords = listOf("username", "user name", "user_name", "userid", "user_id", "handle"),
  ),
  DOB(
    key = "dob",
    label = "Date of Birth",
    chipLabel = "DOB",
    profileLabels = listOf("Date of Birth", "DOB", "Birthday", "Birthdate"),
    keywords = listOf("dob", "date of birth", "date_of_birth", "birthday", "birthdate", "birth date"),
  ),
  BIRTH_DAY(
    key = "birth_day",
    label = "Birth Day",
    chipLabel = "Birth Day",
    profileLabels = listOf("Birth Day", "Day"),
    keywords = listOf("birth day", "birth_day", "dob_day", "bday_day"),
  ),
  BIRTH_MONTH(
    key = "birth_month",
    label = "Birth Month",
    chipLabel = "Birth Month",
    profileLabels = listOf("Birth Month", "Month"),
    keywords = listOf("birth month", "birth_month", "dob_month", "bday_month"),
  ),
  BIRTH_YEAR(
    key = "birth_year",
    label = "Birth Year",
    chipLabel = "Birth Year",
    profileLabels = listOf("Birth Year", "Year"),
    keywords = listOf("birth year", "birth_year", "dob_year", "bday_year"),
  ),
  AGE(
    key = "age",
    label = "Age",
    chipLabel = "Age",
    profileLabels = listOf("Age"),
    keywords = listOf("age"),
  ),
  OTP(
    key = "otp",
    label = "OTP / Verification Code",
    chipLabel = "OTP",
    isSecret = true,
    profileLabels = listOf("OTP Code", "OTP", "Verification Code"),
    keywords = listOf("otp", "verification code", "verify code", "one-time", "one time", "2fa", "totp", "auth code", "security code"),
  ),
  PIN(
    key = "pin",
    label = "PIN Code",
    chipLabel = "PIN",
    isSecret = true,
    profileLabels = listOf("PIN Code", "PIN"),
    keywords = listOf("pin", "pin code", "passpin"),
  ),
  ADDRESS(
    key = "address",
    label = "Street Address",
    chipLabel = "Address",
    profileLabels = listOf("Address", "Street Address", "Street"),
    keywords = listOf("address", "street", "addr", "address_line"),
  ),
  CITY(
    key = "city",
    label = "City",
    chipLabel = "City",
    profileLabels = listOf("City", "Town"),
    keywords = listOf("city", "town", "locality"),
  ),
  STATE(
    key = "state",
    label = "State / Province",
    chipLabel = "State",
    profileLabels = listOf("State / Province", "State", "Province", "Region"),
    keywords = listOf("state", "province", "region"),
  ),
  ZIP(
    key = "zip",
    label = "Postal / ZIP Code",
    chipLabel = "ZIP",
    profileLabels = listOf("Postal / ZIP Code", "ZIP", "Postal Code", "Postcode"),
    keywords = listOf("zip", "postal", "postcode", "pincode", "pin_code"),
  ),
  COUNTRY(
    key = "country",
    label = "Country",
    chipLabel = "Country",
    profileLabels = listOf("Country"),
    keywords = listOf("country", "nation"),
  ),
  COMPANY(
    key = "company",
    label = "Company",
    chipLabel = "Company",
    profileLabels = listOf("Company", "Organization"),
    keywords = listOf("company", "organization", "org", "employer", "business"),
  ),
  JOB_TITLE(
    key = "job_title",
    label = "Job Title",
    chipLabel = "Job Title",
    profileLabels = listOf("Job Title", "Title", "Role"),
    keywords = listOf("job title", "job_title", "occupation", "position"),
  ),
  WEBSITE(
    key = "website",
    label = "Website",
    chipLabel = "Website",
    profileLabels = listOf("Website", "URL", "Homepage"),
    keywords = listOf("website", "url", "homepage", "site"),
  ),
  SOCIAL_HANDLE(
    key = "social",
    label = "Social Handle",
    chipLabel = "Social",
    profileLabels = listOf("Social Handle", "Twitter", "Instagram"),
    keywords = listOf("social", "twitter", "instagram", "linkedin", "tiktok"),
  ),
  SECURITY_ANSWER(
    key = "security_answer",
    label = "Security Answer",
    chipLabel = "Sec Answer",
    isSecret = true,
    profileLabels = listOf("Security Answer"),
    keywords = listOf("security answer", "security_answer", "secret answer"),
  ),
  CHECKBOX(
    key = "checkbox",
    label = "Checkbox / Toggle",
    chipLabel = "Checkbox",
    profileLabels = emptyList(),
    keywords = listOf("checkbox", "agree", "terms", "accept", "consent", "remember me"),
  ),
  CUSTOM(
    key = "custom",
    label = "Custom Field",
    chipLabel = "Custom",
    profileLabels = emptyList(),
    keywords = emptyList(),
  ),
  UNKNOWN(
    key = "unknown",
    label = "Unassigned",
    chipLabel = "Assign",
    profileLabels = emptyList(),
    keywords = emptyList(),
  );

  companion object {
    val assignableTypes: List<FieldType>
      get() = entries.filter { it != UNKNOWN }

    fun fromKey(key: String?): FieldType {
      if (key.isNullOrBlank()) return UNKNOWN
      return entries.firstOrNull { it.key.equals(key, ignoreCase = true) } ?: UNKNOWN
    }
  }
}

object FieldTypeMapper {

  private const val MASKED_SECRET = "••••••••"

  fun classify(
    hint: String = "",
    contentDescription: String = "",
    inputType: Int = InputType.TYPE_NULL,
    viewId: String = "",
    className: String = "",
    isPasswordNode: Boolean = false,
  ): FieldType {
    val lowerClass = className.lowercase()
    if (
      lowerClass.contains("checkbox") ||
        lowerClass.contains("compoundbutton") ||
        lowerClass.contains("switch") ||
        lowerClass.contains("togglebutton")
    ) {
      return FieldType.CHECKBOX
    }

    val resourceIdTail = viewId.substringAfterLast('/').lowercase()
    val combined =
      listOf(hint, contentDescription, resourceIdTail)
        .filter { it.isNotBlank() }
        .joinToString(" ")
        .lowercase()
        .replace('-', ' ')
        .replace('_', ' ')

    // Password checks take highest priority
    val inputClass = inputType and InputType.TYPE_MASK_CLASS
    val inputVariation = inputType and InputType.TYPE_MASK_VARIATION
    val isPasswordInputType =
      isPasswordNode ||
        (inputClass == InputType.TYPE_CLASS_TEXT &&
          (inputVariation == InputType.TYPE_TEXT_VARIATION_PASSWORD ||
            inputVariation == InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD ||
            inputVariation == InputType.TYPE_TEXT_VARIATION_WEB_PASSWORD)) ||
        (inputClass == InputType.TYPE_CLASS_NUMBER &&
          inputVariation == InputType.TYPE_NUMBER_VARIATION_PASSWORD)

    if (isPasswordInputType || matchesAny(combined, FieldType.CONFIRM_PASSWORD.keywords)) {
      return if (matchesAny(combined, FieldType.CONFIRM_PASSWORD.keywords)) {
        FieldType.CONFIRM_PASSWORD
      } else {
        FieldType.PASSWORD
      }
    }

    // Specific keyword matching (ordered most-specific first)
    val orderedCandidates =
      listOf(
        FieldType.CONFIRM_PASSWORD,
        FieldType.OTP,
        FieldType.PIN,
        FieldType.EMAIL,
        FieldType.FIRST_NAME,
        FieldType.MIDDLE_NAME,
        FieldType.LAST_NAME,
        FieldType.FULL_NAME,
        FieldType.USERNAME,
        FieldType.PHONE,
        FieldType.DOB,
        FieldType.BIRTH_DAY,
        FieldType.BIRTH_MONTH,
        FieldType.BIRTH_YEAR,
        FieldType.ZIP,
        FieldType.ADDRESS,
        FieldType.CITY,
        FieldType.STATE,
        FieldType.COUNTRY,
        FieldType.COMPANY,
        FieldType.JOB_TITLE,
        FieldType.WEBSITE,
        FieldType.SOCIAL_HANDLE,
        FieldType.SECURITY_ANSWER,
        FieldType.PASSWORD,
        FieldType.AGE,
      )

    for (candidate in orderedCandidates) {
      if (matchesAny(combined, candidate.keywords)) {
        return candidate
      }
    }

    // Fallback to Android InputType variation hints
    if (inputClass == InputType.TYPE_CLASS_TEXT) {
      when (inputVariation) {
        InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS,
        InputType.TYPE_TEXT_VARIATION_WEB_EMAIL_ADDRESS -> return FieldType.EMAIL
        InputType.TYPE_TEXT_VARIATION_PERSON_NAME -> return FieldType.FULL_NAME
        InputType.TYPE_TEXT_VARIATION_POSTAL_ADDRESS -> return FieldType.ADDRESS
        InputType.TYPE_TEXT_VARIATION_URI -> return FieldType.WEBSITE
      }
    } else if (inputClass == InputType.TYPE_CLASS_PHONE) {
      return FieldType.PHONE
    } else if (inputClass == InputType.TYPE_CLASS_DATETIME) {
      return FieldType.DOB
    }

    return FieldType.UNKNOWN
  }

  private fun matchesAny(haystack: String, keywords: List<String>): Boolean {
    if (haystack.isBlank()) return false
    return keywords.any { kw ->
      val normalizedKw = kw.replace('_', ' ').replace('-', ' ')
      if (normalizedKw.length <= 3) {
        Regex("\\b${Regex.escape(normalizedKw)}\\b").containsMatchIn(haystack)
      } else {
        haystack.contains(normalizedKw)
      }
    }
  }

  fun isSecretType(fieldType: FieldType): Boolean = fieldType.isSecret

  fun maskValue(value: String?, isSecret: Boolean): String {
    if (isSecret || SecretVault.isEncrypted(value)) return MASKED_SECRET
    if (value.isNullOrEmpty()) return ""
    return value
  }

  /**
   * Resolves the runtime text value for a recorded INPUT_TEXT step:
   * 1. Fixed value assigned explicitly on the step (if non-blank).
   * 2. Profile lookup matched by customFieldName or FieldType.profileLabels.
   * 3. Fallback to non-secret legacy params["text"] for backward compatibility with older saved steps.
   */
  fun resolveValue(
    step: RecordedStep,
    profile: DefaultDataProfile?,
  ): String? {
    if (step.fixedValue.isNotBlank()) {
      return step.fixedValue
    }
    val type = FieldType.fromKey(step.fieldType)
    if (profile != null && profile.fields.isNotEmpty()) {
      // Custom field name lookup first
      if (step.customFieldName.isNotBlank()) {
        val exactCustom =
          profile.fields.firstOrNull {
            it.label.equals(step.customFieldName.trim(), ignoreCase = true)
          }
        if (exactCustom != null && exactCustom.value.isNotBlank()) {
          return exactCustom.value
        }
      }
      // Exact match against known profile labels for the field type
      for (candidateLabel in type.profileLabels) {
        val match =
          profile.fields.firstOrNull {
            it.label.equals(candidateLabel, ignoreCase = true)
          }
        if (match != null && match.value.isNotBlank()) {
          return match.value
        }
      }
      // Loose substring match against field label
      if (type != FieldType.UNKNOWN && type != FieldType.CUSTOM) {
        val fuzzy =
          profile.fields.firstOrNull { field ->
            val fl = field.label.lowercase()
            type.keywords.any { kw -> fl.contains(kw.replace('_', ' ')) }
          }
        if (fuzzy != null && fuzzy.value.isNotBlank()) {
          return fuzzy.value
        }
      }
    }
    // Never fall back to stored text for secret fields
    if (step.isSecret || type.isSecret) {
      return null
    }
    val legacyText = step.params["text"].orEmpty()
    return legacyText.ifBlank { null }
  }

  /**
   * Classifies a table column header into a [FieldType] using label and keyword matching.
   */
  fun classifyColumnName(columnName: String): FieldType {
    val clean = columnName.trim()
    if (clean.isBlank()) return FieldType.UNKNOWN
    for (ft in FieldType.assignableTypes) {
      if (ft.profileLabels.any { it.equals(clean, ignoreCase = true) }) {
        return ft
      }
    }
    return classify(hint = clean, viewId = clean)
  }

  fun isSecretColumn(columnName: String): Boolean = SecretVault.isSecretLabel(columnName)

  /**
   * Finds the best matching column name in [columns] for the given [step].
   * Priority: manual [RecordedStep.columnMapping] -> customFieldName -> exact label -> keyword match.
   */
  fun findMatchingColumn(step: RecordedStep, columns: List<String>): String? {
    if (columns.isEmpty()) return null
    if (step.columnMapping.isNotBlank()) {
      columns.firstOrNull { it.equals(step.columnMapping.trim(), ignoreCase = true) }?.let {
        return it
      }
    }
    if (step.customFieldName.isNotBlank()) {
      columns.firstOrNull { it.equals(step.customFieldName.trim(), ignoreCase = true) }?.let {
        return it
      }
    }
    val type = FieldType.fromKey(step.fieldType)
    if (type != FieldType.UNKNOWN && type != FieldType.CUSTOM) {
      columns.firstOrNull { it.equals(type.key, ignoreCase = true) }?.let { return it }
      for (label in type.profileLabels) {
        columns.firstOrNull { it.equals(label, ignoreCase = true) }?.let { return it }
      }
      columns.firstOrNull { col ->
        val normalized = col.lowercase().replace('_', ' ').replace('-', ' ')
        matchesAny(normalized, type.keywords)
      }?.let { return it }
    }
    return null
  }

  /**
   * Resolves a runtime input value using table row first, then profile fallback, then non-secret legacy text.
   */
  fun resolveValueFromRow(
    step: RecordedStep,
    row: com.example.data.preferences.DataTableRow?,
    columns: List<String>,
    profile: DefaultDataProfile? = null,
  ): String? {
    if (step.fixedValue.isNotBlank()) {
      return step.fixedValue
    }
    if (row != null && columns.isNotEmpty()) {
      val matchedCol = findMatchingColumn(step, columns)
      if (matchedCol != null) {
        val cellVal = row.cells[matchedCol]?.trim().orEmpty()
        if (cellVal.isNotEmpty()) return cellVal
        // When using a table row for a mapped column, empty means missing (don't silently mask with profile)
        return null
      }
    }
    return resolveValue(step, profile)
  }
}
