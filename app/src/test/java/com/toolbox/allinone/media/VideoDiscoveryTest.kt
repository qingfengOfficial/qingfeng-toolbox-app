package com.toolbox.allinone.media

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class VideoDiscoveryTest {
    @Test
    fun buildsCmsBrowseQueryWithFilters() {
        val query = buildCmsBrowseQuery(
            CmsBrowseFilter(typeId = "2", area = "大陆", year = "2025", sort = "hit"),
            page = 3,
        )

        assertTrue(query.contains("ac=list"))
        assertTrue(query.contains("t=2"))
        assertTrue(query.contains("order=hit"))
        assertTrue(query.contains("pg=3"))
        assertTrue(query.contains("area=%E5%A4%A7%E9%99%86"))
    }

    @Test
    fun defaultsToLatestSortWithoutFilters() {
        val query = buildCmsBrowseQuery(CmsBrowseFilter(), page = 1)

        assertEquals("ac=list&order=time&pg=1", query)
    }

    @Test
    fun parsesAppleCmsClassTree() {
        val json = """
            {"code":1,"msg":"数据列表","page":1,"pagecount":1,"total":2,"list":[],
             "class":[
               {"type_id":1,"type_pid":0,"type_name":"电影"},
               {"type_id":2,"type_pid":1,"type_name":"动作片"},
               {"type_id":"","type_name":"坏数据"}
             ]}
        """.trimIndent()

        val categories = parseAppleCmsCategories(json)

        assertEquals(2, categories.size)
        assertEquals("电影", categories[0].name)
        assertEquals("动作片", categories[1].name)
        assertEquals("1", categories[1].parentId)
    }

    @Test
    fun parsesBrowsePagePagination() {
        val source = VideoApiSource(id = "s1", name = "测试接口", kind = "CMS", endpoint = "https://example.com/api.php/provide/vod")
        val json = """{"code":1,"page":2,"pagecount":5,"total":96,"list":[]}"""

        val page = parseAppleCmsBrowsePage(json, source)

        assertEquals(2, page.page)
        assertEquals(5, page.pageCount)
        assertEquals(96, page.total)
        assertTrue(page.entries.isEmpty())
    }

    @Test
    fun keepsCategoryIdsBounded() {
        val json = """{"class":[{"type_id":"1","type_name":"${"长".repeat(60)}"}]}"""

        val categories = parseAppleCmsCategories(json)

        assertEquals(1, categories.size)
        assertEquals(40, categories[0].name.length)
    }
}
