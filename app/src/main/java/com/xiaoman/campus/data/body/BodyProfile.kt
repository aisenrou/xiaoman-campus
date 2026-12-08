package com.xiaoman.campus.data.body

import com.xiaoman.campus.data.AppSettings
import kotlin.math.roundToInt

data class BodyProfile(
    val heightCm: Double = 0.0,
    val weightKg: Double = 0.0,
    val age: Int = 0,
    val gender: String = "male",
    val activityLevel: String = "moderate"
) {
    val hasBody: Boolean get() = heightCm >= 100 && weightKg >= 25
    val bmi: Double
        get() = if (heightCm <= 0) 0.0 else weightKg / ((heightCm / 100.0) * (heightCm / 100.0))

    fun bmiLabel(): String = when {
        bmi <= 0 -> "—"
        bmi < 18.5 -> "偏轻"
        bmi < 24 -> "正常"
        bmi < 28 -> "偏重"
        else -> "肥胖"
    }
}

data class BodyTargets(
    val kcal: Double = 2000.0,
    val protein: Double = 60.0,
    val carbs: Double = 250.0,
    val fat: Double = 65.0,
    val bmr: Double = 0.0,
    val tdee: Double = 0.0,
    val bmi: Double = 0.0,
    val hasProfile: Boolean = false
)

data class MicroTargets(
    val calcium: Double = 800.0,
    val iron: Double = 12.0,
    val zinc: Double = 12.5,
    val vc: Double = 100.0,
    val va: Double = 800.0,
    val vb1: Double = 1.4,
    val vb2: Double = 1.4,
    val potassium: Double = 2000.0
)

object BodyCalculator {
    fun profile(s: AppSettings): BodyProfile = BodyProfile(
        heightCm = s.heightCm,
        weightKg = s.weightKg,
        age = s.age,
        gender = s.gender,
        activityLevel = s.activityLevel
    )

    fun targets(s: AppSettings): BodyTargets = targets(profile(s), s.calorieTarget)

    fun microTargets(s: AppSettings): MicroTargets {
        val female = s.gender == "female"
        val older = s.age >= 50
        return MicroTargets(
            calcium = if (older) 1200.0 else 1000.0,
            iron = if (female) 18.0 else 12.0,
            zinc = if (female) 7.5 else 12.5,
            vc = 100.0,
            va = if (female) 700.0 else 800.0,
            vb1 = if (female) 1.2 else 1.4,
            vb2 = if (female) 1.2 else 1.4,
            potassium = 2000.0
        )
    }

    fun targets(profile: BodyProfile, fallbackKcal: Double = 2000.0): BodyTargets {
        if (!profile.hasBody) {
            return BodyTargets(
                kcal = fallbackKcal.coerceAtLeast(1000.0),
                hasProfile = false,
                bmi = profile.bmi
            )
        }
        val age = profile.age.takeIf { it in 10..100 } ?: 20
        val base = 10 * profile.weightKg + 6.25 * profile.heightCm - 5 * age +
            if (profile.gender == "female") -161 else 5
        val factor = when (profile.activityLevel) {
            "low" -> 1.2
            "high" -> 1.6
            else -> 1.4
        }
        val tdee = base * factor
        val kcal = tdee.coerceIn(1200.0, 4200.0)
        val protein = (profile.weightKg * 1.6).coerceIn(45.0, 180.0)
        val fat = (kcal * 0.25 / 9.0).coerceAtLeast(30.0)
        val carbs = ((kcal - protein * 4 - fat * 9) / 4.0).coerceAtLeast(80.0)
        return BodyTargets(
            kcal = kcal.roundToInt().toDouble(),
            protein = protein,
            carbs = carbs,
            fat = fat,
            bmr = base.roundToInt().toDouble(),
            tdee = tdee.roundToInt().toDouble(),
            bmi = profile.bmi,
            hasProfile = true
        )
    }
}
