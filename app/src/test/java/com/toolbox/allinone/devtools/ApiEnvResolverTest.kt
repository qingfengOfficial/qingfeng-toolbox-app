package com.toolbox.allinone.devtools

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ApiEnvResolverTest {
    private val environment = ApiEnvironment(
        variables = listOf(
            ApiVariable("baseUrl", "https://api.example.com"),
            ApiVariable("token", "abc123"),
            ApiVariable("X-Trace", "trace-1"),
        ),
    )

    @Test
    fun resolvesUrlHeaderValuesAndBody() {
        val spec = ApiRequestSpec(
            method = "POST",
            url = "{{baseUrl}}/users",
            headers = listOf(
                ApiHeader("Authorization", "Bearer {{token}}"),
                ApiHeader("X-Trace", "{{X-Trace}}"),
            ),
            body = """{"callback":"{{baseUrl}}/done"}""",
        )
        val resolved = ApiEnvResolver.resolve(spec, environment)
        assertEquals("https://api.example.com/users", resolved.spec.url)
        assertEquals("Bearer abc123", resolved.spec.headers.first { it.name == "Authorization" }.value)
        assertEquals("trace-1", resolved.spec.headers.first { it.name == "X-Trace" }.value)
        assertEquals("""{"callback":"https://api.example.com/done"}""", resolved.spec.body)
        assertTrue(resolved.unresolved.isEmpty())
    }

    @Test
    fun unknownVariableIsPreservedAndReported() {
        val spec = ApiRequestSpec(
            method = "GET",
            url = "{{baseUrl}}/users/{{missing}}",
            headers = listOf(ApiHeader("Authorization", "Bearer {{token}}")),
            body = "",
        )
        val resolved = ApiEnvResolver.resolve(spec, environment)
        assertEquals("https://api.example.com/users/{{missing}}", resolved.spec.url)
        assertEquals(listOf("missing"), resolved.unresolved)
    }

    @Test
    fun disabledVariableIsNotUsed() {
        val env = ApiEnvironment(
            variables = listOf(
                ApiVariable("baseUrl", "https://api.example.com"),
                ApiVariable("token", "secret", enabled = false),
            ),
        )
        val resolved = ApiEnvResolver.resolve(
            ApiRequestSpec("GET", "{{baseUrl}}/me", listOf(ApiHeader("Authorization", "Bearer {{token}}")), ""),
            env,
        )
        assertEquals("Bearer {{token}}", resolved.spec.headers.first().value)
        assertEquals(listOf("token"), resolved.unresolved)
    }

    @Test
    fun lastDuplicateKeyWins() {
        val env = ApiEnvironment(
            variables = listOf(
                ApiVariable("token", "old"),
                ApiVariable("token", "new"),
            ),
        )
        val resolved = ApiEnvResolver.resolve(
            ApiRequestSpec("GET", "https://example.com", listOf(ApiHeader("X-Token", "{{token}}")), ""),
            env,
        )
        assertEquals("new", resolved.spec.headers.first().value)
    }

    @Test
    fun whitespaceInsidePlaceholderIsAccepted() {
        val resolved = ApiEnvResolver.resolve(
            ApiRequestSpec("GET", "{{ baseUrl }}/health", emptyList(), ""),
            environment,
        )
        assertEquals("https://api.example.com/health", resolved.spec.url)
    }

    @Test
    fun singleBraceAndUnknownSyntaxAreLeftAlone() {
        val resolved = ApiEnvResolver.resolve(
            ApiRequestSpec("GET", "https://example.com/{id}/${'$'}{token}", emptyList(), ""),
            environment,
        )
        assertEquals("https://example.com/{id}/${'$'}{token}", resolved.spec.url)
        assertTrue(resolved.unresolved.isEmpty())
    }
}
