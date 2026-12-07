package com.ss.shami
import org.json.*
import java.net.*
object Claude {
    fun call(key: String, system: String, msgs: JSONArray): String {
        val c = URL("https://api.anthropic.com/v1/messages").openConnection() as HttpURLConnection
        c.requestMethod = "POST"; c.doOutput = true; c.connectTimeout = 20000; c.readTimeout = 60000
        c.setRequestProperty("x-api-key", key)
        c.setRequestProperty("anthropic-version", "2023-06-01")
        c.setRequestProperty("content-type", "application/json")
        val body = JSONObject().put("model", "claude-sonnet-5-5").put("max_tokens", 600).put("system", system).put("messages", msgs)
        c.outputStream.use { it.write(body.toString().toByteArray()) }
        val code = c.responseCode
        val txt = (if (code < 400) c.inputStream else c.errorStream).bufferedReader().readText()
        if (code >= 400) throw Exception("API $code: $txt")
        return JSONObject(txt).getJSONArray("content").getJSONObject(0).getString("text")
    }
}
