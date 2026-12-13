package com.danielsalas.reflectorai.ai.response

import android.content.Context
import android.util.Log
import com.danielsalas.reflectorai.R
import com.danielsalas.reflectorai.ai.assistant.AssistantAction
import com.danielsalas.reflectorai.ai.assistant.AssistantReply
import com.danielsalas.reflectorai.ai.assistant.AssistantSettingsStore
import com.danielsalas.reflectorai.data.local.ConversationMessage
import com.google.mlkit.genai.common.FeatureStatus
import com.google.mlkit.genai.common.DownloadStatus
import com.google.mlkit.genai.prompt.Generation
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.io.Reader
import java.time.OffsetDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class ResponseGenerator @Inject constructor(
    private val settingsStore: AssistantSettingsStore,
    @param:ApplicationContext private val context: Context
) {
    suspend fun generate(history: List<ConversationMessage>, languageTag: String): AssistantReply {
        val settings = settingsStore.getSettings()
        val currentMessage = history.lastOrNull { it.role == "user" }?.content.orEmpty()
        if (currentMessage.length > MAX_LOCAL_CURRENT_MESSAGE_CHARS) {
            if (!settings.cloudFallbackEnabled) {
                throw IllegalStateException(
                    context.getString(R.string.assistant_local_request_too_long)
                )
            }
            val apiKey = settingsStore.apiKey()
                ?: throw IllegalStateException(context.getString(R.string.assistant_missing_api_key))
            return withContext(Dispatchers.IO) {
                generateFromApi(history, languageTag, settings.endpoint, settings.model, apiKey)
            }
        }

        var localFailure: Exception? = null
        try {
            generateOnDevice(history, languageTag)?.let { reply ->
                return reply
            }
        } catch (exception: CancellationException) {
            throw exception
        } catch (exception: Exception) {
            localFailure = exception
            Log.w(TAG, "El modelo local no pudo responder; se comprobará el proveedor alternativo.")
        }

        if (settings.cloudFallbackEnabled) {
            val apiKey = settingsStore.apiKey()
                ?: throw IllegalStateException(context.getString(R.string.assistant_missing_api_key))
            return withContext(Dispatchers.IO) {
                generateFromApi(history, languageTag, settings.endpoint, settings.model, apiKey)
            }
        }

        throw IllegalStateException(
            localFailure?.message
                ?: context.getString(R.string.assistant_no_model_available)
        )
    }

    suspend fun prepareLocalModel(
        onFeatureStatus: (Int) -> Unit = {},
        onDownloadStatus: (DownloadStatus) -> Unit = {}
    ) {
        val model = Generation.getClient()
        val status = model.checkStatus()
        onFeatureStatus(status)
        when (status) {
            FeatureStatus.AVAILABLE -> return
            FeatureStatus.DOWNLOADABLE -> model.download().collect(onDownloadStatus)
            FeatureStatus.DOWNLOADING -> throw IllegalStateException(
                context.getString(R.string.assistant_model_downloading)
            )
            else -> throw IllegalStateException(
                context.getString(R.string.assistant_model_unavailable)
            )
        }
        if (model.checkStatus() != FeatureStatus.AVAILABLE) {
            throw IllegalStateException(context.getString(R.string.assistant_model_download_failed))
        }
    }

    private suspend fun generateOnDevice(
        history: List<ConversationMessage>,
        languageTag: String
    ): AssistantReply? {
        val model = Generation.getClient()
        if (model.checkStatus() != FeatureStatus.AVAILABLE) return null

        val prompt = buildString {
            appendLine(requestContext(languageTag))
            appendLine("Conversation:")
            history.takeLast(MAX_LOCAL_HISTORY_MESSAGES).forEach { message ->
                val maximumChars = if (message.role == "user" && message == history.lastOrNull()) {
                    MAX_LOCAL_CURRENT_MESSAGE_CHARS
                } else {
                    MAX_LOCAL_MESSAGE_CHARS
                }
                appendLine("${message.role}: ${message.content.take(maximumChars)}")
            }
            appendLine(
                """Respond naturally without repeating or quoting the user's message. For normal conversation, answer directly in plain text. For an alarm request, return only JSON: {"type":"alarm","hour":0,"minute":0,"label":"..."}. For a calendar event, return only JSON: {"type":"calendar_event","title":"...","start_at":"ISO-8601 with timezone offset","end_at":"ISO-8601 with timezone offset","description":"..."}. Never invent missing date or time details: ask a short follow-up question instead. The app will perform the requested action after any required Android permissions are granted."""
            )
        }
        val output = model.generateContent(prompt).candidates.firstOrNull()?.text?.trim()
            ?.takeIf(String::isNotBlank)
            ?: throw IllegalStateException(context.getString(R.string.assistant_empty_response))
        return parseLocalOutput(output)
    }

    private fun generateFromApi(
        history: List<ConversationMessage>,
        languageTag: String,
        endpoint: String,
        model: String,
        apiKey: String
    ): AssistantReply {
        val url = URL(
            if (endpoint.endsWith("/chat/completions", ignoreCase = true)) {
                endpoint
            } else {
                "$endpoint/chat/completions"
            }
        )
        val connection = url.openConnection() as HttpURLConnection
        try {
            connection.requestMethod = "POST"
            connection.connectTimeout = API_CONNECT_TIMEOUT_MS
            connection.readTimeout = API_READ_TIMEOUT_MS
            connection.instanceFollowRedirects = false
            connection.doOutput = true
            connection.setRequestProperty("Authorization", "Bearer $apiKey")
            connection.setRequestProperty("Content-Type", "application/json")
            connection.setRequestProperty("Accept", "application/json")
            connection.outputStream.bufferedWriter(Charsets.UTF_8).use { writer ->
                writer.write(apiRequest(model, history, languageTag).toString())
            }

            val statusCode = connection.responseCode
            val responseStream = if (statusCode in 200..299) {
                connection.inputStream
            } else {
                connection.errorStream
            }
            val responseLimit = if (statusCode in 200..299) {
                MAX_API_RESPONSE_CHARS
            } else {
                MAX_API_ERROR_CHARS
            }
            val responseBody = responseStream?.bufferedReader(Charsets.UTF_8)?.use { reader ->
                readLimited(reader, responseLimit)
            }.orEmpty()
            if (statusCode !in 200..299) {
                throw IllegalStateException(
                    context.getString(R.string.assistant_api_error, statusCode, responseBody)
                )
            }
            return parseApiResponse(JSONObject(responseBody))
        } finally {
            connection.disconnect()
        }
    }

    private fun apiRequest(
        model: String,
        history: List<ConversationMessage>,
        languageTag: String
    ): JSONObject {
        val messages = JSONArray()
            .put(JSONObject().put("role", "system").put("content", requestContext(languageTag)))
        history.takeLast(MAX_HISTORY_MESSAGES).forEach { message ->
            messages.put(
                JSONObject()
                    .put("role", if (message.role == "assistant") "assistant" else "user")
                    .put("content", message.content.take(MAX_MESSAGE_CHARS))
            )
        }
        return JSONObject()
            .put("model", model)
            .put("messages", messages)
            .put("temperature", 0.3)
            .put("tools", toolDefinitions())
            .put("tool_choice", "auto")
    }

    private fun toolDefinitions(): JSONArray = JSONArray()
        .put(
            functionTool(
                name = "set_alarm",
                description = "Prepare an alarm in the Android Clock app. Use only when the user explicitly asks for an alarm.",
                properties = JSONObject()
                    .put("hour", integerProperty("Hour from 0 to 23"))
                    .put("minute", integerProperty("Minute from 0 to 59"))
                    .put("label", stringProperty("Short alarm label")),
                required = JSONArray().put("hour").put("minute").put("label")
            )
        )
        .put(
            functionTool(
                name = "create_calendar_event",
                description = "Prepare a calendar event. Use only when the user asks to add something to their calendar. Do not guess missing dates or times.",
                properties = JSONObject()
                    .put("title", stringProperty("Event title"))
                    .put("start_at", stringProperty("Event start as ISO-8601 with timezone offset"))
                    .put("end_at", stringProperty("Event end as ISO-8601 with timezone offset"))
                    .put("description", stringProperty("Optional event details")),
                required = JSONArray().put("title").put("start_at").put("end_at")
            )
        )

    private fun functionTool(
        name: String,
        description: String,
        properties: JSONObject,
        required: JSONArray
    ): JSONObject = JSONObject()
        .put("type", "function")
        .put(
            "function",
            JSONObject()
                .put("name", name)
                .put("description", description)
                .put(
                    "parameters",
                    JSONObject()
                        .put("type", "object")
                        .put("properties", properties)
                        .put("required", required)
                )
        )

    private fun integerProperty(description: String): JSONObject =
        JSONObject().put("type", "integer").put("description", description)

    private fun stringProperty(description: String): JSONObject =
        JSONObject().put("type", "string").put("description", description)

    private fun parseApiResponse(response: JSONObject): AssistantReply {
        val message = response.getJSONArray("choices")
            .getJSONObject(0)
            .getJSONObject("message")
        val toolCalls = message.optJSONArray("tool_calls")
        if (toolCalls != null && toolCalls.length() > 0) {
            if (toolCalls.length() > 1) {
                throw IllegalStateException(context.getString(R.string.assistant_multiple_actions))
            }
            val function = toolCalls.getJSONObject(0).getJSONObject("function")
            return parseAction(function.getString("name"), JSONObject(function.getString("arguments")))
        }
        val text = message.optString("content").trim()
        if (text.isBlank()) throw IllegalStateException(
            context.getString(R.string.assistant_empty_response)
        )
        return AssistantReply(text)
    }

    private fun readLimited(reader: Reader, maximumChars: Int): String {
        val output = StringBuilder(minOf(maximumChars, READ_BUFFER_SIZE))
        val buffer = CharArray(READ_BUFFER_SIZE)
        while (output.length < maximumChars) {
            val count = reader.read(buffer, 0, minOf(buffer.size, maximumChars - output.length))
            if (count < 0) break
            output.append(buffer, 0, count)
        }
        return output.toString()
    }

    private fun parseLocalOutput(output: String): AssistantReply {
        val jsonText = output
            .removePrefix("```json")
            .removePrefix("```")
            .removeSuffix("```")
            .trim()
        if (!jsonText.startsWith("{")) return AssistantReply(output)

        return try {
            val payload = JSONObject(jsonText)
            when (payload.optString("type")) {
                "alarm" -> parseAction("set_alarm", payload)
                "calendar_event" -> parseAction("create_calendar_event", payload)
                "answer" -> AssistantReply(payload.getString("text"))
                else -> AssistantReply(output)
            }
        } catch (_: JSONException) {
            AssistantReply(output)
        }
    }

    private fun parseAction(name: String, arguments: JSONObject): AssistantReply {
        val action = when (name) {
            "set_alarm" -> {
                val hour = arguments.getInt("hour")
                val minute = arguments.getInt("minute")
                require(hour in 0..23 && minute in 0..59) {
                    context.getString(R.string.assistant_invalid_alarm)
                }
                AssistantAction.SetAlarm(
                    hour = hour,
                    minute = minute,
                    label = arguments.optString("label").take(MAX_ALARM_LABEL_CHARS)
                )
            }
            "create_calendar_event" -> {
                val title = arguments.getString("title").trim()
                require(title.isNotEmpty() && title.length <= MAX_EVENT_TITLE_CHARS) {
                    context.getString(R.string.assistant_invalid_event)
                }
                val startAt = parseDateTime(arguments.getString("start_at"))
                val endAt = parseDateTime(arguments.getString("end_at"))
                require(endAt.isAfter(startAt)) {
                    context.getString(R.string.assistant_invalid_event_time)
                }
                AssistantAction.CreateCalendarEvent(
                    title = title,
                    startAt = startAt.format(DateTimeFormatter.ISO_OFFSET_DATE_TIME),
                    endAt = endAt.format(DateTimeFormatter.ISO_OFFSET_DATE_TIME),
                    description = arguments.optString("description").take(MAX_EVENT_DESCRIPTION_CHARS)
                )
            }
            else -> throw IllegalStateException(
                context.getString(R.string.assistant_unknown_action, name)
            )
        }
        return AssistantReply(actionAcknowledgement(action), action)
    }

    private fun parseDateTime(value: String): OffsetDateTime {
        return try {
            OffsetDateTime.parse(value)
        } catch (exception: java.time.format.DateTimeParseException) {
            throw IllegalArgumentException(
                context.getString(R.string.assistant_invalid_event_time),
                exception
            )
        }
    }

    private fun actionAcknowledgement(action: AssistantAction): String =
        when (action) {
            is AssistantAction.SetAlarm -> context.getString(
                R.string.assistant_alarm_started,
                "%02d:%02d".format(action.hour, action.minute)
            )
            is AssistantAction.CreateCalendarEvent -> context.getString(
                R.string.assistant_event_started,
                action.title
            )
        }

    private fun systemInstruction(languageTag: String): String =
        "You are a capable personal assistant. Reply in the user's selected language ($languageTag). " +
            "Answer the question or carry out a clearly requested supported action. Never echo, quote, " +
            "or merely confirm the user's words. Ask one concise follow-up question when essential " +
            "information is missing. Supported actions are setting an alarm and creating a calendar event. " +
            "For these requests, call the matching tool rather than replying as if it were done. Never claim " +
            "an action completed; the app will execute it after any required Android permissions are granted. Return no more " +
            "than one action per turn."

    private fun requestContext(languageTag: String): String =
        "${systemInstruction(languageTag)} Current local date and time: ${OffsetDateTime.now()}. " +
            "Local timezone: ${ZoneId.systemDefault().id}."

    private companion object {
        const val TAG = "ResponseGenerator"
        const val MAX_HISTORY_MESSAGES = 12
        const val MAX_MESSAGE_CHARS = 2_000
        const val MAX_LOCAL_HISTORY_MESSAGES = 6
        const val MAX_LOCAL_MESSAGE_CHARS = 800
        const val MAX_LOCAL_CURRENT_MESSAGE_CHARS = 4_000
        const val MAX_ALARM_LABEL_CHARS = 80
        const val MAX_EVENT_TITLE_CHARS = 200
        const val MAX_EVENT_DESCRIPTION_CHARS = 1_000
        const val MAX_API_RESPONSE_CHARS = 32_000
        const val MAX_API_ERROR_CHARS = 1_000
        const val READ_BUFFER_SIZE = 4_096
        const val API_CONNECT_TIMEOUT_MS = 15_000
        const val API_READ_TIMEOUT_MS = 45_000
    }
}
