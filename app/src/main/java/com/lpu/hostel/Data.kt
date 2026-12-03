package com.lpu.hostel

import android.content.Context
import androidx.room.*
import kotlinx.coroutines.flow.Flow
import java.security.MessageDigest

fun sha(s: String): String =
    MessageDigest.getInstance("SHA-256").digest(s.toByteArray()).joinToString("") { "%02x".format(it) }

@Entity(tableName = "users")
data class User(@PrimaryKey(autoGenerate = true) val id: Long = 0, val regNo: String, val name: String,
                val password: String, val role: String, val phone: String = "", val course: String = "", val roomId: Long = 0)

@Entity(tableName = "rooms")
data class HostelRoom(@PrimaryKey(autoGenerate = true) val id: Long = 0, val hostel: String, val roomNo: String,
                      val type: String, val capacity: Int, val occupied: Int = 0, val fee: Int)

@Entity(tableName = "room_requests")
data class RoomRequest(@PrimaryKey(autoGenerate = true) val id: Long = 0, val studentId: Long, val studentName: String,
                       val roomId: Long, val label: String, val status: String = "PENDING")

@Entity(tableName = "fees")
data class Fee(@PrimaryKey(autoGenerate = true) val id: Long = 0, val studentId: Long, val studentName: String,
               val title: String, val amount: Int, val paid: Boolean = false, val paidOn: Long = 0, val method: String = "")

@Entity(tableName = "leaves")
data class Leave(@PrimaryKey(autoGenerate = true) val id: Long = 0, val studentId: Long, val studentName: String,
                 val type: String, val fromDate: String, val toDate: String, val reason: String, val status: String = "PENDING")

@Entity(tableName = "complaints")
data class Complaint(@PrimaryKey(autoGenerate = true) val id: Long = 0, val studentId: Long, val studentName: String,
                     val roomLabel: String, val category: String, val description: String,
                     val status: String = "PENDING", val createdAt: Long = System.currentTimeMillis(), val rating: Int = 0)

@Entity(tableName = "notices")
data class Notice(@PrimaryKey(autoGenerate = true) val id: Long = 0, val title: String, val message: String,
                  val author: String, val createdAt: Long = System.currentTimeMillis())

@Entity(tableName = "visitors")
data class Visitor(@PrimaryKey(autoGenerate = true) val id: Long = 0, val studentReg: String, val studentName: String,
                   val visitorName: String, val purpose: String, val inTime: Long = System.currentTimeMillis(), val outTime: Long = 0)

@Entity(tableName = "attendance")
data class Attendance(@PrimaryKey(autoGenerate = true) val id: Long = 0, val studentId: Long, val studentName: String,
                      val date: String, val present: Boolean)

@Entity(tableName = "menu")
data class MessMenu(@PrimaryKey val day: String, val idx: Int, val breakfast: String, val lunch: String, val dinner: String)

@Entity(tableName = "feedback")
data class MessFeedback(@PrimaryKey(autoGenerate = true) val id: Long = 0, val studentId: Long, val studentName: String,
                        val rating: Int, val comment: String)

@Entity(tableName = "meal_skips")
data class MealSkip(@PrimaryKey(autoGenerate = true) val id: Long = 0, val studentId: Long, val studentName: String,
                    val date: String, val meal: String)

@Entity(tableName = "sos")
data class Sos(@PrimaryKey(autoGenerate = true) val id: Long = 0, val studentName: String, val regNo: String,
               val roomLabel: String, val time: Long = System.currentTimeMillis())

@Entity(tableName = "gate_logs")
data class GateLog(@PrimaryKey(autoGenerate = true) val id: Long = 0, val leaveId: Long, val studentName: String,
                   val action: String, val time: Long = System.currentTimeMillis())

@Dao
interface HmsDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun put(x: User): Long
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun put(x: HostelRoom): Long
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun put(x: RoomRequest): Long
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun put(x: Fee): Long
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun put(x: Leave): Long
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun put(x: Complaint): Long
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun put(x: Notice): Long
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun put(x: Visitor): Long
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun put(x: Attendance): Long
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun put(x: MessMenu): Long
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun put(x: MessFeedback): Long
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun put(x: MealSkip): Long
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun put(x: Sos): Long
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun put(x: GateLog): Long

    @Query("SELECT * FROM users WHERE regNo=:r AND password=:p LIMIT 1") suspend fun login(r: String, p: String): User?
    @Query("SELECT * FROM users WHERE regNo=:r LIMIT 1") suspend fun userByReg(r: String): User?
    @Query("SELECT * FROM users WHERE id=:id") suspend fun user(id: Long): User?
    @Query("SELECT * FROM users WHERE id=:id") fun userFlow(id: Long): Flow<User?>
    @Query("SELECT * FROM users WHERE role='STUDENT' ORDER BY name") fun students(): Flow<List<User>>
    @Query("SELECT * FROM users WHERE role='STUDENT'") suspend fun studentsNow(): List<User>
    @Query("SELECT * FROM users ORDER BY role, name") fun users(): Flow<List<User>>
    @Query("SELECT * FROM users WHERE roomId=:r AND role='STUDENT'") fun roommates(r: Long): Flow<List<User>>

    @Query("SELECT * FROM rooms ORDER BY hostel, roomNo") fun rooms(): Flow<List<HostelRoom>>
    @Query("SELECT * FROM rooms WHERE id=:id") suspend fun room(id: Long): HostelRoom?

    @Query("SELECT * FROM room_requests ORDER BY id DESC") fun requests(): Flow<List<RoomRequest>>
    @Query("SELECT * FROM room_requests WHERE studentId=:s ORDER BY id DESC") fun requestsFor(s: Long): Flow<List<RoomRequest>>

    @Query("SELECT * FROM fees WHERE studentId=:s ORDER BY id DESC") fun feesFor(s: Long): Flow<List<Fee>>
    @Query("SELECT * FROM fees ORDER BY id DESC") fun fees(): Flow<List<Fee>>

    @Query("SELECT * FROM leaves WHERE studentId=:s ORDER BY id DESC") fun leavesFor(s: Long): Flow<List<Leave>>
    @Query("SELECT * FROM leaves ORDER BY id DESC") fun leaves(): Flow<List<Leave>>
    @Query("SELECT * FROM leaves WHERE id=:id") suspend fun leave(id: Long): Leave?

    @Query("SELECT * FROM complaints WHERE studentId=:s ORDER BY id DESC") fun complaintsFor(s: Long): Flow<List<Complaint>>
    @Query("SELECT * FROM complaints ORDER BY id DESC") fun complaints(): Flow<List<Complaint>>

    @Query("SELECT * FROM notices ORDER BY createdAt DESC") fun notices(): Flow<List<Notice>>
    @Query("SELECT * FROM visitors ORDER BY inTime DESC") fun visitors(): Flow<List<Visitor>>

    @Query("SELECT * FROM attendance WHERE studentId=:s ORDER BY date DESC") fun attendanceFor(s: Long): Flow<List<Attendance>>
    @Query("DELETE FROM attendance WHERE date=:d") suspend fun deleteAttendance(d: String)

    @Query("SELECT * FROM menu ORDER BY idx") fun menu(): Flow<List<MessMenu>>
    @Query("SELECT * FROM feedback ORDER BY id DESC") fun feedback(): Flow<List<MessFeedback>>
    @Query("SELECT * FROM meal_skips WHERE date=:d") fun mealSkips(d: String): Flow<List<MealSkip>>

    @Query("SELECT * FROM sos ORDER BY time DESC") fun sos(): Flow<List<Sos>>
    @Query("SELECT * FROM gate_logs ORDER BY time DESC LIMIT 30") fun gateLogs(): Flow<List<GateLog>>
}

@Database(
    entities = [User::class, HostelRoom::class, RoomRequest::class, Fee::class, Leave::class, Complaint::class,
        Notice::class, Visitor::class, Attendance::class, MessMenu::class, MessFeedback::class, MealSkip::class,
        Sos::class, GateLog::class],
    version = 1, exportSchema = false
)
abstract class AppDb : RoomDatabase() {
    abstract fun dao(): HmsDao

    companion object {
        @Volatile private var inst: AppDb? = null
        fun get(c: Context): AppDb = inst ?: synchronized(this) {
            inst ?: Room.databaseBuilder(c.applicationContext, AppDb::class.java, "hms.db").build().also { inst = it }
        }
    }
}
