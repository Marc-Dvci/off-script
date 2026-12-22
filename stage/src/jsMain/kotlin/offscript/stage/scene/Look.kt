package offscript.stage.scene

import offscript.stage.gl.Shape
import offscript.stage.gl.Vec3

/** A lamp in the roof: where it points, how wide, and how strong. */
class Beam(var aim: Vec3 = Vec3.ZERO, var spread: Double = .055, var power: Double = 0.0)

/** The parts of the costume that move by themselves. */
class Costume(val coat: Shape, val mane: Shape)

/** The performer at one instant, kept so that it can be drawn again somewhere else. */
class Snapshot(var bones: FloatArray, val costume: Costume, var x: Double)

/** A pale copy of the performer. */
class Ghost(
    val body: Snapshot,
    val x: Double,
    val z: Double = 0.0,
    val y: Double = 0.0,
    val tint: Vec3 = Vec3(1.0, .93, .82),
    var power: Double = 1.0,
    var gone: Double = 0.0,
    /** Hides what is behind it. The faint traces of a leap do not. */
    val solid: Boolean = true,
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

    /** How brightly the leaps of act one light the performer during the interval. */
    var aura = 0.0

    /** The light from the wings that comes up for the bow, when the performer turns round to the player. */
    var front = 0.0

    /** How much of the follow spot the haze throws back. Less of it leaves the performer clear. */
    var veil = 1.0
    var dancer = true
    val ghosts = mutableListOf<Ghost>()

    /** The feet on the floor, and the dust of the last landing: where, how long ago, how hard. */
    var feet = listOf(Vec3.ZERO, Vec3.ZERO)
    var puffX = 0.0
    var puffAge = 9.0
    var puffPower = 0.0
    val strikes = mutableListOf<Strike>()

    var words = 0.0
    var wordReach = .55
    var wordTint = Vec3(1.0, .93, .82)
    var flash = 0.0
    var exposure = 1.0
    var wind = 0.0
}
