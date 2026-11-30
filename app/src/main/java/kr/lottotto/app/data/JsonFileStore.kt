package kr.lottotto.app.data

import kotlinx.serialization.KSerializer
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import java.io.File
import java.io.IOException
import java.nio.file.Files
import java.nio.file.StandardCopyOption

/**
 * 기기 내부 저장소(filesDir) JSON 파일 저장 (SEC-001).
 * 임시 파일에 쓴 뒤 교체해 쓰기 도중 종료돼도 기존 파일을 보존한다.
 * 읽기 실패(손상) 시 원본을 `.bak`으로 보존하고 기본값으로 시작한다.
 */
class JsonFileStore<T>(
    private val file: File,
    private val serializer: KSerializer<T>,
    private val default: () -> T,
) {
    fun read(): T {
        if (!file.exists()) return default()
        return try {
            JSON.decodeFromString(serializer, file.readText(Charsets.UTF_8))
        } catch (e: SerializationException) {
            backupCorrupted()
            default()
        } catch (e: IllegalArgumentException) {
            backupCorrupted()
            default()
        } catch (e: IOException) {
            default()
        }
    }

    @Throws(IOException::class)
    fun write(value: T) {
        file.parentFile?.mkdirs()
        val tmp = File(file.parentFile, file.name + ".tmp")
        tmp.writeText(JSON.encodeToString(serializer, value), Charsets.UTF_8)
        Files.move(tmp.toPath(), file.toPath(), StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE)
    }

    fun delete() {
        file.delete()
    }

    private fun backupCorrupted() {
        val bak = File(file.parentFile, file.name + ".bak")
        file.copyTo(bak, overwrite = true)
    }

    companion object {
        val JSON = Json {
            ignoreUnknownKeys = true
            encodeDefaults = true
        }
    }
}
