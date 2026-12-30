package com.exfile.explorer

import com.exfile.explorer.data.util.ArchiveUtils
import com.exfile.explorer.model.FileCategory
import com.exfile.explorer.model.FileItem
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class FileItemAndArchiveTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    @Test
    fun fileCategoryAndSizeFormatting_areAccurate() {
        val video = FileItem(name = "movie.mkv", path = "/Movies/movie.mkv", isDirectory = false, size = 1048576L)
        assertEquals(FileCategory.VIDEO, video.category)
        assertEquals("1 MB", video.formattedSize())

        val folder = FileItem(name = "Docs", path = "/Docs", isDirectory = true, childCount = 4)
        assertEquals(FileCategory.FOLDER, folder.category)
        assertEquals("4 items", folder.formattedSize())
    }

    @Test
    fun archiveCompressAndExtract_roundTripWorks() = runTest {
        val srcDir = tempFolder.newFolder("source")
        val sample = File(srcDir, "hello.txt").apply { writeText("ExFile STB Sync") }
        val zipFile = File(tempFolder.root, "bundle.zip")
        val outDir = tempFolder.newFolder("extracted")

        val comp = ArchiveUtils.compressToZip(listOf(sample.absolutePath), zipFile.absolutePath)
        assertTrue(comp.isSuccess)
        assertTrue(zipFile.exists())

        val ext = ArchiveUtils.extractZip(zipFile.absolutePath, outDir.absolutePath)
        assertTrue(ext.isSuccess)
        val restored = File(outDir, "hello.txt")
        assertTrue(restored.exists())
        assertEquals("ExFile STB Sync", restored.readText())
    }
}
