package com.example.expathousing

import android.content.ContentValues
import android.content.Context
import android.database.Cursor
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper

private fun Cursor.s(col: String): String = getString(getColumnIndexOrThrow(col)) ?: ""
private fun Cursor.l(col: String): Long = getLong(getColumnIndexOrThrow(col))
private fun Cursor.i(col: String): Int = getInt(getColumnIndexOrThrow(col))
private fun Cursor.f(col: String): Float = getFloat(getColumnIndexOrThrow(col))

class HousingDatabaseHelper private constructor(private val appContext: Context) :
    SQLiteOpenHelper(appContext, DB_NAME, null, DB_VERSION) {

    companion object {
        private const val DB_NAME = "housing.db"
        private const val DB_VERSION = 1

        @Volatile
        private var instance: HousingDatabaseHelper? = null

        fun getInstance(context: Context): HousingDatabaseHelper =
            instance ?: synchronized(this) {
                instance ?: HousingDatabaseHelper(context.applicationContext).also { instance = it }
            }

        private const val APT_SELECT =
            "SELECT a.*, " +
                "(SELECT COUNT(*) FROM reviews r WHERE r.apartment_id = a.id) AS review_count, " +
                "(SELECT COUNT(*) FROM favorites f WHERE f.apartment_id = a.id AND f.user_id = ?) AS fav " +
                "FROM apartments a"
    }

    // ---------------------------------------------------------------- schema

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL(
            """CREATE TABLE users (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                full_name TEXT NOT NULL,
                username TEXT NOT NULL UNIQUE,
                password_hash TEXT NOT NULL,
                salt TEXT NOT NULL,
                phone TEXT,
                university TEXT,
                avatar_path TEXT
            )"""
        )
        db.execSQL(
            """CREATE TABLE apartments (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                owner_id INTEGER NOT NULL,
                title TEXT NOT NULL,
                university TEXT NOT NULL,
                price INTEGER NOT NULL,
                is_available INTEGER NOT NULL DEFAULT 1,
                has_wifi INTEGER NOT NULL DEFAULT 0,
                has_ac INTEGER NOT NULL DEFAULT 0,
                has_washer INTEGER NOT NULL DEFAULT 0,
                beds INTEGER NOT NULL DEFAULT 1,
                description TEXT,
                landlord_phone TEXT NOT NULL,
                image_paths TEXT,
                avg_rating REAL NOT NULL DEFAULT 0,
                created_at INTEGER NOT NULL
            )"""
        )
        db.execSQL(
            """CREATE TABLE favorites (
                user_id INTEGER NOT NULL,
                apartment_id INTEGER NOT NULL,
                PRIMARY KEY (user_id, apartment_id)
            )"""
        )
        db.execSQL(
            """CREATE TABLE reviews (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                apartment_id INTEGER NOT NULL,
                user_id INTEGER NOT NULL,
                user_name TEXT NOT NULL,
                rating INTEGER NOT NULL,
                comment TEXT,
                created_at INTEGER NOT NULL
            )"""
        )
        db.execSQL("CREATE INDEX idx_apartments_university ON apartments(university)")
        db.execSQL("CREATE INDEX idx_reviews_apartment ON reviews(apartment_id)")
        seed(db)
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        listOf("reviews", "favorites", "apartments", "users").forEach {
            db.execSQL("DROP TABLE IF EXISTS $it")
        }
        onCreate(db)
    }

    // ------------------------------------------------------------------ seed

    private fun seed(db: SQLiteDatabase) {
        val unis = appContext.resources.getStringArray(R.array.universities)

        val salt = Security.newSalt()
        val demoId = db.insert("users", null, ContentValues().apply {
            put("full_name", "طالب تجريبي")
            put("username", "student")
            put("password_hash", Security.hash("123456", salt))
            put("salt", salt)
            put("phone", "01000000000")
            put("university", unis[0])
        })

        val a1 = seedApartment(
            db, demoId, "شقة مفروشة بالقرب من كلية الهندسة - سموحة", unis[0], 2200,
            true, true, true, true, 3,
            "شقة مفروشة بالكامل بالدور الثالث، 3 غرف نوم وصالة ومطبخ، على بعد 10 دقائق من الجامعة، مناسبة لمجموعة طلاب.",
            "01012345678"
        )
        val a2 = seedApartment(
            db, demoId, "سكن طلابي بالعباسية - قريب من عين شمس", unis[1], 1800,
            true, true, false, true, 4,
            "غرفة مشتركة في شقة هادئة بالعباسية، قريبة من المترو والمواصلات، شاملة المياه والغاز.",
            "01123456789"
        )
        val a3 = seedApartment(
            db, demoId, "شقة هادئة بحي الاستاد - كفر الشيخ", unis[2], 1200,
            true, true, false, true, 2,
            "شقة بغرفتين وصالة في عمارة جديدة، بالقرب من الجامعة وأماكن الخدمات، مناسبة لطالبين أو ثلاثة.",
            "01234567890"
        )
        val a4 = seedApartment(
            db, demoId, "شقة بشارع الجمهورية قرب جامعة أسيوط", unis[3], 1000,
            false, true, true, false, 3,
            "شقة واسعة بالدور الثاني، مكيفة بالكامل، يتوفر بها إنترنت. محجوزة حالياً حتى نهاية الفصل.",
            "01511223344"
        )
        val a5 = seedApartment(
            db, demoId, "شقة بحي الجامعة - المنصورة", unis[4], 1600,
            true, true, true, true, 3,
            "شقة حديثة بحي الجامعة، مفروشة ومجهزة بالكامل، بجوار الكليات الطبية والمطاعم.",
            "01098765432"
        )
        val a6 = seedApartment(
            db, demoId, "غرفة بحي القومية - الزقازيق", unis[5], 900,
            true, true, false, false, 2,
            "غرفة مشتركة بسريرين في شقة نظيفة، قريبة من الجامعة، مناسبة للطلاب بميزانية محدودة.",
            "01155667788"
        )

        seedReview(db, a1, demoId, "أحمد محمود", 5, "شقة ممتازة ونظيفة والمالك محترم جداً، أنصح بها بشدة.")
        seedReview(db, a1, demoId, "محمد علي", 4, "موقعها قريب من الكلية، لكن السعر مرتفع قليلاً.")
        seedReview(db, a2, demoId, "كريم حسن", 4, "سكن مريح وهادئ ومناسب للمذاكرة.")
        seedReview(db, a3, demoId, "يوسف إبراهيم", 5, "أفضل سعر بالنسبة للمنطقة، والمرافق كاملة.")
        seedReview(db, a5, demoId, "عمر خالد", 5, "شقة حديثة جداً وقريبة من الكلية، تجربة ممتازة.")
        seedReview(db, a5, demoId, "مصطفى سعيد", 4, "جيدة جداً وإن كان الإنترنت أحياناً بطيئاً.")
        seedReview(db, a6, demoId, "إسلام نبيل", 3, "مقبولة بالنسبة للسعر، تحتاج بعض الصيانة.")
        if (a4 < 0) throw IllegalStateException("seed failed")
    }

    private fun seedApartment(
        db: SQLiteDatabase, owner: Long, title: String, uni: String, price: Int,
        available: Boolean, wifi: Boolean, ac: Boolean, washer: Boolean, beds: Int,
        desc: String, phone: String
    ): Long = insertApartment(
        db,
        Apartment(
            0, owner, title, uni, price, available, wifi, ac, washer, beds,
            desc, phone, emptyList(), 0f, 0
        )
    )

    private fun seedReview(db: SQLiteDatabase, aptId: Long, userId: Long, name: String, rating: Int, comment: String) {
        insertReview(db, aptId, userId, name, rating, comment)
    }

    // ----------------------------------------------------------------- users

    fun registerUser(fullName: String, username: String, password: String, phone: String, university: String): Long {
        val salt = Security.newSalt()
        val cv = ContentValues().apply {
            put("full_name", fullName)
            put("username", username.trim().lowercase())
            put("password_hash", Security.hash(password, salt))
            put("salt", salt)
            put("phone", phone)
            put("university", university)
        }
        return writableDatabase.insert("users", null, cv) // -1 عند تكرار اسم المستخدم
    }

    fun authenticate(username: String, password: String): User? {
        readableDatabase.rawQuery(
            "SELECT id, salt, password_hash FROM users WHERE username = ?",
            arrayOf(username.trim().lowercase())
        ).use { c ->
            if (!c.moveToFirst()) return null
            val ok = Security.hash(password, c.s("salt")) == c.s("password_hash")
            return if (ok) getUserById(c.l("id")) else null
        }
    }

    fun getUserById(id: Long): User? {
        if (id <= 0) return null
        readableDatabase.rawQuery(
            "SELECT id, full_name, username, phone, university, avatar_path FROM users WHERE id = ?",
            arrayOf(id.toString())
        ).use { c ->
            if (!c.moveToFirst()) return null
            return User(
                c.l("id"), c.s("full_name"), c.s("username"), c.s("phone"), c.s("university"),
                c.s("avatar_path").ifEmpty { null }
            )
        }
    }

    fun getAllUsernames(): List<String> {
        readableDatabase.rawQuery("SELECT username FROM users ORDER BY id", null).use { c ->
            val list = ArrayList<String>()
            while (c.moveToNext()) list += c.s("username")
            return list
        }
    }

    fun updateUser(id: Long, fullName: String, phone: String, university: String, newPassword: String?, avatarPath: String?) {
        val cv = ContentValues().apply {
            put("full_name", fullName)
            put("phone", phone)
            put("university", university)
            if (!newPassword.isNullOrEmpty()) {
                val salt = Security.newSalt()
                put("salt", salt)
                put("password_hash", Security.hash(newPassword, salt))
            }
            if (avatarPath != null) put("avatar_path", avatarPath)
        }
        writableDatabase.update("users", cv, "id = ?", arrayOf(id.toString()))
    }

    // ------------------------------------------------------------ apartments

    private fun insertApartment(db: SQLiteDatabase, a: Apartment): Long {
        val cv = ContentValues().apply {
            put("owner_id", a.ownerId)
            put("title", a.title)
            put("university", a.university)
            put("price", a.price)
            put("is_available", if (a.isAvailable) 1 else 0)
            put("has_wifi", if (a.hasWifi) 1 else 0)
            put("has_ac", if (a.hasAc) 1 else 0)
            put("has_washer", if (a.hasWasher) 1 else 0)
            put("beds", a.beds)
            put("description", a.description)
            put("landlord_phone", a.landlordPhone)
            put("image_paths", a.imagePaths.joinToString("|"))
            put("avg_rating", 0.0)
            put("created_at", System.currentTimeMillis())
        }
        return db.insert("apartments", null, cv)
    }

    fun addApartment(a: Apartment): Long = insertApartment(writableDatabase, a)

    private fun Cursor.toApartment() = Apartment(
        id = l("id"),
        ownerId = l("owner_id"),
        title = s("title"),
        university = s("university"),
        price = i("price"),
        isAvailable = i("is_available") == 1,
        hasWifi = i("has_wifi") == 1,
        hasAc = i("has_ac") == 1,
        hasWasher = i("has_washer") == 1,
        beds = i("beds"),
        description = s("description"),
        landlordPhone = s("landlord_phone"),
        imagePaths = s("image_paths").split("|").filter { it.isNotEmpty() },
        avgRating = f("avg_rating"),
        reviewCount = i("review_count"),
        isFavorite = i("fav") > 0
    )

    /** status: -1 الكل، 1 متاحة، 0 غير متاحة */
    fun getApartments(userId: Long, status: Int, university: String?): List<Apartment> {
        val where = ArrayList<String>()
        val args = arrayListOf(userId.toString())
        if (status >= 0) {
            where += "a.is_available = ?"
            args += status.toString()
        }
        if (!university.isNullOrEmpty()) {
            where += "a.university = ?"
            args += university
        }
        val sql = APT_SELECT +
            (if (where.isEmpty()) "" else " WHERE " + where.joinToString(" AND ")) +
            " ORDER BY a.id DESC"
        readableDatabase.rawQuery(sql, args.toTypedArray()).use { c ->
            val list = ArrayList<Apartment>()
            while (c.moveToNext()) list += c.toApartment()
            return list
        }
    }

    fun getFavorites(userId: Long): List<Apartment> {
        val sql = APT_SELECT +
            " WHERE a.id IN (SELECT apartment_id FROM favorites WHERE user_id = ?) ORDER BY a.id DESC"
        readableDatabase.rawQuery(sql, arrayOf(userId.toString(), userId.toString())).use { c ->
            val list = ArrayList<Apartment>()
            while (c.moveToNext()) list += c.toApartment()
            return list
        }
    }

    fun getApartment(id: Long, userId: Long): Apartment? {
        readableDatabase.rawQuery(
            "$APT_SELECT WHERE a.id = ?",
            arrayOf(userId.toString(), id.toString())
        ).use { c ->
            return if (c.moveToFirst()) c.toApartment() else null
        }
    }

    /** يعيد الحالة الجديدة: true = أصبحت مفضلة */
    fun toggleFavorite(userId: Long, apartmentId: Long): Boolean {
        val db = writableDatabase
        val args = arrayOf(userId.toString(), apartmentId.toString())
        val exists = db.rawQuery(
            "SELECT 1 FROM favorites WHERE user_id = ? AND apartment_id = ?", args
        ).use { it.moveToFirst() }
        return if (exists) {
            db.delete("favorites", "user_id = ? AND apartment_id = ?", args)
            false
        } else {
            db.insert("favorites", null, ContentValues().apply {
                put("user_id", userId)
                put("apartment_id", apartmentId)
            })
            true
        }
    }

    // --------------------------------------------------------------- reviews

    private fun insertReview(db: SQLiteDatabase, aptId: Long, userId: Long, name: String, rating: Int, comment: String): Long {
        val id = db.insert("reviews", null, ContentValues().apply {
            put("apartment_id", aptId)
            put("user_id", userId)
            put("user_name", name)
            put("rating", rating)
            put("comment", comment)
            put("created_at", System.currentTimeMillis())
        })
        db.execSQL(
            "UPDATE apartments SET avg_rating = " +
                "(SELECT IFNULL(AVG(rating), 0) FROM reviews WHERE apartment_id = ?) WHERE id = ?",
            arrayOf<Any>(aptId, aptId)
        )
        return id
    }

    fun addReview(apartmentId: Long, userId: Long, userName: String, rating: Int, comment: String): Long =
        insertReview(writableDatabase, apartmentId, userId, userName, rating, comment)

    fun getReviews(apartmentId: Long): List<Review> {
        readableDatabase.rawQuery(
            "SELECT * FROM reviews WHERE apartment_id = ? ORDER BY id DESC",
            arrayOf(apartmentId.toString())
        ).use { c ->
            val list = ArrayList<Review>()
            while (c.moveToNext()) {
                list += Review(
                    c.l("id"), c.l("apartment_id"), c.l("user_id"), c.s("user_name"),
                    c.i("rating"), c.s("comment"), c.l("created_at")
                )
            }
            return list
        }
    }
}
