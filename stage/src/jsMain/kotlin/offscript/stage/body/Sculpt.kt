package offscript.stage.body

import offscript.stage.gl.Vec3
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt

/** What a part of the performer is made of. The number is read by the shader. */
enum class Cloth { COAT, TROUSERS, SKIN, HEADSET, SHOE, HAIR }

/** A piece of the figure: how far any point is from its surface, negative inside. */
private class Part(val cloth: Cloth, val blend: Double, val distance: (Double, Double, Double) -> Double)

/** Triangles ready for the graphics card: position, normal, two bones, the share of the first, and the material. */
class Mesh(val vertices: FloatArray, val indices: IntArray) {
    companion object {
        const val STRIDE = 10
    }
}

/**
 * Models the performer from simple solids that melt into each other, then wraps a skin of triangles around them.
 * The figure is original and is built when the page opens, so there is no model file to load or license.
 */
object Sculpt {
    fun figure(): Mesh {
        val b = Skeleton.bind
        val at = { bone: Bone, x: Double, y: Double, z: Double -> b[bone.ordinal].point(Vec3(x, y, z)) }
        val groups = mutableListOf<Mesh>()
        val chest = b[Bone.CHEST.ordinal].origin.y
        val hip = Build.HIP_HEIGHT

        val torso = mutableListOf(
            ellipsoid(Cloth.COAT, .05, Vec3(0.0, chest + .01, .004), Vec3(.150, .185, .100)),
            ellipsoid(Cloth.COAT, .07, Vec3(0.0, hip + .13, .0), Vec3(.118, .15, .086)),
            ellipsoid(Cloth.TROUSERS, .06, Vec3(0.0, hip - .02, .004), Vec3(.138, .105, .096)),
            cone(Cloth.COAT, .05, at(Bone.CHEST, -.145, .140, .006), at(Bone.CHEST, .145, .140, .006), .052, .052),
            cone(Cloth.COAT, .05, at(Bone.CHEST, -.02, .225, .012), at(Bone.CHEST, -.135, .160, .008), .046, .044),
            cone(Cloth.COAT, .05, at(Bone.CHEST, .02, .225, .012), at(Bone.CHEST, .135, .160, .008), .046, .044),
            ring(Cloth.COAT, .016, at(Bone.CHEST, 0.0, .250, .008), .060, .013, .030),
        )
        for (arm in listOf(Bone.UPPER_ARM_L, Bone.UPPER_ARM_R)) {
            val fore = Bone.entries[arm.ordinal + 1]
            torso += cone(Cloth.COAT, .045, at(arm, 0.0, 0.0, 0.0), at(arm, 0.0, Build.UPPER_ARM, 0.0), .051, .041)
            torso += cone(Cloth.COAT, .02, at(fore, 0.0, 0.0, 0.0), at(fore, 0.0, Build.FOREARM - .035, 0.0), .041, .034)
            torso += cone(Cloth.COAT, .008, at(fore, 0.0, Build.FOREARM - .055, 0.0), at(fore, 0.0, Build.FOREARM - .02, 0.0), .039, .040)
        }
        groups += wrap(torso, .0125, Vec3(-.62, .78, -.17), Vec3(.62, 1.56, .17), listOf(0, 1, 2, 4, 5, 7, 8))

        for (thigh in listOf(Bone.THIGH_L, Bone.THIGH_R)) {
            val shin = Bone.entries[thigh.ordinal + 1]
            val foot = Bone.entries[thigh.ordinal + 2]
            val side = if (thigh == Bone.THIGH_L) -1 else 1
            val leg = listOf(
                cone(Cloth.TROUSERS, .05, at(thigh, 0.0, .0, 0.0), at(thigh, 0.0, Build.THIGH * .55, -.004), .080, .066),
                cone(Cloth.TROUSERS, .05, at(thigh, 0.0, Build.THIGH * .5, -.004), at(thigh, 0.0, Build.THIGH, -.006), .068, .052),
                cone(Cloth.TROUSERS, .04, at(shin, 0.0, 0.0, -.006), at(shin, 0.0, .13, .012), .052, .054),
                cone(Cloth.TROUSERS, .04, at(shin, 0.0, .13, .012), at(shin, 0.0, Build.SHIN - .03, .004), .054, .038),
                ellipsoid(Cloth.SHOE, .02, at(foot, 0.0, -.028, .022), Vec3(.037, .046, .050)),
                ellipsoid(Cloth.SHOE, .035, at(foot, 0.0, -.044, -.075), Vec3(.041, .030, .092)),
                ellipsoid(Cloth.SHOE, .02, at(foot, 0.0, -.050, -.125), Vec3(.039, .024, .055)),
            )
            val from = Vec3(if (side < 0) -.21 else -.005, .0, -.22)
            val to = Vec3(if (side < 0) .005 else .21, 1.04, .14)
            groups += wrap(leg, .0125, from, to, listOf(0, thigh.ordinal, shin.ordinal, foot.ordinal))
        }

        val head = at(Bone.HEAD, 0.0, .095, -.012)
        val skull = listOf(
            cone(Cloth.SKIN, .02, at(Bone.CHEST, 0.0, .15, .012), at(Bone.HEAD, 0.0, .06, .004), .050, .047),
            ellipsoid(Cloth.SKIN, .03, head + Vec3(0.0, .032, .012), Vec3(.077, .092, .094)),
            ellipsoid(Cloth.SKIN, .04, head + Vec3(0.0, -.030, -.022), Vec3(.056, .068, .070)),
            ellipsoid(Cloth.SKIN, .012, head + Vec3(0.0, -.012, -.098), Vec3(.011, .018, .016)),
            ellipsoid(Cloth.HAIR, .012, head + Vec3(0.0, .046, .024), Vec3(.088, .092, .099)),
            ellipsoid(Cloth.HAIR, .03, head + Vec3(0.0, .006, .046), Vec3(.070, .056, .060)),
            ellipsoid(Cloth.HAIR, .022, head + Vec3(0.0, .108, .102), Vec3(.044, .040, .040)),
        )
        groups += wrap(skull, .0095, Vec3(-.12, 1.42, -.15), Vec3(.12, 1.87, .17), listOf(Bone.CHEST.ordinal, Bone.HEAD.ordinal))
        val headset = listOf(
            band(Cloth.HEADSET, head + Vec3(0.0, .020, .004), .128, .014, .020),
            puck(Cloth.HEADSET, .010, head + Vec3(-.098, -.004, .004), .045, .022),
            puck(Cloth.HEADSET, .010, head + Vec3(.098, -.004, .004), .045, .022),
        )
        groups += wrap(headset, .0085, Vec3(-.15, 1.50, -.08), Vec3(.15, 1.87, .10), listOf(Bone.HEAD.ordinal))

        for (hand in listOf(Bone.HAND_L, Bone.HAND_R)) {
            val side = if (hand == Bone.HAND_L) 1.0 else -1.0
            val fingers = listOf(-.026 to .076, -.009 to .088, .008 to .084, .024 to .068).map { (across, length) ->
                val root = at(hand, .004 * side, .078, across)
                val middle = at(hand, .012 * side, .078 + length * .5, across * 1.25)
                val tip = at(hand, .030 * side, .078 + length * .96, across * 1.45)
                val first = capsule(root, middle, .0092, .0084)
                val last = capsule(middle, tip, .0084, .0066)
                Part(Cloth.SKIN, .008) { x, y, z -> min(first(x, y, z), last(x, y, z)) }
            }
            val palm = listOf(
                cone(Cloth.SKIN, .015, at(hand, 0.0, -.03, 0.0), at(hand, 0.0, .02, 0.0), .024, .025),
                cone(Cloth.SKIN, .022, at(hand, 0.0, .03, -.016), at(hand, .004 * side, .072, -.018), .0165, .0140),
                cone(Cloth.SKIN, .022, at(hand, 0.0, .03, .012), at(hand, .004 * side, .070, .015), .0165, .0135),
                cone(Cloth.SKIN, .012, at(hand, .0, .022, -.022), at(hand, .016 * side, .062, -.056), .0125, .0100),
                cone(Cloth.SKIN, .006, at(hand, .016 * side, .062, -.056), at(hand, .026 * side, .090, -.064), .0098, .0078),
            )
            val wrist = b[hand.ordinal].origin
            val tip = at(hand, 0.0, .17, 0.0)
            val low = Vec3(min(wrist.x, tip.x) - .05, min(wrist.y, tip.y) - .04, -.10)
            val high = Vec3(max(wrist.x, tip.x) + .05, max(wrist.y, tip.y) + .04, .06)
            groups += wrap(palm + fingers, .0056, low, high, listOf(hand.ordinal - 1, hand.ordinal))
        }
        return join(groups)
    }

    private fun join(parts: List<Mesh>): Mesh {
        val vertices = FloatArray(parts.sumOf { it.vertices.size })
        val indices = IntArray(parts.sumOf { it.indices.size })
        var v = 0
        var i = 0
        for (part in parts) {
            val base = v / Mesh.STRIDE
            part.vertices.copyInto(vertices, v)
            for (index in part.indices) indices[i++] = index + base
            v += part.vertices.size
        }
        return Mesh(vertices, indices)
    }

    private fun ellipsoid(cloth: Cloth, blend: Double, c: Vec3, r: Vec3) = Part(cloth, blend) { x, y, z ->
        val dx = (x - c.x) / r.x
        val dy = (y - c.y) / r.y
        val dz = (z - c.z) / r.z
        val k0 = sqrt(dx * dx + dy * dy + dz * dz)
        val gx = dx / r.x
        val gy = dy / r.y
        val gz = dz / r.z
        val k1 = sqrt(gx * gx + gy * gy + gz * gz)
        if (k1 < 1e-6) -min(r.x, min(r.y, r.z)) else k0 * (k0 - 1) / k1
    }

    private fun capsule(a: Vec3, b: Vec3, ra: Double, rb: Double): (Double, Double, Double) -> Double {
        val ab = b - a
        val inv = 1 / (ab dot ab)
        return { x, y, z ->
            val px = x - a.x
            val py = y - a.y
            val pz = z - a.z
            val t = min(1.0, max(0.0, (px * ab.x + py * ab.y + pz * ab.z) * inv))
            val dx = px - ab.x * t
            val dy = py - ab.y * t
            val dz = pz - ab.z * t
            sqrt(dx * dx + dy * dy + dz * dz) - (ra + (rb - ra) * t)
        }
    }

    private fun cone(cloth: Cloth, blend: Double, a: Vec3, b: Vec3, ra: Double, rb: Double) = Part(cloth, blend, capsule(a, b, ra, rb))

    /** A soft upright ring, such as a collar. */
    private fun ring(cloth: Cloth, blend: Double, c: Vec3, radius: Double, thick: Double, tall: Double) = Part(cloth, blend) { x, y, z ->
        val around = sqrt((x - c.x) * (x - c.x) + (z - c.z) * (z - c.z)) - radius
        val up = max(0.0, abs(y - c.y) - tall)
        sqrt(around * around + up * up) - thick
    }

    /** The band of the headset: the upper half of a hoop. */
    private fun band(cloth: Cloth, c: Vec3, radius: Double, thick: Double, deep: Double) = Part(cloth, .006) { x, y, z ->
        val dx = (x - c.x) * 1.10
        val dy = max(0.0, y - c.y + .02)
        val around = sqrt(dx * dx + dy * dy) - radius
        val side = max(0.0, abs(z - c.z) - deep + thick * .5)
        val below = max(0.0, c.y - .02 - y)
        sqrt(around * around + side * side + below * below) - thick * .5
    }

    /** A round ear cup lying on its side. */
    private fun puck(cloth: Cloth, blend: Double, c: Vec3, radius: Double, half: Double) = Part(cloth, blend) { x, y, z ->
        val round = .010
        val dy = (y - c.y) * .86
        val r = sqrt(dy * dy + (z - c.z) * (z - c.z)) - radius + round
        val h = abs(x - c.x) - half + round
        min(max(r, h), 0.0) + sqrt(max(r, 0.0) * max(r, 0.0) + max(h, 0.0) * max(h, 0.0)) - round
    }

    /** Wraps triangles around the melted parts: one point in every cell the surface crosses, joined to its neighbours. */
    private fun wrap(parts: List<Part>, cell: Double, low: Vec3, high: Vec3, bones: List<Int>): Mesh {
        val nx = ((high.x - low.x) / cell).toInt() + 2
        val ny = ((high.y - low.y) / cell).toInt() + 2
        val nz = ((high.z - low.z) / cell).toInt() + 2
        val field = FloatArray(nx * ny * nz) { FAR }

        fun distance(x: Double, y: Double, z: Double): Double {
            var d = 1e3
            for (part in parts) {
                val e = part.distance(x, y, z)
                val h = max(0.0, part.blend - abs(d - e)) / part.blend
                d = min(d, e) - h * h * part.blend * .25
            }
            return d
        }
        val reach = BLOCK * cell * 1.0
        for (bz in 0 until nz step BLOCK) {
            for (by in 0 until ny step BLOCK) {
                for (bx in 0 until nx step BLOCK) {
                    val half = BLOCK / 2.0
                    if (abs(distance(low.x + (bx + half) * cell, low.y + (by + half) * cell, low.z + (bz + half) * cell)) > reach) {
                        val inside = distance(low.x + (bx + half) * cell, low.y + (by + half) * cell, low.z + (bz + half) * cell) < 0
                        if (inside) {
                            for (z in bz until min(bz + BLOCK, nz)) {
                                for (y in by until min(by + BLOCK, ny)) {
                                    for (x in bx until min(bx + BLOCK, nx)) {
                                        field[(z * ny + y) * nx + x] = -FAR
                                    }
                                }
                            }
                        }
                        continue
                    }
                    for (z in bz until min(bz + BLOCK, nz)) {
                        for (y in by until min(by + BLOCK, ny)) {
                            for (x in bx until min(bx + BLOCK, nx)) {
                                field[(z * ny + y) * nx + x] = distance(low.x + x * cell, low.y + y * cell, low.z + z * cell).toFloat()
                            }
                        }
                    }
                }
            }
        }

        val index = IntArray(nx * ny * nz) { -1 }
        val points = mutableListOf<Vec3>()
        for (z in 0 until nz - 1) {
            for (y in 0 until ny - 1) {
                for (x in 0 until nx - 1) {
                    var crossings = 0
                    var sx = 0.0
                    var sy = 0.0
                    var sz = 0.0
                    for (edge in EDGES) {
                        val a = edge[0]
                        val b = edge[1]
                        val va = field[((z + (a shr 2)) * ny + y + ((a shr 1) and 1)) * nx + x + (a and 1)]
                        val vb = field[((z + (b shr 2)) * ny + y + ((b shr 1) and 1)) * nx + x + (b and 1)]
                        if ((va < 0) == (vb < 0)) continue
                        val t = (va / (va - vb)).toDouble()
                        sx += (a and 1) + ((b and 1) - (a and 1)) * t
                        sy += ((a shr 1) and 1) + (((b shr 1) and 1) - ((a shr 1) and 1)) * t
                        sz += (a shr 2) + ((b shr 2) - (a shr 2)) * t
                        crossings++
                    }
                    if (crossings == 0) continue
                    index[(z * ny + y) * nx + x] = points.size
                    points += Vec3(low.x + (x + sx / crossings) * cell, low.y + (y + sy / crossings) * cell, low.z + (z + sz / crossings) * cell)
                }
            }
        }
        val triangles = mutableListOf<Int>()

        fun quad(a: Int, b: Int, c: Int, d: Int, flip: Boolean) {
            if (a < 0 || b < 0 || c < 0 || d < 0) return
            if (flip) triangles += listOf(a, c, b, a, d, c) else triangles += listOf(a, b, c, a, c, d)
        }

        fun cellAt(x: Int, y: Int, z: Int) = index[(z * ny + y) * nx + x]
        for (z in 1 until nz - 1) {
            for (y in 1 until ny - 1) {
                for (x in 1 until nx - 1) {
                    val here = field[(z * ny + y) * nx + x] < 0
                    if (here != field[(z * ny + y) * nx + x + 1] < 0) {
                        quad(cellAt(x, y - 1, z - 1), cellAt(x, y, z - 1), cellAt(x, y, z), cellAt(x, y - 1, z), !here)
                    }
                    if (here != field[(z * ny + y + 1) * nx + x] < 0) {
                        quad(cellAt(x - 1, y, z - 1), cellAt(x - 1, y, z), cellAt(x, y, z), cellAt(x, y, z - 1), !here)
                    }
                    if (here != field[((z + 1) * ny + y) * nx + x] < 0) {
                        quad(cellAt(x - 1, y - 1, z), cellAt(x, y - 1, z), cellAt(x, y, z), cellAt(x - 1, y, z), !here)
                    }
                }
            }
        }

        val out = FloatArray(points.size * Mesh.STRIDE)
        val e = cell * .6
        points.forEachIndexed { i, p ->
            val n = Vec3(
                distance(p.x + e, p.y, p.z) - distance(p.x - e, p.y, p.z),
                distance(p.x, p.y + e, p.z) - distance(p.x, p.y - e, p.z),
                distance(p.x, p.y, p.z + e) - distance(p.x, p.y, p.z - e),
            ).normalized()
            val cloth = parts.minBy { it.distance(p.x, p.y, p.z) }.cloth
            val (first, second, share) = weights(p, bones)
            val o = i * Mesh.STRIDE
            listOf(p.x, p.y, p.z, n.x, n.y, n.z, first.toDouble(), second.toDouble(), share, cloth.ordinal.toDouble())
                .forEachIndexed { k, value -> out[o + k] = value.toFloat() }
        }
        return Mesh(out, triangles.toIntArray())
    }

    /** The two nearest bones, and how much the first one counts. */
    private fun weights(p: Vec3, bones: List<Int>): Triple<Int, Int, Double> {
        val near = bones.map { it to toBone(p, it) }.sortedBy { it.second }
        if (near.size == 1) return Triple(near[0].first, near[0].first, 1.0)
        val nearest = near[0]
        val joined = near.drop(1).firstOrNull { Bone.entries[it.first].parent == nearest.first || Bone.entries[nearest.first].parent == it.first }
            ?: return Triple(nearest.first, nearest.first, 1.0)
        val gap = joined.second - nearest.second
        return Triple(nearest.first, joined.first, 1 - .5 * exp(-gap / .022))
    }

    private fun toBone(p: Vec3, bone: Int): Double {
        val frame = Skeleton.bind[bone]
        val length = when (Bone.entries[bone]) {
            Bone.PELVIS -> .05
            Bone.SPINE -> .16
            Bone.CHEST -> .18
            Bone.HEAD -> .20
            Bone.UPPER_ARM_L, Bone.UPPER_ARM_R -> Build.UPPER_ARM
            Bone.FOREARM_L, Bone.FOREARM_R -> Build.FOREARM
            Bone.HAND_L, Bone.HAND_R -> Build.HAND
            Bone.THIGH_L, Bone.THIGH_R -> Build.THIGH
            Bone.SHIN_L, Bone.SHIN_R -> Build.SHIN
            Bone.FOOT_L, Bone.FOOT_R -> 0.0
        }
        val rest = p - frame.origin
        if (length == 0.0) return (rest - Vec3(0.0, -.04, -.06)).length
        val t = (rest dot frame.up).coerceIn(0.0, length)
        return (rest - frame.up * t).length
    }

    private const val BLOCK = 6
    private const val FAR = 9f
    private val EDGES = arrayOf(
        intArrayOf(0, 1), intArrayOf(2, 3), intArrayOf(4, 5), intArrayOf(6, 7),
        intArrayOf(0, 2), intArrayOf(1, 3), intArrayOf(4, 6), intArrayOf(5, 7),
        intArrayOf(0, 4), intArrayOf(1, 5), intArrayOf(2, 6), intArrayOf(3, 7),
    )
}
