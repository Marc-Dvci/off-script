package offscript.stage.scene

import offscript.stage.gl.Shape
import offscript.stage.gl.Vec3

/** A lamp in the roof: where it points, how wide, and how strong. */
class Beam(var aim: Vec3 = Vec3.ZERO, var spread: Double = .055, var power: Double = 0.0)

/** The performer at one instant, kept so that it can be drawn again somewhere else. */
class Snapshot(val bones: FloatArray, val coat: Shape, val x: Double)

/** A pale copy of the performer. */
class Ghost(
    val body: Snapshot,
    val x: Double,
    val z: Double = 0.0,
    val tint: Vec3 = Vec3(1.0, .93, .82),
    var power: Double = 1.0,
    var gone: Double = 0.0,
)

/** A red pencil stroke on a ghost. */
class Strike(val shape: Shape, var drawn: Double = 0.0, var fade: Double = 1.0)

/** Everything the renderer needs to know for one picture. The director fills it in; the renderer only reads it. */
class Look {
    var eye = Vec3(0.0, 1.35, 6.2)
    var target = Vec3(0.0, 2.0, 0.0)
    var lens = 40.0
    var roll = 0.0

    var spotAim = Vec3(0.0, .95, 0.0)
    var spotPower = 0.0
    var spotSpread = .0285
    val beams = List(Arena.LAMPS.size) { Beam() }
    var cool = 1.0
    val tape = doubleArrayOf(.1, .1, .1)
    var ringX = 0.0
    var ringRadius = 1.0
    var ringPower = 0.0

    /** How wild the crowd is, and the share of phones that are lit. */
    var cheer = 0.0
    var phones = 0.0
    var ribbon = 1.0
    var dancer = true
    val ghosts = mutableListOf<Ghost>()
    val strikes = mutableListOf<Strike>()

    var words = 0.0
    var wordReach = .55
    var wordTint = Vec3(1.0, .93, .82)
    var flash = 0.0
    var exposure = 1.0
    var wind = 0.0
}
