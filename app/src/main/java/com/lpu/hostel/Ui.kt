@file:OptIn(ExperimentalMaterial3Api::class)

package com.lpu.hostel

import android.graphics.Bitmap
import androidx.activity.compose.BackHandler
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.google.zxing.BarcodeFormat
import com.google.zxing.qrcode.QRCodeWriter
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

fun fmt(t: Long): String = if (t == 0L) "-" else SimpleDateFormat("dd MMM, HH:mm", Locale.getDefault()).format(Date(t))
fun today(): String = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).format(Date())

fun qr(text: String, size: Int = 500): Bitmap {
    val m = QRCodeWriter().encode(text, BarcodeFormat.QR_CODE, size, size)
    val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.RGB_565)
    for (x in 0 until size) for (y in 0 until size) bmp.setPixel(x, y, if (m[x, y]) android.graphics.Color.BLACK else android.graphics.Color.WHITE)
    return bmp
}

// ---------- reusable components ----------
@Composable
fun Field(
    label: String,
    value: String,
    onChange: (String) -> Unit,
    pw: Boolean = false,
    number: Boolean = false
) {
    var visible by remember { mutableStateOf(false) }
    OutlinedTextField(
        value = value,
        onValueChange = onChange,
        label = { Text(label) },
        singleLine = true,
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        visualTransformation = if (pw && !visible) PasswordVisualTransformation() else VisualTransformation.None,
        trailingIcon = {
            if (pw) {
                IconButton(onClick = { visible = !visible }) {
                    Text(if (visible) "🙈" else "👁️", fontSize = 16.sp)
                }
            }
        },
        keyboardOptions = KeyboardOptions(keyboardType = if (pw) KeyboardType.Password else if (number) KeyboardType.Number else KeyboardType.Text)
    )
}

@Composable
fun Chips(options: List<String>, selected: String, onSelect: (String) -> Unit) {
    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        options.forEach {
            FilterChip(
                selected = it == selected,
                onClick = { onSelect(it) },
                label = { Text(it, fontWeight = if (it == selected) FontWeight.Bold else FontWeight.Normal) },
                shape = RoundedCornerShape(20.dp)
            )
        }
    }
}

@Composable
fun StatusChip(s: String) {
    val (c, icon) = when (s) {
        "APPROVED", "RESOLVED", "PAID" -> Color(0xFF2E7D32) to "✔"
        "REJECTED" -> Color(0xFFC62828) to "❌"
        "IN_PROGRESS" -> Color(0xFF1565C0) to "⏳"
        else -> Color(0xFFEF6C00) to "⚡"
    }
    Surface(color = c.copy(alpha = 0.12f), shape = RoundedCornerShape(50), border = BorderStroke(1.dp, c.copy(alpha = 0.25f))) {
        Text(
            text = "$icon ${s.replace('_', ' ')}",
            color = c,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
        )
    }
}

@Composable
fun ItemCard(content: @Composable ColumnScope.() -> Unit) {
    ElevatedCard(
        modifier = Modifier.fillMaxWidth().animateContentSize(),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.elevatedCardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.elevatedCardElevation(defaultElevation = 3.dp)
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.25f), RoundedCornerShape(18.dp))
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            content = content
        )
    }
}

@Composable
fun GlassCard(
    accent: Color = MaterialTheme.colorScheme.primary,
    content: @Composable ColumnScope.() -> Unit
) {
    val bgBrush = Brush.linearGradient(
        listOf(
            accent.copy(alpha = 0.14f),
            MaterialTheme.colorScheme.surface.copy(alpha = 0.92f)
        )
    )
    Surface(
        modifier = Modifier.fillMaxWidth().animateContentSize(),
        shape = RoundedCornerShape(20.dp),
        color = Color.Transparent,
        border = BorderStroke(1.dp, accent.copy(alpha = 0.30f)),
        shadowElevation = 4.dp
    ) {
        Column(
            Modifier.background(bgBrush).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            content = content
        )
    }
}

@Composable
fun LiveTimeline(status: String) {
    val steps = listOf("PENDING" to "Submitted", "IN_PROGRESS" to "In Progress", "RESOLVED" to "Resolved")
    val currentIdx = when (status) {
        "RESOLVED" -> 2
        "IN_PROGRESS" -> 1
        else -> 0
    }
    Row(
        Modifier.fillMaxWidth().padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        steps.forEachIndexed { idx, (_, label) ->
            val active = idx <= currentIdx
            val c = if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Box(
                    Modifier
                        .size(20.dp)
                        .clip(CircleShape)
                        .background(if (active) c else c.copy(alpha = 0.2f)),
                    contentAlignment = Alignment.Center
                ) {
                    Text(if (active) "✓" else "${idx + 1}", fontSize = 10.sp, color = if (active) Color.White else MaterialTheme.colorScheme.onSurfaceVariant, fontWeight = FontWeight.Bold)
                }
                Spacer(Modifier.height(2.dp))
                Text(label, fontSize = 10.sp, fontWeight = if (active) FontWeight.Bold else FontWeight.Normal, color = if (active) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant)
            }
            if (idx < steps.lastIndex) {
                HorizontalDivider(
                    modifier = Modifier.weight(1f).padding(horizontal = 4.dp).padding(bottom = 14.dp),
                    thickness = 2.dp,
                    color = if (idx < currentIdx) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)
                )
            }
        }
    }
}

@Composable
fun Page(content: LazyListScope.() -> Unit) {
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp), content = content)
}

@Composable fun Title(t: String) = Text(t, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
@Composable fun Empty(t: String) = Text(t, color = MaterialTheme.colorScheme.onSurfaceVariant)

@Composable
fun HeaderRow(title: String, status: String) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
        Text(title, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
        StatusChip(status)
    }
}

@Composable
fun Bar(label: String, value: Int, max: Int) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(label, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Medium)
            Text("$value / $max", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
        }
        LinearProgressIndicator(
            progress = { if (max == 0) 0f else value.toFloat() / max },
            modifier = Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(4.dp))
        )
    }
}

@Composable
fun LpuLogo(modifier: Modifier = Modifier) {
    val lpuOrange = Color(0xFFEF7D00)
    Canvas(modifier = modifier) {
        val diameter = size.minDimension
        val center = Offset(size.width / 2f, size.height / 2f)
        val outerRadius = diameter / 2f - 2.dp.toPx()
        val innerRadius = outerRadius * 0.72f

        drawCircle(color = Color.White, radius = outerRadius, center = center)
        drawCircle(color = Color.Black, radius = outerRadius, center = center, style = Stroke(width = 2.5.dp.toPx()))

        drawCircle(color = lpuOrange, radius = innerRadius, center = center)
        drawCircle(color = Color.Black, radius = innerRadius, center = center, style = Stroke(width = 1.8.dp.toPx()))

        clipPath(Path().apply { addOval(Rect(center, innerRadius)) }) {
            val strokeW = innerRadius * 0.22f
            drawLine(Color.Black, start = Offset(center.x - innerRadius * 0.9f, center.y + innerRadius), end = Offset(center.x - innerRadius * 0.2f, center.y - innerRadius * 1.2f), strokeWidth = strokeW)
            drawLine(Color.Black, start = Offset(center.x - innerRadius * 0.4f, center.y + innerRadius), end = Offset(center.x + innerRadius * 0.1f, center.y - innerRadius * 1.2f), strokeWidth = strokeW)
            drawLine(Color.Black, start = Offset(center.x + innerRadius * 0.1f, center.y + innerRadius), end = Offset(center.x + innerRadius * 0.5f, center.y - innerRadius * 1.2f), strokeWidth = strokeW)
            drawLine(Color.Black, start = Offset(center.x + innerRadius * 0.5f, center.y + innerRadius), end = Offset(center.x + innerRadius * 0.9f, center.y - innerRadius * 1.2f), strokeWidth = strokeW)
        }

        val paint = android.graphics.Paint().apply {
            color = android.graphics.Color.BLACK
            textSize = (outerRadius - innerRadius) * 0.42f
            isAntiAlias = true
            textAlign = android.graphics.Paint.Align.CENTER
            typeface = android.graphics.Typeface.DEFAULT_BOLD
        }

        val textRadius = (outerRadius + innerRadius) / 2f
        val arcRect = android.graphics.RectF(center.x - textRadius, center.y - textRadius, center.x + textRadius, center.y + textRadius)

        val textPathTop = android.graphics.Path().apply { addArc(arcRect, 195f, 150f) }
        drawContext.canvas.nativeCanvas.drawTextOnPath("LOVELY PROFESSIONAL", textPathTop, 0f, paint.textSize * 0.25f, paint)

        val textPathBottom = android.graphics.Path().apply { addArc(arcRect, 20f, 140f) }
        drawContext.canvas.nativeCanvas.drawTextOnPath("UNIVERSITY", textPathBottom, 0f, paint.textSize * 0.25f, paint)
    }
}

// ---------- auth ----------
@Composable
fun AuthScreen(vm: AppVM) {
    var reg by remember { mutableStateOf("") }
    var pw by remember { mutableStateOf("") }
    var name by remember { mutableStateOf("") }
    var phone by remember { mutableStateOf("") }
    var course by remember { mutableStateOf("") }
    var tabIndex by remember { mutableStateOf(0) }
    var err by remember { mutableStateOf("") }

    val register = tabIndex == 1

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Spacer(Modifier.height(10.dp))

        // Hero Header Card
        ElevatedCard(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(24.dp),
            colors = CardDefaults.elevatedCardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
            elevation = CardDefaults.elevatedCardElevation(3.dp)
        ) {
            Column(
                Modifier.fillMaxWidth().padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                LpuLogo(Modifier.size(105.dp))
                Text(
                    "LPU Hostel Management",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary,
                    textAlign = TextAlign.Center
                )
                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer,
                    shape = RoundedCornerShape(50)
                ) {
                    Text(
                        "Lovely Professional University",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
                    )
                }
            }
        }

        // Segmented Tab Control (Sign In vs Register)
        TabRow(
            selectedTabIndex = tabIndex,
            modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)),
            containerColor = MaterialTheme.colorScheme.surfaceVariant
        ) {
            Tab(selected = tabIndex == 0, onClick = { tabIndex = 0; err = "" }) {
                Text("Sign In", modifier = Modifier.padding(14.dp), fontWeight = FontWeight.Bold)
            }
            Tab(selected = tabIndex == 1, onClick = { tabIndex = 1; err = "" }) {
                Text("Register Student", modifier = Modifier.padding(14.dp), fontWeight = FontWeight.Bold)
            }
        }

        // Form Fields
        if (register) {
            Field("Full name", name, { name = it })
            Field("Phone number", phone, { phone = it }, number = true)
            Field("Course / Branch", course, { course = it })
        }
        Field("Registration No / Username", reg, { reg = it })
        Field("Password", pw, { pw = it }, pw = true)

        if (err.isNotEmpty()) {
            Surface(color = MaterialTheme.colorScheme.errorContainer, shape = RoundedCornerShape(12.dp)) {
                Text(
                    err,
                    color = MaterialTheme.colorScheme.onErrorContainer,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.Medium
                )
            }
        }

        Button(
            onClick = {
                if (register) vm.register(name, reg, pw, phone, course) { e -> err = e ?: "" }
                else vm.login(reg, pw) { ok -> err = if (ok) "" else "Invalid credentials. Check username or password." }
            },
            modifier = Modifier.fillMaxWidth().height(52.dp),
            shape = RoundedCornerShape(14.dp)
        ) {
            Text(
                if (register) "Create Account" else "Sign In",
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold
            )
        }

        if (!register) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text("Quick Demo Logins (Tap to fill):", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    SuggestionChip(
                        onClick = { reg = "12345678"; pw = "student123" },
                        label = { Text("🎓 Student (Aman)") }
                    )
                    SuggestionChip(
                        onClick = { reg = "warden"; pw = "warden123" },
                        label = { Text("👔 Warden") }
                    )
                    SuggestionChip(
                        onClick = { reg = "admin"; pw = "admin123" },
                        label = { Text("⚙️ Admin") }
                    )
                    SuggestionChip(
                        onClick = { reg = "guard"; pw = "guard123" },
                        label = { Text("🛡️ Guard") }
                    )
                    SuggestionChip(
                        onClick = { reg = "mess"; pw = "mess123" },
                        label = { Text("🍲 Mess Manager") }
                    )
                }
            }
        }
    }
}

// ---------- shell ----------
fun modulesFor(role: String): List<Pair<String, String>> = when (role) {
    "STUDENT" -> listOf("🛏️ My Room" to "room", "💳 Fees" to "fees", "🚪 Leave & Gate Pass" to "leave", "🛠️ Complaints" to "complaints",
        "🍽️ Mess" to "mess", "📢 Notices" to "notices", "📅 Attendance" to "attendance", "🚨 Emergency SOS" to "sos", "🤖 AI Chatbot" to "chat")
    "WARDEN" -> listOf("📝 Room Requests" to "roomreq", "🚪 Leave Approvals" to "leaves", "🛠️ Complaints" to "complaints", "📅 Attendance" to "attendance",
        "👥 Students" to "students", "🧑‍🤝‍🧑 Visitors" to "visitors", "📢 Notices" to "notices", "🚨 SOS Alerts" to "sos", "🤖 AI Chatbot" to "chat")
    "ADMIN" -> listOf("📊 Dashboard" to "dashboard", "🏢 Manage Rooms" to "rooms", "👤 Users" to "users", "💳 Fees & Defaulters" to "fees_admin",
        "📝 Room Requests" to "roomreq", "🛠️ Complaints" to "complaints", "📢 Notices" to "notices", "🍽️ Mess" to "mess", "🚨 SOS Alerts" to "sos", "🤖 AI Chatbot" to "chat")
    "GUARD" -> listOf("🔳 Gate Pass Check" to "gate", "🧑‍🤝‍🧑 Visitor Log" to "visitors", "🚨 SOS Alerts" to "sos", "📢 Notices" to "notices", "🤖 AI Chatbot" to "chat")
    else -> listOf("🍽️ Menu & Feedback" to "mess", "📢 Notices" to "notices", "🤖 AI Chatbot" to "chat")
}

@Composable
fun MainShell(vm: AppVM, u: User) {
    val me by remember(u.id) { vm.dao.userFlow(u.id) }.collectAsState(u)
    val cur = me ?: u
    var screen by remember { mutableStateOf("home") }
    BackHandler(screen != "home") { screen = "home" }
    val mods = modulesFor(cur.role)
    Scaffold(topBar = {
        TopAppBar(
            title = {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    LpuLogo(Modifier.size(34.dp))
                    Column {
                        Text(
                            text = "LPU Hostel",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = if (screen == "home") "LPU Hostel Portal" else mods.firstOrNull { it.second == screen }?.first ?: "",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            },
            navigationIcon = {
                if (screen != "home") {
                    IconButton(onClick = { screen = "home" }) { Text("←", fontSize = 22.sp, fontWeight = FontWeight.Bold) }
                }
            },
            actions = {
                val toggleTheme = LocalThemeToggle.current
                val isDark = LocalIsDark.current
                IconButton(onClick = toggleTheme) {
                    Text(if (isDark) "☀️" else "🌙", fontSize = 18.sp)
                }
                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer,
                    shape = CircleShape,
                    modifier = Modifier.padding(end = 8.dp)
                ) {
                    Text(
                        text = cur.role,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
                TextButton(onClick = { vm.logout() }) { Text("Logout", fontWeight = FontWeight.Bold) }
            }
        )
    }) { pad ->
        Box(Modifier.padding(pad)) {
            if (screen == "home") Home(vm, cur, mods) { screen = it } else Screen(vm, cur, screen)
        }
    }
}

@Composable
fun Home(vm: AppVM, me: User, mods: List<Pair<String, String>>, onOpen: (String) -> Unit) {
    val rooms by remember { vm.dao.rooms() }.collectAsState(emptyList())
    val hour = java.util.Calendar.getInstance().get(java.util.Calendar.HOUR_OF_DAY)
    val greeting = when {
        hour < 12 -> "Good Morning 🌅"
        hour < 17 -> "Good Afternoon ☀️"
        else -> "Good Evening 🌙"
    }

    LazyVerticalGrid(
        columns = GridCells.Fixed(2), contentPadding = PaddingValues(16.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp), verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item(span = { GridItemSpan(2) }) {
            ElevatedCard(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(22.dp),
                colors = CardDefaults.elevatedCardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
                elevation = CardDefaults.elevatedCardElevation(3.dp)
            ) {
                Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                            Box(
                                modifier = Modifier.size(56.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primary),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = me.name.take(1).uppercase(),
                                    color = MaterialTheme.colorScheme.onPrimary,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 24.sp
                                )
                            }
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(greeting, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.7f), fontWeight = FontWeight.SemiBold)
                                Text(me.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onPrimaryContainer)
                                Text("ID: ${me.regNo} • ${me.role}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f))
                            }
                        }
                    }

                    if (me.role == "STUDENT") {
                        val r = rooms.firstOrNull { it.id == me.roomId }
                        Divider(color = MaterialTheme.colorScheme.primary.copy(alpha = 0.2f))
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = if (r != null) "🏢 Room: ${r.hostel} - ${r.roomNo}" else "🏢 Room: Not allotted yet",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Surface(
                                color = MaterialTheme.colorScheme.surface,
                                shape = RoundedCornerShape(50)
                            ) {
                                Text(
                                    text = "Verified Student ✓",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.secondary,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
        items(mods) { (label, key) ->
            ElevatedCard(
                onClick = { onOpen(key) },
                modifier = Modifier.height(100.dp),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.elevatedCardColors(containerColor = MaterialTheme.colorScheme.surface),
                elevation = CardDefaults.elevatedCardElevation(2.dp)
            ) {
                Box(Modifier.fillMaxSize().padding(14.dp), Alignment.Center) {
                    Text(
                        text = label,
                        textAlign = TextAlign.Center,
                        fontWeight = FontWeight.Bold,
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
            }
        }
    }
}

@Composable
fun Screen(vm: AppVM, me: User, key: String) {
    when (key) {
        "room" -> RoomScreen(vm, me)
        "fees" -> FeesScreen(vm, me)
        "leave" -> LeaveScreen(vm, me)
        "complaints" -> if (me.role == "STUDENT") MyComplaints(vm, me) else StaffComplaints(vm)
        "mess" -> MessScreen(vm, me)
        "notices" -> NoticesScreen(vm, me)
        "attendance" -> if (me.role == "STUDENT") MyAttendance(vm, me) else MarkAttendance(vm)
        "sos" -> SosScreen(vm, me)
        "roomreq" -> RoomRequests(vm)
        "leaves" -> LeaveApprovals(vm)
        "students" -> StudentsScreen(vm)
        "visitors" -> VisitorsScreen(vm, me)
        "gate" -> GateScreen(vm)
        "dashboard" -> Dashboard(vm)
        "rooms" -> RoomsAdmin(vm)
        "users" -> UsersAdmin(vm)
        "fees_admin" -> FeesAdmin(vm)
        "chat" -> ChatbotScreen(vm, me)
    }
}

