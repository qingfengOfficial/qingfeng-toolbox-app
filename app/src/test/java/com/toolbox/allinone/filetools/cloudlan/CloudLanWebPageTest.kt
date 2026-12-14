package com.toolbox.allinone.filetools.cloudlan

import org.junit.Assert.assertTrue
import org.junit.Test

class CloudLanWebPageTest {

    private val page = CloudLanWebPage.render()

    @Test
    fun pageIsSelfContainedWithoutExternalAssets() {
        assertTrue(page.contains("<meta charset=\"utf-8\">"))
        assertTrue(page.contains("<style>"))
        assertTrue(page.contains("<script>"))
        // 局域网可能没有外网，页面不允许引用 CDN/外链资源。
        assertTrue(!page.contains("http://") && !page.contains("https://"))
        assertTrue(!page.contains("<link rel=\"stylesheet\""))
    }

    @Test
    fun pageUsesShareApiRoutes() {
        assertTrue(page.contains("/api/list"))
        assertTrue(page.contains("/download?id="))
        assertTrue(page.contains("encodeURIComponent"))
    }

    @Test
    fun pageHandlesTokenAndExpiry() {
        assertTrue(page.contains("get('t')"))
        assertTrue(page.contains("访问码无效或已过期"))
        assertTrue(page.contains("needToken"))
    }
}
