package ru.dstu.schedule.domain

enum class LessonType(
    val displayName: String,
    val shortLabel: String
) {
    LECTURE("Лекция", "Лекция"),
    PRACTICE("Практика", "Практика"),
    LAB("Лабораторная", "Лаб"),
    CREDIT("Зачёт", "Зачёт"),
    GRADED_CREDIT("Диф. зачёт", "Диф. зачёт"),
    EXAM("Экзамен", "Экзамен"),
    CONSULTATION("Консультация", "Конс."),
    OTHER("Занятие", "Занятие");

    companion object {
        fun fromNameSafe(name: String): LessonType =
            entries.firstOrNull { it.name == name } ?: OTHER
    }
}
