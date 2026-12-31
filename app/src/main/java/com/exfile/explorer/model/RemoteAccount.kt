package com.exfile.explorer.model

enum class ProviderType(
    val displayName: String,
    val category: ProviderCategory,
    val defaultPort: Int,
    val shortBadge: String
) {
    // Cloud Storage
    GOOGLE_DRIVE("Google Drive", ProviderCategory.CLOUD, 443, "GDrive"),
    DROPBOX("Dropbox", ProviderCategory.CLOUD, 443, "Dropbox"),
    ONEDRIVE("OneDrive", ProviderCategory.CLOUD, 443, "OneDrive"),
    MEGA("MEGA", ProviderCategory.CLOUD, 443, "MEGA"),
    TERABOX("TeraBox", ProviderCategory.CLOUD, 443, "TeraBox"),
    ICLOUD("iCloud Drive", ProviderCategory.CLOUD, 443, "iCloud"),
    SYNOLOGY_DRIVE("Synology Drive", ProviderCategory.CLOUD, 5001, "SynoDrive"),

    // NAS & WebDAV
    SYNOLOGY_DSM("Synology NAS (DSM)", ProviderCategory.NAS, 5001, "Synology"),
    OPENMEDIAVAULT("OpenMediaVault", ProviderCategory.NAS, 445, "OMV"),
    NEXTCLOUD("Nextcloud", ProviderCategory.NAS, 443, "Nextcloud"),
    OWNCLOUD("ownCloud", ProviderCategory.NAS, 443, "ownCloud"),
    WEBDAV("WebDAV", ProviderCategory.NAS, 443, "WebDAV"),

    // Local Network & Remote Protocols
    SMB("Local Network (SMB)", ProviderCategory.LAN, 445, "SMB"),
    SSH("SSH Terminal (PuTTY)", ProviderCategory.LAN, 22, "SSH"),
    SFTP("SFTP (SSH)", ProviderCategory.LAN, 22, "SFTP"),
    FTP("FTP", ProviderCategory.LAN, 21, "FTP"),
    FTPS("FTPS", ProviderCategory.LAN, 990, "FTPS")
}

enum class ProviderCategory {
    CLOUD, NAS, LAN
}

data class RemoteAccount(
    val id: String,
    val name: String,
    val type: ProviderType,
    val host: String = "",
    val port: Int = type.defaultPort,
    val username: String = "",
    val passwordOrToken: String = "",
    val refreshToken: String = "",
    val shareOrBasePath: String = "/",
    val useHttps: Boolean = true,
    val createdAt: Long = System.currentTimeMillis()
)
