package com.ricardofrango.firebook.storage

import com.ricardofrango.firebook.config.StorageConfig
import org.testcontainers.containers.GenericContainer
import org.testcontainers.containers.wait.strategy.Wait
import org.testcontainers.utility.DockerImageName
import kotlin.io.path.createTempDirectory
import kotlin.test.*

/** The same checks for both storages: a folder, and an S3-compatible bucket (S3Mock, standing in for Railway's). */
abstract class FileStorageContract {
    abstract val storage: FileStorage

    @Test
    fun putGetAndDelete() {
        val bytes = byteArrayOf(1, 2, 3)
        storage.put("extinguishers/e1/equipment/p1.jpg", bytes, "image/jpeg")

        val file = assertNotNull(storage.get("extinguishers/e1/equipment/p1.jpg"))
        assertContentEquals(bytes, file.bytes)
        assertEquals("image/jpeg", file.contentType)

        storage.delete("extinguishers/e1/equipment/p1.jpg")
        assertNull(storage.get("extinguishers/e1/equipment/p1.jpg"))
        // Deleting what is not there is fine
        storage.delete("extinguishers/e1/equipment/p1.jpg")
    }

    @Test
    fun missingFile_isNull() {
        assertNull(storage.get("extinguishers/none.jpg"))
    }
}

class LocalFileStorageTest : FileStorageContract() {
    override val storage = LocalFileStorage(createTempDirectory("firebook-files"))

    @Test
    fun refusesKeysOutsideTheFolder() {
        assertFailsWith<IllegalArgumentException> { storage.put("../escape.jpg", byteArrayOf(1), "image/jpeg") }
    }
}

class S3FileStorageTest : FileStorageContract() {
    override val storage: FileStorage = S3FileStorage(config)

    private companion object {
        // Adobe's S3 emulator, standing in for the Railway bucket; it accepts any keys
        val s3mock: GenericContainer<*> by lazy {
            GenericContainer(DockerImageName.parse("adobe/s3mock:5.2.3"))
                .withExposedPorts(9090)
                .withEnv("COM_ADOBE_TESTING_S3MOCK_STORE_INITIAL_BUCKETS", "firebook-test")
                .waitingFor(Wait.forHttp("/").forPort(9090))
                .apply { start() }
        }

        val config: StorageConfig.S3 by lazy {
            StorageConfig.S3("http://${s3mock.host}:${s3mock.getMappedPort(9090)}", "us-east-1", "firebook-test", "test-key", "test-secret", pathStyle = true)
        }
    }
}
