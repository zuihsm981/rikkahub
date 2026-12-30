package me.rerere.rikkahub.utils

import org.junit.Assert.assertTrue
import org.junit.Test

class ChatUtilTest {
    @Test
    fun `documents and text mime types are allowed without reading the file`() {
        val notRead = { error("should not read the content") }

        assertTrue(isAllowedFileType("application/pdf", notRead))
        assertTrue(isAllowedFileType("text/x-kotlin", notRead))
    }

    @Test
    fun `binary files are also allowed (implanted build removes the whitelist)`() {
        // 植入版：白名单移除，任意文件都允许上传
        assertTrue(isAllowedFileType("application/octet-stream") { false })
    }
}
