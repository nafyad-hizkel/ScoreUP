package com.example.data

import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject
import java.util.Locale

data class ParsedContentImport(
    val subject: String,
    val resolvedSubjectId: String,
    val chapter: String,
    val items: List<ContentItem>
)

sealed interface ContentImportParseResult {
    data class Valid(val payload: ParsedContentImport) : ContentImportParseResult
    data class Invalid(val errors: List<String>) : ContentImportParseResult
}

/**
 * Strictly validates editor JSON imports matching:
 * {
 *   "subject": "...",
 *   "chapter": "...",
 *   "items": [
 *     { "type", "topic", "pageStart", "pageEnd", "difficulty", "level",
 *       "title", "body", "options", "answerIndex", "url", "source" }
 *   ]
 * }
 */
object ContentJsonParser {

    fun parse(rawJson: String): ContentImportParseResult {
        val trimmed = rawJson.trim().removePrefix("\uFEFF")
        if (trimmed.isEmpty()) {
            return ContentImportParseResult.Invalid(listOf("The selected file is empty."))
        }

        val root = try {
            JSONObject(trimmed)
        } catch (e: JSONException) {
            return ContentImportParseResult.Invalid(
                listOf("Invalid JSON syntax: ${e.message ?: "could not parse file"}")
            )
        }

        val errors = mutableListOf<String>()

        val subject = root.optString("subject", "").trim()
        if (subject.isEmpty()) {
            errors.add("Missing required top-level field \"subject\".")
        }
        val resolvedSubjectId = SubjectCatalog.resolveSubjectId(subject)
        if (subject.isNotEmpty() && resolvedSubjectId == null) {
            errors.add("Unknown subject \"$subject\". Use one of the 13 Grade 10 subjects.")
        }

        val chapter = root.optString("chapter", "").trim()
        if (chapter.isEmpty()) {
            errors.add("Missing required top-level field \"chapter\".")
        } else if (chapter.length > 200) {
            errors.add("Field \"chapter\" must be 200 characters or fewer.")
        }

        val itemsArray: JSONArray? = root.optJSONArray("items")
        if (itemsArray == null) {
            errors.add("Missing required top-level array \"items\".")
            return ContentImportParseResult.Invalid(errors)
        }
        if (itemsArray.length() == 0) {
            errors.add("The \"items\" array is empty. Add at least one item.")
            return ContentImportParseResult.Invalid(errors)
        }
        if (itemsArray.length() > 300) {
            errors.add("Too many items (${itemsArray.length()}). Import at most 300 items per file.")
            return ContentImportParseResult.Invalid(errors)
        }

        val parsedItems = mutableListOf<ContentItem>()
        for (index in 0 until itemsArray.length()) {
            val label = "Item #${index + 1}"
            val obj = itemsArray.optJSONObject(index)
            if (obj == null) {
                errors.add("$label must be a JSON object.")
                continue
            }

            val type = obj.optString("type", "").trim().lowercase(Locale.ROOT)
            if (type !in ContentItem.ALL_TYPES) {
                errors.add(
                    "$label: invalid \"type\" (\"$type\"). Allowed: question, note, explanation, flashcard, objective, tip, video."
                )
                continue
            }

            val topic = obj.optString("topic", "").trim()
            if (topic.isEmpty()) {
                errors.add("$label ($type): missing required field \"topic\".")
            } else if (topic.length > 160) {
                errors.add("$label ($type): \"topic\" must be 160 characters or fewer.")
            }

            val pageStart = parseOptionalPositiveInt(obj, "pageStart", label, errors)
            val pageEnd = parseOptionalPositiveInt(obj, "pageEnd", label, errors)
            if (pageStart != null && pageEnd != null && pageEnd < pageStart) {
                errors.add("$label ($type): \"pageEnd\" ($pageEnd) cannot be less than \"pageStart\" ($pageStart).")
            }

            val difficultyRaw = obj.optString("difficulty", "").trim().lowercase(Locale.ROOT)
            val difficulty = difficultyRaw.takeIf { it.isNotEmpty() }
            if (difficulty != null && difficulty !in ContentItem.ALL_DIFFICULTIES) {
                errors.add("$label ($type): invalid \"difficulty\" (\"$difficultyRaw\"). Allowed: easy, medium, hard.")
            }

            val levelRaw = obj.optString("level", "").trim().lowercase(Locale.ROOT)
            val level = levelRaw.takeIf { it.isNotEmpty() }
            if (level != null && level !in ContentItem.ALL_LEVELS) {
                errors.add("$label ($type): invalid \"level\" (\"$levelRaw\"). Allowed: light, medium, detailed.")
            }

            val title = obj.optString("title", "").trim()
            val body = obj.optString("body", "").trim()
            if (title.length > 1000) errors.add("$label ($type): \"title\" exceeds 1000 characters.")
            if (body.length > 12000) errors.add("$label ($type): \"body\" exceeds 12000 characters.")

            var options: List<String>? = null
            var answerIndex: Long? = null
            var url: String? = null
            var source: String? = null

            when (type) {
                ContentItem.TYPE_QUESTION -> {
                    if (title.isEmpty()) errors.add("$label (question): missing question text in \"title\".")
                    if (difficulty == null) errors.add("$label (question): missing \"difficulty\" (easy, medium, or hard).")
                    val optsArray = obj.optJSONArray("options")
                    if (optsArray == null || optsArray.length() < 2 || optsArray.length() > 6) {
                        errors.add("$label (question): \"options\" must contain 2 to 6 choices.")
                    } else {
                        val parsedOpts = mutableListOf<String>()
                        for (i in 0 until optsArray.length()) {
                            val opt = optsArray.optString(i, "").trim()
                            if (opt.isEmpty()) {
                                errors.add("$label (question): option #${i + 1} is empty.")
                            }
                            parsedOpts.add(opt)
                        }
                        options = parsedOpts
                    }
                    if (!obj.has("answerIndex") || obj.isNull("answerIndex")) {
                        errors.add("$label (question): missing required \"answerIndex\".")
                    } else {
                        val idx = obj.optInt("answerIndex", -1)
                        val maxSize = options?.size ?: 0
                        if (idx < 0 || (maxSize > 0 && idx >= maxSize)) {
                            errors.add("$label (question): \"answerIndex\" ($idx) is out of range for ${maxSize} options.")
                        } else {
                            answerIndex = idx.toLong()
                        }
                    }
                }

                ContentItem.TYPE_NOTE -> {
                    if (title.isEmpty() && body.isEmpty()) {
                        errors.add("$label (note): provide at least \"title\" or \"body\".")
                    }
                }

                ContentItem.TYPE_EXPLANATION -> {
                    if (body.isEmpty()) errors.add("$label (explanation): missing required \"body\".")
                    if (level == null) errors.add("$label (explanation): missing \"level\" (light, medium, or detailed).")
                }

                ContentItem.TYPE_FLASHCARD -> {
                    if (title.isEmpty()) errors.add("$label (flashcard): missing front text in \"title\".")
                    if (body.isEmpty()) errors.add("$label (flashcard): missing answer text in \"body\".")
                }

                ContentItem.TYPE_OBJECTIVE -> {
                    if (title.isEmpty() && body.isEmpty()) {
                        errors.add("$label (objective): provide \"title\" or \"body\".")
                    }
                }

                ContentItem.TYPE_TIP -> {
                    if (title.isEmpty() && body.isEmpty()) {
                        errors.add("$label (tip): provide \"title\" or \"body\".")
                    }
                }

                ContentItem.TYPE_VIDEO -> {
                    if (title.isEmpty()) errors.add("$label (video): missing video \"title\".")
                    val rawUrl = obj.optString("url", "").trim()
                    if (rawUrl.isEmpty()) {
                        errors.add("$label (video): missing required \"url\".")
                    } else if (!rawUrl.startsWith("https://") && !rawUrl.startsWith("http://")) {
                        errors.add("$label (video): \"url\" must start with https:// or http://.")
                    } else {
                        url = rawUrl.take(1000)
                    }
                    val rawSource = obj.optString("source", "").trim()
                    if (rawSource.isEmpty()) {
                        errors.add("$label (video): missing channel name in \"source\".")
                    } else {
                        source = rawSource.take(160)
                    }
                }
            }

            parsedItems.add(
                ContentItem(
                    subject = subject,
                    chapter = chapter,
                    type = type,
                    topic = topic,
                    pageStart = pageStart?.toLong(),
                    pageEnd = pageEnd?.toLong(),
                    difficulty = difficulty,
                    level = level,
                    title = title,
                    body = body,
                    options = options,
                    answerIndex = answerIndex,
                    url = url,
                    source = source,
                    reviewed = false,
                    isSample = false
                )
            )
        }

        return if (errors.isNotEmpty()) {
            ContentImportParseResult.Invalid(errors)
        } else {
            ContentImportParseResult.Valid(
                ParsedContentImport(
                    subject = subject,
                    resolvedSubjectId = resolvedSubjectId!!,
                    chapter = chapter,
                    items = parsedItems
                )
            )
        }
    }

    private fun parseOptionalPositiveInt(
        obj: JSONObject,
        key: String,
        label: String,
        errors: MutableList<String>
    ): Int? {
        if (!obj.has(key) || obj.isNull(key)) return null
        val value = obj.opt(key)
        val parsed = when (value) {
            is Number -> value.toInt().takeIf { value.toDouble() == value.toInt().toDouble() }
            is String -> value.trim().toIntOrNull()
            else -> null
        }
        if (parsed == null || parsed < 1 || parsed > 3000) {
            errors.add("$label: \"$key\" must be a whole number between 1 and 3000.")
            return null
        }
        return parsed
    }
}
