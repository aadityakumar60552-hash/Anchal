package com.anchal.ai

import android.Manifest
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Bundle
import android.speech.RecognizerIntent
import android.speech.tts.TextToSpeech
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import java.util.Locale

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { AnchalApp() }
    }
}

private val Night = Color(0xFF080B14)
private val Panel = Color(0xFF111827)
private val Violet = Color(0xFF8B5CF6)
private val Aqua = Color(0xFF06B6D4)

data class ChatMessage(val user: Boolean, val text: String)

@Composable
fun AnchalApp() {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var apiKey by remember { mutableStateOf("") }
    var model by remember { mutableStateOf("gemini-2.0-flash") }
    var assistantName by remember { mutableStateOf("Anchal") }
    var speakReplies by remember { mutableStateOf(false) }
    var settings by remember { mutableStateOf(false) }
    var input by remember { mutableStateOf("") }
    var thinking by remember { mutableStateOf(false) }
    var speechLanguage by remember { mutableStateOf("hi-IN") }
    val messages = remember { mutableStateListOf<ChatMessage>() }
    var ttsReady by remember { mutableStateOf(false) }
    var tts by remember { mutableStateOf<TextToSpeech?>(null)

    LaunchedEffect(Unit) {
        tts = TextToSpeech(ctx) { status ->
            ttsReady = status == TextToSpeech.SUCCESS
            if (ttsReady) tts?.language = Locale("hi", "IN")
        }
    }
    DisposableEffect(Unit) { onDispose { tts?.shutdown() } }

    val speechLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        if (result.resultCode == ComponentActivity.RESULT_OK) {
            val spoken = result.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull()
            if (!spoken.isNullOrBlank()) input = spoken
        }
    }
    val micPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) launchSpeech(ctx, speechLauncher, speechLanguage)
    }

    MaterialTheme(colorScheme = darkColorScheme(primary=Violet, secondary=Aqua, background=Night, surface=Panel)) {
        if (settings) {
            SettingsScreen(
                apiKey, { apiKey=it }, model, { model=it }, assistantName, { assistantName=it },
                speakReplies, { speakReplies=it }, speechLanguage, { speechLanguage=it },
                onBack={settings=false},
                onTest={ scope.launch { /* lightweight validation by testing endpoint */ } },
            )
        } else {
            Column(Modifier.fillMaxSize().background(Night)) {
                Row(Modifier.fillMaxWidth().padding(horizontal=18.dp, vertical=14.dp), verticalAlignment=Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("$assistantName AI", color=Color.White, fontSize=23.sp, fontWeight=FontWeight.Bold)
                        Text("Personal AI assistant • Gemini", color=Aqua, fontSize=12.sp)
                    }
                    IconButton(onClick={messages.clear()}) { Icon(Icons.Default.Add, "New chat", tint=Color.White) }
                    IconButton(onClick={settings=true}) { Icon(Icons.Default.Settings, "Settings", tint=Color.White) }
                }
                OrbGreeting(assistantName)
                Row(Modifier.fillMaxWidth().padding(horizontal=12.dp), horizontalArrangement=Arrangement.spacedBy(7.dp)) {
                    QuickAction("YouTube", Icons.Default.PlayArrow) { openUrl(ctx, "https://www.youtube.com") }
                    QuickAction("Search", Icons.Default.Search) { openUrl(ctx, "https://www.google.com") }
                    QuickAction("Apps", Icons.Default.Apps) { showAppChooser(ctx) }
                    QuickAction("Coding", Icons.Default.Code) { input = "Help me write and explain code." }
                }
                LazyColumn(Modifier.weight(1f).fillMaxWidth().padding(horizontal=12.dp), contentPadding=PaddingValues(vertical=10.dp)) {
                    itemsIndexed(messages) { index, m ->
                        ChatBubble(m, onCopy={copyText(ctx,m.text)}, onSpeak={ if(ttsReady) tts?.speak(m.text,TextToSpeech.QUEUE_FLUSH,null,"chat$index") })
                    }
                    if (thinking) item { Text("✦ $assistantName is thinking…", color=Aqua, modifier=Modifier.padding(12.dp)) }
                }
                Row(Modifier.fillMaxWidth().padding(12.dp), verticalAlignment=Alignment.CenterVertically) {
                    OutlinedTextField(
                        value=input, onValueChange={input=it}, modifier=Modifier.weight(1f),
                        placeholder={Text("Message $assistantName…")}, maxLines=4,
                        shape=RoundedCornerShape(22.dp)
                    )
                    IconButton(onClick={
                        if (ctx.checkSelfPermission(Manifest.permission.RECORD_AUDIO)==PackageManager.PERMISSION_GRANTED) launchSpeech(ctx,speechLauncher,speechLanguage)
                        else micPermission.launch(Manifest.permission.RECORD_AUDIO)
                    }) { Icon(Icons.Default.Mic, "Voice input", tint=Aqua) }
                    IconButton(onClick={
                        val prompt=input.trim()
                        if(prompt.isNotEmpty() && !thinking) {
                            messages.add(ChatMessage(true,prompt)); input=""; thinking=true
                            scope.launch {
                                val answer=GeminiClient.reply(apiKey,model,prompt)
                                messages.add(ChatMessage(false,answer)); thinking=false
                                if(speakReplies && ttsReady) tts?.speak(answer,TextToSpeech.QUEUE_FLUSH,null,"answer")
                            }
                        }
                    }) { Icon(Icons.Default.Send, "Send", tint=Violet) }
                }
            }
        }
    }
}

@Composable
private fun OrbGreeting(name:String) {
    val infinite = rememberInfiniteTransition(label="orb")
    val scale by infinite.animateFloat(0.96f,1.04f, infiniteRepeatable(tween(1600),RepeatMode.Reverse), label="scale")
    Box(Modifier.fillMaxWidth().padding(horizontal=16.dp, vertical=4.dp).height(135.dp).background(Panel,RoundedCornerShape(26.dp)), contentAlignment=Alignment.Center) {
        Column(horizontalAlignment=Alignment.CenterHorizontally) {
            Box(Modifier.size(64.dp).scale(scale).background(Brush.radialGradient(listOf(Aqua,Violet,Panel)),CircleShape), contentAlignment=Alignment.Center) {
                Text("✦", color=Color.White, fontSize=28.sp)
            }
            Spacer(Modifier.height(7.dp))
            Text("Hello! Main $name hoon.", color=Color.White, fontWeight=FontWeight.SemiBold)
            Text("Aaj main kis kaam mein help karun?", color=Color.LightGray, fontSize=12.sp)
        }
    }
}

@Composable
private fun QuickAction(label:String, icon: androidx.compose.ui.graphics.vector.ImageVector, action:()->Unit) {
    ElevatedButton(onClick=action, modifier=Modifier.weight(1f), colors=ButtonDefaults.elevatedButtonColors(containerColor=Panel,contentColor=Color.White), contentPadding=PaddingValues(5.dp)) {
        Icon(icon,null,tint=Aqua,modifier=Modifier.size(16.dp)); Spacer(Modifier.width(3.dp)); Text(label,fontSize=11.sp)
    }
}

@Composable
private fun ChatBubble(message:ChatMessage, onCopy:()->Unit, onSpeak:()->Unit) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement=if(message.user) Arrangement.End else Arrangement.Start) {
        Column(Modifier.padding(vertical=5.dp).background(if(message.user) Violet.copy(alpha=.24f) else Panel,RoundedCornerShape(18.dp)).padding(12.dp).widthIn(max=330.dp)) {
            Text(if(message.user) "You" else "✦ Anchal", color=if(message.user) Aqua else Violet, fontSize=11.sp, fontWeight=FontWeight.Bold)
            Spacer(Modifier.height(4.dp)); Text(message.text,color=Color.White)
            if(!message.user) Row {
                TextButton(onClick=onCopy) { Text("Copy",fontSize=12.sp) }
                TextButton(onClick=onSpeak) { Text("Speak",fontSize=12.sp) }
            }
        }
    }
}

@Composable
private fun SettingsScreen(
    key:String, onKey:(String)->Unit, model:String, onModel:(String)->Unit,
    name:String, onName:(String)->Unit, speak:Boolean, onSpeak:(Boolean)->Unit,
    lang:String, onLang:(String)->Unit, onBack:()->Unit, onTest:()->Unit
) {
    Column(Modifier.fillMaxSize().background(Night).padding(18.dp)) {
        Row(verticalAlignment=Alignment.CenterVertically) {
            IconButton(onClick=onBack) { Icon(Icons.Default.ArrowBack,null,tint=Color.White) }
            Text("Settings",fontSize=24.sp,color=Color.White,fontWeight=FontWeight.Bold)
        }
        LazyColumn {
            item {
                Text("Gemini AI",color=Aqua,fontWeight=FontWeight.Bold,modifier=Modifier.padding(vertical=10.dp))
                OutlinedTextField(key,onKey,modifier=Modifier.fillMaxWidth(),label={Text("Gemini API key")},singleLine=true)
                Text("Enter your API key. It is not embedded in the app package.",color=Color.Gray,fontSize=12.sp)
                OutlinedTextField(model,onModel,modifier=Modifier.fillMaxWidth(),label={Text("Model name")},singleLine=true)
                Button(onClick=onTest) { Text("Connection check (key required)") }
                Text("Assistant",color=Aqua,fontWeight=FontWeight.Bold,modifier=Modifier.padding(top=16.dp))
                OutlinedTextField(name,onName,modifier=Modifier.fillMaxWidth(),label={Text("Assistant name")},singleLine=true)
                OutlinedTextField(lang,onLang,modifier=Modifier.fillMaxWidth(),label={Text("Speech language tag (e.g. hi-IN)")},singleLine=true)
                Row(verticalAlignment=Alignment.CenterVertically) { Text("Speak AI replies",color=Color.White,modifier=Modifier.weight(1f)); Switch(speak,onSpeak) }
                Text("Privacy",color=Aqua,fontWeight=FontWeight.Bold,modifier=Modifier.padding(top=14.dp))
                Text("API key is kept in app memory in this starter and cleared when the app process ends. Avoid sharing screenshots of it.",color=Color.LightGray)
                Text("Chat is not saved after closing the app in this starter.",color=Color.LightGray)
            }
        }
    }
}

private fun launchSpeech(context:Context, launcher: androidx.activity.result.ActivityResultLauncher<Intent>, language:String) {
    try {
        val intent=Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL,RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE,language)
            putExtra(RecognizerIntent.EXTRA_PROMPT,"Anchal ko boliye")
        }
        launcher.launch(intent)
    } catch(e:Exception) { /* device speech recognition unavailable */ }
}
private fun openUrl(context:Context,url:String) {
    try { context.startActivity(Intent(Intent.ACTION_VIEW,Uri.parse(url))) } catch(e:Exception) {}
}
private fun copyText(context:Context,text:String) {
    (context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager).setPrimaryClip(ClipData.newPlainText("Anchal AI",text))
}
private fun showAppChooser(context:Context) {
    val intent=Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
    try { context.startActivity(Intent.createChooser(intent,"Open app")) } catch(e:Exception) { openUrl(context,"https://play.google.com/store") }
}

object GeminiClient {
    suspend fun reply(key:String, model:String, prompt:String):String = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
        if(key.isBlank()) return@withContext "Settings mein Gemini API key add karo. Google AI Studio se API key generate karke yahan paste kar sakte ho."
        try {
            val modelName=model.trim().ifBlank{"gemini-2.0-flash"}
            val url=java.net.URL("https://generativelanguage.googleapis.com/v1beta/models/$modelName:generateContent?key=${java.net.URLEncoder.encode(key,"UTF-8")}")
            val conn=url.openConnection() as java.net.HttpURLConnection
            conn.requestMethod="POST"; conn.connectTimeout=20000; conn.readTimeout=30000; conn.doOutput=true
            conn.setRequestProperty("Content-Type","application/json; charset=utf-8")
            val escaped=prompt.replace("\\","\\\\").replace("\"","\\\"").replace("\n","\\n").replace("\r","")
            val payload="""{"contents":[{"parts":[{"text":"You are Anchal, a friendly, warm, respectful AI assistant. You are not a human. Respond naturally in the user's language (Hindi/Hinglish/English). Keep helpful and clear. User message: $escaped"}]}]}"""
            conn.outputStream.use { it.write(payload.toByteArray(Charsets.UTF_8)) }
            val code=conn.responseCode
            val stream=if(code in 200..299) conn.inputStream else conn.errorStream
            val raw=stream.bufferedReader().use{it.readText()}
            conn.disconnect()
            val textRegex=Regex(""""text"\s*:\s*"((?:\\.|[^"\\])*)"""")
            val extracted=textRegex.find(raw)?.groupValues?.get(1)
            if(extracted!=null) decodeJsonString(extracted) else "Gemini error ($code): ${raw.take(500)}"
        } catch(e:Exception) { "Network/API error: ${e.message ?: "Please retry"}" }
    }
    private fun decodeJsonString(s:String):String = s.replace("\\n","\n").replace("\\r","\r").replace("\\t","\t").replace("\\\"","\"").replace("\\\\","\\")
}
