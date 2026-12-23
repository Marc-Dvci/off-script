package offscript.stage.body

import offscript.stage.gl.Vec3
import offscript.stage.gl.radians
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

/** What a part of the performer is made of. The number is read by the shader. */
enum class Cloth { JACKET, TROUSERS, SKIN, HEADSET, SHOE, HAIR, SATIN, SOLE, LAMP, LIPS }

/** How far a point is from a surface, negative inside. */
private typealias Solid = (x: Double, y: Double, z: Double) -> Double

/** A solid, how softly it melts into the others, and whether it is cut out of them instead. */
private class Part(val blend: Double, val solid: Solid, val hollow: Boolean = false)

/** Triangles ready for the graphics card: position, normal, two bones, the share of the first, and the material. */
class Mesh(val vertices: FloatArray, val indices: IntArray) {
    companion object {
        const val STRIDE = 10
    }
}

/**
 * Models the performer from simple solids that melt into each other, then wraps a skin of triangles around them.
 * Each piece of clothing is wrapped on its own, so the line where two materials meet is as clean as a seam.
 * The figure is original and is built when the page opens, so there is no model file to load or license.
 */
object Sculpt {
    private val bind = Skeleton.bind
    private val sides = listOf(-1.0, 1.0)

    private fun at(bone: Bone, x: Double, y: Double, z: Double) = bind[bone.ordinal].point(Vec3(x, y, z))

    /** How finely to model: the performer in person, a copy in the air or a shadow, or a blurred reflection. */
    enum class Care { FULL, COPY, BLURRED }

    fun figure(care: Care): Mesh = join(listOf(jacket(care), trousers(care), shoes(care), head(care), headset(care), hands(care)).flatten())

    /** The size of a triangle, in metres. */
    private fun size(care: Care, full: Double, copy: Double, blurred: Double) = when (care) {
        Care.FULL -> full
        Care.COPY -> copy
        Care.BLURRED -> blurred
    }

    // ---------------------------------------------------------------- clothes

    private fun jacket(care: Care): List<Mesh> {
        val chest = bind[Bone.CHEST.ordinal].origin.y
        val hip = Build.HIP_HEIGHT
        val body = mutableListOf(
            Part(.05, ellipsoid(Vec3(0.0, chest + .015, .004), Vec3(.132, .180, .094))),
            Part(.06, ellipsoid(Vec3(0.0, chest + .075, .018), Vec3(.120, .090, .078))),
            Part(.07, ellipsoid(Vec3(0.0, hip + .150, .002), Vec3(.110, .140, .080))),
            Part(.05, ellipsoid(Vec3(0.0, hip + .055, .004), Vec3(.126, .070, .090))),
            Part(.045, cone(at(Bone.CHEST, -.124, .146, .004), at(Bone.CHEST, .124, .146, .004), .042, .042)),
        )
        val trims = mutableListOf(
            // The collar stands up and opens at the throat.
            Part(.004, collar(at(Bone.CHEST, 0.0, .232, .010), .060, .0070, .023)),
            Part(.004, belt(Vec3(0.0, hip + .088, .003), .127, .092, .021, .0075)),
        )
        for (side in sides) {
            val arm = if (side < 0) Bone.UPPER_ARM_L else Bone.UPPER_ARM_R
            val fore = Bone.entries[arm.ordinal + 1]
            body += Part(.05, cone(at(Bone.CHEST, side * .030, .222, .014), at(Bone.CHEST, side * .130, .160, .006), .040, .040))
            body += Part(.05, ellipsoid(at(arm, 0.0, .020, .0), Vec3(.0425, .046, .0430)))
            body += Part(.04, cone(at(arm, 0.0, .02, 0.0), at(arm, 0.0, Build.UPPER_ARM * .55, .002), .0400, .0360))
            body += Part(.04, cone(at(arm, 0.0, Build.UPPER_ARM * .5, .002), at(arm, 0.0, Build.UPPER_ARM, .0), .0360, .0335))
            body += Part(.03, cone(at(fore, 0.0, 0.0, 0.0), at(fore, 0.0, Build.FOREARM * .32, 0.0), .0335, .0345))
            body += Part(.03, cone(at(fore, 0.0, Build.FOREARM * .3, 0.0), at(fore, 0.0, Build.FOREARM - .030, 0.0), .0345, .0270))
            trims += Part(.003, cone(at(fore, 0.0, Build.FOREARM - .046, 0.0), at(fore, 0.0, Build.FOREARM - .012, 0.0), .0300, .0310))
        }
        val bones = listOf(0, 1, 2, 4, 5, 7, 8)
        val low = Vec3(-.62, .98, -.16)
        val high = Vec3(.62, 1.64, .16)
        return listOf(
            wrap(Cloth.JACKET, body, size(care, .0115, .0210, .0320), low, high, bones),
            wrap(Cloth.SATIN, trims, size(care, .0066, .0100, .0110), low, high, bones),
        )
    }

    private fun trousers(care: Care): List<Mesh> {
        val hip = Build.HIP_HEIGHT
        val seat = listOf(
            Part(.05, ellipsoid(Vec3(0.0, hip + .010, .004), Vec3(.128, .100, .090))),
            Part(.05, ellipsoid(Vec3(-.055, hip - .035, .026), Vec3(.074, .080, .074))),
            Part(.05, ellipsoid(Vec3(.055, hip - .035, .026), Vec3(.074, .080, .074))),
        )
        return sides.map { side ->
            val thigh = if (side < 0) Bone.THIGH_L else Bone.THIGH_R
            val shin = Bone.entries[thigh.ordinal + 1]
            val leg = seat + listOf(
                Part(.05, cone(at(thigh, 0.0, .015, .004), at(thigh, 0.0, Build.THIGH * .5, -.004), .078, .064)),
                Part(.05, cone(at(thigh, 0.0, Build.THIGH * .45, -.004), at(thigh, 0.0, Build.THIGH, -.004), .064, .0475)),
                Part(.05, cone(at(shin, 0.0, 0.0, -.004), at(shin, 0.0, Build.SHIN * .34, .010), .0475, .0490)),
                Part(.05, cone(at(shin, 0.0, Build.SHIN * .3, .010), at(shin, 0.0, Build.SHIN - .040, .003), .0490, .0365)),
                Part(.02, cone(at(shin, 0.0, Build.SHIN - .055, .003), at(shin, 0.0, Build.SHIN - .025, .002), .0370, .0400)),
            )
            val from = Vec3(if (side < 0) -.21 else -.012, .06, -.24)
            val to = Vec3(if (side < 0) .012 else .21, 1.075, .13)
            val bones = listOf(0, thigh.ordinal, shin.ordinal)
            wrap(Cloth.TROUSERS, leg, size(care, .0115, .0210, .0320), from, to, bones)
        }
    }

    private fun shoes(care: Care): List<Mesh> = sides.flatMap { side ->
        val foot = if (side < 0) Bone.FOOT_L else Bone.FOOT_R
        val upper = listOf(
            Part(.02, cone(at(foot, 0.0, .030, .008), at(foot, 0.0, -.020, .012), .0350, .0360)),
            Part(.03, ellipsoid(at(foot, 0.0, -.030, .020), Vec3(.0345, .040, .045))),
            Part(.035, ellipsoid(at(foot, 0.0, -.030, -.045), Vec3(.0365, .034, .075))),
            Part(.025, ellipsoid(at(foot, 0.0, -.042, -.110), Vec3(.0375, .024, .050))),
        )
        val sole = listOf(
            Part(.03, slab(at(foot, 0.0, -.0655, .015), .0360, .0100, .048, .010)),
            Part(.03, slab(at(foot, 0.0, -.0655, -.085), .0410, .0090, .068, .010)),
        )
        val x = at(foot, 0.0, 0.0, 0.0).x
        val low = Vec3(x - .07, -.02, -.20)
        val high = Vec3(x + .07, .16, .10)
        val only = listOf(foot.ordinal)
        listOf(
            wrap(Cloth.SHOE, upper, size(care, .0075, .0140, .0200), low, high, only),
            wrap(Cloth.SOLE, sole, size(care, .0065, .0130, .0180), low, high, only),
        )
    }

    // ---------------------------------------------------------------- head

    /** The middle of the head, a little above the ears. */
    private val head = at(Bone.HEAD, 0.0, .100, -.006)

    private fun onHead(x: Double, y: Double, z: Double) = head + Vec3(x, y, z)

    private fun head(care: Care): List<Mesh> {
        val face = mutableListOf(
            Part(.02, cone(at(Bone.CHEST, 0.0, .17, .016), at(Bone.HEAD, 0.0, .050, .012), .0470, .0425)),
            Part(.03, ellipsoid(onHead(0.0, .030, .012), Vec3(.0735, .0860, .0900))),
            Part(.035, ellipsoid(onHead(0.0, -.018, -.036), Vec3(.0560, .0640, .0500))),
            // The jaw and the chin.
            Part(.030, ellipsoid(onHead(0.0, -.058, -.030), Vec3(.0440, .0340, .0460))),
            Part(.020, ellipsoid(onHead(0.0, -.082, -.062), Vec3(.0180, .0140, .0150))),
            // The brow, and the bridge and tip of the nose.
            Part(.022, cone(onHead(-.032, .022, -.072), onHead(.032, .022, -.072), .0110, .0110)),
            Part(.012, cone(onHead(0.0, .016, -.080), onHead(0.0, -.018, -.0965), .0058, .0074)),
            Part(.008, ellipsoid(onHead(0.0, -.0210, -.0950), Vec3(.0112, .0064, .0086))),
            // Lips are a separate colour; this is the soft swelling round them.
            Part(.016, ellipsoid(onHead(0.0, -.048, -.077), Vec3(.0230, .0130, .0110))),
        )
        for (side in sides) {
            face += Part(.024, ellipsoid(onHead(side * .040, -.014, -.055), Vec3(.0190, .0150, .0170)))
            face += Part(.016, ellipsoid(onHead(side * .0305, .004, -.0885), Vec3(.0170, .0100, .0130)), hollow = true)
            // The eyes: their whites and colours are painted on by the shader.
            face += Part(.004, ellipsoid(onHead(side * .0300, .0025, -.0700), Vec3(.0142, .0096, .0098)))
            face += Part(.008, ellipsoid(onHead(side * .0735, -.006, .014), Vec3(.0080, .0260, .0160)))
        }
        val lips = listOf(
            Part(.004, ellipsoid(onHead(0.0, -.0445, -.0855), Vec3(.0165, .0038, .0055))),
            Part(.003, ellipsoid(onHead(0.0, -.0520, -.0845), Vec3(.0135, .0046, .0055))),
        )
        val lashes = sides.flatMap { side ->
            listOf(
                Part(.003, cone(onHead(side * .0180, .0275, -.0800), onHead(side * .0420, .0295, -.0705), .0030, .0020)),
                Part(.002, cone(onHead(side * .0180, .0072, -.0790), onHead(side * .0300, .0112, -.0800), .0013, .0016)),
                Part(.002, cone(onHead(side * .0300, .0112, -.0800), onHead(side * .0440, .0078, -.0680), .0016, .0013)),
            )
        }
        val hair = listOf(
            Part(.02, ellipsoid(onHead(0.0, .0440, .0270), Vec3(.0815, .0850, .0920))),
            Part(.03, ellipsoid(onHead(0.0, .0010, .0440), Vec3(.0660, .0560, .0580))),
            Part(.02, ellipsoid(onHead(0.0, .0760, -.0300), Vec3(.0560, .0360, .0520))),
            Part(.02, cone(onHead(0.0, .0900, .0900), onHead(0.0, .1000, .1220), .0240, .0170)),
            Part(.018, ellipsoid(onHead(0.0, .0160, -.0830), Vec3(.0560, .0400, .0300)), hollow = true),
        )
        val tie = listOf(Part(.004, cone(onHead(0.0, .0980, .1080), onHead(0.0, .1010, .1200), .0225, .0205)))
        val low = Vec3(-.115, 1.44, -.135)
        val high = Vec3(.115, 1.94, .175)
        val bones = listOf(Bone.CHEST.ordinal, Bone.HEAD.ordinal)
        val only = listOf(Bone.HEAD.ordinal)
        if (care != Care.FULL) {
            return listOf(
                wrap(Cloth.SKIN, face, size(care, .0, .0120, .0170), low, high, bones), wrap(Cloth.HAIR, hair, size(care, .0, .0140, .0200), low, high, only),
                wrap(Cloth.SATIN, tie, .0090, onHead(-.04, .06, .08), onHead(.04, .14, .15), only),
            )
        }
        return listOf(
            wrap(Cloth.SKIN, face, .0058, low, high, bones),
            wrap(Cloth.LIPS, lips, .0030, onHead(-.03, -.07, -.10), onHead(.03, -.03, -.07), only),
            wrap(Cloth.HAIR, lashes, .0024, onHead(-.05, -.012, -.095), onHead(.05, .040, -.055), only),
            wrap(Cloth.HAIR, hair, .0072, low, high, only),
            wrap(Cloth.SATIN, tie, .0055, onHead(-.04, .06, .08), onHead(.04, .14, .15), only),
        )
    }

    private fun headset(care: Care): List<Mesh> {
        val shell = mutableListOf(Part(.006, band(onHead(0.0, .022, .006), .1235, .0110, .0170)))
        val lamps = mutableListOf<Part>()
        val pads = mutableListOf<Part>()
        for (side in sides) {
            shell += Part(.006, puck(onHead(side * .1060, -.004, .006), .0400, .0130, .0070))
            shell += Part(.006, cone(onHead(side * .1190, .040, .006), onHead(side * .1120, .012, .006), .0065, .0065))
            pads += Part(.004, puck(onHead(side * .0900, -.004, .006), .0385, .0090, .0080))
            lamps += Part(.001, hoop(onHead(side * .1195, -.004, .006), .0270, .0024))
        }
        // The microphone, on the left as always.
        shell += Part(.003, cone(onHead(-.1080, -.030, -.010), onHead(-.0860, -.066, -.072), .0034, .0028))
        shell += Part(.003, cone(onHead(-.0860, -.066, -.072), onHead(-.0520, -.062, -.098), .0028, .0028))
        shell += Part(.004, ellipsoid(onHead(-.0470, -.061, -.100), Vec3(.0090, .0060, .0060)))
        val low = onHead(-.150, -.090, -.125)
        val high = onHead(.150, .175, .070)
        val only = listOf(Bone.HEAD.ordinal)
        return listOf(
            wrap(Cloth.HEADSET, shell, size(care, .0060, .0090, .0100), low, high, only),
            wrap(Cloth.SATIN, pads, size(care, .0065, .0120, .0130), low, high, only),
            wrap(Cloth.LAMP, lamps, size(care, .0034, .0046, .0046), low, high, only),
        )
    }

    private fun hands(care: Care): List<Mesh> = listOf(Bone.HAND_L, Bone.HAND_R).map { hand ->
        val side = if (hand == Bone.HAND_L) 1.0 else -1.0
        val fingers = listOf(-.026 to .074, -.0085 to .086, .0085 to .082, .0240 to .066).map { (across, length) ->
            val root = at(hand, .004 * side, .078, across)
            val middle = at(hand, .014 * side, .078 + length * .5, across * 1.18)
            val tip = at(hand, .034 * side, .078 + length * .94, across * 1.30)
            val first = cone(root, middle, .0088, .0080)
            val last = cone(middle, tip, .0080, .0060)
            Part(.008, { x, y, z -> min(first(x, y, z), last(x, y, z)) })
        }
        val palm = listOf(
            Part(.015, cone(at(hand, 0.0, -.035, 0.0), at(hand, 0.0, .02, 0.0), .0225, .0240)),
            Part(.022, cone(at(hand, 0.0, .03, -.015), at(hand, .004 * side, .072, -.018), .0155, .0130)),
            Part(.022, cone(at(hand, 0.0, .03, .012), at(hand, .004 * side, .070, .015), .0155, .0125)),
            Part(.012, cone(at(hand, .0, .022, -.022), at(hand, .016 * side, .062, -.052), .0120, .0095)),
            Part(.006, cone(at(hand, .016 * side, .062, -.052), at(hand, .026 * side, .090, -.060), .0094, .0074)),
        )
        val wrist = bind[hand.ordinal].origin
        val tip = at(hand, 0.0, .17, 0.0)
        val low = Vec3(min(wrist.x, tip.x) - .05, min(wrist.y, tip.y) - .04, -.10)
        val high = Vec3(max(wrist.x, tip.x) + .05, max(wrist.y, tip.y) + .05, .06)
        wrap(Cloth.SKIN, palm + fingers, size(care, .0056, .0090, .0125), low, high, listOf(hand.ordinal - 1, hand.ordinal))
    }

    // ---------------------------------------------------------------- solids

    private fun ellipsoid(c: Vec3, r: Vec3): Solid = { x, y, z ->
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

    /** A rod with round ends that may be thicker at one of them. */
    private fun cone(a: Vec3, b: Vec3, ra: Double, rb: Double): Solid {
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

    /** A standing collar: a ring that leans outwards and is open in front. */
    private fun collar(c: Vec3, radius: Double, thick: Double, tall: Double): Solid = { x, y, z ->
        val px = x - c.x
        val pz = z - c.z
        val up = y - c.y
        val wide = radius - .10 * up
        val round = sqrt(px * px + pz * pz)
        val ring = round - wide
        val over = max(0.0, abs(up) - tall)
        val gap = radians(26.0)
        val open = if (round > 1e-6 && -pz / round > cos(gap)) (sin(gap) * round - abs(px)) else 0.0
        sqrt(ring * ring + over * over + open * open) - thick
    }

    private fun belt(c: Vec3, wide: Double, deep: Double, tall: Double, thick: Double): Solid = { x, y, z ->
        val dx = (x - c.x) / wide
        val dz = (z - c.z) / deep
        val k = sqrt(dx * dx + dz * dz)
        val ring = (k - 1) * (wide + deep) / 2
        val over = max(0.0, abs(y - c.y) - tall)
        sqrt(ring * ring + over * over) - thick
    }

    /** A box with round edges. */
    private fun slab(c: Vec3, x0: Double, y0: Double, z0: Double, round: Double): Solid = { x, y, z ->
        val dx = max(0.0, abs(x - c.x) - x0 + round)
        val dy = max(0.0, abs(y - c.y) - y0 + round)
        val dz = max(0.0, abs(z - c.z) - z0 + round)
        sqrt(dx * dx + dy * dy + dz * dz) - round
    }

    /** The band of the headset: the upper half of a hoop. */
    private fun band(c: Vec3, radius: Double, thick: Double, deep: Double): Solid = { x, y, z ->
        val dx = (x - c.x) * 1.06
        val dy = max(0.0, y - c.y)
        val around = sqrt(dx * dx + dy * dy) - radius
        val side = max(0.0, abs(z - c.z) - deep + thick * .5)
        val below = max(0.0, c.y - y)
        sqrt(around * around + side * side + below * below) - thick * .5
    }

    /** A round ear cup lying on its side. */
    private fun puck(c: Vec3, radius: Double, half: Double, round: Double): Solid = { x, y, z ->
        val dy = (y - c.y) * .84
        val r = sqrt(dy * dy + (z - c.z) * (z - c.z)) - radius + round
        val h = abs(x - c.x) - half + round
        min(max(r, h), 0.0) + sqrt(max(r, 0.0) * max(r, 0.0) + max(h, 0.0) * max(h, 0.0)) - round
    }

    /** A thin ring standing in the plane of the ear cup. */
    private fun hoop(c: Vec3, radius: Double, thick: Double): Solid = { x, y, z ->
        val dy = (y - c.y) * .84
        val r = sqrt(dy * dy + (z - c.z) * (z - c.z)) - radius
        sqrt(r * r + (x - c.x) * (x - c.x)) - thick
    }

    // ---------------------------------------------------------------- skin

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

    /** Solids that melt into each other. */
    private class Melt(parts: List<Part>) {
        private val solid = parts.filter { !it.hollow }.toTypedArray()
        private val hollow = parts.filter { it.hollow }.toTypedArray()

        fun at(x: Double, y: Double, z: Double): Double {
            var d = 1e3
            for (part in solid) {
                val e = part.solid(x, y, z)
                val h = max(0.0, part.blend - abs(d - e)) / part.blend
                d = min(d, e) - h * h * part.blend * .25
            }
            for (part in hollow) {
                val e = -part.solid(x, y, z)
                val h = max(0.0, part.blend - abs(d - e)) / part.blend
                d = max(d, e) + h * h * part.blend * .25
            }
            return d
        }

        /** The parts that can matter within [reach] of a point. An elbow has no say in the shape of a knee. */
        fun near(x: Double, y: Double, z: Double, reach: Double): Melt {
            val nearest = solid.minOf { it.solid(x, y, z) }

            // Both distances can change by the reach, and an ellipsoid's is only roughly a distance.
            fun counts(part: Part, gap: Double) = gap < part.blend * 1.5 + reach * 3.2
            return Melt(solid.filter { counts(it, it.solid(x, y, z) - nearest) } + hollow.filter { counts(it, nearest + it.solid(x, y, z)) })
        }
    }

    /** Wraps triangles around the melted parts: one point in every cell the surface crosses, joined to its neighbours. */
    private fun wrap(cloth: Cloth, parts: List<Part>, cell: Double, low: Vec3, high: Vec3, bones: List<Int>): Mesh {
        val nx = ((high.x - low.x) / cell).toInt() + 2
        val ny = ((high.y - low.y) / cell).toInt() + 2
        val nz = ((high.z - low.z) / cell).toInt() + 2
        val field = FloatArray(nx * ny * nz) { FAR }
        val all = Melt(parts)
        val across = (nx + BLOCK - 1) / BLOCK
        val up = (ny + BLOCK - 1) / BLOCK
        val blocks = arrayOfNulls<Melt>(across * up * ((nz + BLOCK - 1) / BLOCK))
        val near = mutableListOf<Int>()
        for (bz in 0 until nz step BLOCK) {
            for (by in 0 until ny step BLOCK) {
                for (bx in 0 until nx step BLOCK) {
                    val half = BLOCK / 2.0
                    val mx = low.x + (bx + half) * cell
                    val my = low.y + (by + half) * cell
                    val mz = low.z + (bz + half) * cell
                    val middle = all.at(mx, my, mz)
                    val close = abs(middle) <= BLOCK * cell * 1.05
                    if (!close && middle > 0) continue
                    val here = if (close) all.near(mx, my, mz, BLOCK * cell) else all
                    blocks[(bz / BLOCK * up + by / BLOCK) * across + bx / BLOCK] = here
                    for (z in bz until min(bz + BLOCK, nz)) {
                        for (y in by until min(by + BLOCK, ny)) {
                            for (x in bx until min(bx + BLOCK, nx)) {
                                val i = (z * ny + y) * nx + x
                                field[i] = if (close) here.at(low.x + x * cell, low.y + y * cell, low.z + z * cell).toFloat() else -FAR
                                if (close) near += i
                            }
                        }
                    }
                }
            }
        }

        val index = IntArray(nx * ny * nz) { -1 }
        val points = mutableListOf<Vec3>()
        val shapes = mutableListOf<Melt>()
        for (here in near) {
            val x = here % nx
            val y = here / nx % ny
            val z = here / nx / ny
            if (x >= nx - 1 || y >= ny - 1 || z >= nz - 1) continue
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
            index[here] = points.size
            shapes += blocks[(z / BLOCK * up + y / BLOCK) * across + x / BLOCK] ?: all
            points += Vec3(low.x + (x + sx / crossings) * cell, low.y + (y + sy / crossings) * cell, low.z + (z + sz / crossings) * cell)
        }
        val triangles = mutableListOf<Int>()

        fun quad(a: Int, b: Int, c: Int, d: Int, flip: Boolean) {
            if (a < 0 || b < 0 || c < 0 || d < 0) return
            if (flip) {
                triangles += a
                triangles += c
                triangles += b
                triangles += a
                triangles += d
                triangles += c
            } else {
                triangles += a
                triangles += b
                triangles += c
                triangles += a
                triangles += c
                triangles += d
            }
        }
        val deep = nx * ny
        for (here in near) {
            val x = here % nx
            val y = here / nx % ny
            val z = here / nx / ny
            if (x < 1 || y < 1 || z < 1 || x >= nx - 1 || y >= ny - 1 || z >= nz - 1) continue
            val inside = field[here] < 0
            if (inside != field[here + 1] < 0) quad(index[here - nx - deep], index[here - deep], index[here], index[here - nx], !inside)
            if (inside != field[here + nx] < 0) quad(index[here - 1 - deep], index[here - 1], index[here], index[here - deep], !inside)
            if (inside != field[here + deep] < 0) quad(index[here - 1 - nx], index[here - nx], index[here], index[here - 1], !inside)
        }

        val out = FloatArray(points.size * Mesh.STRIDE)
        val e = cell * .55
        points.forEachIndexed { i, p ->
            val shape = shapes[i]
            var nxx = shape.at(p.x + e, p.y, p.z) - shape.at(p.x - e, p.y, p.z)
            var nyy = shape.at(p.x, p.y + e, p.z) - shape.at(p.x, p.y - e, p.z)
            var nzz = shape.at(p.x, p.y, p.z + e) - shape.at(p.x, p.y, p.z - e)
            val length = max(1e-9, sqrt(nxx * nxx + nyy * nyy + nzz * nzz))
            nxx /= length
            nyy /= length
            nzz /= length
            val (first, second, share) = weights(p, bones)
            val o = i * Mesh.STRIDE
            out[o] = p.x.toFloat()
            out[o + 1] = p.y.toFloat()
            out[o + 2] = p.z.toFloat()
            out[o + 3] = nxx.toFloat()
            out[o + 4] = nyy.toFloat()
            out[o + 5] = nzz.toFloat()
            out[o + 6] = first.toFloat()
            out[o + 7] = second.toFloat()
            out[o + 8] = share.toFloat()
            out[o + 9] = cloth.ordinal.toFloat()
        }
        return Mesh(out, triangles.toIntArray())
    }

    /** The two nearest bones, and how much the first one counts. */
    private fun weights(p: Vec3, bones: List<Int>): Triple<Int, Int, Double> {
        if (bones.size == 1) return Triple(bones[0], bones[0], 1.0)
        val far = DoubleArray(bones.size) { toBone(p, bones[it]) }
        var nearest = 0
        for (i in far.indices) if (far[i] < far[nearest]) nearest = i
        var joined = -1
        for (i in far.indices) {
            val neighbours = Bone.entries[bones[i]].parent == bones[nearest] || Bone.entries[bones[nearest]].parent == bones[i]
            if (i != nearest && neighbours && (joined < 0 || far[i] < far[joined])) joined = i
        }
        if (joined < 0) return Triple(bones[nearest], bones[nearest], 1.0)
        return Triple(bones[nearest], bones[joined], 1 - .5 * exp(-(far[joined] - far[nearest]) / .030))
    }

    private fun toBone(p: Vec3, bone: Int): Double {
        val frame = bind[bone]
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
        val along = rest dot frame.up
        val distance = (rest - frame.up * along.coerceIn(0.0, length)).length
        // The chest moves its own cloth: an arm only takes over beyond the shoulder.
        val arm = bone == Bone.UPPER_ARM_L.ordinal || bone == Bone.UPPER_ARM_R.ordinal
        return if (arm) distance + max(0.0, .03 - along) * 1.5 + max(0.0, .152 - abs(p.x)) * 2.2 else distance
    }

    private const val BLOCK = 6
    private const val FAR = 9f
    private val EDGES = arrayOf(
        intArrayOf(0, 1), intArrayOf(2, 3), intArrayOf(4, 5), intArrayOf(6, 7),
        intArrayOf(0, 2), intArrayOf(1, 3), intArrayOf(4, 6), intArrayOf(5, 7),
        intArrayOf(0, 4), intArrayOf(1, 5), intArrayOf(2, 6), intArrayOf(3, 7),
    )
}
