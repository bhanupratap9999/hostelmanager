package com.lpu.hostel

import android.app.Activity
import android.content.Intent
import android.speech.RecognizerIntent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.BufferedReader
import java.io.InputStreamReader
import java.net.HttpURLConnection
import java.net.URL
import java.util.Locale

data class ChatMessage(val text: String, val isUser: Boolean, val timestamp: Long = System.currentTimeMillis())

object ChatbotLogic {
    fun getOfflineResponse(query: String): String {
        val q = query.lowercase(Locale.getDefault())
        return when {
            q.contains("book") || q.contains("room booking") || q.contains("allotment") ->
                "🛏️ **Room Booking & Allotment**: You can request or view hostel room allocation under the 'My Room' module in your portal. Wardens review and approve requests daily."
            q.contains("poll") || q.contains("vote") || q.contains("survey") ->
                "📊 **Hostel Polls & Surveys**: Active student opinion polls regarding mess menu changes or hostel facilities are posted under the 'Notices' section."
            q.contains("event") || q.contains("fest") || q.contains("sports") || q.contains("cultural") ->
                "🎉 **LPU Events & Fests**: Upcoming cultural fests, inter-hostel sports tournaments, and club events are announced weekly in the Notices module."
            q.contains("lost") || q.contains("found") || q.contains("missing") ->
                "🔍 **Lost & Found**: If you lost or found any item in the hostel premises, please report it immediately to the Hostel Security Desk or Warden Office."
            q.contains("leave") || q.contains("outpass") || q.contains("gate pass") ->
                "🚪 **Leave & Gate Pass**: Apply for night-out or day-out leaves via 'Leave & Gate Pass'. Approved outpasses generate a QR code for seamless gate scanning."
            q.contains("fee") || q.contains("dues") || q.contains("payment") ->
                "💳 **Fee Dues & Receipts**: Check your pending hostel/mess dues under 'Fees'. You can instantly pay online and download official PDF receipts."
            q.contains("mess") || q.contains("food") || q.contains("menu") || q.contains("skip") ->
                "🍽️ **Mess & Food**: View daily mess menus, submit food ratings, or submit meal skip requests under the 'Mess' section."
            q.contains("sos") || q.contains("emergency") || q.contains("help") ->
                "🚨 **Emergency SOS**: If you require immediate medical or security assistance, tap the 'Emergency SOS' button on your dashboard to alert the warden and security guard."
            q.contains("timing") || q.contains("gate close") || q.contains(" curfew") ->
                "⏰ **Hostel Timings**: Main hostel gates close at 10:00 PM. Night-out leaves must be pre-approved by your warden."
            else ->
                "🤖 I am your LPU AI Hostel Assistant! I can help you with room bookings, polls, events, lost & found items, outpasses, fees, mess menus, and hostel rules. How can I assist you today?"
        }
    }

    suspend fun queryAnthropicApi(apiKey: String, systemPrompt: String, userPrompt: String): String {
        return withContext(Dispatchers.IO) {
            try {
                val url = URL("https://api.anthropic.com/v1/messages")
                val conn = url.openConnection() as HttpURLConnection
                conn.requestMethod = "POST"
                conn.setRequestProperty("x-api-key", apiKey)
                conn.setRequestProperty("anthropic-version", "2023-06-01")
                conn.setRequestProperty("content-type", "application/json")
                conn.doOutput = true

                val body = """
                    {
                      "model": "claude-3-5-sonnet-20241022",
                      "max_tokens": 1024,
                      "system": "$systemPrompt",
                      "messages": [{"role": "user", "content": "$userPrompt"}]
                    }
                """.trimIndent()

                conn.outputStream.write(body.toByteArray(Charsets.UTF_8))

                val responseCode = conn.responseCode
                if (responseCode == 200) {
                    val reader = BufferedReader(InputStreamReader(conn.inputStream))
                    val response = StringBuilder()
                    var line: String?
                    while (reader.readLine().also { line = reader.readLine() } != null) {
                        response.append(line)
                    }
                    reader.close()
                    val respStr = response.toString()
                    val textKey = "\"text\":\""
                    val startIdx = respStr.indexOf(textKey)
                    if (startIdx != -1) {
                        val sub = respStr.substring(startIdx + textKey.length)
                        val endIdx = sub.indexOf("\"")
                        if (endIdx != -1) {
                            return@withContext sub.substring(0, endIdx).replace("\\n", "\n")
                        }
                    }
                    return@withContext "🤖 Received response from AI assistant."
                } else {
                    return@withContext "⚠️ AI Mode unavailable (HTTP $responseCode). Falling back to offline bot."
                }
            } catch (e: Exception) {
                return@withContext "⚠️ Network error in AI Mode: ${e.localizedMessage}. Using offline bot."
            }
        }
    }
}

@Composable
fun ChatbotScreen(vm: AppVM, me: User) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val apiKey = BuildConfig.ANTHROPIC_API_KEY
    var aiMode by remember { mutableStateOf(apiKey.isNotBlank()) }
    var input by remember { mutableStateOf("") }
    val messages = remember {
        mutableStateOf(
            listOf(
                ChatMessage("Hello ${me.name}! I am your LPU AI Hostel Assistant. Ask me about room bookings, polls, events, lost & found, fees, or outpasses!", false)
            )
        )
    }

    val speechLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val data = result.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
            val spokenText = data?.firstOrNull()
            if (!spokenText.isNullOrBlank()) {
                input = spokenText
            }
        }
    }

    Column(Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text("LPU AI Assistant", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Text(if (aiMode && apiKey.isNotBlank()) "🤖 AI Mode (Online Claude)" else "🤖 Offline Rule-Based Bot", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
            }
            if (apiKey.isNotBlank()) {
                Switch(checked = aiMode, onCheckedChange = { aiMode = it })
            }
        }

        LazyColumn(
            modifier = Modifier.weight(1f).fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            contentPadding = PaddingValues(vertical = 8.dp)
        ) {
            items(messages.value) { msg ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = if (msg.isUser) Arrangement.End else Arrangement.Start
                ) {
                    Surface(
                        color = if (msg.isUser) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.widthIn(max = 280.dp)
                    ) {
                        Text(
                            text = msg.text,
                            color = if (msg.isUser) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(12.dp),
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                }
            }
        }

        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            SuggestionChip(onClick = { input = "How to book a room?" }, label = { Text("🛏️ Book Room") })
            SuggestionChip(onClick = { input = "Active hostel polls" }, label = { Text("📊 Polls") })
            SuggestionChip(onClick = { input = "Upcoming events and fests" }, label = { Text("🎉 Events") })
            SuggestionChip(onClick = { input = "Lost and found items" }, label = { Text("🔍 Lost & Found") })
            SuggestionChip(onClick = { input = "Fee payment receipts" }, label = { Text("💳 Fees") })
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            OutlinedTextField(
                value = input,
                onValueChange = { input = it },
                placeholder = { Text("Ask anything about LPU hostel...") },
                modifier = Modifier.weight(1f),
                shape = RoundedCornerShape(24.dp),
                singleLine = true
            )

            IconButton(
                onClick = {
                    val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                        putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                        putExtra(RecognizerIntent.EXTRA_PROMPT, "Speak your query for LPU Hostel Assistant...")
                    }
                    try {
                        speechLauncher.launch(intent)
                    } catch (e: Exception) {
                        // ignore if speech recognizer unavailable
                    }
                },
                modifier = Modifier.size(48.dp).background(MaterialTheme.colorScheme.secondaryContainer, CircleShape)
            ) {
                Text("🎤", fontSize = 20.sp)
            }

            Button(
                onClick = {
                    val query = input.trim()
                    if (query.isNotEmpty()) {
                        val userMsg = ChatMessage(query, true)
                        messages.value = messages.value + userMsg
                        input = ""

                        scope.launch {
                            val replyText = if (aiMode && apiKey.isNotBlank()) {
                                val systemPrompt = "You are LPU AI Hostel Assistant, an intelligent helper for Lovely Professional University Hostel Management. Student Name: ${me.name}, Reg: ${me.regNo}, Course: ${me.course}."
                                ChatbotLogic.queryAnthropicApi(apiKey, systemPrompt, query)
                            } else {
                                ChatbotLogic.getOfflineResponse(query)
                            }
                            messages.value = messages.value + ChatMessage(replyText, false)
                        }
                    }
                },
                shape = RoundedCornerShape(24.dp),
                modifier = Modifier.height(52.dp)
            ) {
                Text("Send", fontWeight = FontWeight.Bold)
            }
        }
    }
}
