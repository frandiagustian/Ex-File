package com.exfile.explorer.network

import android.os.Environment
import fi.iki.elonen.NanoHTTPD
import java.io.File
import java.io.FileInputStream
import java.net.URLEncoder
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Embedded HTTP File Server ("Access from PC") so any PC/phone on the LAN
 * can browse, download, upload, and create folders on the STB via browser.
 */
class PcAccessServer(
    port: Int = 8080,
    private val accessPin: String = "",
    private val rootDir: File = Environment.getExternalStorageDirectory()
) : NanoHTTPD(port) {

    override fun serve(session: IHTTPSession): Response {
        val uri = session.uri ?: "/"
        if (accessPin.isNotEmpty()) {
            val cookiePin = session.cookies.read("exfile_pin")
            val queryPin = session.parms["pin"]
            if (cookiePin != accessPin && queryPin != accessPin) {
                return newFixedLengthResponse(Response.Status.OK, "text/html; charset=utf-8", renderPinLoginHtml(uri))
            }
            if (queryPin == accessPin && cookiePin != accessPin) {
                session.cookies.set("exfile_pin", accessPin, 1)
            }
        }
        if (session.method == Method.POST) {
            return handlePost(session, uri)
        }
        val target = resolveSafeFile(uri) ?: return newFixedLengthResponse(
            Response.Status.FORBIDDEN, MIME_PLAINTEXT, "Access denied"
        )
        if (!target.exists()) {
            return newFixedLengthResponse(Response.Status.NOT_FOUND, MIME_PLAINTEXT, "Not found")
        }
        if (target.isFile) {
            val mime = getMimeTypeForFile(target.name)
            val fis = FileInputStream(target)
            return newChunkedResponse(Response.Status.OK, mime, fis).apply {
                addHeader("Content-Disposition", "inline; filename=\"${target.name}\"")
            }
        }
        return newFixedLengthResponse(Response.Status.OK, "text/html; charset=utf-8", renderDirectoryHtml(target, uri))
    }

    private fun handlePost(session: IHTTPSession, uri: String): Response {
        val files = mutableMapOf<String, String>()
        return try {
            session.parseBody(files)
            val targetDir = resolveSafeFile(uri) ?: rootDir
            val folderName = session.parms["mkdir"]
            if (!folderName.isNullOrBlank()) {
                File(targetDir, folderName.trim()).mkdirs()
            }
            val tempFilePath = files["upload"]
            val origName = session.parms["upload"]
            if (!tempFilePath.isNullOrBlank() && !origName.isNullOrBlank()) {
                val src = File(tempFilePath)
                val dst = File(targetDir, File(origName).name)
                src.copyTo(dst, overwrite = true)
            }
            newFixedLengthResponse(Response.Status.REDIRECT, MIME_PLAINTEXT, "").apply {
                addHeader("Location", uri)
            }
        } catch (e: Exception) {
            newFixedLengthResponse(Response.Status.INTERNAL_ERROR, MIME_PLAINTEXT, "Error: ${e.message}")
        }
    }

    private fun resolveSafeFile(uri: String): File? {
        val clean = uri.trimStart('/')
        val candidate = if (clean.isEmpty()) rootDir else File(rootDir, clean)
        val canonicalRoot = rootDir.canonicalPath
        val canonicalTarget = candidate.canonicalPath
        return if (canonicalTarget == canonicalRoot || canonicalTarget.startsWith(canonicalRoot + File.separator)) {
            candidate
        } else null
    }

    private fun renderDirectoryHtml(dir: File, uri: String): String {
        val fmt = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault())
        val children = dir.listFiles()?.sortedWith(compareBy({ !it.isDirectory }, { it.name.lowercase() })) ?: emptyList()
        val normUri = if (uri.endsWith("/")) uri else "$uri/"
        val rows = StringBuilder()
        if (normUri != "/") {
            val parent = normUri.trimEnd('/').substringBeforeLast('/', "")
            val parentHref = if (parent.isEmpty()) "/" else "$parent/"
            rows.append("<tr><td>📁 <a href=\"$parentHref\">.. (Parent)</a></td><td>-</td><td>-</td></tr>")
        }
        for (f in children) {
            val encoded = URLEncoder.encode(f.name, "UTF-8").replace("+", "%20")
            val href = "$normUri$encoded${if (f.isDirectory) "/" else ""}"
            val icon = if (f.isDirectory) "📁" else "📄"
            val size = if (f.isDirectory) "Folder" else "${f.length() / 1024} KB"
            val date = fmt.format(Date(f.lastModified()))
            rows.append("<tr><td>$icon <a href=\"$href\">${escapeHtml(f.name)}</a></td><td>$size</td><td>$date</td></tr>")
        }

        return """
            <!DOCTYPE html>
            <html>
            <head>
              <meta charset="utf-8"/>
              <meta name="viewport" content="width=device-width,initial-scale=1"/>
              <title>ExFile STB - Access from PC</title>
              <style>
                body { font-family: system-ui, sans-serif; background: #0f172a; color: #e2e8f0; margin: 0; padding: 24px; }
                .card { max-width: 960px; margin: 0 auto; background: #1e293b; border-radius: 12px; padding: 20px; box-shadow: 0 10px 25px rgba(0,0,0,.3); }
                h1 { margin-top: 0; color: #38bdf8; font-size: 20px; }
                table { width: 100%; border-collapse: collapse; margin-top: 16px; }
                th, td { text-align: left; padding: 10px 8px; border-bottom: 1px solid #334155; }
                a { color: #7dd3fc; text-decoration: none; }
                a:hover { text-decoration: underline; }
                .toolbar { display: flex; gap: 12px; flex-wrap: wrap; margin-bottom: 12px; }
                input, button { padding: 8px 12px; border-radius: 6px; border: 1px solid #475569; background: #0f172a; color: #f8fafc; }
                button { background: #0284c7; border-color: #0284c7; cursor: pointer; font-weight: 600; }
              </style>
            </head>
            <body>
              <div class="card">
                <h1>ExFile STB &mdash; ${escapeHtml(normUri)}</h1>
                <div class="toolbar">
                  <form method="POST" enctype="multipart/form-data">
                    <input type="file" name="upload" required />
                    <button type="submit">Upload File</button>
                  </form>
                  <form method="POST">
                    <input type="text" name="mkdir" placeholder="New folder name" required />
                    <button type="submit">Create Folder</button>
                  </form>
                </div>
                <table>
                  <thead><tr><th>Name</th><th>Size</th><th>Modified</th></tr></thead>
                  <tbody>$rows</tbody>
                </table>
              </div>
            </body>
            </html>
        """.trimIndent()
    }

    private fun escapeHtml(s: String): String =
        s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;")

    private fun renderPinLoginHtml(redirectUri: String): String = """
        <!DOCTYPE html>
        <html>
        <head>
          <meta charset="utf-8"/>
          <meta name="viewport" content="width=device-width,initial-scale=1"/>
          <title>Ex-File STB - PIN Required</title>
          <style>
            body { font-family: system-ui, sans-serif; background: #0f172a; color: #e2e8f0; display:flex; align-items:center; justify-content:center; height:100vh; margin:0; }
            .box { background:#1e293b; padding:28px; border-radius:14px; width:320px; text-align:center; box-shadow:0 12px 30px rgba(0,0,0,.4); }
            h2 { color:#38bdf8; margin-top:0; }
            input, button { width:100%; box-sizing:border-box; padding:10px; margin-top:10px; border-radius:8px; border:1px solid #475569; background:#0f172a; color:#f8fafc; font-size:16px; }
            button { background:#0284c7; border-color:#0284c7; font-weight:600; cursor:pointer; }
          </style>
        </head>
        <body>
          <div class="box">
            <h2>Ex-File Access PIN</h2>
            <p>Enter the 6-digit PIN shown on your TV / STB screen.</p>
            <form method="GET" action="${escapeHtml(redirectUri)}">
              <input type="password" name="pin" placeholder="6-digit PIN" required autofocus />
              <button type="submit">Unlock</button>
            </form>
          </div>
        </body>
        </html>
    """.trimIndent()
}
