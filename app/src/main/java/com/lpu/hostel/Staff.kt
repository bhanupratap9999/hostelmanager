package com.lpu.hostel

import android.content.Intent
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch

@Composable
fun RoomRequests(vm: AppVM) {
    val list by remember { vm.dao.requests() }.collectAsState(emptyList())
    Page {
        if (list.isEmpty()) item { Empty("No room requests.") }
        items(list) { r ->
            ItemCard {
                HeaderRow(r.studentName, r.status)
                Text(r.label)
                if (r.status == "PENDING") Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = { vm.decideRoom(r, true) }) { Text("Approve") }
                    OutlinedButton(onClick = { vm.decideRoom(r, false) }) { Text("Reject") }
                }
            }
        }
    }
}

@Composable
fun LeaveApprovals(vm: AppVM) {
    val list by remember { vm.dao.leaves() }.collectAsState(emptyList())
    Page {
        if (list.isEmpty()) item { Empty("No leave requests.") }
        items(list) { l ->
            ItemCard {
                HeaderRow("${l.studentName} • ${l.type}", l.status)
                Text("${l.fromDate} → ${l.toDate}"); Text(l.reason)
                if (l.status == "PENDING") Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = { vm.decideLeave(l, true) }) { Text("Approve") }
                    OutlinedButton(onClick = { vm.decideLeave(l, false) }) { Text("Reject") }
                }
            }
        }
    }
}

@Composable
fun StaffComplaints(vm: AppVM) {
    val list by remember { vm.dao.complaints() }.collectAsState(emptyList())
    var filter by remember { mutableStateOf("ALL") }
    Page {
        item { Chips(listOf("ALL", "PENDING", "IN_PROGRESS", "RESOLVED"), filter) { filter = it } }
        items(list.filter { filter == "ALL" || it.status == filter }) { c ->
            ItemCard {
                HeaderRow("${c.category} • ${c.studentName}", c.status)
                Text("Room: ${c.roomLabel}"); Text(c.description)
                Text(fmt(c.createdAt) + if (c.rating > 0) "  •  Rated ⭐${c.rating}" else "", style = MaterialTheme.typography.bodySmall)
                if (c.status != "RESOLVED") Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (c.status == "PENDING") OutlinedButton(onClick = { vm.setComplaint(c, "IN_PROGRESS") }) { Text("In progress") }
                    Button(onClick = { vm.setComplaint(c, "RESOLVED") }) { Text("Resolved") }
                }
            }
        }
    }
}

@Composable
fun MarkAttendance(vm: AppVM) {
    val students by remember { vm.dao.students() }.collectAsState(emptyList())
    val marks = remember { mutableStateMapOf<Long, Boolean>() }
    var saved by remember { mutableStateOf(false) }
    Page {
        item {
            ItemCard {
                Title("Attendance • ${today()}")
                Button(onClick = { vm.saveAttendance(students, marks.toMap()); saved = true }) { Text("Save attendance") }
                if (saved) Text("Saved ✓")
            }
        }
        items(students) { s ->
            ItemCard {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) { Text(s.name, fontWeight = FontWeight.Bold); Text(s.regNo) }
                    Switch(checked = marks[s.id] ?: true, onCheckedChange = { marks[s.id] = it; saved = false })
                }
            }
        }
    }
}

@Composable
fun StudentsScreen(vm: AppVM) {
    val students by remember { vm.dao.students() }.collectAsState(emptyList())
    val rooms by remember { vm.dao.rooms() }.collectAsState(emptyList())
    var q by remember { mutableStateOf("") }
    Page {
        item { Field("Search name / reg no", q, { q = it }) }
        items(students.filter { q.isBlank() || it.name.contains(q, true) || it.regNo.contains(q) }) { s ->
            val r = rooms.firstOrNull { it.id == s.roomId }
            ItemCard {
                Text(s.name, fontWeight = FontWeight.Bold)
                Text("${s.regNo} • ${s.course}"); Text("📞 ${s.phone}")
                Text(if (r != null) "Room: ${r.hostel} ${r.roomNo}" else "No room allotted")
            }
        }
    }
}

@Composable
fun VisitorsScreen(vm: AppVM, me: User) {
    val list by remember { vm.dao.visitors() }.collectAsState(emptyList())
    var reg by remember { mutableStateOf("") }
    var name by remember { mutableStateOf("") }
    var purpose by remember { mutableStateOf("") }
    var err by remember { mutableStateOf("") }
    Page {
        if (me.role == "GUARD" || me.role == "WARDEN") item {
            ItemCard {
                Title("Register visitor")
                Field("Student reg no", reg, { reg = it }); Field("Visitor name", name, { name = it }); Field("Purpose", purpose, { purpose = it })
                if (err.isNotEmpty()) Text(err, color = MaterialTheme.colorScheme.error)
                Button(onClick = {
                    if (name.isNotBlank()) vm.addVisitor(reg, name, purpose) { e -> err = e ?: ""; if (e == null) { reg = ""; name = ""; purpose = "" } }
                }) { Text("Check in") }
            }
        }
        items(list) { v ->
            ItemCard {
                Text("${v.visitorName} → ${v.studentName}", fontWeight = FontWeight.Bold)
                Text("Purpose: ${v.purpose}"); Text("In: ${fmt(v.inTime)}   Out: ${fmt(v.outTime)}")
                if (v.outTime == 0L && (me.role == "GUARD" || me.role == "WARDEN")) OutlinedButton(onClick = { vm.visitorOut(v) }) { Text("Mark out") }
            }
        }
    }
}

@Composable
fun GateScreen(vm: AppVM) {
    val logs by remember { vm.dao.gateLogs() }.collectAsState(emptyList())
    var code by remember { mutableStateOf("") }
    var found by remember { mutableStateOf<Leave?>(null) }
    var msg by remember { mutableStateOf("") }
    val scope = rememberCoroutineScope()
    Page {
        item {
            ItemCard {
                Title("Verify gate pass")
                Field("Pass code (e.g. LPU-GP-1)", code, { code = it })
                Button(onClick = {
                    val id = code.trim().removePrefix("LPU-GP-").toLongOrNull()
                    scope.launch {
                        val l = if (id != null) vm.dao.leave(id) else null
                        if (l != null && l.status == "APPROVED") { found = l; msg = "" } else { found = null; msg = "Invalid or unapproved pass" }
                    }
                }) { Text("Verify") }
                if (msg.isNotEmpty()) Text(msg, color = MaterialTheme.colorScheme.error)
                found?.let { l ->
                    Text("✔ ${l.studentName} • ${l.type}", fontWeight = FontWeight.Bold)
                    Text("${l.fromDate} → ${l.toDate}")
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(onClick = { vm.gateAction(l, "OUT") }) { Text("Mark OUT") }
                        OutlinedButton(onClick = { vm.gateAction(l, "IN") }) { Text("Mark IN") }
                    }
                }
            }
        }
        item { Title("Recent gate activity") }
        items(logs) { g -> ItemCard { Text("${g.studentName} — ${g.action}", fontWeight = FontWeight.Bold); Text(fmt(g.time)) } }
    }
}

@Composable
fun Dashboard(vm: AppVM) {
    val students by remember { vm.dao.students() }.collectAsState(emptyList())
    val rooms by remember { vm.dao.rooms() }.collectAsState(emptyList())
    val complaints by remember { vm.dao.complaints() }.collectAsState(emptyList())
    val leaves by remember { vm.dao.leaves() }.collectAsState(emptyList())
    val fees by remember { vm.dao.fees() }.collectAsState(emptyList())
    val ctx = LocalContext.current
    val cap = rooms.sumOf { it.capacity }; val occ = rooms.sumOf { it.occupied }
    val collected = fees.filter { it.paid }.sumOf { it.amount }; val due = fees.filter { !it.paid }.sumOf { it.amount }
    val report = """
        LPU Hostel Report ${today()}
        Students: ${students.size}
        Occupancy: $occ/$cap beds
        Complaints: ${complaints.size} (pending ${complaints.count { it.status == "PENDING" }}, resolved ${complaints.count { it.status == "RESOLVED" }})
        Pending leaves: ${leaves.count { it.status == "PENDING" }}
        Fees collected: ₹$collected | Fees due: ₹$due
    """.trimIndent()
    Page {
        item { ItemCard { Title("Overview"); Text("👥 Students: ${students.size}"); Text("🏢 Rooms: ${rooms.size}"); Text("🚪 Pending leaves: ${leaves.count { it.status == "PENDING" }}") } }
        item {
            ItemCard {
                Title("Occupancy by hostel")
                rooms.groupBy { it.hostel }.forEach { (h, rs) -> Bar(h, rs.sumOf { it.occupied }, rs.sumOf { it.capacity }) }
                Bar("Overall", occ, cap)
            }
        }
        item {
            ItemCard {
                Title("Complaints")
                Bar("Pending", complaints.count { it.status == "PENDING" }, complaints.size)
                Bar("In progress", complaints.count { it.status == "IN_PROGRESS" }, complaints.size)
                Bar("Resolved", complaints.count { it.status == "RESOLVED" }, complaints.size)
            }
        }
        item { ItemCard { Title("Fees"); Bar("Collected ₹$collected", collected, collected + due); Text("Outstanding: ₹$due") } }
        item {
            Button(onClick = {
                val i = Intent(Intent.ACTION_SEND).apply { type = "text/plain"; putExtra(Intent.EXTRA_TEXT, report) }
                ctx.startActivity(Intent.createChooser(i, "Share report"))
            }) { Text("Export / share report") }
        }
    }
}

@Composable
fun RoomsAdmin(vm: AppVM) {
    val rooms by remember { vm.dao.rooms() }.collectAsState(emptyList())
    var h by remember { mutableStateOf("") }
    var no by remember { mutableStateOf("") }
    var type by remember { mutableStateOf("Double AC") }
    var cap by remember { mutableStateOf("2") }
    var fee by remember { mutableStateOf("85000") }
    Page {
        item {
            ItemCard {
                Title("Add room")
                Field("Hostel / block", h, { h = it }); Field("Room no", no, { no = it })
                Chips(listOf("Single AC", "Double AC", "Double Non-AC", "Triple Non-AC"), type) { type = it }
                Field("Capacity", cap, { cap = it }, number = true); Field("Fee per semester", fee, { fee = it }, number = true)
                Button(onClick = {
                    val c = cap.toIntOrNull(); val f = fee.toIntOrNull()
                    if (h.isNotBlank() && no.isNotBlank() && c != null && f != null) { vm.addRoom(h, no, type, c, f); no = "" }
                }) { Text("Add") }
            }
        }
        items(rooms) { r -> ItemCard { Text("${r.hostel} • ${r.roomNo}", fontWeight = FontWeight.Bold); Text("${r.type} • ${r.occupied}/${r.capacity} occupied • ₹${r.fee}") } }
    }
}

@Composable
fun UsersAdmin(vm: AppVM) {
    val users by remember { vm.dao.users() }.collectAsState(emptyList())
    var name by remember { mutableStateOf("") }
    var reg by remember { mutableStateOf("") }
    var pw by remember { mutableStateOf("") }
    var role by remember { mutableStateOf("WARDEN") }
    var err by remember { mutableStateOf("") }
    Page {
        item {
            ItemCard {
                Title("Add user")
                Field("Full name", name, { name = it }); Field("Username / reg no", reg, { reg = it }); Field("Password", pw, { pw = it }, pw = true)
                Chips(listOf("STUDENT", "WARDEN", "GUARD", "MESS", "ADMIN"), role) { role = it }
                if (err.isNotEmpty()) Text(err, color = MaterialTheme.colorScheme.error)
                Button(onClick = { vm.addUser(name, reg, pw, role) { e -> err = e ?: ""; if (e == null) { name = ""; reg = ""; pw = "" } } }) { Text("Create") }
            }
        }
        items(users) { u -> ItemCard { HeaderRow(u.name, u.role); Text(u.regNo) } }
    }
}

@Composable
fun FeesAdmin(vm: AppVM) {
    val fees by remember { vm.dao.fees() }.collectAsState(emptyList())
    var title by remember { mutableStateOf("") }
    var amt by remember { mutableStateOf("") }
    Page {
        item {
            ItemCard {
                Title("Charge all students")
                Field("Fee title", title, { title = it }); Field("Amount (₹)", amt, { amt = it }, number = true)
                Button(onClick = { val a = amt.toIntOrNull(); if (title.isNotBlank() && a != null) { vm.chargeAll(title, a); title = ""; amt = "" } }) { Text("Apply") }
            }
        }
        item { Title("Defaulters") }
        val defaulters = fees.filter { !it.paid }.groupBy { it.studentName }
        if (defaulters.isEmpty()) item { Empty("No outstanding fees 🎉") }
        items(defaulters.entries.toList()) { (n, fs) -> ItemCard { Text(n, fontWeight = FontWeight.Bold); Text("Due: ₹${fs.sumOf { it.amount }} (${fs.size} item(s))") } }
        item { Title("All payments") }
        items(fees.filter { it.paid }) { f -> ItemCard { HeaderRow(f.studentName, "PAID"); Text("${f.title} • ₹${f.amount} • ${f.method}") } }
    }
}
