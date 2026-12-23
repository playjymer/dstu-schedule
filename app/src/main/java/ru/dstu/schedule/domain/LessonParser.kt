package ru.dstu.schedule.domain

data class ParsedLesson(
    val subject: String,
    val type: LessonType
)

object LessonParser {

    private data class PrefixRule(
        val regex: Regex,
        val type: LessonType
    )

    private val prefixRules = listOf(
        PrefixRule(Regex("""^(?:диф\.?\s*зач(?:[ёе]т)?\.?|зчо\.?|дифф?\.?\s*зач\.?)\s+""", RegexOption.IGNORE_CASE), LessonType.GRADED_CREDIT),
        PrefixRule(Regex("""^(?:лек(?:ц(?:ия)?)?\.?)\s+""", RegexOption.IGNORE_CASE), LessonType.LECTURE),
        PrefixRule(Regex("""^(?:пр(?:акт(?:ика)?)?\.?)\s+""", RegexOption.IGNORE_CASE), LessonType.PRACTICE),
        PrefixRule(Regex("""^(?:лаб(?:ор(?:аторная)?)?\.?)\s+""", RegexOption.IGNORE_CASE), LessonType.LAB),
        PrefixRule(Regex("""^(?:экз(?:амен)?\.?)\s+""", RegexOption.IGNORE_CASE), LessonType.EXAM),
        PrefixRule(Regex("""^(?:зач(?:[ёе]т)?\.?)\s+""", RegexOption.IGNORE_CASE), LessonType.CREDIT),
        PrefixRule(Regex("""^(?:конс(?:ульт(?:ация)?)?\.?)\s+""", RegexOption.IGNORE_CASE), LessonType.CONSULTATION),
        PrefixRule(Regex("""^(?:к/р\.?|кр\.?)\s+""", RegexOption.IGNORE_CASE), LessonType.PRACTICE)
    )

    fun parse(rawDiscipline: String, colorHex: String? = null): ParsedLesson {
        val trimmed = rawDiscipline.trim().replace(Regex("""\s+"""), " ")
        if (trimmed.isEmpty()) {
            return ParsedLesson(subject = "Без названия", type = typeFromColor(colorHex))
        }

        for (rule in prefixRules) {
            val match = rule.regex.find(trimmed)
            if (match != null && match.range.first == 0) {
                val remainder = trimmed.substring(match.range.last + 1).trim()
                val subject = if (remainder.isNotEmpty()) capitalizeFirst(remainder) else capitalizeFirst(trimmed)
                return ParsedLesson(subject = subject, type = rule.type)
            }
        }

        return ParsedLesson(
            subject = capitalizeFirst(trimmed),
            type = typeFromColor(colorHex)
        )
    }

    fun typeFromColor(colorHex: String?): LessonType {
        return when (colorHex?.trim()?.lowercase()) {
            "#008000" -> LessonType.LECTURE
            "#e49400", "#ffa500" -> LessonType.PRACTICE
            "#800080" -> LessonType.LAB
            "#0000ff" -> LessonType.CREDIT
            "#ff0000" -> LessonType.EXAM
            else -> LessonType.OTHER
        }
    }

    fun formatTeacher(teacherShort: String?, teacherFull: String?): String {
        val short = teacherShort?.trim().orEmpty()
        val full = teacherFull?.trim().orEmpty()
        return when {
            short.isNotEmpty() -> short
            full.isNotEmpty() -> full
            else -> ""
        }
    }

    fun formatAuditorium(auditorium: String?): String {
        val cleaned = auditorium?.trim().orEmpty()
        return if (cleaned.isEmpty() || cleaned == "-") "—" else cleaned
    }

    private fun capitalizeFirst(value: String): String {
        return value.replaceFirstChar { ch ->
            if (ch.isLowerCase()) ch.titlecase() else ch.toString()
        }
    }
}
