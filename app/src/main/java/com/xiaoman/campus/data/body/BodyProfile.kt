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

object BodyCalculator {
    fun profile(s: AppSettings): BodyProfile = BodyProfile(
        heightCm = s.heightCm,
        weightKg = s.weightKg,
        age = s.age,
        gender = s.gender,
        activityLevel = s.activityLevel
    )

    fun targets(s: AppSettings): BodyTargets = targets(profile(s), s.calorieTarget)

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
