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
    private val links = mutableListOf<Link>()
    private var settled = false
    private var lastStep = STEP

    /** Which way each point faces, for the air it pushes against. */
    private val facing = DoubleArray(count * 3)

    /** The cloth is drawn twice as fine as it is worked out, on a smooth curve through the points. */
    private val fine = DoubleArray(PANELS * FINE_ROWS * FINE_COLUMNS * 3)

    /** Position and normal of every point, for the graphics card. */
    val vertices = FloatArray(PANELS * FINE_ROWS * FINE_COLUMNS * STRIDE)
    val indices: IntArray = triangles()

    private class Link(val a: Int, val b: Int, val length: Double, val give: Double)

    init {
        for (panel in 0 until PANELS) {
            for (row in 0 until ROWS) {
                for (column in 0 until COLUMNS) {
                    link(panel, row, column, 0, 1, 1.0)
                    link(panel, row, column, 1, 0, 1.0)
                    link(panel, row, column, 1, 1, .5)
                    link(panel, row, column, 1, -1, .5)
                    link(panel, row, column, 0, 2, .25)
                    link(panel, row, column, 2, 0, .25)
                }
            }
        }
    }

    private fun id(panel: Int, row: Int, column: Int) = (panel * ROWS + row) * COLUMNS + column

    private fun link(panel: Int, row: Int, column: Int, down: Int, across: Int, give: Double) {
        val r = row + down
        val c = column + across
        if (r >= ROWS || c !in 0 until COLUMNS || r < PINNED) return
        val a = id(panel, row, column)
        val b = id(panel, r, c)
        links += Link(a, b, (rest[a] - rest[b]).length, give)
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

    fun step(joints: Joints, seconds: Double) {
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
        if (now.any { !it.isFinite() || abs(it) > FARTHEST }) {
            settled = false
            return step(joints, 0.0)
        }
        shade()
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
        repeat(PASSES) {
            for (link in links) hold(link)
        }
        for (bone in LEGS) {
            val thigh = bone == Bone.THIGH_L || bone == Bone.THIGH_R
            outside(joints.frames[bone.ordinal], if (thigh) Build.THIGH else Build.SHIN, if (thigh) .097 else .066, pelvis)
        }
        outsideHips(pelvis)
    }

    private fun hold(link: Link) {
        val a = link.a * 3
        val b = link.b * 3
        val dx = now[b] - now[a]
        val dy = now[b + 1] - now[a + 1]
        val dz = now[b + 2] - now[a + 2]
        val length = sqrt(dx * dx + dy * dy + dz * dz)
        if (length < 1e-9) return
        val aPinned = (link.a / COLUMNS) % ROWS < PINNED
        val pull = (length - link.length) / length * link.give * if (aPinned) 1.0 else .5
        if (!aPinned) {
            now[a] += dx * pull
            now[a + 1] += dy * pull
            now[a + 2] += dz * pull
        }
        now[b] -= dx * pull
        now[b + 1] -= dy * pull
        now[b + 2] -= dz * pull
    }

    /** Pushes the cloth out of a leg, and keeps the back of the coat from slipping between the legs. */
    private fun outside(bone: Frame, length: Double, radius: Double, pelvis: Frame) {
        val back = pelvis.back
        val a = bone.origin
        val u = bone.up
        for (i in 0 until count) {
            if ((i / COLUMNS) % ROWS < PINNED) continue
            val o = i * 3
            val x = now[o] - a.x
            val y = now[o + 1] - a.y
            val z = now[o + 2] - a.z
            val along = minOf(length, maxOf(-.05, x * u.x + y * u.y + z * u.z))
            val gx = x - u.x * along
            val gy = y - u.y * along
            val gz = z - u.z * along
            val far = gx * gx + gy * gy + gz * gz
            val behind = gx * back.x + gy * back.y + gz * back.z
            if (far < radius * radius * 2.6 && behind < radius * .4) {
                // Cloth that a fast turn has swept in front of a leg slides off it to the outside.
                val aside = if (behind > 0) {
                    0.0
                } else if (i < COLUMNS * ROWS) {
                    -SLIDE
                } else {
                    SLIDE
                }
                now[o] += back.x * NUDGE + pelvis.right.x * aside
                now[o + 1] += back.y * NUDGE + pelvis.right.y * aside
                now[o + 2] += back.z * NUDGE + pelvis.right.z * aside
            }
            if (far >= radius * radius) continue
            val push = radius / sqrt(maxOf(far, 1e-10)) - 1
            now[o] += gx * push
            now[o + 1] += gy * push
            now[o + 2] += gz * push
        }
    }

    /** Pushes the cloth out of the hips, and keeps it above the floor. */
    private fun outsideHips(pelvis: Frame) {
        for (i in 0 until count) {
            if ((i / COLUMNS) % ROWS < PINNED) continue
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
                    val across = load(now, id(panel, row, minOf(column + 1, COLUMNS - 1))) - load(now, id(panel, row, maxOf(column - 1, 0)))
                    val down = load(now, id(panel, minOf(row + 1, ROWS - 1), column)) - load(now, id(panel, maxOf(row - 1, 0), column))
                    store(facing, id(panel, row, column), (across cross down).normalized())
                }
            }
        }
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
                    val across = load(fine, fineId(panel, row, minOf(column + 1, FINE_COLUMNS - 1))) - load(fine, fineId(panel, row, maxOf(column - 1, 0)))
                    val down = load(fine, fineId(panel, minOf(row + 1, FINE_ROWS - 1), column)) - load(fine, fineId(panel, maxOf(row - 1, 0), column))
                    val normal = (across cross down).normalized() * if (panel == 0) 1.0 else -1.0
                    val o = i * STRIDE
                    vertices[o] = fine[i * 3].toFloat()
                    vertices[o + 1] = fine[i * 3 + 1].toFloat()
                    vertices[o + 2] = fine[i * 3 + 2].toFloat()
                    vertices[o + 3] = normal.x.toFloat()
                    vertices[o + 4] = normal.y.toFloat()
                    vertices[o + 5] = normal.z.toFloat()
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
        private val LEGS = listOf(Bone.THIGH_L, Bone.THIGH_R, Bone.SHIN_L, Bone.SHIN_R)
    }
}
