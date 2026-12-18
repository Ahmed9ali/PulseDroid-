package com.example

import com.example.data.preferences.DataTableItem
import com.example.data.preferences.DataTableRow
import com.example.data.preferences.DefaultDataField
import com.example.data.preferences.DefaultDataProfile
import com.example.data.preferences.MyDataBackupPayload
import com.example.data.preferences.WorkspaceToolsRepository
import com.example.data.preferences.WorkspaceToolsState
import com.example.engine.CsvTableParser
import com.example.engine.FieldType
import com.example.engine.FieldTypeMapper
import com.example.engine.RecordedStep
import com.example.engine.RecordedStepKind
import com.example.engine.RecorderPulseScriptCodec
import com.example.engine.SecretVault
import javax.crypto.KeyGenerator
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.junit.After
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class Issue1SecurityTest {

  private val json = Json {
    ignoreUnknownKeys = true
    encodeDefaults = true
  }

  @Before
  fun setUp() {
    val keyGen = KeyGenerator.getInstance("AES").apply { init(256) }
    val testKey = keyGen.generateKey()
    SecretVault.overrideCipherForTesting(SecretVault.createKeyCipher(testKey))
  }

  @After
  fun tearDown() {
    SecretVault.overrideCipherForTesting(null)
  }

  @Test
  fun base64RoundTripHandlesAllPaddingLengths() {
    for (len in listOf(0, 1, 2, 3, 4, 15, 16, 37, 128)) {
      val bytes = ByteArray(len) { idx -> ((idx * 31 + 7) and 0xFF).toByte() }
      val encoded = SecretVault.encodeBase64(bytes)
      val decoded = SecretVault.decodeBase64(encoded)
      assertArrayEquals("Mismatch for length $len", bytes, decoded)
    }
  }

  @Test
  fun secretVaultEncryptDecryptAndIdempotency() {
    val secret = "Sup3r!Secret#2026"
    val encrypted = SecretVault.encryptIfNeeded(secret)
    assertTrue(SecretVault.isEncrypted(encrypted))
    assertFalse(encrypted.contains(secret))

    // Idempotent when called again on already-encrypted token
    assertEquals(encrypted, SecretVault.encryptIfNeeded(encrypted))

    // Randomized IV produces different ciphertexts for the same plaintext
    val encrypted2 = SecretVault.encryptIfNeeded(secret)
    assertNotEquals(encrypted, encrypted2)

    // Decrypt recovers exact plaintext
    assertEquals(secret, SecretVault.decryptIfEncrypted(encrypted))
    assertEquals(secret, SecretVault.decryptIfEncrypted(encrypted2))

    // Legacy plaintext passes through until migrated
    assertEquals("legacy-plain", SecretVault.decryptIfEncrypted("legacy-plain"))

    // Redacted placeholder is never stored as a real secret
    assertEquals("", SecretVault.encryptIfNeeded(SecretVault.EXPORT_PLACEHOLDER))

    // Corrupted ciphertext fails closed to empty string
    assertEquals("", SecretVault.decryptIfEncrypted("${SecretVault.ENC_PREFIX}!!!invalid!!!"))
  }

  @Test
  fun legacyPlaintextJsonLoadsAndMigratesToEncryptedForm() {
    val legacyJson =
      """
      {
        "initialized": true,
        "defaultDataProfiles": [
          {
            "id": "p1",
            "name": "Legacy Profile",
            "fields": [
              {"id": "f1", "label": "Email", "value": "alice@example.com"},
              {"id": "f2", "label": "Password", "value": "PlainOldPass!9"},
              {"id": "f3", "label": "Security Answer", "value": "Oakwood Elementary"}
            ]
          }
        ],
        "dataTables": [
          {
            "id": "t1",
            "name": "Signups",
            "columns": ["email", "password", "pin"],
            "rows": [
              {"id": "r1", "cells": {"email": "bob@example.com", "password": "RowPassword#7", "pin": "4321"}}
            ]
          }
        ]
      }
      """
        .trimIndent()

    val loaded = json.decodeFromString<WorkspaceToolsState>(legacyJson)
    val (migrated, changed) = WorkspaceToolsRepository.encryptSecretsInState(loaded)
    assertTrue("Expected legacy plaintext secrets to trigger migration", changed)

    val storedJson = json.encodeToString(migrated)
    assertFalse(storedJson.contains("PlainOldPass!9"))
    assertFalse(storedJson.contains("Oakwood Elementary"))
    assertFalse(storedJson.contains("RowPassword#7"))
    assertFalse(storedJson.contains("4321"))
    assertTrue(storedJson.contains("alice@example.com"))
    assertTrue(storedJson.contains("bob@example.com"))

    // Replay decrypts exact original values
    val migratedProfile = migrated.defaultDataProfiles.first()
    val migratedPwd = migratedProfile.fields.first { it.label == "Password" }
    assertTrue(migratedPwd.isSecret)
    assertTrue(SecretVault.isEncrypted(migratedPwd.value))
    assertEquals("PlainOldPass!9", SecretVault.decryptIfEncrypted(migratedPwd.value))

    val migratedTable = migrated.dataTables.first()
    assertTrue(migratedTable.secretColumns.contains("password"))
    assertTrue(migratedTable.secretColumns.contains("pin"))
    val row = migratedTable.rows.first()
    assertEquals("RowPassword#7", SecretVault.decryptIfEncrypted(row.cells["password"].orEmpty()))
    assertEquals("4321", SecretVault.decryptIfEncrypted(row.cells["pin"].orEmpty()))

    // Running migration a second time is a no-op
    val (_, changedAgain) = WorkspaceToolsRepository.encryptSecretsInState(migrated)
    assertFalse(changedAgain)
  }

  @Test
  fun csvAndJsonExportsRedactSecretsAndCiphertext() {
    val encPwd = SecretVault.encryptIfNeeded("TopSecret99!")
    val encCustom = SecretVault.encryptIfNeeded("CustomSecret42")

    val profile =
      DefaultDataProfile(
        id = "p1",
        name = "Main",
        fields =
          listOf(
            DefaultDataField(id = "f1", label = "Email", value = "me@example.com"),
            DefaultDataField(id = "f2", label = "Password", value = encPwd, isSecret = true),
            DefaultDataField(
              id = "f3",
              label = "Custom Token",
              value = encCustom,
              isSecret = true,
            ),
          ),
      )

    val table =
      DataTableItem(
        id = "t1",
        name = "Accounts",
        columns = listOf("email", "password", "note"),
        secretColumns = setOf("password"),
        rows =
          listOf(
            DataTableRow(
              id = "r1",
              cells = mapOf("email" to "user@example.com", "password" to encPwd, "note" to encCustom),
            )
          ),
      )

    val csv = CsvTableParser.tableToCsv(table)
    assertTrue(csv.contains("user@example.com"))
    assertTrue(csv.contains(SecretVault.EXPORT_PLACEHOLDER))
    assertFalse(csv.contains("TopSecret99!"))
    assertFalse(csv.contains("CustomSecret42"))
    assertFalse(csv.contains(SecretVault.ENC_PREFIX))

    val backup =
      WorkspaceToolsRepository.sanitizeBackupPayloadForExport(
        MyDataBackupPayload(defaultDataProfiles = listOf(profile), dataTables = listOf(table))
      )
    val backupJson = json.encodeToString(backup)
    assertTrue(backupJson.contains("me@example.com"))
    assertTrue(backupJson.contains("user@example.com"))
    assertTrue(backupJson.contains(SecretVault.EXPORT_PLACEHOLDER))
    assertFalse(backupJson.contains("TopSecret99!"))
    assertFalse(backupJson.contains("CustomSecret42"))
    assertFalse(backupJson.contains(SecretVault.ENC_PREFIX))
  }

  @Test
  fun maskValueAndPulseScriptNeverLeakSecretsOrCiphertext() {
    val enc = SecretVault.encryptIfNeeded("MySecretPwd!")
    assertEquals("••••••••", FieldTypeMapper.maskValue(enc, isSecret = false))
    assertEquals("••••••••", FieldTypeMapper.maskValue("MySecretPwd!", isSecret = true))
    assertEquals("visible@example.com", FieldTypeMapper.maskValue("visible@example.com", isSecret = false))

    val secretStep =
      RecordedStep(
        kind = RecordedStepKind.INPUT_TEXT,
        label = "Enter Password",
        summary = "Password field",
        fieldType = FieldType.PASSWORD.key,
        columnMapping = "password",
        fixedValue = enc,
        isSecret = true,
      )
    val disguisedStep =
      RecordedStep(
        kind = RecordedStepKind.INPUT_TEXT,
        label = "Enter Token",
        summary = "API key field",
        fieldType = FieldType.CUSTOM.key,
        customFieldName = "api_key",
        fixedValue = "sk-live-secret-12345",
        isSecret = false,
      )
    val script = RecorderPulseScriptCodec.serializeToPulseScript(listOf(secretStep, disguisedStep))
    assertFalse(script.contains("MySecretPwd!"))
    assertFalse(script.contains(SecretVault.ENC_PREFIX))
    assertFalse(script.contains("sk-live-secret-12345"))
    assertTrue(script.contains("secret"))
  }
}
