package com.exfile.explorer.data.provider

import com.exfile.explorer.model.FileItem
import com.exfile.explorer.model.RemoteAccount
import com.hierynomus.msdtyp.AccessMask
import com.hierynomus.msfscc.FileAttributes
import com.hierynomus.mssmb2.SMB2CreateDisposition
import com.hierynomus.mssmb2.SMB2ShareAccess
import com.hierynomus.smbj.SMBClient
import com.hierynomus.smbj.SmbConfig
import com.hierynomus.smbj.auth.AuthenticationContext
import com.hierynomus.smbj.share.DiskShare
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.InputStream
import java.util.EnumSet
import java.util.concurrent.TimeUnit

class SmbFileProvider(private val account: RemoteAccount) : FileProvider {
    override val providerId: String = account.id
    override val displayName: String = account.name

    private fun createClient(): SMBClient {
        val config = SmbConfig.builder()
            .withTimeout(15, TimeUnit.SECONDS)
            .withSoTimeout(20, TimeUnit.SECONDS)
            .build()
        return SMBClient(config)
    }

    private fun <T> withShare(block: (DiskShare) -> T): T {
        val shareName = account.shareOrBasePath.trim('/').substringBefore('/').ifEmpty { "Public" }
        createClient().use { client ->
            client.connect(account.host, account.port).use { connection ->
                val auth = if (account.username.isBlank()) {
                    AuthenticationContext.guest()
                } else {
                    AuthenticationContext(account.username, account.passwordOrToken.toCharArray(), "")
                }
                connection.authenticate(auth).use { session ->
                    (session.connectShare(shareName) as DiskShare).use { share ->
                        return block(share)
                    }
                }
            }
        }
    }

    private fun toSmbRelativePath(path: String): String {
        val shareName = account.shareOrBasePath.trim('/').substringBefore('/')
        var rel = path.trim('/')
        if (shareName.isNotEmpty() && rel.startsWith(shareName)) {
            rel = rel.removePrefix(shareName).trim('/')
        }
        return rel.replace('/', '\\')
    }

    override suspend fun testConnection(): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            withShare { share ->
                share.list("")
                "Connected to SMB //${account.host}/${account.shareOrBasePath.trim('/')}"
            }
        }
    }

    override suspend fun listFiles(path: String): Result<List<FileItem>> = withContext(Dispatchers.IO) {
        runCatching {
            withShare { share ->
                val smbPath = toSmbRelativePath(path)
                share.list(smbPath).mapNotNull { info ->
                    val name = info.fileName
                    if (name == "." || name == "..") return@mapNotNull null
                    val isDir = (info.fileAttributes and FileAttributes.FILE_ATTRIBUTE_DIRECTORY.value) != 0L
                    val fullPath = if (path.trim('/').isEmpty()) "/$name" else "${path.trimEnd('/')}/$name"
                    FileItem(
                        name = name,
                        path = fullPath,
                        isDirectory = isDir,
                        size = if (isDir) 0L else info.endOfFile,
                        lastModified = info.lastWriteTime.toEpochMillis(),
                        providerId = providerId,
                        isHidden = name.startsWith(".")
                    )
                }
            }
        }
    }

    override suspend fun createDirectory(parentPath: String, name: String): Result<FileItem> =
        withContext(Dispatchers.IO) {
            runCatching {
                withShare { share ->
                    val relParent = toSmbRelativePath(parentPath)
                    val target = if (relParent.isEmpty()) name else "$relParent\\$name"
                    share.mkdir(target)
                    FileItem(
                        name = name,
                        path = "${parentPath.trimEnd('/')}/$name",
                        isDirectory = true,
                        lastModified = System.currentTimeMillis(),
                        providerId = providerId
                    )
                }
            }
        }

    override suspend fun delete(path: String, isDirectory: Boolean): Result<Unit> =
        withContext(Dispatchers.IO) {
            runCatching {
                withShare { share ->
                    val rel = toSmbRelativePath(path)
                    if (isDirectory) share.rmdir(rel, true) else share.rm(rel)
                }
            }
        }

    override suspend fun rename(path: String, newName: String): Result<FileItem> =
        withContext(Dispatchers.IO) {
            runCatching {
                withShare { share ->
                    val rel = toSmbRelativePath(path)
                    val parentRel = rel.substringBeforeLast('\\', "")
                    val newRel = if (parentRel.isEmpty()) newName else "$parentRel\\$newName"
                    share.openFile(
                        rel,
                        EnumSet.of(AccessMask.DELETE, AccessMask.GENERIC_WRITE),
                        null,
                        SMB2ShareAccess.ALL,
                        SMB2CreateDisposition.FILE_OPEN,
                        null
                    ).use { f ->
                        f.rename(newRel, true)
                    }
                    val parentPath = path.substringBeforeLast('/', "")
                    FileItem(
                        name = newName,
                        path = "$parentPath/$newName",
                        isDirectory = false,
                        lastModified = System.currentTimeMillis(),
                        providerId = providerId
                    )
                }
            }
        }

    override suspend fun openInputStream(path: String): Result<InputStream> =
        withContext(Dispatchers.IO) {
            runCatching {
                val shareName = account.shareOrBasePath.trim('/').substringBefore('/').ifEmpty { "Public" }
                val client = createClient()
                val connection = client.connect(account.host, account.port)
                val auth = if (account.username.isBlank()) AuthenticationContext.guest()
                else AuthenticationContext(account.username, account.passwordOrToken.toCharArray(), "")
                val session = connection.authenticate(auth)
                val share = session.connectShare(shareName) as DiskShare
                val rel = toSmbRelativePath(path)
                val smbFile = share.openFile(
                    rel,
                    EnumSet.of(AccessMask.GENERIC_READ),
                    null,
                    SMB2ShareAccess.ALL,
                    SMB2CreateDisposition.FILE_OPEN,
                    null
                )
                val rawStream = smbFile.inputStream
                object : InputStream() {
                    override fun read(): Int = rawStream.read()
                    override fun read(b: ByteArray, off: Int, len: Int): Int = rawStream.read(b, off, len)
                    override fun close() {
                        runCatching { rawStream.close() }
                        runCatching { smbFile.close() }
                        runCatching { share.close() }
                        runCatching { session.close() }
                        runCatching { connection.close() }
                        runCatching { client.close() }
                    }
                }
            }
        }

    override suspend fun uploadFromStream(
        remoteParentPath: String,
        fileName: String,
        inputStream: InputStream,
        size: Long,
        onProgress: (Long) -> Unit
    ): Result<FileItem> = withContext(Dispatchers.IO) {
        runCatching {
            withShare { share ->
                val relParent = toSmbRelativePath(remoteParentPath)
                val target = if (relParent.isEmpty()) fileName else "$relParent\\$fileName"
                share.openFile(
                    target,
                    EnumSet.of(AccessMask.GENERIC_WRITE, AccessMask.GENERIC_READ),
                    EnumSet.of(FileAttributes.FILE_ATTRIBUTE_NORMAL),
                    SMB2ShareAccess.ALL,
                    SMB2CreateDisposition.FILE_OVERWRITE_IF,
                    null
                ).use { smbFile ->
                    smbFile.outputStream.use { out ->
                        val buf = ByteArray(64 * 1024)
                        var total = 0L
                        var read: Int
                        while (inputStream.read(buf).also { read = it } != -1) {
                            out.write(buf, 0, read)
                            total += read
                            onProgress(total)
                        }
                        out.flush()
                    }
                }
                FileItem(
                    name = fileName,
                    path = "${remoteParentPath.trimEnd('/')}/$fileName",
                    isDirectory = false,
                    size = size,
                    lastModified = System.currentTimeMillis(),
                    providerId = providerId
                )
            }
        }
    }
}
