package com.lpu.hostel

import android.app.Application
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.launch

class AppVM(app: Application) : AndroidViewModel(app) {
    val dao = AppDb.get(app).dao()
    var user by mutableStateOf<User?>(null)
    var ready by mutableStateOf(false)

    init { viewModelScope.launch { seed(); ready = true } }

    private suspend fun seed() {
        if (dao.userByReg("admin") != null) return
        dao.put(User(regNo = "admin", name = "Hostel Admin", password = sha("admin123"), role = "ADMIN"))
        dao.put(User(regNo = "warden", name = "Mr. Warden", password = sha("warden123"), role = "WARDEN", phone = "9800000001"))
        dao.put(User(regNo = "guard", name = "Security Guard", password = sha("guard123"), role = "GUARD"))
        dao.put(User(regNo = "mess", name = "Mess Manager", password = sha("mess123"), role = "MESS"))
        val s1 = dao.put(User(regNo = "12345678", name = "Aman Sharma", password = sha("student123"), role = "STUDENT", phone = "9811111111", course = "B.Tech CSE"))
        dao.put(User(regNo = "12300001", name = "Riya Verma", password = sha("student123"), role = "STUDENT", phone = "9822222222", course = "BBA"))
        listOf(
            HostelRoom(hostel = "BH-1 (Boys)", roomNo = "101", type = "Double AC", capacity = 2, fee = 85000),
            HostelRoom(hostel = "BH-1 (Boys)", roomNo = "102", type = "Triple Non-AC", capacity = 3, fee = 55000),
            HostelRoom(hostel = "BH-2 (Boys)", roomNo = "201", type = "Single AC", capacity = 1, fee = 120000),
            HostelRoom(hostel = "BH-2 (Boys)", roomNo = "202", type = "Double Non-AC", capacity = 2, fee = 65000),
            HostelRoom(hostel = "GH-1 (Girls)", roomNo = "G11", type = "Double AC", capacity = 2, fee = 85000),
            HostelRoom(hostel = "GH-1 (Girls)", roomNo = "G12", type = "Triple Non-AC", capacity = 3, fee = 55000),
            HostelRoom(hostel = "GH-2 (Girls)", roomNo = "G21", type = "Single AC", capacity = 1, fee = 120000)
        ).forEach { dao.put(it) }
        val menu = listOf(
            Triple("Monday", "Poha, Tea", "Dal, Rice, Roti, Sabzi") to "Paneer, Roti, Rice",
            Triple("Tuesday", "Aloo Paratha, Curd", "Rajma, Rice, Roti") to "Mix Veg, Dal, Roti",
            Triple("Wednesday", "Idli, Sambar", "Chole, Bhature") to "Kadhi, Rice, Roti",
            Triple("Thursday", "Upma, Tea", "Dal Makhani, Rice") to "Egg Curry / Paneer, Roti",
            Triple("Friday", "Bread, Butter, Jam", "Veg Pulao, Raita") to "Dal Tadka, Roti",
            Triple("Saturday", "Puri, Sabzi", "Kadhi Chawal") to "Veg Biryani",
            Triple("Sunday", "Chole Kulche", "Special Thali") to "Pizza / Pasta"
        )
        menu.forEachIndexed { i, (a, d) -> dao.put(MessMenu(a.first, i, a.second, a.third, d)) }
        dao.put(Notice(title = "Welcome to LPU Hostel", message = "Hostel gate closes at 10:00 PM. Carry your ID card.", author = "Admin"))
        dao.put(Fee(studentId = s1, studentName = "Aman Sharma", title = "Mess fee - Semester", amount = 25000))
    }

    fun go(b: suspend () -> Unit) = viewModelScope.launch { b() }

    // ---------- auth ----------
    fun login(reg: String, pw: String, cb: (Boolean) -> Unit) {
        viewModelScope.launch { val u = dao.login(reg.trim(), sha(pw)); user = u; cb(u != null) }
    }

    fun register(name: String, reg: String, pw: String, phone: String, course: String, cb: (String?) -> Unit) {
        viewModelScope.launch {
            when {
                name.isBlank() || reg.isBlank() -> cb("Name and registration number are required")
                pw.length < 6 -> cb("Password must be at least 6 characters")
                dao.userByReg(reg.trim()) != null -> cb("Registration number already exists")
                else -> {
                    val id = dao.put(User(regNo = reg.trim(), name = name.trim(), password = sha(pw), role = "STUDENT", phone = phone, course = course))
                    user = dao.user(id); cb(null)
                }
            }
        }
    }

    fun logout() { user = null }

    // ---------- rooms ----------
    fun requestRoom(u: User, r: HostelRoom) = go {
        dao.put(RoomRequest(studentId = u.id, studentName = u.name, roomId = r.id, label = "${r.hostel} - ${r.roomNo} (${r.type})"))
    }

    fun decideRoom(q: RoomRequest, ok: Boolean) = go {
        val r = dao.room(q.roomId); val s = dao.user(q.studentId)
        if (ok && r != null && s != null && r.occupied < r.capacity && s.roomId == 0L) {
            dao.put(r.copy(occupied = r.occupied + 1))
            dao.put(s.copy(roomId = r.id))
            dao.put(Fee(studentId = s.id, studentName = s.name, title = "Hostel fee - ${r.hostel} ${r.roomNo}", amount = r.fee))
            dao.put(q.copy(status = "APPROVED"))
        } else dao.put(q.copy(status = "REJECTED"))
    }

    fun vacate(u: User) = go {
        val r = dao.room(u.roomId)
        if (r != null) dao.put(r.copy(occupied = maxOf(0, r.occupied - 1)))
        dao.put(u.copy(roomId = 0))
    }

    fun addRoom(h: String, no: String, type: String, cap: Int, fee: Int) = go {
        dao.put(HostelRoom(hostel = h, roomNo = no, type = type, capacity = cap, fee = fee))
    }

    // ---------- fees ----------
    fun pay(f: Fee, method: String) = go { dao.put(f.copy(paid = true, paidOn = System.currentTimeMillis(), method = method)) }

    fun chargeAll(title: String, amount: Int) = go {
        dao.studentsNow().forEach { dao.put(Fee(studentId = it.id, studentName = it.name, title = title, amount = amount)) }
    }

    // ---------- leave / gate ----------
    fun applyLeave(u: User, type: String, from: String, to: String, reason: String) = go {
        dao.put(Leave(studentId = u.id, studentName = u.name, type = type, fromDate = from, toDate = to, reason = reason))
    }

    fun decideLeave(l: Leave, ok: Boolean) = go { dao.put(l.copy(status = if (ok) "APPROVED" else "REJECTED")) }

    fun gateAction(l: Leave, action: String) = go { dao.put(GateLog(leaveId = l.id, studentName = l.studentName, action = action)) }

    // ---------- complaints ----------
    fun addComplaint(u: User, cat: String, desc: String, room: String) = go {
        dao.put(Complaint(studentId = u.id, studentName = u.name, roomLabel = room, category = cat, description = desc))
    }

    fun setComplaint(c: Complaint, status: String) = go { dao.put(c.copy(status = status)) }
    fun rate(c: Complaint, n: Int) = go { dao.put(c.copy(rating = n)) }

    // ---------- notices ----------
    fun postNotice(title: String, msg: String, author: String) = go { dao.put(Notice(title = title, message = msg, author = author)) }

    // ---------- visitors ----------
    fun addVisitor(reg: String, name: String, purpose: String, cb: (String?) -> Unit) {
        viewModelScope.launch {
            val s = dao.userByReg(reg.trim())
            if (s == null || s.role != "STUDENT") cb("Student not found") else {
                dao.put(Visitor(studentReg = s.regNo, studentName = s.name, visitorName = name, purpose = purpose)); cb(null)
            }
        }
    }

    fun visitorOut(v: Visitor) = go { dao.put(v.copy(outTime = System.currentTimeMillis())) }

    // ---------- attendance ----------
    fun saveAttendance(students: List<User>, marks: Map<Long, Boolean>) = go {
        val d = today()
        dao.deleteAttendance(d)
        students.forEach { dao.put(Attendance(studentId = it.id, studentName = it.name, date = d, present = marks[it.id] ?: true)) }
    }

    // ---------- mess ----------
    fun saveMenu(m: MessMenu) = go { dao.put(m) }
    fun addFeedback(u: User, rating: Int, comment: String) = go { dao.put(MessFeedback(studentId = u.id, studentName = u.name, rating = rating, comment = comment)) }
    fun skipMeal(u: User, meal: String) = go { dao.put(MealSkip(studentId = u.id, studentName = u.name, date = today(), meal = meal)) }

    // ---------- SOS ----------
    fun sendSos(u: User, room: String) = go { dao.put(Sos(studentName = u.name, regNo = u.regNo, roomLabel = room)) }

    // ---------- users ----------
    fun addUser(name: String, reg: String, pw: String, role: String, cb: (String?) -> Unit) {
        viewModelScope.launch {
            if (name.isBlank() || reg.isBlank() || pw.length < 6) cb("Fill all fields (password min 6 chars)")
            else if (dao.userByReg(reg.trim()) != null) cb("Username already exists")
            else { dao.put(User(regNo = reg.trim(), name = name.trim(), password = sha(pw), role = role)); cb(null) }
        }
    }
}
