package com.ricardofrango.firebook.storage

import com.ricardofrango.firebook.config.StorageConfig
import software.amazon.awssdk.auth.credentials.AwsBasicCredentials
import software.amazon.awssdk.auth.credentials.StaticCredentialsProvider
import software.amazon.awssdk.core.exception.SdkException
import software.amazon.awssdk.core.sync.RequestBody
import software.amazon.awssdk.http.urlconnection.UrlConnectionHttpClient
import software.amazon.awssdk.regions.Region
import software.amazon.awssdk.services.s3.S3Client
import software.amazon.awssdk.services.s3.model.NoSuchKeyException
import java.net.URI

/**
 * Files in an S3-compatible bucket: a Railway bucket in stg and prod, MinIO in tests. The bucket stays private; the
 * server reads the files with its keys.
 */
class S3FileStorage(private val config: StorageConfig.S3) : FileStorage {
    private val client: S3Client = S3Client.builder()
        .endpointOverride(URI.create(config.endpoint))
        .region(Region.of(config.region))
        .credentialsProvider(StaticCredentialsProvider.create(AwsBasicCredentials.create(config.accessKeyId, config.secretAccessKey)))
        .forcePathStyle(config.pathStyle)
        .httpClient(UrlConnectionHttpClient.create())
        .build()

    override fun put(key: String, bytes: ByteArray, contentType: String) = s3("write", key) {
        client.putObject({ it.bucket(config.bucket).key(key).contentType(contentType) }, RequestBody.fromBytes(bytes))
        Unit
    }

    override fun get(key: String): StoredFile? = s3("read", key) {
        try {
            val response = client.getObjectAsBytes { it.bucket(config.bucket).key(key) }
            StoredFile(response.asByteArray(), response.response().contentType() ?: "application/octet-stream")
        } catch (e: NoSuchKeyException) {
            null
        }
    }

    override fun delete(key: String) = s3("delete", key) {
        client.deleteObject { it.bucket(config.bucket).key(key) }
        Unit
    }

    private fun <T> s3(action: String, key: String, block: () -> T): T = try {
        block()
    } catch (e: SdkException) {
        throw StorageException("Could not $action $key", e)
    }
}
