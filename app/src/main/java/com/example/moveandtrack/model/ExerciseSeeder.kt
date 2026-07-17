package com.example.moveandtrack.model

import android.content.Context
import com.google.firebase.firestore.FirebaseFirestore

/**
 * One-time seeder that populates the global `exercises` Firestore collection.
 * Uses SharedPreferences so it only runs once per device installation.
 */
object ExerciseSeeder {

    private const val PREF_FILE = "moveandtrack_prefs"
    private const val KEY_SEEDED = "exercises_seeded_v2"

    private val exercises = listOf(
        // ── CARDIO ──────────────────────────────────────────────────────────
        // distance_time (km + min): names containing run/jog/cycl/bike/swim/walk/row/hike/ski/skat/elliptical/treadmill/stair
        // reps_time (reps + min): everything else in cardio
        Exercise("Running (Treadmill)",      "cardio"),   // distance_time
        Exercise("Running (Outdoor)",        "cardio"),   // distance_time
        Exercise("Stationary Bike",          "cardio"),   // distance_time
        Exercise("Cycling (Outdoor)",        "cardio"),   // distance_time
        Exercise("Jump Rope",                "cardio"),   // reps_time
        Exercise("Rowing Machine",           "cardio"),   // distance_time
        Exercise("Elliptical Trainer",       "cardio"),   // distance_time
        Exercise("Stair Climber",            "cardio"),   // distance_time
        Exercise("Swimming",                 "cardio"),   // distance_time
        Exercise("Walking",                  "cardio"),   // distance_time
        Exercise("Hiking",                   "cardio"),   // distance_time
        Exercise("Ski Erg",                  "cardio"),   // distance_time
        Exercise("Assault Bike",             "cardio"),   // distance_time
        Exercise("Burpees",                  "cardio"),   // reps_time
        Exercise("Box Jumps",                "cardio"),   // reps_time
        Exercise("Mountain Climbers",        "cardio"),   // reps_time
        Exercise("High Knees",               "cardio"),   // reps_time
        Exercise("Sprint Intervals",         "cardio"),   // distance_time
        Exercise("Jump Squats",              "cardio"),   // reps_time
        Exercise("Jumping Jacks",            "cardio"),   // reps_time

        // ── ARMS ─────────────────────────────────────────────────────────────
        // All: weight + reps
        Exercise("Bicep Curl",               "arms"),
        Exercise("Barbell Bicep Curl",       "arms"),
        Exercise("Dumbbell Bicep Curl",      "arms"),
        Exercise("EZ-Bar Curl",              "arms"),
        Exercise("Hammer Curl",              "arms"),
        Exercise("Preacher Curl",            "arms"),
        Exercise("Concentration Curl",       "arms"),
        Exercise("Spider Curl",              "arms"),
        Exercise("Incline Dumbbell Curl",    "arms"),
        Exercise("Zottman Curl",             "arms"),
        Exercise("Reverse Curl",             "arms"),
        Exercise("Wrist Curl",               "arms"),
        Exercise("Cable Bicep Curl",         "arms"),
        Exercise("Cable Hammer Curl",        "arms"),
        Exercise("Tricep Dip",               "arms"),
        Exercise("Cable Tricep Pushdown",    "arms"),
        Exercise("Rope Tricep Pushdown",     "arms"),
        Exercise("Skull Crusher",            "arms"),
        Exercise("Overhead Tricep Extension","arms"),
        Exercise("Tricep Kickback",          "arms"),
        Exercise("Close-Grip Bench Press",   "arms"),
        Exercise("Diamond Push-Up",          "arms"),

        // ── CORE ─────────────────────────────────────────────────────────────
        // Bodyweight holds use weight(opt.) + reps; enter hold duration as reps (seconds)
        Exercise("Plank",                    "core"),
        Exercise("Side Plank",               "core"),
        Exercise("Copenhagen Plank",         "core"),
        Exercise("Crunch",                   "core"),
        Exercise("Bicycle Crunch",           "core"),
        Exercise("Reverse Crunch",           "core"),
        Exercise("Leg Raise",                "core"),
        Exercise("Flutter Kicks",            "core"),
        Exercise("Russian Twist",            "core"),
        Exercise("Dead Bug",                 "core"),
        Exercise("Ab Wheel Rollout",         "core"),
        Exercise("Hollow Body Hold",         "core"),
        Exercise("Cable Crunch",             "core"),
        Exercise("Pallof Press",             "core"),
        Exercise("V-Up",                     "core"),
        Exercise("Dragon Flag",              "core"),
        Exercise("L-Sit",                    "core"),
        Exercise("Toes to Bar",              "core"),
        Exercise("Hanging Knee Raise",       "core"),
        Exercise("GHD Sit-Up",              "core"),

        // ── BACK ─────────────────────────────────────────────────────────────
        // All: weight + reps
        Exercise("Pull-Up",                  "back"),
        Exercise("Chin-Up",                  "back"),
        Exercise("Barbell Deadlift",         "back"),
        Exercise("Deficit Deadlift",         "back"),
        Exercise("Bent-Over Barbell Row",    "back"),
        Exercise("Pendlay Row",              "back"),
        Exercise("Meadows Row",              "back"),
        Exercise("Seal Row",                 "back"),
        Exercise("Seated Cable Row",         "back"),
        Exercise("Lat Pulldown",             "back"),
        Exercise("T-Bar Row",                "back"),
        Exercise("Single-Arm Dumbbell Row",  "back"),
        Exercise("Inverted Row",             "back"),
        Exercise("Face Pull",                "back"),
        Exercise("Cable Pullover",           "back"),
        Exercise("Straight-Arm Pulldown",    "back"),
        Exercise("Good Morning",             "back"),
        Exercise("Hyperextension",           "back"),
        Exercise("Superman",                 "back"),
        Exercise("Rack Pull",                "back"),

        // ── CHEST ────────────────────────────────────────────────────────────
        // Push-up variants: weight shows as "kg (opt.)" via isBodyweightExercise
        Exercise("Barbell Bench Press",      "chest"),
        Exercise("Incline Barbell Bench Press","chest"),
        Exercise("Decline Barbell Bench Press","chest"),
        Exercise("Smith Machine Bench Press","chest"),
        Exercise("Dumbbell Bench Press",     "chest"),
        Exercise("Incline Dumbbell Press",   "chest"),
        Exercise("Floor Press",              "chest"),
        Exercise("Dumbbell Fly",             "chest"),
        Exercise("Cable Crossover",          "chest"),
        Exercise("Cable Chest Press",        "chest"),
        Exercise("Push-Up",                  "chest"),
        Exercise("Wide Push-Up",             "chest"),
        Exercise("Decline Push-Up",          "chest"),
        Exercise("Incline Push-Up",          "chest"),
        Exercise("Russian Push-Up",          "chest"),
        Exercise("Chest Dip",                "chest"),
        Exercise("Pec Deck Machine",         "chest"),
        Exercise("Svend Press",              "chest"),
        Exercise("Landmine Press",           "chest"),

        // ── LEGS ─────────────────────────────────────────────────────────────
        // All: weight + reps
        Exercise("Barbell Back Squat",       "legs"),
        Exercise("Front Squat",              "legs"),
        Exercise("Box Squat",                "legs"),
        Exercise("Goblet Squat",             "legs"),
        Exercise("Overhead Squat",           "legs"),
        Exercise("Leg Press",                "legs"),
        Exercise("Single-Leg Press",         "legs"),
        Exercise("Romanian Deadlift",        "legs"),
        Exercise("Sumo Deadlift",            "legs"),
        Exercise("Trap Bar Deadlift",        "legs"),
        Exercise("Leg Curl (Machine)",       "legs"),
        Exercise("Nordic Curl",              "legs"),
        Exercise("Leg Extension (Machine)",  "legs"),
        Exercise("Lunge",                    "legs"),
        Exercise("Bulgarian Split Squat",    "legs"),
        Exercise("Sissy Squat",              "legs"),
        Exercise("Pistol Squat",             "legs"),
        Exercise("Hack Squat",               "legs"),
        Exercise("Standing Calf Raise",      "legs"),
        Exercise("Seated Calf Raise",        "legs"),
        Exercise("Step-Up",                  "legs"),

        // ── SHOULDERS ────────────────────────────────────────────────────────
        // All: weight + reps
        Exercise("Barbell Overhead Press",   "shoulders"),
        Exercise("Dumbbell Shoulder Press",  "shoulders"),
        Exercise("Arnold Press",             "shoulders"),
        Exercise("Push Press",               "shoulders"),
        Exercise("Bradford Press",           "shoulders"),
        Exercise("Lateral Raise",            "shoulders"),
        Exercise("Front Raise",              "shoulders"),
        Exercise("Plate Front Raise",        "shoulders"),
        Exercise("Rear Delt Fly",            "shoulders"),
        Exercise("Bent-Over Lateral Raise",  "shoulders"),
        Exercise("Upright Row",              "shoulders"),
        Exercise("Cable Lateral Raise",      "shoulders"),
        Exercise("Machine Shoulder Press",   "shoulders"),
        Exercise("Machine Rear Delt Fly",    "shoulders"),
        Exercise("Dumbbell Cuban Press",     "shoulders"),
        Exercise("Shrug",                    "shoulders"),

        // ── GLUTES ───────────────────────────────────────────────────────────
        // All: weight + reps
        Exercise("Barbell Hip Thrust",       "glutes"),
        Exercise("Hip Thrust (Machine)",     "glutes"),
        Exercise("Glute Bridge",             "glutes"),
        Exercise("Single-Leg Hip Thrust",    "glutes"),
        Exercise("Frog Pump",                "glutes"),
        Exercise("Cable Kickback",           "glutes"),
        Exercise("Donkey Kick",              "glutes"),
        Exercise("Fire Hydrant",             "glutes"),
        Exercise("Banded Clamshell",         "glutes"),
        Exercise("Lateral Band Walk",        "glutes"),
        Exercise("Sumo Squat",               "glutes"),
        Exercise("Reverse Lunge",            "glutes"),
        Exercise("Curtsy Lunge",             "glutes"),
        Exercise("Hip Abduction Machine",    "glutes"),

        // ── FULL BODY ─────────────────────────────────────────────────────────
        // All: weight + reps
        Exercise("Kettlebell Swing",         "full_body"),
        Exercise("Clean and Press",          "full_body"),
        Exercise("Hang Clean",               "full_body"),
        Exercise("Thruster",                 "full_body"),
        Exercise("Push Jerk",                "full_body"),
        Exercise("Turkish Get-Up",           "full_body"),
        Exercise("Power Clean",              "full_body"),
        Exercise("Barbell Snatch",           "full_body"),
        Exercise("Dumbbell Snatch",          "full_body"),
        Exercise("Farmer's Walk",            "full_body"),
        Exercise("Battle Ropes",             "full_body"),
        Exercise("Sled Push",                "full_body"),
        Exercise("Rope Climb",               "full_body"),
        Exercise("Bear Crawl",               "full_body"),
        Exercise("Man Maker",                "full_body"),
        Exercise("Devil's Press",            "full_body")
    )

    fun seedIfNeeded(context: Context) {
        val prefs = context.getSharedPreferences(PREF_FILE, Context.MODE_PRIVATE)
        if (prefs.getBoolean(KEY_SEEDED, false)) return

        val db = FirebaseFirestore.getInstance()
        val col = db.collection("exercises")

        // Use batched writes (max 500 per batch). Document ID is derived from the name
        // so re-seeding overwrites existing docs rather than creating duplicates.
        val batch = db.batch()
        exercises.forEach { exercise ->
            val docId = exercise.name.lowercase().replace(Regex("[^a-z0-9]+"), "_").trim('_')
            val doc = col.document(docId)
            batch.set(doc, mapOf(
                "name"     to exercise.name,
                "category" to exercise.category
            ))
        }

        batch.commit().addOnSuccessListener {
            prefs.edit().putBoolean(KEY_SEEDED, true).apply()
        }
    }
}
