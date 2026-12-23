package offscript.stage.gl

import org.khronos.webgl.Float32Array
import org.khronos.webgl.Uint32Array
import org.khronos.webgl.Uint8Array
import org.khronos.webgl.WebGLShader
import org.khronos.webgl.WebGLUniformLocation
import org.w3c.dom.HTMLCanvasElement
import kotlin.math.ceil

/** One attribute of a vertex layout. */
class Attribute(val location: Int, val size: Int, val divisor: Int = 0)

/** A shader program that looks its uniforms up once, by name. */
class Program(private val gl: WebGL2RenderingContext, val name: String, private val raw: RawProgram) {
    private val locations = mutableMapOf<String, WebGLUniformLocation?>()

    private fun at(uniform: String) = locations.getOrPut(uniform) { gl.getUniformLocation(raw, uniform) }

    fun use(): Program = apply { gl.useProgram(raw) }

    /** Waits for the graphics driver, and says what it did not like. */
    fun check() {
        if (gl.getProgramParameter(raw, G.LINK_STATUS) == true) return
        val shaders = gl.getAttachedShaders(raw).orEmpty().mapNotNull { gl.getShaderInfoLog(it) }
        error("$name: ${(shaders + gl.getProgramInfoLog(raw)).joinToString(" ")}")
    }

    operator fun set(uniform: String, value: Int) = gl.uniform1i(at(uniform), value)

    operator fun set(uniform: String, value: Double) = gl.uniform1f(at(uniform), value.toFloat())

    operator fun set(uniform: String, value: Vec3) =
        gl.uniform3f(at(uniform), value.x.toFloat(), value.y.toFloat(), value.z.toFloat())

    fun set(uniform: String, x: Double, y: Double) = gl.uniform2f(at(uniform), x.toFloat(), y.toFloat())

    fun set(uniform: String, x: Double, y: Double, z: Double, w: Double) =
        gl.uniform4f(at(uniform), x.toFloat(), y.toFloat(), z.toFloat(), w.toFloat())

    fun matrix(uniform: String, value: FloatArray) = gl.uniformMatrix4fv(at(uniform), false, value.view())

    fun vectors(uniform: String, value: FloatArray) = gl.uniform4fv(at(uniform), value.view())

    fun texture(uniform: String, unit: Int, texture: Texture, target: Int = G.TEXTURE_2D) {
        gl.activeTexture(G.TEXTURE0 + unit)
        gl.bindTexture(target, texture)
        gl.uniform1i(at(uniform), unit)
    }
}

/** Geometry on the graphics card. */
class Shape(
    private val gl: WebGL2RenderingContext,
    private val array: WebGLVertexArrayObject,
    private val vertices: Buffer,
    private val order: Buffer,
    private val indices: Int,
    private val mode: Int,
) {
    fun draw() {
        gl.bindVertexArray(array)
        gl.drawElements(mode, indices, G.UNSIGNED_INT, 0)
    }

    fun update(data: FloatArray) {
        gl.bindBuffer(G.ARRAY_BUFFER, vertices)
        gl.bufferData(G.ARRAY_BUFFER, data.view(), G.DYNAMIC_DRAW)
    }

    fun free() {
        gl.deleteBuffer(vertices)
        gl.deleteBuffer(order)
        gl.deleteVertexArray(array)
    }
}

/** Many copies of a small quad or point, each with its own numbers. */
class Swarm(private val gl: WebGL2RenderingContext, private val array: WebGLVertexArrayObject, val count: Int) {
    fun draw(corners: Int = 4, mode: Int = G.TRIANGLE_STRIP) {
        gl.bindVertexArray(array)
        gl.drawArraysInstanced(mode, 0, corners, count)
    }
}

/** An image the stage draws into, with a depth texture when asked for. */
class Target(val width: Int, val height: Int, val frame: Framebuffer, val colour: Texture, val depth: Texture?)

/** A multisampled image, resolved into a [Target] before it can be read. */
class SmoothTarget(val width: Int, val height: Int, val frame: Framebuffer, val stores: List<Renderbuffer>)

/** Everything that talks to the graphics card. */
class Canvas(val element: HTMLCanvasElement) {
    val gl: WebGL2RenderingContext = open(element)
    private val most: Int
    private val shaders = mutableMapOf<String, WebGLShader>()
    private val shared: WebGLVertexArrayObject

    init {
        gl.getExtension("EXT_color_buffer_float") ?: gl.getExtension("EXT_color_buffer_half_float")
        gl.getExtension("OES_texture_float_linear")
        most = gl.getParameter(G.MAX_SAMPLES) as Int
        shared = gl.createVertexArray()
        gl.pixelStorei(G.UNPACK_ALIGNMENT, 1)
    }

    /** Hands a program to the driver without waiting for it, so that all of them are worked on side by side. [Program.check] waits. */
    fun program(name: String, vertex: String, fragment: String): Program {
        val raw = gl.createProgram() ?: error("No program")
        gl.attachShader(raw, shader(G.VERTEX_SHADER, vertex))
        gl.attachShader(raw, shader(G.FRAGMENT_SHADER, fragment))
        gl.linkProgram(raw)
        return Program(gl, name, raw)
    }

    private fun shader(type: Int, source: String) = shaders.getOrPut(source) {
        val shader = gl.createShader(type) ?: error("No shader")
        gl.shaderSource(shader, source)
        gl.compileShader(shader)
        shader
    }

    /** Waits until everything ordered so far has been drawn. */
    fun finish() {
        gl.bindFramebuffer(G.FRAMEBUFFER, null)
        gl.readPixels(0, 0, 1, 1, G.RGBA, G.UNSIGNED_BYTE, Uint8Array(4))
    }

    /** Draws only the lower [share] of a target of this size, until [everywhere]. */
    fun only(width: Int, height: Int, share: Double) {
        gl.enable(G.SCISSOR_TEST)
        gl.scissor(0, 0, width, ceil(height * share).toInt().coerceIn(1, height))
    }

    fun everywhere() = gl.disable(G.SCISSOR_TEST)

    fun shape(data: FloatArray, indices: IntArray, layout: List<Attribute>, mode: Int = G.TRIANGLES, moving: Boolean = false): Shape {
        val array = gl.createVertexArray()
        gl.bindVertexArray(array)
        val vertices = gl.createBuffer() ?: error("No buffer")
        gl.bindBuffer(G.ARRAY_BUFFER, vertices)
        gl.bufferData(G.ARRAY_BUFFER, data.view(), if (moving) G.DYNAMIC_DRAW else G.STATIC_DRAW)
        point(layout)
        val order = gl.createBuffer() ?: error("No buffer")
        gl.bindBuffer(G.ELEMENT_ARRAY_BUFFER, order)
        gl.bufferData(G.ELEMENT_ARRAY_BUFFER, Uint32Array(indices.toTypedArray()), G.STATIC_DRAW)
        gl.bindVertexArray(null)
        return Shape(gl, array, vertices, order, indices.size, mode)
    }

    fun swarm(data: FloatArray, layout: List<Attribute>): Swarm {
        val array = gl.createVertexArray()
        gl.bindVertexArray(array)
        gl.bindBuffer(G.ARRAY_BUFFER, gl.createBuffer())
        gl.bufferData(G.ARRAY_BUFFER, data.view(), G.STATIC_DRAW)
        point(layout.map { Attribute(it.location, it.size, 1) })
        gl.bindVertexArray(null)
        return Swarm(gl, array, data.size / layout.sumOf { it.size })
    }

    private fun point(layout: List<Attribute>) {
        val stride = layout.sumOf { it.size } * 4
        var offset = 0
        for (attribute in layout) {
            gl.enableVertexAttribArray(attribute.location)
            gl.vertexAttribPointer(attribute.location, attribute.size, G.FLOAT, false, stride, offset)
            if (attribute.divisor > 0) gl.vertexAttribDivisor(attribute.location, attribute.divisor)
            offset += attribute.size * 4
        }
    }

    fun target(width: Int, height: Int, format: Int = G.RGBA16F, depth: Boolean = false): Target {
        val colour = image(width, height, format, G.LINEAR)
        val deep = if (depth) image(width, height, G.DEPTH_COMPONENT24, G.NEAREST) else null
        val frame = gl.createFramebuffer() ?: error("No framebuffer")
        gl.bindFramebuffer(G.FRAMEBUFFER, frame)
        gl.framebufferTexture2D(G.FRAMEBUFFER, G.COLOR_ATTACHMENT0, G.TEXTURE_2D, colour, 0)
        if (deep != null) gl.framebufferTexture2D(G.FRAMEBUFFER, G.DEPTH_ATTACHMENT, G.TEXTURE_2D, deep, 0)
        check(gl.checkFramebufferStatus(G.FRAMEBUFFER) == G.FRAMEBUFFER_COMPLETE) { "This device cannot draw the stage" }
        return Target(width, height, frame, colour, deep)
    }

    /** A depth image that the shaders can compare against, for shadows. */
    fun shadow(size: Int): Target {
        val deep = image(size, size, G.DEPTH_COMPONENT24, G.LINEAR)
        gl.texParameteri(G.TEXTURE_2D, G.TEXTURE_COMPARE_MODE, G.COMPARE_REF_TO_TEXTURE)
        gl.texParameteri(G.TEXTURE_2D, G.TEXTURE_COMPARE_FUNC, G.LEQUAL)
        val frame = gl.createFramebuffer() ?: error("No framebuffer")
        gl.bindFramebuffer(G.FRAMEBUFFER, frame)
        gl.framebufferTexture2D(G.FRAMEBUFFER, G.DEPTH_ATTACHMENT, G.TEXTURE_2D, deep, 0)
        gl.drawBuffers(arrayOf(G.ZERO))
        return Target(size, size, frame, deep, deep)
    }

    fun smooth(width: Int, height: Int, samples: Int): SmoothTarget {
        val frame = gl.createFramebuffer() ?: error("No framebuffer")
        gl.bindFramebuffer(G.FRAMEBUFFER, frame)
        val stores = listOf(G.RGBA16F to G.COLOR_ATTACHMENT0, G.DEPTH_COMPONENT24 to G.DEPTH_ATTACHMENT).map { (format, slot) ->
            val store = gl.createRenderbuffer() ?: error("No renderbuffer")
            gl.bindRenderbuffer(G.RENDERBUFFER, store)
            gl.renderbufferStorageMultisample(G.RENDERBUFFER, minOf(samples, most), format, width, height)
            gl.framebufferRenderbuffer(G.FRAMEBUFFER, slot, G.RENDERBUFFER, store)
            store
        }
        return SmoothTarget(width, height, frame, stores)
    }

    fun resolve(from: SmoothTarget, to: Target) {
        gl.bindFramebuffer(G.READ_FRAMEBUFFER, from.frame)
        gl.bindFramebuffer(G.DRAW_FRAMEBUFFER, to.frame)
        val mask = G.COLOR_BUFFER_BIT or if (to.depth != null) G.DEPTH_BUFFER_BIT else 0
        gl.blitFramebuffer(0, 0, from.width, from.height, 0, 0, to.width, to.height, mask, G.NEAREST)
    }

    private fun image(width: Int, height: Int, format: Int, filter: Int): Texture {
        val texture = gl.createTexture() ?: error("No texture")
        gl.bindTexture(G.TEXTURE_2D, texture)
        gl.texStorage2D(G.TEXTURE_2D, 1, format, width, height)
        gl.texParameteri(G.TEXTURE_2D, G.TEXTURE_MIN_FILTER, filter)
        gl.texParameteri(G.TEXTURE_2D, G.TEXTURE_MAG_FILTER, filter)
        gl.texParameteri(G.TEXTURE_2D, G.TEXTURE_WRAP_S, G.CLAMP_TO_EDGE)
        gl.texParameteri(G.TEXTURE_2D, G.TEXTURE_WRAP_T, G.CLAMP_TO_EDGE)
        return texture
    }

    /** A block of noise that repeats in every direction, for the haze. */
    fun volume(size: Int, data: ByteArray): Texture {
        val texture = gl.createTexture() ?: error("No texture")
        gl.bindTexture(G.TEXTURE_3D, texture)
        gl.texStorage3D(G.TEXTURE_3D, 1, G.R8, size, size, size)
        val bytes = Uint8Array(data.unsafeCast<org.khronos.webgl.Int8Array>().buffer)
        gl.texSubImage3D(G.TEXTURE_3D, 0, 0, 0, 0, size, size, size, G.RED, G.UNSIGNED_BYTE, bytes)
        for (side in listOf(G.TEXTURE_WRAP_S, G.TEXTURE_WRAP_T, G.TEXTURE_WRAP_R)) gl.texParameteri(G.TEXTURE_3D, side, G.REPEAT)
        gl.texParameteri(G.TEXTURE_3D, G.TEXTURE_MIN_FILTER, G.LINEAR)
        gl.texParameteri(G.TEXTURE_3D, G.TEXTURE_MAG_FILTER, G.LINEAR)
        return texture
    }

    /** A texture that copies what is drawn on a 2D canvas, for lettering. */
    fun lettering(): Texture {
        val texture = gl.createTexture() ?: error("No texture")
        gl.bindTexture(G.TEXTURE_2D, texture)
        gl.texParameteri(G.TEXTURE_2D, G.TEXTURE_MIN_FILTER, G.LINEAR_MIPMAP_LINEAR)
        gl.texParameteri(G.TEXTURE_2D, G.TEXTURE_MAG_FILTER, G.LINEAR)
        gl.texParameteri(G.TEXTURE_2D, G.TEXTURE_WRAP_S, G.CLAMP_TO_EDGE)
        gl.texParameteri(G.TEXTURE_2D, G.TEXTURE_WRAP_T, G.CLAMP_TO_EDGE)
        return texture
    }

    fun copy(from: HTMLCanvasElement, to: Texture) {
        gl.bindTexture(G.TEXTURE_2D, to)
        gl.pixelStorei(G.UNPACK_FLIP_Y_WEBGL, 1)
        gl.texImage2D(G.TEXTURE_2D, 0, G.RGBA8, G.RGBA, G.UNSIGNED_BYTE, from)
        gl.pixelStorei(G.UNPACK_FLIP_Y_WEBGL, 0)
        gl.generateMipmap(G.TEXTURE_2D)
    }

    fun drawTo(target: Target?) {
        gl.bindFramebuffer(G.FRAMEBUFFER, target?.frame)
        gl.viewport(0, 0, target?.width ?: element.width, target?.height ?: element.height)
    }

    fun drawTo(target: SmoothTarget) {
        gl.bindFramebuffer(G.FRAMEBUFFER, target.frame)
        gl.viewport(0, 0, target.width, target.height)
    }

    /** Runs a fragment shader over the whole target. */
    fun fill() {
        gl.bindVertexArray(shared)
        gl.drawArrays(G.TRIANGLES, 0, 3)
    }

    fun release(vararg targets: Target?) = targets.filterNotNull().forEach {
        gl.deleteTexture(it.colour)
        it.depth?.let { depth -> gl.deleteTexture(depth) }
        gl.deleteFramebuffer(it.frame)
    }

    fun release(target: SmoothTarget) {
        target.stores.forEach { gl.deleteRenderbuffer(it) }
        gl.deleteFramebuffer(target.frame)
    }

    companion object {
        private fun open(element: HTMLCanvasElement): WebGL2RenderingContext {
            val options = js("({antialias: false, alpha: false, depth: false, powerPreference: 'high-performance', preserveDrawingBuffer: false})")
            val context = element.asDynamic().getContext("webgl2", options)
                ?: error("This browser has no WebGL 2, which the stage needs.")
            return context.unsafeCast<WebGL2RenderingContext>()
        }
    }
}

internal fun FloatArray.view(): Float32Array = unsafeCast<Float32Array>()
