package com.exfile.explorer.data.provider

import com.exfile.explorer.model.FileItem
import com.exfile.explorer.model.RemoteAccount
import com.jcraft.jsch.ChannelSftp
import com.jcraft.jsch.JSch
import com.jcraft.jsch.Session
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.InputStream
import java.util.Properties

class SftpFileProvider(private val account: RemoteAccount) : FileProvider {
    override val providerId: String = account.id
    override val displayName: String = account.name

    private fun <T> withSftp(block: (ChannelSftp) -> T): T {
        val jsch = JSch()
        val session: Session = jsch.getSession(account.username, account.host, account.port)
        session.setPassword(account.passwordOrToken)
        val config = Properties().apply {
            put("StrictHostKeyChecking", "no")
        }
        session.setConfig(config)
        session.timeout = 15_000
        session.connect()
        val channel = session.openChannel("sftp") as ChannelSftp
        channel.connect(15_000)
        try {
            return block(channel)
        } finally {
            runCatching { channel.disconnect() }
            runCatching { session.disconnect() }
        }
    }

    override suspend fun testConnection(): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            withSftp { sftp ->
                "Connected to SFTP (${sftp.pwd()})"
            }
        }
    }

    override suspend fun listFiles(path: String): Result<List<FileItem>> = withContext(Dispatchers.IO) {
        runCatching {
            val target = path.ifBlank { "/" }
            withSftp { sftp ->
                val entries = sftp.ls(target)
                entries.mapNotNull { obj ->
                    val entry = obj as ChannelSftp.LsEntry
                    val name = entry.filename
                    if (name == "." || name == "..") return@mapNotNull null
                    val attrs = entry.attrs
                    val fullPath = if (target == "/") "/$name" else "${target.trimEnd('/')}/$name"
                    FileItem(
                        name = name,
                        path = fullPath,
                        isDirectory = attrs.isDir,
                        size = if (attrs.isDir) 0L else attrs.size,
                        lastModified = attrs.mTime.toLong() * 1000L,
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
                val full = "${parentPath.trimEnd('/')}/$name"
                withSftp { sftp ->
                    sftp.mkdir(full)
                    FileItem(name = name, path = full, isDirectory = true, providerId = providerId)
                }
            }
        }

    override suspend fun delete(path: String, isDirectory: Boolean): Result<Unit> =
        withContext(Dispatchers.IO) {
            runCatching {
                withSftp { sftp ->
                    if (isDirectory) sftp.rmdir(path) else sftp.rm(path)
                }
            }
        }

    override suspend fun rename(path: String, newName: String): Result<FileItem> =
        withContext(Dispatchers.IO) {
            runCatching {
                val parent = path.substringBeforeLast('/', "")
                val newPath = "$parent/$newName"
                withSftp { sftp ->
                    sftp.rename(path, newPath)
                    FileItem(name = newName, path = newPath, isDirectory = false, providerId = providerId)
                }
            }
        }

    override suspend fun openInputStream(path: String): Result<InputStream> =
        withContext(Dispatchers.IO) {
            runCatching {
                val jsch = JSch()
                val session = jsch.getSession(account.username, account.host, account.port)
                session.setPassword(account.passwordOrToken)
                session.setConfig(Properties().apply { put("StrictHostKeyChecking", "no") })
                session.connect(15_000)
                val channel = session.openChannel("sftp") as ChannelSftp
                channel.connect(15_000)
                val raw = channel.get(path)
                object : InputStream() {
                    override fun read(): Int = raw.read()
                    override fun read(b: ByteArray, off: Int, len: Int): Int = raw.read(b, off, len)
                    override fun close() {
                        runCatching { raw.close() }
                        runCatching { channel.disconnect() }
                        runCatching { session.disconnect() }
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
            withSftp { sftp ->
                sftp.put(inputStream, fullPath)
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
