package com.lpu.hostel

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

@Composable
fun RoomScreen(vm: AppVM, me: User) {
    val dao = vm.dao
    val rooms by remember { dao.rooms() }.collectAsState(emptyList())
    val reqs by remember(me.id) { dao.requestsFor(me.id) }.collectAsState(emptyList())
    val mates by remember(me.roomId) { dao.roommates(me.roomId) }.collectAsState(emptyList())
    var q by remember { mutableStateOf("") }
    Page {
        if (me.roomId != 0L) {
            val room = rooms.firstOrNull { it.id == me.roomId }
            item {
                ItemCard {
                    Title("Your room")
                    if (room != null) {
                        Text("${room.hostel} • Room ${room.roomNo}")
                        Text("${room.type} • Capacity ${room.capacity}")
                        Text("Fee per semester: ₹${room.fee}")
                    }
                    Text("Roommates: " + mates.filter { it.id != me.id }.joinToString { it.name }.ifBlank { "none yet" })
                    OutlinedButton(onClick = { vm.vacate(me) }) { Text("Check-out / vacate room") }
                }
            }
        } else {
            val pending = reqs.any { it.status == "PENDING" }
            item { Title("Room requests") }
            if (reqs.isEmpty()) item { Empty("No requests yet.") }
            items(reqs) { r -> ItemCard { HeaderRow(r.label, r.status) } }
            item { Title("Available rooms") }
            item { Field("Search (hostel / type)", q, { q = it }) }
            val list = rooms.filter { it.occupied < it.capacity && (q.isBlank() || "${it.hostel} ${it.type}".contains(q, true)) }
            items(list) { r ->
                ItemCard {
                    Text("${r.hostel} • ${r.roomNo}", fontWeight = FontWeight.Bold)
                    Text("${r.type} • ${r.capacity - r.occupied} bed(s) free • ₹${r.fee}/sem")
                    Button(enabled = !pending, onClick = { vm.requestRoom(me, r) }) { Text(if (pending) "Request pending" else "Request this room") }
                }
            }
        }
    }
}

@Composable
fun FeesScreen(vm: AppVM, me: User) {
    val context = LocalContext.current
    val fees by remember(me.id) { vm.dao.feesFor(me.id) }.collectAsState(emptyList())
    var pay by remember { mutableStateOf<Fee?>(null) }
    var paidReceiptFee by remember { mutableStateOf<Fee?>(null) }
    var method by remember { mutableStateOf("UPI") }

    Page {
        item {
            ItemCard {
                Text("Total Due Amount", color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.labelLarge)
                Text("₹${fees.filter { !it.paid }.sumOf { it.amount }}", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
            }
        }
        if (fees.isEmpty()) item { Empty("No fees yet. Hostel fee appears after room allotment.") }
        items(fees) { f ->
            ItemCard {
                HeaderRow(f.title, if (f.paid) "PAID" else "DUE")
                Text("₹${f.amount}", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                if (f.paid) {
                    Text("Receipt: LPU-RCPT-${f.id} • ${f.method} • ${fmt(f.paidOn)}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.padding(top = 4.dp)
                    ) {
                        OutlinedButton(
                            onClick = {
                                val pdfFile = PdfReceiptGenerator.generateReceiptPdf(context, f, me)
                                PdfReceiptGenerator.openPdf(context, pdfFile)
                            },
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                        ) {
                            Text("📄 View PDF")
                        }
                        OutlinedButton(
                            onClick = {
                                val pdfFile = PdfReceiptGenerator.generateReceiptPdf(context, f, me)
                                PdfReceiptGenerator.sharePdf(context, pdfFile)
                            },
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                        ) {
                            Text("📤 Share PDF")
                        }
                    }
                } else {
                    Button(
                        onClick = { pay = f },
                        modifier = Modifier.fillMaxWidth().padding(top = 4.dp)
                    ) {
                        Text("Pay Now")
                    }
                }
            }
        }
    }

    pay?.let { f ->
        AlertDialog(
            onDismissRequest = { pay = null },
            title = { Text("Pay Fee ₹${f.amount}", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Select Payment Method:")
                    Chips(listOf("UPI", "Card", "Net Banking"), method) { method = it }
                    Text("A PDF receipt will be automatically generated upon payment.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            },
            confirmButton = {
                Button(onClick = {
                    vm.pay(f, method)
                    paidReceiptFee = f.copy(paid = true, method = method, paidOn = System.currentTimeMillis())
                    pay = null
                }) { Text("Confirm & Pay") }
            },
            dismissButton = { TextButton(onClick = { pay = null }) { Text("Cancel") } }
        )
    }

    paidReceiptFee?.let { f ->
        AlertDialog(
            onDismissRequest = { paidReceiptFee = null },
            title = { Text("Payment Successful! 🎉", fontWeight = FontWeight.Bold) },
            text = { Text("Fee receipt LPU-RCPT-${f.id} generated successfully as a PDF document.") },
            confirmButton = {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = {
                        val pdfFile = PdfReceiptGenerator.generateReceiptPdf(context, f, me)
                        PdfReceiptGenerator.openPdf(context, pdfFile)
                        paidReceiptFee = null
                    }) { Text("View PDF 📄") }
                    Button(onClick = {
                        val pdfFile = PdfReceiptGenerator.generateReceiptPdf(context, f, me)
                        PdfReceiptGenerator.sharePdf(context, pdfFile)
                        paidReceiptFee = null
                    }) { Text("Share 📤") }
                }
            },
            dismissButton = { TextButton(onClick = { paidReceiptFee = null }) { Text("Close") } }
        )
    }
}

@Composable
fun LeaveScreen(vm: AppVM, me: User) {
    val leaves by remember(me.id) { vm.dao.leavesFor(me.id) }.collectAsState(emptyList())
    var type by remember { mutableStateOf("Night Out") }
    var from by remember { mutableStateOf(today()) }
    var to by remember { mutableStateOf(today()) }
    var reason by remember { mutableStateOf("") }
    var show by remember { mutableStateOf<Long?>(null) }
    Page {
        item {
            ItemCard {
                Title("Apply for leave / outing")
                Chips(listOf("Night Out", "Home Leave", "Day Outing"), type) { type = it }
                Field("From (yyyy-mm-dd)", from, { from = it })
                Field("To (yyyy-mm-dd)", to, { to = it })
                Field("Reason", reason, { reason = it })
                Button(onClick = { if (reason.isNotBlank()) { vm.applyLeave(me, type, from, to, reason); reason = "" } }) { Text("Submit request") }
            }
        }
        items(leaves) { l ->
            ItemCard {
                HeaderRow(l.type, l.status)
                Text("${l.fromDate} → ${l.toDate}")
                Text(l.reason)
                if (l.status == "APPROVED") {
                    FilledTonalButton(onClick = { show = if (show == l.id) null else l.id }) {
                        Text(if (show == l.id) "Hide Gate Pass QR" else "Show Digital Gate Pass (QR)")
                    }
                    if (show == l.id) {
                        val payload = "LPU-GP-${l.id}|${me.regNo}|${l.type}|${l.fromDate}->${l.toDate}"
                        val bmp = remember(payload) { qr(payload) }
                        GlassCard(accent = Color(0xFF16A34A)) {
                            Text("DIGITAL GATE PASS", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = Color(0xFF16A34A), modifier = Modifier.align(Alignment.CenterHorizontally))
                            Surface(color = Color.White, shape = RoundedCornerShape(14.dp), modifier = Modifier.align(Alignment.CenterHorizontally).padding(6.dp)) {
                                Image(bmp.asImageBitmap(), "Gate pass QR", Modifier.size(190.dp).padding(8.dp))
                            }
                            Text("${me.name} (${me.regNo})", fontWeight = FontWeight.Bold, modifier = Modifier.align(Alignment.CenterHorizontally))
                            Text("Pass ID: LPU-GP-${l.id} • ${l.type}", style = MaterialTheme.typography.bodySmall, modifier = Modifier.align(Alignment.CenterHorizontally))
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun MyComplaints(vm: AppVM, me: User) {
    val list by remember(me.id) { vm.dao.complaintsFor(me.id) }.collectAsState(emptyList())
    val rooms by remember { vm.dao.rooms() }.collectAsState(emptyList())
    var cat by remember { mutableStateOf("Electricity") }
    var desc by remember { mutableStateOf("") }
    var photoUri by remember { mutableStateOf<Uri?>(null) }
    val pickPhoto = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri -> photoUri = uri }
    Page {
        item {
            ItemCard {
                Title("Raise a complaint")
                Chips(listOf("Electricity", "Plumbing", "Wi-Fi", "Cleanliness", "Furniture", "Other"), cat) { cat = it }
                Field("Describe the problem", desc, { desc = it })
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    OutlinedButton(onClick = { pickPhoto.launch("image/*") }) {
                        Text(if (photoUri == null) "📷 Attach Photo" else "📷 Change Photo")
                    }
                    if (photoUri != null) {
                        Text("Photo attached ✓", color = MaterialTheme.colorScheme.secondary, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                    }
                }
                Button(onClick = {
                    if (desc.isNotBlank()) {
                        val r = rooms.firstOrNull { it.id == me.roomId }
                        val finalDesc = if (photoUri != null) "$desc\n[📷 Photo attached]" else desc
                        vm.addComplaint(me, cat, finalDesc, if (r != null) "${r.hostel} ${r.roomNo}" else "-")
                        desc = ""
                        photoUri = null
                    }
                }) { Text("Submit Complaint") }
            }
        }
        items(list) { c ->
            ItemCard {
                HeaderRow(c.category, c.status)
                LiveTimeline(c.status)
                Text(c.description)
                Text(fmt(c.createdAt), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                if (c.status == "RESOLVED") {
                    if (c.rating == 0) {
                        Text("Rate the resolution:")
                        Chips(listOf("1", "2", "3", "4", "5"), "") { vm.rate(c, it.toInt()) }
                    } else Text("Your rating: ⭐${c.rating}")
                }
            }
        }
    }
}

@Composable
fun MessScreen(vm: AppVM, me: User) {
    val menu by remember { vm.dao.menu() }.collectAsState(emptyList())
    val fb by remember { vm.dao.feedback() }.collectAsState(emptyList())
    val skips by remember { vm.dao.mealSkips(today()) }.collectAsState(emptyList())
    var edit by remember { mutableStateOf<MessMenu?>(null) }
    var rating by remember { mutableStateOf(5) }
    var comment by remember { mutableStateOf("") }
    var meal by remember { mutableStateOf("Lunch") }
    val canEdit = me.role == "MESS" || me.role == "ADMIN"
    val avgRating = if (fb.isEmpty()) "New" else "%.1f ★".format(fb.map { it.rating }.average())
    val todayDay = java.text.SimpleDateFormat("EEEE", java.util.Locale.getDefault()).format(java.util.Date())
    val todayMenu = menu.firstOrNull { it.day.equals(todayDay, ignoreCase = true) } ?: menu.firstOrNull()
    Page {
        if (todayMenu != null) {
            item {
                GlassCard(accent = Color(0xFFFF6D00)) {
                    HeaderRow("Today's Menu (${todayMenu.day})", avgRating)
                    Text("🌅 Breakfast: ${todayMenu.breakfast}", style = MaterialTheme.typography.bodyMedium)
                    Text("🍛 Lunch: ${todayMenu.lunch}", style = MaterialTheme.typography.bodyMedium)
                    Text("🌙 Dinner: ${todayMenu.dinner}", style = MaterialTheme.typography.bodyMedium)
                }
            }
        }
        if (me.role == "STUDENT") {
            item {
                ItemCard {
                    Title("Skip a meal today (opt-out)")
                    Chips(listOf("Breakfast", "Lunch", "Dinner"), meal) { meal = it }
                    Button(onClick = { vm.skipMeal(me, meal) }) { Text("Skip $meal") }
                }
            }
        } else {
            item { ItemCard { Title("Today's opt-outs"); listOf("Breakfast", "Lunch", "Dinner").forEach { m -> Text("$m: ${skips.count { it.meal == m }} skipped") } } }
        }
        item { Title("Weekly menu") }
        items(menu) { m ->
            ItemCard {
                Text(m.day, fontWeight = FontWeight.Bold)
                Text("🌅 ${m.breakfast}"); Text("🍛 ${m.lunch}"); Text("🌙 ${m.dinner}")
                if (canEdit) TextButton(onClick = { edit = m }) { Text("Edit") }
            }
        }
        if (me.role == "STUDENT") {
            item {
                ItemCard {
                    Title("Rate Today's Meal")
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        (1..5).forEach { star ->
                            TextButton(onClick = { rating = star }, contentPadding = PaddingValues(4.dp)) {
                                Text(if (star <= rating) "★" else "☆", fontSize = 26.sp, color = if (star <= rating) Color(0xFFFFB300) else MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                        Text("$rating / 5", fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                    }
                    Field("Comment (optional)", comment, { comment = it })
                    Button(onClick = { vm.addFeedback(me, rating, comment); comment = "" }) { Text("Submit Rating") }
                }
            }
        }
        item { Title("Recent Reviews • $avgRating (${fb.size})") }
        items(fb.take(10)) { f ->
            ItemCard {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(f.studentName, fontWeight = FontWeight.Bold)
                    Text("★".repeat(f.rating), color = Color(0xFFFFB300), fontWeight = FontWeight.Bold)
                }
                if (f.comment.isNotBlank()) Text(f.comment, style = MaterialTheme.typography.bodyMedium)
            }
        }
    }
    edit?.let { m ->
        var b by remember(m.day) { mutableStateOf(m.breakfast) }
        var l by remember(m.day) { mutableStateOf(m.lunch) }
        var d by remember(m.day) { mutableStateOf(m.dinner) }
        AlertDialog(
            onDismissRequest = { edit = null },
            title = { Text("Edit ${m.day}") },
            text = { Column(verticalArrangement = Arrangement.spacedBy(6.dp)) { Field("Breakfast", b, { b = it }); Field("Lunch", l, { l = it }); Field("Dinner", d, { d = it }) } },
            confirmButton = { Button(onClick = { vm.saveMenu(m.copy(breakfast = b, lunch = l, dinner = d)); edit = null }) { Text("Save") } },
            dismissButton = { TextButton(onClick = { edit = null }) { Text("Cancel") } }
        )
    }
}

@Composable
fun NoticesScreen(vm: AppVM, me: User) {
    val list by remember { vm.dao.notices() }.collectAsState(emptyList())
    var title by remember { mutableStateOf("") }
    var msg by remember { mutableStateOf("") }
    Page {
        if (me.role in listOf("ADMIN", "WARDEN", "MESS")) item {
            ItemCard {
                Title("Post announcement")
                Field("Title", title, { title = it }); Field("Message", msg, { msg = it })
                Button(onClick = { if (title.isNotBlank()) { vm.postNotice(title, msg, me.name); title = ""; msg = "" } }) { Text("Publish") }
            }
        }
        if (list.isEmpty()) item { Empty("No notices.") }
        items(list) { n -> ItemCard { Text(n.title, fontWeight = FontWeight.Bold); Text(n.message); Text("${n.author} • ${fmt(n.createdAt)}", style = MaterialTheme.typography.bodySmall) } }
    }
}

@Composable
fun MyAttendance(vm: AppVM, me: User) {
    val list by remember(me.id) { vm.dao.attendanceFor(me.id) }.collectAsState(emptyList())
    Page {
        item {
            ItemCard {
                Title("Attendance")
                val pct = if (list.isEmpty()) 0 else list.count { it.present } * 100 / list.size
                Bar("Present", list.count { it.present }, list.size); Text("$pct% attendance")
            }
        }
        items(list) { a -> ItemCard { HeaderRow(a.date, if (a.present) "APPROVED" else "REJECTED"); Text(if (a.present) "Present" else "Absent") } }
    }
}

@Composable
fun SosScreen(vm: AppVM, me: User) {
    val alerts by remember { vm.dao.sos() }.collectAsState(emptyList())
    val rooms by remember { vm.dao.rooms() }.collectAsState(emptyList())
    var sent by remember { mutableStateOf(false) }
    Page {
        if (me.role == "STUDENT") item {
            ItemCard {
                Title("Emergency SOS")
                Text("Alerts the warden and security immediately.")
                Button(
                    onClick = {
                        val r = rooms.firstOrNull { it.id == me.roomId }
                        vm.sendSos(me, if (r != null) "${r.hostel} ${r.roomNo}" else "unknown"); sent = true
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = androidx.compose.ui.graphics.Color(0xFFC62828)),
                    modifier = Modifier.fillMaxWidth().height(64.dp)
                ) { Text("🚨 SEND SOS") }
                if (sent) Text("SOS sent ✓ Help is on the way.")
            }
        } else {
            if (alerts.isEmpty()) item { Empty("No SOS alerts.") }
            items(alerts) { s -> ItemCard { Text("🚨 ${s.studentName} (${s.regNo})", fontWeight = FontWeight.Bold); Text("Room: ${s.roomLabel}"); Text(fmt(s.time)) } }
        }
    }
}
