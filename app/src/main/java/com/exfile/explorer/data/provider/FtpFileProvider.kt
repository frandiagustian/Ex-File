package com.exfile.explorer.data.provider

import com.exfile.explorer.model.FileItem
import com.exfile.explorer.model.ProviderType
import com.exfile.explorer.model.RemoteAccount
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.apache.commons.net.ftp.FTP
import org.apache.commons.net.ftp.FTPClient
import org.apache.commons.net.ftp.FTPSClient
import java.io.InputStream

class FtpFileProvider(private val account: RemoteAccount) : FileProvider {
    override val providerId: String = account.id
    override val displayName: String = account.name

    private fun <T> withFtp(block: (FTPClient) -> T): T {
        val client = if (account.type == ProviderType.FTPS) FTPSClient(false) else FTPClient()
        client.connectTimeout = 15_000
        client.defaultTimeout = 20_000
        try {
            client.connect(account.host, account.port)
            val user = account.username.ifBlank { "anonymous" }
            if (!client.login(user, account.passwordOrToken)) {
                throw IllegalStateException("FTP login failed: ${client.replyString}")
            }
            if (client is FTPSClient) {
                client.execPBSZ(0)
                client.execPROT("P")
            }
            client.enterLocalPassiveMode()
            client.setFileType(FTP.BINARY_FILE_TYPE)
            return block(client)
        } finally {
            runCatching {
                if (client.isConnected) {
                    client.logout()
                    client.disconnect()
                }
            }
        }
    }

    override suspend fun testConnection(): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            withFtp { client ->
                "Connected to ${account.type.displayName} (${client.systemType})"
            }
        }
    }

    override suspend fun listFiles(path: String): Result<List<FileItem>> = withContext(Dispatchers.IO) {
        runCatching {
            val target = path.ifBlank { "/" }
            withFtp { client ->
                client.listFiles(target).mapNotNull { f ->
                    if (f.name == "." || f.name == "..") return@mapNotNull null
                    val fullPath = if (target == "/") "/${f.name}" else "${target.trimEnd('/')}/${f.name}"
                    FileItem(
                        name = f.name,
                        path = fullPath,
                        isDirectory = f.isDirectory,
                        size = if (f.isDirectory) 0L else f.size,
                        lastModified = f.timestamp?.timeInMillis ?: 0L,
                        providerId = providerId,
                        isHidden = f.name.startsWith(".")
                    )
                }
            }
        }
    }

    override suspend fun createDirectory(parentPath: String, name: String): Result<FileItem> =
        withContext(Dispatchers.IO) {
            runCatching {
                val full = "${parentPath.trimEnd('/')}/$name"
                withFtp { client ->
                    if (!client.makeDirectory(full)) {
                        throw IllegalStateException("FTP mkdir failed: ${client.replyString}")
                    }
                    FileItem(name = name, path = full, isDirectory = true, providerId = providerId)
                }
            }
        }

    override suspend fun delete(path: String, isDirectory: Boolean): Result<Unit> =
        withContext(Dispatchers.IO) {
            runCatching {
                withFtp { client ->
                    val ok = if (isDirectory) client.removeDirectory(path) else client.deleteFile(path)
                    if (!ok) throw IllegalStateException("FTP delete failed: ${client.replyString}")
                }
            }
        }

    override suspend fun rename(path: String, newName: String): Result<FileItem> =
        withContext(Dispatchers.IO) {
            runCatching {
                val parent = path.substringBeforeLast('/', "")
                val newPath = "$parent/$newName"
                withFtp { client ->
                    if (!client.rename(path, newPath)) {
                        throw IllegalStateException("FTP rename failed: ${client.replyString}")
                    }
                    FileItem(name = newName, path = newPath, isDirectory = false, providerId = providerId)
                }
            }
        }

    override suspend fun openInputStream(path: String): Result<InputStream> =
        withContext(Dispatchers.IO) {
            runCatching {
                val client = if (account.type == ProviderType.FTPS) FTPSClient(false) else FTPClient()
                client.connect(account.host, account.port)
                client.login(account.username.ifBlank { "anonymous" }, account.passwordOrToken)
                client.enterLocalPassiveMode()
                client.setFileType(FTP.BINARY_FILE_TYPE)
                val raw = client.retrieveFileStream(path)
                    ?: throw IllegalStateException("Unable to open FTP stream: $path")
                object : InputStream() {
                    override fun read(): Int = raw.read()
                    override fun read(b: ByteArray, off: Int, len: Int): Int = raw.read(b, off, len)
                    override fun close() {
                        runCatching { raw.close() }
                        runCatching { client.completePendingCommand() }
                        runCatching { client.logout(); client.disconnect() }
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
            val fullPath = "${remoteParentPath.trimEnd('/')}/$fileName"
            withFtp { client ->
                if (!client.storeFile(fullPath, inputStream)) {
                    throw IllegalStateException("FTP upload failed: ${client.replyString}")
                }
                onProgress(size)
                FileItem(
                    name = fileName,
                    path = fullPath,
                    isDirectory = false,
                    size = size,
                    lastModified = System.currentTimeMillis(),
                    providerId = providerId
                )
            }
        }
    }
}
