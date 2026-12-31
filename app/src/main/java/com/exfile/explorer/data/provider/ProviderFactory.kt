package com.exfile.explorer.data.provider

import android.content.Context
import com.exfile.explorer.model.ProviderType
import com.exfile.explorer.model.RemoteAccount

object ProviderFactory {
    fun create(account: RemoteAccount, context: Context? = null): FileProvider {
        if (account.host == "web" && context != null) {
            return WebSessionCloudProvider(context, account)
        }
        return when (account.type) {
            ProviderType.GOOGLE_DRIVE -> GoogleDriveProvider(account)
            ProviderType.DROPBOX -> DropboxProvider(account)
            ProviderType.ONEDRIVE -> OneDriveProvider(account)
            ProviderType.SYNOLOGY_DRIVE,
            ProviderType.SYNOLOGY_DSM -> SynologyDsmProvider(account)
            ProviderType.OPENMEDIAVAULT -> if (account.port == 22) SftpFileProvider(account) else SmbFileProvider(account)
            ProviderType.MEGA -> MegaProvider(account)
            ProviderType.TERABOX -> TeraBoxProvider(account)
            ProviderType.ICLOUD,
            ProviderType.NEXTCLOUD,
            ProviderType.OWNCLOUD,
            ProviderType.WEBDAV -> WebDavFileProvider(account)
            ProviderType.SMB -> SmbFileProvider(account)
            ProviderType.SSH,
            ProviderType.SFTP -> SftpFileProvider(account)
            ProviderType.FTP, ProviderType.FTPS -> FtpFileProvider(account)
        }
    }
}
