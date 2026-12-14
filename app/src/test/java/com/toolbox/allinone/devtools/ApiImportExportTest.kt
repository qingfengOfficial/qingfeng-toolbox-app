package com.toolbox.allinone.devtools

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ApiImportExportTest {
    @Test
    fun curlImportReadsMethodHeadersAndBody() {
        val result = ApiImportExport.parse(
            ApiImportFormat.CURL,
            """curl -X POST 'https://example.com/api?x=1' -H 'Content-Type: application/json' -d '{"ok":true}'""",
        )
        val spec = result.requests.single()
        assertEquals("POST", spec.method)
        assertEquals("https://example.com/api?x=1", spec.url)
        assertEquals("application/json", spec.headers.first { it.name == "Content-Type" }.value)
        assertEquals("""{"ok":true}""", spec.body)
    }

    @Test
    fun curlImportReadsBasicAuthAndMarksIgnoredFlags() {
        val result = ApiImportExport.parse(
            ApiImportFormat.CURL,
            """curl -u user:pass --proxy http://127.0.0.1:8080 https://example.com/""",
        )
        val spec = result.requests.single()
        assertEquals("GET", spec.method)
        assertEquals(
            "Basic dXNlcjpwYXNz",
            spec.headers.first { it.name == "Authorization" }.value,
        )
        assertTrue(result.warnings.any { "proxy" in it })
    }

    @Test
    fun postmanImportSkipsDisabledHeaders() {
        val raw = """
            {
              "info": {"name": "demo", "schema": "https://schema.getpostman.com/json/collection/v2.1.0/collection.json"},
              "item": [{
                "name": "create",
                "request": {
                  "method": "POST",
                  "header": [
                    {"key": "Content-Type", "value": "application/json"},
                    {"key": "X-Skip", "value": "1", "disabled": true}
                  ],
                  "body": {"mode": "raw", "raw": "{\"a\":1}"},
                  "url": {"raw": "https://example.com/users"}
                }
              }]
            }
        """.trimIndent()
        val spec = ApiImportExport.parse(ApiImportFormat.POSTMAN, raw).requests.single()
        assertEquals("POST", spec.method)
        assertEquals("https://example.com/users", spec.url)
        assertEquals("""{"a":1}""", spec.body)
        assertTrue(spec.headers.none { it.name == "X-Skip" })
    }

    @Test
    fun openApiImportBuildsPathQueryHeaderAndUrl() {
        val raw = """
            {
              "openapi": "3.0.0",
              "servers": [{"url": "https://api.example.com/v1"}],
              "paths": {
                "/users/{id}": {
                  "get": {
                    "parameters": [
                      {"name": "id", "in": "path", "schema": {"example": "42"}},
                      {"name": "q", "in": "query", "example": "hello"},
                      {"name": "X-Token", "in": "header", "example": "abc"}
                    ],
                    "responses": {}
                  }
                }
              }
            }
        """.trimIndent()
        val spec = ApiImportExport.parse(ApiImportFormat.OPENAPI, raw).requests.single()
        assertEquals("GET", spec.method)
        assertEquals("https://api.example.com/v1/users/42?q=hello", spec.url)
        assertEquals("abc", spec.headers.first { it.name == "X-Token" }.value)
    }

    @Test
    fun harImportReadsFirstRequestAndSkipsPseudoHeaders() {
        val raw = """
            {
              "log": {
                "version": "1.2",
                "entries": [{
                  "request": {
                    "method": "PUT",
                    "url": "https://example.com/x",
                    "headers": [
                      {"name": "Content-Type", "value": "application/json"},
                      {"name": ":authority", "value": "example.com"}
                    ],
                    "postData": {"text": "{\"x\":1}"}
                  }
                }]
              }
            }
        """.trimIndent()
        val spec = ApiImportExport.parse(ApiImportFormat.HAR, raw).requests.single()
        assertEquals("PUT", spec.method)
        assertEquals("https://example.com/x", spec.url)
        assertEquals("""{"x":1}""", spec.body)
        assertTrue(spec.headers.none { it.name.startsWith(":") })
    }

    @Test
    fun curlAndHarExportsRoundTrip() {
        val original = ApiRequestSpec(
            method = "PATCH",
            url = "https://example.com/items/1",
            headers = listOf(ApiHeader("Content-Type", "application/json"), ApiHeader("X-Test", "a b")),
            body = """{"name":"O'Reilly"}""",
        )
        val curl = ApiImportExport.toCurl(original)
        val fromCurl = ApiImportExport.parse(ApiImportFormat.CURL, curl).requests.single()
        assertEquals(original.method, fromCurl.method)
        assertEquals(original.url, fromCurl.url)
        assertEquals(original.body, fromCurl.body)
        assertEquals("a b", fromCurl.headers.first { it.name == "X-Test" }.value)

        val har = ApiImportExport.toHar(original)
        val fromHar = ApiImportExport.parse(ApiImportFormat.HAR, har).requests.single()
        assertEquals(original.method, fromHar.method)
        assertEquals(original.url, fromHar.url)
        assertEquals(original.body, fromHar.body)
    }

    @Test
    fun postmanImportKeepsAllRequestsAndNames() {
        val raw = """
            {
              "info": {"name": "demo"},
              "item": [
                {
                  "name": "list users",
                  "request": {
                    "method": "GET",
                    "url": {"raw": "https://example.com/users"}
                  }
                },
                {
                  "name": "create user",
                  "request": {
                    "method": "POST",
                    "header": [{"key": "Content-Type", "value": "application/json"}],
                    "body": {"mode": "raw", "raw": "{\"name\":\"a\"}"},
                    "url": {"raw": "https://example.com/users"}
                  }
                }
              ]
            }
        """.trimIndent()
        val result = ApiImportExport.parse(ApiImportFormat.POSTMAN, raw)
        assertEquals(2, result.requests.size)
        assertEquals(listOf("list users", "create user"), result.names)
        assertEquals("POST", result.requests[1].method)
    }

    @Test
    fun openApiImportKeepsAllOperationsAndNames() {
        val raw = """
            {
              "openapi": "3.0.0",
              "servers": [{"url": "https://api.example.com/v1"}],
              "paths": {
                "/users": {
                  "get": {"summary": "列出用户", "responses": {}},
                  "post": {"summary": "创建用户", "responses": {}}
                }
              }
            }
        """.trimIndent()
        val result = ApiImportExport.parse(ApiImportFormat.OPENAPI, raw)
        assertEquals(2, result.requests.size)
        assertEquals(listOf("列出用户", "创建用户"), result.names)
        assertTrue(result.requests.all { it.url == "https://api.example.com/v1/users" })
    }

    @Test(expected = IllegalArgumentException::class)
    fun curlWithoutUrlFails() {
        ApiImportExport.parse(ApiImportFormat.CURL, "curl -X GET -H 'Accept: application/json'")
    }
}
