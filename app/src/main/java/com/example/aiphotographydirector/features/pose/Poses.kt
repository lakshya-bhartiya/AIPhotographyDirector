package com.example.aiphotographydirector.features.pose


import androidx.compose.ui.geometry.Offset
import com.google.mlkit.vision.pose.PoseLandmark
import kotlin.math.abs
import kotlin.math.atan2

/** One side of the upper body. */
class Arm(val shoulder: Offset, val elbow: Offset, val wrist: Offset, val hip: Offset) {
    val elbowAngle = run {
        val a = Math.toDegrees(atan2(shoulder.y - elbow.y, shoulder.x - elbow.x).toDouble())
        val b = Math.toDegrees(atan2(wrist.y - elbow.y, wrist.x - elbow.x).toDouble())
        val d = abs(a - b)
        if (d > 180) 360 - d else d
    }
    val straight = elbowAngle > 145
    // Distances are compared with torso length, so they work near or far.
    val onHip = (wrist - hip).getDistance() < (shoulder - hip).getDistance() * 0.4f && elbowAngle < 145
    // Screen y grows downwards.
    val raised = wrist.y < shoulder.y
}

class Check(val tip: String, val passed: (Arm, Arm) -> Boolean)

class TargetPose(val name: String, val hint: String, val checks: List<Check>)

private val level = Check("Level your shoulders") { l, r ->
    abs(l.shoulder.y - r.shoulder.y) < abs(l.shoulder.x - r.shoulder.x) * 0.14f
}

val targetPoses = listOf(
    TargetPose("Relaxed", "Stand tall with arms by your sides", listOf(
        level,
        Check("Let both arms hang straight") { l, r -> l.straight && r.straight },
        Check("Lower your hands") { l, r -> l.wrist.y > l.elbow.y && r.wrist.y > r.elbow.y }
    )),
    TargetPose("Hand on hip", "One hand on your hip, other arm relaxed", listOf(
        Check("Place one hand on your hip") { l, r -> l.onHip || r.onHip },
        Check("Keep the other arm straight") { l, r -> l.straight || r.straight }
    )),
    TargetPose("Arms crossed", "Fold your arms across your chest", listOf(
        level,
        Check("Bend both elbows more") { l, r -> l.elbowAngle < 110 && r.elbowAngle < 110 },
        Check("Bring each hand towards the opposite elbow") { l, r ->
            val reach = abs(l.shoulder.x - r.shoulder.x) * 0.6f
            (l.wrist - r.elbow).getDistance() < reach && (r.wrist - l.elbow).getDistance() < reach
        }
    )),
    TargetPose("Celebrate", "Raise both hands above your shoulders", listOf(
        Check("Raise both hands higher") { l, r -> l.raised && r.raised },
        level
    )),
    TargetPose("Both hands on hips", "Hands on hips, elbows out", listOf(
        level,
        Check("Place both hands on your hips") { l, r -> l.onHip && r.onHip }
    )),
    TargetPose("Wave", "Raise one hand, relax the other arm", listOf(
        Check("Raise one hand above your shoulder") { l, r -> l.raised != r.raised },
        Check("Keep the other arm straight") { l, r -> l.straight || r.straight }
    ))
)

val leftArmPoints = listOf(PoseLandmark.LEFT_SHOULDER, PoseLandmark.LEFT_ELBOW, PoseLandmark.LEFT_WRIST, PoseLandmark.LEFT_HIP)
val rightArmPoints = listOf(PoseLandmark.RIGHT_SHOULDER, PoseLandmark.RIGHT_ELBOW, PoseLandmark.RIGHT_WRIST, PoseLandmark.RIGHT_HIP)
