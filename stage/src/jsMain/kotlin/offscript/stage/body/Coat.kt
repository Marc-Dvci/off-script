package offscript.stage.body

import offscript.stage.gl.Frame
import offscript.stage.gl.Vec3
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * The tails of the coat: two panels of cloth, pinned at the waist and open at the front and at the back.
 *
 * Each point keeps its speed from step to step and is pulled back to its distance from its neighbours, so the coat
 * lags behind a leap, opens in a turn and settles afterwards.
 */
class Coat {
    private val count = PANELS * COLUMNS * ROWS
    private val now = DoubleArray(count * 3)
    private val last = DoubleArray(count * 3)
    private val rest = Array(count) { hanging(it / (COLUMNS * ROWS), it % COLUMNS, (it / COLUMNS) % ROWS) }

    /** The threads between points, as plain numbers: this runs thousands of times for every picture. */
    private val from: IntArray
    private val to: IntArray
    private val long: DoubleArray
    private val pullFrom: DoubleArray
    private val pullTo: DoubleArray

    /** The points that are not sewn to the waist. */
    private val free = (0 until count).filter { (it / COLUMNS) % ROWS >= PINNED }.toIntArray()
    private var settled = false
    private var lastStep = STEP

    /** Which way each point faces, for the air it pushes against. */
    private val facing = DoubleArray(count * 3)

    /** The cloth is drawn twice as fine as it is worked out, on a smooth curve through the points. */
    private val fine = DoubleArray(PANELS * FINE_ROWS * FINE_COLUMNS * 3)

    private val side = DoubleArray(3)

    /** Position and normal of every point, for the graphics card. */
    val vertices = FloatArray(PANELS * FINE_ROWS * FINE_COLUMNS * STRIDE)
    val indices: IntArray = triangles()

    private class Link(val a: Int, val b: Int, val length: Double, val give: Double) {
        val pinned = (a / COLUMNS) % ROWS < PINNED
    }

    init {
        val links = mutableListOf<Link>()
        for (panel in 0 until PANELS) {
            for (row in 0 until ROWS) {
                for (column in 0 until COLUMNS) {
                    for ((down, across, give) in WEAVE) link(panel, row, column, down, across, give)?.let { links += it }
                }
            }
        }
        from = IntArray(links.size) { links[it].a * 3 }
        to = IntArray(links.size) { links[it].b * 3 }
        long = DoubleArray(links.size) { links[it].length }
        // A pinned point does not give way, so its neighbour does all of it.
        pullFrom = DoubleArray(links.size) { if (links[it].pinned) 0.0 else links[it].give * .5 }
        pullTo = DoubleArray(links.size) { links[it].give * if (links[it].pinned) 1.0 else .5 }
    }

    private fun id(panel: Int, row: Int, column: Int) = (panel * ROWS + row) * COLUMNS + column

    private fun link(panel: Int, row: Int, column: Int, down: Int, across: Int, give: Double): Link? {
        val r = row + down
        val c = column + across
        if (r >= ROWS || c !in 0 until COLUMNS || r < PINNED) return null
        val a = id(panel, row, column)
        val b = id(panel, r, c)
        return Link(a, b, (rest[a] - rest[b]).length, give)
    }

    /** Where a point hangs, from the pelvis, when nothing moves. */
    private fun hanging(panel: Int, column: Int, row: Int): Vec3 {
        val side = if (panel == 0) -1.0 else 1.0
        val down = row / (ROWS - 1.0)
        val across = column / (COLUMNS - 1.0)
        // Cut away towards the front, like a tailcoat, and further back the lower it hangs, so the legs stay free.
        val angle = side * (VENT + (WRAP - .46 * minOf(1.0, down * 1.5) - VENT) * across)
        val long = LENGTH * (1 - .42 * across * across)
        val flare = .86 + .26 * sin(PI * minOf(1.0, down * 4.2) * .5) + .55 * down + .16 * down * sin(across * PI * 4)
        return Vec3(sin(angle) * .150 * flare, .092 - long * down, .004 + cos(angle) * .112 * flare)
    }

    /** Puts the cloth back to hanging straight, for a new player. */
    fun reset() {
        settled = false
    }

    /** Moves the cloth on. A step that nobody sees needs no surface to draw. */
    fun step(joints: Joints, seconds: Double, seen: Boolean = true) {
        // Two pictures at almost the same moment: nothing has had time to move.
        if (settled && seconds < SHORTEST) return
        val pelvis = joints.frames[Bone.PELVIS.ordinal]
        if (!settled) {
            for (i in 0 until count) store(now, i, pelvis.point(rest[i])).also { store(last, i, load(now, i)) }
            settled = true
        }
        face()
        val steps = (seconds / STEP).toInt().coerceIn(1, 12)
        val dt = seconds / steps
        repeat(steps) { move(joints, pelvis, dt) }
        // Should the sums ever run away, the coat hangs straight again. A booth runs all day.
        if (!sane()) {
            settled = false
            return step(joints, 0.0)
        }
        if (seen) shade()
    }

    /** Also false for a value that is not a number. */
    private fun sane(): Boolean {
        for (value in now) if (!(abs(value) <= FARTHEST)) return false
        return true
    }

    private fun move(joints: Joints, pelvis: Frame, dt: Double) {
        // The speed is kept as a distance per step, so a longer or shorter step carries more or less of it.
        val keep = (1 - DRAG * dt) * (dt / lastStep).coerceIn(.5, 2.0)
        lastStep = dt
        val pull = STIFF * dt * dt
        for (i in 0 until count) {
            val o = i * 3
            val home = rest[i]
            val hx = pelvis.origin.x + pelvis.right.x * home.x + pelvis.up.x * home.y + pelvis.back.x * home.z
            val hy = pelvis.origin.y + pelvis.right.y * home.x + pelvis.up.y * home.y + pelvis.back.y * home.z
            val hz = pelvis.origin.z + pelvis.right.z * home.x + pelvis.up.z * home.y + pelvis.back.z * home.z
            if ((i / COLUMNS) % ROWS < PINNED) {
                last[o] = now[o]
                last[o + 1] = now[o + 1]
                last[o + 2] = now[o + 2]
                now[o] = hx
                now[o + 1] = hy
                now[o + 2] = hz
                continue
            }
            val x = now[o]
            val y = now[o + 1]
            val z = now[o + 2]
            var vx = (x - last[o]) * keep
            var vy = (y - last[o + 1]) * keep
            var vz = (z - last[o + 2]) * keep
            // Cloth that moves flat against the air is slowed; cloth that slices through it is not. This makes it billow.
            val against = (vx * facing[o] + vy * facing[o + 1] + vz * facing[o + 2]) * AIR * dt
            vx -= facing[o] * against
            vy -= facing[o + 1] * against
            vz -= facing[o + 2] * against
            now[o] = x + vx + (hx - x) * pull
            now[o + 1] = y + vy + (hy - y) * pull - GRAVITY * dt * dt
            now[o + 2] = z + vz + (hz - z) * pull
            last[o] = x
            last[o + 1] = y
            last[o + 2] = z
        }
        repeat(PASSES) { hold() }
        for (bone in LEGS) {
            val thigh = bone == Bone.THIGH_L || bone == Bone.THIGH_R
            outside(joints.frames[bone.ordinal], if (thigh) Build.THIGH else Build.SHIN, if (thigh) .097 else .066, pelvis)
        }
        outsideHips(pelvis)
    }

    /** Pulls every two neighbours back to the length of the thread between them. */
    private fun hold() {
        val now = now
        for (i in from.indices) {
            val a = from[i]
            val b = to[i]
            val dx = now[b] - now[a]
            val dy = now[b + 1] - now[a + 1]
            val dz = now[b + 2] - now[a + 2]
            val length = sqrt(dx * dx + dy * dy + dz * dz)
            if (length < 1e-9) continue
            val stretch = (length - long[i]) / length
            val mine = stretch * pullFrom[i]
            val yours = stretch * pullTo[i]
            now[a] += dx * mine
            now[a + 1] += dy * mine
            now[a + 2] += dz * mine
            now[b] -= dx * yours
            now[b + 1] -= dy * yours
            now[b + 2] -= dz * yours
        }
    }

    /** Pushes the cloth out of a leg, and keeps the back of the coat from slipping between the legs. */
    private fun outside(bone: Frame, length: Double, radius: Double, pelvis: Frame) {
        val now = now
        val (bx, by, bz) = pelvis.back
        val (rx, ry, rz) = pelvis.right
        val (ax, ay, az) = bone.origin
        val (ux, uy, uz) = bone.up
        val square = radius * radius
        for (i in free) {
            val o = i * 3
            val x = now[o] - ax
            val y = now[o + 1] - ay
            val z = now[o + 2] - az
            val along = minOf(length, maxOf(-.05, x * ux + y * uy + z * uz))
            val gx = x - ux * along
            val gy = y - uy * along
            val gz = z - uz * along
            val far = gx * gx + gy * gy + gz * gz
            if (far >= square * 2.6) continue
            val behind = gx * bx + gy * by + gz * bz
            if (behind < radius * .4) {
                // Cloth that a fast turn has swept in front of a leg slides off it to the outside.
                val aside = if (behind > 0) {
                    0.0
                } else if (i < COLUMNS * ROWS) {
                    -SLIDE
                } else {
                    SLIDE
                }
                now[o] += bx * NUDGE + rx * aside
                now[o + 1] += by * NUDGE + ry * aside
                now[o + 2] += bz * NUDGE + rz * aside
            }
            if (far >= square) continue
            val push = radius / sqrt(maxOf(far, 1e-10)) - 1
            now[o] += gx * push
            now[o + 1] += gy * push
            now[o + 2] += gz * push
        }
    }

    /** Pushes the cloth out of the hips, and keeps it above the floor. */
    private fun outsideHips(pelvis: Frame) {
        for (i in free) {
            val o = i * 3
            val x = now[o] - pelvis.origin.x
            val y = now[o + 1] - pelvis.origin.y
            val z = now[o + 2] - pelvis.origin.z
            val r = (x * pelvis.right.x + y * pelvis.right.y + z * pelvis.right.z) / .168
            val u = (x * pelvis.up.x + y * pelvis.up.y + z * pelvis.up.z) / .14
            val b = (x * pelvis.back.x + y * pelvis.back.y + z * pelvis.back.z) / .126
            val inside = r * r + u * u + b * b
            if (inside < 1) {
                val out = 1 / sqrt(maxOf(inside, 1e-6)) - 1
                now[o] += x * out
                now[o + 1] += y * out
                now[o + 2] += z * out
            }
            if (now[o + 1] < .02) now[o + 1] = .02
        }
    }

    private fun face() {
        for (panel in 0 until PANELS) {
            for (row in 0 until ROWS) {
                for (column in 0 until COLUMNS) {
                    normal(
                        now, id(panel, row, maxOf(column - 1, 0)), id(panel, row, minOf(column + 1, COLUMNS - 1)),
                        id(panel, maxOf(row - 1, 0), column), id(panel, minOf(row + 1, ROWS - 1), column), 1.0,
                        facing, id(panel, row, column) * 3,
                    )
                }
            }
        }
    }

    /** Which way the cloth faces between four neighbours, written into [out]: across is [left] to [right], down is [over] to [under]. */
    private fun normal(at: DoubleArray, left: Int, right: Int, over: Int, under: Int, side: Double, out: DoubleArray, o: Int) {
        val ax = at[right * 3] - at[left * 3]
        val ay = at[right * 3 + 1] - at[left * 3 + 1]
        val az = at[right * 3 + 2] - at[left * 3 + 2]
        val dx = at[under * 3] - at[over * 3]
        val dy = at[under * 3 + 1] - at[over * 3 + 1]
        val dz = at[under * 3 + 2] - at[over * 3 + 2]
        val x = ay * dz - az * dy
        val y = az * dx - ax * dz
        val z = ax * dy - ay * dx
        val length = sqrt(x * x + y * y + z * z)
        val flat = length < 1e-9
        val one = if (flat) 0.0 else side / length
        out[o] = x * one
        out[o + 1] = if (flat) side else y * one
        out[o + 2] = z * one
    }

    /** A smooth curve through four values, half way between the middle two. */
    private fun between(a: Double, b: Double, c: Double, d: Double) = (b + c) * .5625 - (a + d) * .0625

    private fun fineId(panel: Int, row: Int, column: Int) = (panel * FINE_ROWS + row) * FINE_COLUMNS + column

    private fun shade() {
        for (panel in 0 until PANELS) {
            for (row in 0 until ROWS) {
                for (column in 0 until FINE_COLUMNS) {
                    val c = column / 2
                    val to = fineId(panel, row * 2, column) * 3
                    for (k in 0..2) {
                        fine[to + k] = if (column % 2 == 0) {
                            now[id(panel, row, c) * 3 + k]
                        } else {
                            between(
                                now[id(panel, row, maxOf(c - 1, 0)) * 3 + k], now[id(panel, row, c) * 3 + k],
                                now[id(panel, row, c + 1) * 3 + k], now[id(panel, row, minOf(c + 2, COLUMNS - 1)) * 3 + k],
                            )
                        }
                    }
                }
            }
            for (row in 1 until FINE_ROWS step 2) {
                for (column in 0 until FINE_COLUMNS) {
                    val to = fineId(panel, row, column) * 3
                    for (k in 0..2) {
                        fine[to + k] = between(
                            fine[fineId(panel, maxOf(row - 3, 0), column) * 3 + k], fine[fineId(panel, row - 1, column) * 3 + k],
                            fine[fineId(panel, row + 1, column) * 3 + k], fine[fineId(panel, minOf(row + 3, FINE_ROWS - 1), column) * 3 + k],
                        )
                    }
                }
            }
        }
        for (panel in 0 until PANELS) {
            for (row in 0 until FINE_ROWS) {
                for (column in 0 until FINE_COLUMNS) {
                    val i = fineId(panel, row, column)
                    normal(
                        fine, fineId(panel, row, maxOf(column - 1, 0)), fineId(panel, row, minOf(column + 1, FINE_COLUMNS - 1)),
                        fineId(panel, maxOf(row - 1, 0), column), fineId(panel, minOf(row + 1, FINE_ROWS - 1), column), if (panel == 0) 1.0 else -1.0,
                        side, 0,
                    )
                    val o = i * STRIDE
                    for (k in 0..2) {
                        vertices[o + k] = fine[i * 3 + k].toFloat()
                        vertices[o + 3 + k] = side[k].toFloat()
                    }
                    vertices[o + 6] = (row / (FINE_ROWS - 1f))
                    vertices[o + 7] = (column / (FINE_COLUMNS - 1f))
                }
            }
        }
    }

    private fun triangles(): IntArray {
        val out = mutableListOf<Int>()
        for (panel in 0 until PANELS) {
            for (row in 0 until FINE_ROWS - 1) {
                for (column in 0 until FINE_COLUMNS - 1) {
                    val a = fineId(panel, row, column)
                    val b = fineId(panel, row, column + 1)
                    val c = fineId(panel, row + 1, column)
                    val d = fineId(panel, row + 1, column + 1)
                    out += listOf(a, c, b, b, c, d)
                }
            }
        }
        return out.toIntArray()
    }

    private fun load(from: DoubleArray, i: Int) = Vec3(from[i * 3], from[i * 3 + 1], from[i * 3 + 2])

    private fun store(to: DoubleArray, i: Int, p: Vec3) {
        to[i * 3] = p.x
        to[i * 3 + 1] = p.y
        to[i * 3 + 2] = p.z
    }

    companion object {
        const val STRIDE = 8
        private const val PANELS = 2
        private const val COLUMNS = 13
        private const val ROWS = 17
        private const val FINE_COLUMNS = COLUMNS * 2 - 1
        private const val FINE_ROWS = ROWS * 2 - 1
        private const val PINNED = 3
        private const val LENGTH = .84
        private const val VENT = .05
        private const val WRAP = 1.92
        private const val STEP = 1.0 / 240
        private const val PASSES = 5

        /** Seconds, and metres from the middle of the stage. */
        internal const val SHORTEST = .001
        private const val FARTHEST = 20.0
        private const val DRAG = 1.9

        /** Air resistance. */
        private const val AIR = 13.0

        /** How firmly the wool goes back to its cut. */
        private const val STIFF = 44.0
        private const val NUDGE = .0016
        private const val SLIDE = .0030
        private const val GRAVITY = 9.8
        private val WEAVE = listOf(Triple(0, 1, 1.0), Triple(1, 0, 1.0), Triple(1, 1, .5), Triple(1, -1, .5), Triple(0, 2, .25), Triple(2, 0, .25))
        private val LEGS = listOf(Bone.THIGH_L, Bone.THIGH_R, Bone.SHIN_L, Bone.SHIN_R)
    }
}
