package ly.mahd.app.data

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper

/**
 * The app's local database, using Android's built-in SQLite directly (no extra library).
 *
 * Dates are stored as ISO text ("2026-10-02"), which sorts correctly and is easy to read in backups.
 * When the schema changes, bump [VERSION] and add a step to [onUpgrade] — never delete user data.
 */
class MahdDatabase(context: Context) : SQLiteOpenHelper(context, NAME, null, VERSION) {

    override fun onConfigure(db: SQLiteDatabase) {
        db.setForeignKeyConstraintsEnabled(true)
    }

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE profiles (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                kind TEXT NOT NULL,
                name TEXT NOT NULL,
                sex TEXT,
                birth_date TEXT,
                due_date TEXT,
                weeks_at_birth INTEGER,
                birth_type TEXT
            )
            """.trimIndent()
        )
        db.execSQL(
            """
            CREATE TABLE growth (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                profile_id INTEGER NOT NULL REFERENCES profiles(id) ON DELETE CASCADE,
                date TEXT NOT NULL,
                weight_kg REAL,
                length_cm REAL,
                head_cm REAL
            )
            """.trimIndent()
        )
        db.execSQL("CREATE INDEX growth_profile ON growth(profile_id, date)")
        db.execSQL(
            """
            CREATE TABLE vaccine_doses (
                profile_id INTEGER NOT NULL REFERENCES profiles(id) ON DELETE CASCADE,
                dose_id TEXT NOT NULL,
                given_date TEXT NOT NULL,
                PRIMARY KEY (profile_id, dose_id)
            )
            """.trimIndent()
        )
        db.execSQL(
            """
            CREATE TABLE milestone_answers (
                profile_id INTEGER NOT NULL REFERENCES profiles(id) ON DELETE CASCADE,
                item_id TEXT NOT NULL,
                answer INTEGER NOT NULL,
                PRIMARY KEY (profile_id, item_id)
            )
            """.trimIndent()
        )
        createVaccineSkips(db)
        createPhotos(db)
        createExerciseLog(db)
        createQuestions(db)
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        // Future migrations go here, e.g.:
        // if (oldVersion < 5) db.execSQL("ALTER TABLE profiles ADD COLUMN note TEXT")
        if (oldVersion < 2) createVaccineSkips(db)
        if (oldVersion < 3) createPhotos(db)
        if (oldVersion < 4) db.execSQL("ALTER TABLE profiles ADD COLUMN birth_type TEXT") // natural / caesarean
        if (oldVersion < 5) createExerciseLog(db)
        if (oldVersion < 6) createQuestions(db)
    }

    /** The questions for the doctor, and the day of the next visit (one for each profile). */
    private fun createQuestions(db: SQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS questions (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                profile_id INTEGER NOT NULL REFERENCES profiles(id) ON DELETE CASCADE,
                text TEXT NOT NULL,
                answered INTEGER NOT NULL DEFAULT 0
            )
            """.trimIndent()
        )
        db.execSQL("CREATE INDEX IF NOT EXISTS questions_profile ON questions(profile_id)")
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS visits (
                profile_id INTEGER PRIMARY KEY REFERENCES profiles(id) ON DELETE CASCADE,
                date TEXT NOT NULL
            )
            """.trimIndent()
        )
    }

    /** The daily exercise program: which exercise was done on which day (one row per tick). */
    private fun createExerciseLog(db: SQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS exercise_log (
                profile_id INTEGER NOT NULL REFERENCES profiles(id) ON DELETE CASCADE,
                date TEXT NOT NULL,
                exercise_id TEXT NOT NULL,
                PRIMARY KEY (profile_id, date, exercise_id)
            )
            """.trimIndent()
        )
    }

    /** The children's photos; the pictures themselves are files (see PhotoStore), this table says whose and when. */
    private fun createPhotos(db: SQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS photos (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                profile_id INTEGER NOT NULL REFERENCES profiles(id) ON DELETE CASCADE,
                date TEXT NOT NULL,
                file TEXT NOT NULL
            )
            """.trimIndent()
        )
        db.execSQL("CREATE INDEX IF NOT EXISTS photos_profile ON photos(profile_id, date)")
    }

    /** Doses the mother marked "not applicable / skipped" (so they stop counting as late). */
    private fun createVaccineSkips(db: SQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS vaccine_skips (
                profile_id INTEGER NOT NULL REFERENCES profiles(id) ON DELETE CASCADE,
                dose_id TEXT NOT NULL,
                PRIMARY KEY (profile_id, dose_id)
            )
            """.trimIndent()
        )
    }

    companion object {
        const val NAME = "mahd.db"
        const val VERSION = 6
    }
}
