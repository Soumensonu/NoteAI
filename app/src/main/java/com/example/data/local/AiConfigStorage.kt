package com.example.data.local

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import java.nio.charset.StandardCharsets
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class AiResponseLanguage(val code: String, val displayLabel: String, val promptInstruction: String) {
  AUTO(
    code = "auto",
    displayLabel = "Auto",
    promptInstruction = "Respond in the same language as the user's note or question (supporting English and all major Indian languages).",
  ),
  ENGLISH(
    code = "en",
    displayLabel = "English",
    promptInstruction = "Always respond clearly in English.",
  ),
  HINDI(
    code = "hi",
    displayLabel = "हिन्दी (Hindi)",
    promptInstruction = "Always respond clearly in Hindi (हिन्दी), keeping technical terms readable.",
  ),
  BENGALI(
    code = "bn",
    displayLabel = "বাংলা (Bengali)",
    promptInstruction = "Always respond clearly in Bengali (বাংলা), keeping technical terms readable.",
  ),
  TAMIL(
    code = "ta",
    displayLabel = "தமிழ் (Tamil)",
    promptInstruction = "Always respond clearly in Tamil (தமிழ்), keeping technical terms readable.",
  ),
  TELUGU(
    code = "te",
    displayLabel = "తెలుగు (Telugu)",
    promptInstruction = "Always respond clearly in Telugu (తెలుగు), keeping technical terms readable.",
  ),
  KANNADA(
    code = "kn",
    displayLabel = "ಕನ್ನಡ (Kannada)",
    promptInstruction = "Always respond clearly in Kannada (ಕನ್ನಡ), keeping technical terms readable.",
  ),
  MALAYALAM(
    code = "ml",
    displayLabel = "മലയാളം (Malayalam)",
    promptInstruction = "Always respond clearly in Malayalam (മലയാളം), keeping technical terms readable.",
  ),
  MARATHI(
    code = "mr",
    displayLabel = "मराठी (Marathi)",
    promptInstruction = "Always respond clearly in Marathi (मराठी), keeping technical terms readable.",
  ),
  GUJARATI(
    code = "gu",
    displayLabel = "ગુજરાતી (Gujarati)",
    promptInstruction = "Always respond clearly in Gujarati (ગુજરાતી), keeping technical terms readable.",
  ),
  PUNJABI(
    code = "pa",
    displayLabel = "ਪੰਜਾਬੀ (Punjabi)",
    promptInstruction = "Always respond clearly in Punjabi (ਪੰਜਾਬੀ), keeping technical terms readable.",
  ),
  ODIA(
    code = "or",
    displayLabel = "ଓଡ଼ିଆ (Odia)",
    promptInstruction = "Always respond clearly in Odia (ଓଡ଼ିଆ), keeping technical terms readable.",
  ),
  ASSAMESE(
    code = "as",
    displayLabel = "অসমীয়া (Assamese)",
    promptInstruction = "Always respond clearly in Assamese (অসমীয়া), keeping technical terms readable.",
  ),
  URDU(
    code = "ur",
    displayLabel = "اردو (Urdu)",
    promptInstruction = "Always respond clearly in Urdu (اردو), keeping technical terms readable.",
  );

  companion object {
    fun fromCode(code: String?): AiResponseLanguage =
      entries.firstOrNull { it.code == code } ?: AUTO
  }
}

data class TokenUsageStats(
  val promptTokens: Long = 0L,
  val outputTokens: Long = 0L,
  val thoughtTokens: Long = 0L,
) {
  val totalTokens: Long
    get() = promptTokens + outputTokens + thoughtTokens
}

data class AiConfigSnapshot(
  val hasApiKey: Boolean = false,
  val fastModel: String = AiConfigStorage.DEFAULT_FAST_MODEL,
  val chatModel: String = AiConfigStorage.DEFAULT_CHAT_MODEL,
  val responseLanguage: AiResponseLanguage = AiResponseLanguage.AUTO,
  val tokenUsage: TokenUsageStats = TokenUsageStats(),
  val availableModels: List<String> = AiConfigStorage.DEFAULT_MODEL_LIST,
)

/**
 * Stores the user's Gemini API key encrypted with **Android Keystore (AES-256-GCM)**
 * inside private SharedPreferences, along with model, language, and token usage prefs.
 *
 * Security rules:
 * - Never hardcodes any API key.
 * - Never logs the plaintext or ciphertext API key.
 */
class AiConfigStorage(context: Context) {

  private val prefs =
    context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

  private val _configFlow = MutableStateFlow(loadSnapshot())
  val configFlow: StateFlow<AiConfigSnapshot> = _configFlow.asStateFlow()

  fun getApiKey(): String? {
    val encodedCipher = prefs.getString(KEY_API_CIPHERTEXT, null) ?: return null
    val encodedIv = prefs.getString(KEY_API_IV, null) ?: return null
    return try {
      val cipherBytes = Base64.decode(encodedCipher, Base64.NO_WRAP)
      val ivBytes = Base64.decode(encodedIv, Base64.NO_WRAP)
      val cipher = Cipher.getInstance(AES_GCM_TRANSFORMATION)
      val spec = GCMParameterSpec(GCM_TAG_LENGTH_BITS, ivBytes)
      cipher.init(Cipher.DECRYPT_MODE, getOrCreateSecretKey(), spec)
      val plainBytes = cipher.doFinal(cipherBytes)
      String(plainBytes, StandardCharsets.UTF_8).trim().ifEmpty { null }
    } catch (_: Exception) {
      // Do not log key material or crash if Keystore key was invalidated
      null
    }
  }

  fun hasApiKey(): Boolean = !prefs.getString(KEY_API_CIPHERTEXT, null).isNullOrBlank()

  fun saveApiKey(rawKey: String): Boolean {
    val clean = rawKey.trim()
    if (clean.isEmpty()) return false
    return try {
      val cipher = Cipher.getInstance(AES_GCM_TRANSFORMATION)
      cipher.init(Cipher.ENCRYPT_MODE, getOrCreateSecretKey())
      val iv = cipher.iv
      val encrypted = cipher.doFinal(clean.toByteArray(StandardCharsets.UTF_8))

      prefs.edit()
        .putString(KEY_API_CIPHERTEXT, Base64.encodeToString(encrypted, Base64.NO_WRAP))
        .putString(KEY_API_IV, Base64.encodeToString(iv, Base64.NO_WRAP))
        .apply()
      refreshFlow()
      true
    } catch (_: Exception) {
      false
    }
  }

  fun clearApiKey() {
    prefs.edit()
      .remove(KEY_API_CIPHERTEXT)
      .remove(KEY_API_IV)
      .apply()
    refreshFlow()
  }

  fun getFastModel(): String =
    prefs.getString(KEY_FAST_MODEL, DEFAULT_FAST_MODEL)?.ifBlank { DEFAULT_FAST_MODEL }
      ?: DEFAULT_FAST_MODEL

  fun setFastModel(modelId: String) {
    val clean = modelId.trim().removePrefix("models/")
    if (clean.isEmpty()) return
    prefs.edit().putString(KEY_FAST_MODEL, clean).apply()
    refreshFlow()
  }

  fun getChatModel(): String =
    prefs.getString(KEY_CHAT_MODEL, DEFAULT_CHAT_MODEL)?.ifBlank { DEFAULT_CHAT_MODEL }
      ?: DEFAULT_CHAT_MODEL

  fun setChatModel(modelId: String) {
    val clean = modelId.trim().removePrefix("models/")
    if (clean.isEmpty()) return
    prefs.edit().putString(KEY_CHAT_MODEL, clean).apply()
    refreshFlow()
  }

  fun getResponseLanguage(): AiResponseLanguage =
    AiResponseLanguage.fromCode(prefs.getString(KEY_RESPONSE_LANG, AiResponseLanguage.AUTO.code))

  fun setResponseLanguage(language: AiResponseLanguage) {
    prefs.edit().putString(KEY_RESPONSE_LANG, language.code).apply()
    refreshFlow()
  }

  fun saveAvailableModels(models: List<String>) {
    val cleaned = models.map { it.removePrefix("models/").trim() }.filter { it.isNotEmpty() }.distinct()
    if (cleaned.isEmpty()) return
    prefs.edit().putString(KEY_AVAILABLE_MODELS, cleaned.joinToString(",")).apply()
    refreshFlow()
  }

  fun getAvailableModels(): List<String> {
    val raw = prefs.getString(KEY_AVAILABLE_MODELS, null).orEmpty()
    val parsed = raw.split(",").map { it.trim() }.filter { it.isNotEmpty() }
    return if (parsed.isEmpty()) DEFAULT_MODEL_LIST else (parsed + DEFAULT_MODEL_LIST).distinct()
  }

  fun recordTokenUsage(promptDelta: Long, outputDelta: Long, thoughtDelta: Long) {
    val currentPrompt = prefs.getLong(KEY_PROMPT_TOKENS, 0L)
    val currentOutput = prefs.getLong(KEY_OUTPUT_TOKENS, 0L)
    val currentThought = prefs.getLong(KEY_THOUGHT_TOKENS, 0L)
    prefs.edit()
      .putLong(KEY_PROMPT_TOKENS, currentPrompt + promptDelta.coerceAtLeast(0L))
      .putLong(KEY_OUTPUT_TOKENS, currentOutput + outputDelta.coerceAtLeast(0L))
      .putLong(KEY_THOUGHT_TOKENS, currentThought + thoughtDelta.coerceAtLeast(0L))
      .apply()
    refreshFlow()
  }

  fun resetTokenUsage() {
    prefs.edit()
      .putLong(KEY_PROMPT_TOKENS, 0L)
      .putLong(KEY_OUTPUT_TOKENS, 0L)
      .putLong(KEY_THOUGHT_TOKENS, 0L)
      .apply()
    refreshFlow()
  }

  private fun loadSnapshot(): AiConfigSnapshot =
    AiConfigSnapshot(
      hasApiKey = hasApiKey(),
      fastModel = getFastModel(),
      chatModel = getChatModel(),
      responseLanguage = getResponseLanguage(),
      tokenUsage =
        TokenUsageStats(
          promptTokens = prefs.getLong(KEY_PROMPT_TOKENS, 0L),
          outputTokens = prefs.getLong(KEY_OUTPUT_TOKENS, 0L),
          thoughtTokens = prefs.getLong(KEY_THOUGHT_TOKENS, 0L),
        ),
      availableModels = getAvailableModels(),
    )

  private fun refreshFlow() {
    _configFlow.value = loadSnapshot()
  }

  private fun getOrCreateSecretKey(): SecretKey {
    val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
    val existing = keyStore.getKey(KEY_ALIAS, null) as? SecretKey
    if (existing != null) return existing

    val generator =
      KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
    val spec =
      KeyGenParameterSpec.Builder(
        KEY_ALIAS,
        KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT,
      )
        .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
        .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
        .setKeySize(256)
        .build()
    generator.init(spec)
    return generator.generateKey()
  }

  companion object {
    const val DEFAULT_FAST_MODEL = "gemini-3.5-flash-lite"
    const val DEFAULT_CHAT_MODEL = "gemini-helium"
    val DEFAULT_MODEL_LIST =
      listOf(
        "gemini-3.5-flash-lite",
        "gemini-helium",
        "gemini-4-neon",
      )

    private const val PREFS_NAME = "noteai_secure_ai_prefs"
    private const val ANDROID_KEYSTORE = "AndroidKeyStore"
    private const val KEY_ALIAS = "noteai_gemini_api_key_aes256"
    private const val AES_GCM_TRANSFORMATION = "AES/GCM/NoPadding"
    private const val GCM_TAG_LENGTH_BITS = 128

    private const val KEY_API_CIPHERTEXT = "api_key_ciphertext"
    private const val KEY_API_IV = "api_key_iv"
    private const val KEY_FAST_MODEL = "fast_model_id"
    private const val KEY_CHAT_MODEL = "chat_model_id"
    private const val KEY_RESPONSE_LANG = "response_language"
    private const val KEY_AVAILABLE_MODELS = "available_models_csv"
    private const val KEY_PROMPT_TOKENS = "tokens_prompt"
    private const val KEY_OUTPUT_TOKENS = "tokens_output"
    private const val KEY_THOUGHT_TOKENS = "tokens_thought"
  }
}
