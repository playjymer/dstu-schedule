package ru.dstu.schedule.data.remote

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.IOException
import java.time.LocalDate
import java.time.ZoneId
import java.util.concurrent.TimeUnit

class DstuApiClient(
    private val httpClient: OkHttpClient = defaultHttpClient(),
    private val json: Json = defaultJson()
) {

    suspend fun fetchYears(): List<String> = withContext(Dispatchers.IO) {
        val url = "${BASE_URL}Rasp/ListYears"
        val body = executeGet(url)
        val dto = json.decodeFromString<YearsResponseDto>(body)
        dto.data?.years.orEmpty().filter { it.isNotBlank() }
    }

    suspend fun resolveCurrentAcademicYear(
        today: LocalDate = LocalDate.now(MOSCOW_ZONE)
    ): String {
        return try {
            val years = fetchYears()
            years.lastOrNull() ?: computeFallbackAcademicYear(today)
        } catch (_: Exception) {
            computeFallbackAcademicYear(today)
        }
    }

    suspend fun fetchGroups(year: String): List<GroupDto> = withContext(Dispatchers.IO) {
        val url = "${BASE_URL}raspGrouplist".toHttpUrl()
            .newBuilder()
            .addQueryParameter("year", year)
            .build()
            .toString()
        val body = executeGet(url)
        val dto = json.decodeFromString<GroupListResponseDto>(body)
        dto.data.filter { it.id > 0 && it.name.isNotBlank() }
    }

    suspend fun fetchTeachers(year: String): List<TeacherDto> = withContext(Dispatchers.IO) {
        val url = "${BASE_URL}raspTeacherlist".toHttpUrl()
            .newBuilder()
            .addQueryParameter("year", year)
            .build()
            .toString()
        val body = executeGet(url)
        val dto = json.decodeFromString<TeacherListResponseDto>(body)
        dto.data.filter { it.id > 0 && it.name.isNotBlank() }
    }

    suspend fun fetchSchedule(
        groupId: Int,
        sdate: LocalDate? = null
    ): ScheduleDataDto = withContext(Dispatchers.IO) {
        val builder = "${BASE_URL}Rasp".toHttpUrl()
            .newBuilder()
            .addQueryParameter("idGroup", groupId.toString())
        if (sdate != null) {
            builder.addQueryParameter("sdate", sdate.toString())
        }
        val body = executeGet(builder.build().toString())
        val dto = json.decodeFromString<ScheduleResponseDto>(body)
        dto.data ?: throw IOException("Пустой ответ от сервера расписания ДГТУ")
    }

    suspend fun fetchTeacherSchedule(
        teacherId: Int,
        sdate: LocalDate? = null
    ): ScheduleDataDto = withContext(Dispatchers.IO) {
        val builder = "${BASE_URL}Rasp".toHttpUrl()
            .newBuilder()
            .addQueryParameter("idTeacher", teacherId.toString())
        if (sdate != null) {
            builder.addQueryParameter("sdate", sdate.toString())
        }
        val body = executeGet(builder.build().toString())
        val dto = json.decodeFromString<ScheduleResponseDto>(body)
        dto.data ?: throw IOException("Пустой ответ от сервера расписания ДГТУ")
    }

    private fun executeGet(url: String): String {
        val request = Request.Builder()
            .url(url)
            .header("Accept", "application/json")
            .header("User-Agent", "DstuScheduleAndroid/1.2")
            .get()
            .build()

        httpClient.newCall(request).execute().use { response ->
            if (!response.isSuccessful) {
                throw IOException("HTTP ${response.code} при запросе $url")
            }
            return response.body?.string() ?: throw IOException("Пустое тело ответа от $url")
        }
    }

    companion object {
        const val BASE_URL = "https://edu.donstu.ru/api/"
        val MOSCOW_ZONE: ZoneId = ZoneId.of("Europe/Moscow")

        fun defaultJson(): Json = Json {
            ignoreUnknownKeys = true
            isLenient = true
            coerceInputValues = true
        }

        fun defaultHttpClient(): OkHttpClient = OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(25, TimeUnit.SECONDS)
            .writeTimeout(15, TimeUnit.SECONDS)
            .callTimeout(35, TimeUnit.SECONDS)
            .build()

        fun computeFallbackAcademicYear(today: LocalDate = LocalDate.now(MOSCOW_ZONE)): String {
            val year = today.year
            return if (today.monthValue >= 8) "$year-${year + 1}" else "${year - 1}-$year"
        }
    }
}
