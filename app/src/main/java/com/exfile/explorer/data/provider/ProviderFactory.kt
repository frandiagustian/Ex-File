package com.exfile.explorer.data.provider

import com.exfile.explorer.model.ProviderType
import com.exfile.explorer.model.RemoteAccount

object ProviderFactory {
    fun create(account: RemoteAccount): FileProvider {
        return when (account.type) {
            ProviderType.GOOGLE_DRIVE -> GoogleDriveProvider(account)
            ProviderType.DROPBOX -> DropboxProvider(account)
            ProviderType.ONEDRIVE -> OneDriveProvider(account)
            ProviderType.SYNOLOGY_DRIVE,
            ProviderType.SYNOLOGY_DSM -> SynologyDsmProvider(account)
            ProviderType.MEGA,
            ProviderType.TERABOX,
            ProviderType.ICLOUD,
            ProviderType.NEXTCLOUD,
            ProviderType.OWNCLOUD,
            ProviderType.WEBDAV -> WebDavFileProvider(account)
            ProviderType.SMB -> SmbFileProvider(account)
            ProviderType.SFTP -> SftpFileProvider(account)
            ProviderType.FTP, ProviderType.FTPS -> FtpFileProvider(account)
        }
    }
}
