package com.example.data.remote

import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import okhttp3.*
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.ResponseBody.Companion.toResponseBody
import java.io.IOException

object MockServerState {
    var isOnline: Boolean = true
    var simulateError500: Boolean = false
    var latencyMs: Long = 500L
    
    // In-memory list simulating the remote backend database
    val remoteIssues = mutableListOf<IssueDto>(
        IssueDto("init-1", "Authentication fails on Android 12+", "Users cannot log in via Google OAuth on modern devices.", "HIGH", "OPEN", System.currentTimeMillis() - 86400000 * 2),
        IssueDto("init-2", "NullPointerException in Room migration", "Database crash during v1 to v2 migration due to non-nullable fields.", "HIGH", "IN_PROGRESS", System.currentTimeMillis() - 86400000),
        IssueDto("init-3", "Typo in home screen banner", "Spelling error in the main dashboard greeting title.", "LOW", "CLOSED", System.currentTimeMillis() - 43200000)
    )
}

class MockInterceptor : Interceptor {
    private val moshi = Moshi.Builder().addLast(KotlinJsonAdapterFactory()).build()
    private val listAdapter = moshi.adapter<List<IssueDto>>(
        com.squareup.moshi.Types.newParameterizedType(List::class.java, IssueDto::class.java)
    )
    private val issueAdapter = moshi.adapter(IssueDto::class.java)

    override fun intercept(chain: Interceptor.Chain): Response {
        val request = chain.request()
        val url = request.url.toString()
        val method = request.method

        // Simulate network latency
        if (MockServerState.latencyMs > 0) {
            try {
                Thread.sleep(MockServerState.latencyMs)
            } catch (e: InterruptedException) {
                e.printStackTrace()
            }
        }

        // Simulate offline / no internet connection
        if (!MockServerState.isOnline) {
            throw IOException("Simulated network failure: Server is offline / Host unreachable")
        }

        // Simulate server-side internal errors (500)
        if (MockServerState.simulateError500) {
            return Response.Builder()
                .code(500)
                .message("Internal Server Error")
                .request(request)
                .protocol(Protocol.HTTP_1_1)
                .body("{\"error\": \"Simulated Internal Server Error 500\"}".toResponseBody("application/json".toMediaTypeOrNull()))
                .build()
        }

        // Match routes
        return when {
            url.endsWith("issues") && method == "GET" -> {
                val json = listAdapter.toJson(MockServerState.remoteIssues)
                makeResponse(request, 200, "OK", json)
            }
            url.endsWith("issues") && method == "POST" -> {
                val bodyString = requestBodyToString(request.body)
                val issue = issueAdapter.fromJson(bodyString)
                if (issue != null) {
                    // Check if already exists to avoid duplication
                    val index = MockServerState.remoteIssues.indexOfFirst { it.id == issue.id }
                    if (index != -1) {
                        MockServerState.remoteIssues[index] = issue
                    } else {
                        MockServerState.remoteIssues.add(issue)
                    }
                    makeResponse(request, 201, "Created", issueAdapter.toJson(issue))
                } else {
                    makeResponse(request, 400, "Bad Request", "{\"error\": \"Invalid JSON\"}")
                }
            }
            url.contains("issues/") && method == "PUT" -> {
                val id = url.substringAfter("issues/")
                val bodyString = requestBodyToString(request.body)
                val issue = issueAdapter.fromJson(bodyString)
                if (issue != null) {
                    val index = MockServerState.remoteIssues.indexOfFirst { it.id == id }
                    if (index != -1) {
                        MockServerState.remoteIssues[index] = issue
                    } else {
                        MockServerState.remoteIssues.add(issue)
                    }
                    makeResponse(request, 200, "OK", issueAdapter.toJson(issue))
                } else {
                    makeResponse(request, 400, "Bad Request", "{\"error\": \"Invalid JSON\"}")
                }
            }
            url.contains("issues/") && method == "DELETE" -> {
                val id = url.substringAfter("issues/")
                val removed = MockServerState.remoteIssues.removeAll { it.id == id }
                if (removed) {
                    makeResponse(request, 200, "OK", "")
                } else {
                    makeResponse(request, 404, "Not Found", "{\"error\": \"Issue not found\"}")
                }
            }
            else -> {
                makeResponse(request, 404, "Not Found", "{\"error\": \"Not Found\"}")
            }
        }
    }

    private fun makeResponse(request: Request, code: Int, message: String, json: String): Response {
        val mediaType = "application/json".toMediaTypeOrNull()
        val body = json.toResponseBody(mediaType)
        return Response.Builder()
            .request(request)
            .protocol(Protocol.HTTP_1_1)
            .code(code)
            .message(message)
            .body(body)
            .build()
    }

    private fun requestBodyToString(requestBody: RequestBody?): String {
        if (requestBody == null) return ""
        val buffer = okio.Buffer()
        requestBody.writeTo(buffer)
        return buffer.readUtf8()
    }
}
