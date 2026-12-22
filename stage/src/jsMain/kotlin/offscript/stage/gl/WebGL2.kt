package offscript.stage.gl

import org.khronos.webgl.ArrayBufferView
import org.khronos.webgl.WebGLBuffer
import org.khronos.webgl.WebGLFramebuffer
import org.khronos.webgl.WebGLProgram
import org.khronos.webgl.WebGLRenderbuffer
import org.khronos.webgl.WebGLRenderingContext
import org.khronos.webgl.WebGLTexture

/** The parts of WebGL 2 the stage uses beyond the WebGL 1 declarations in the standard library. */
abstract external class WebGL2RenderingContext : WebGLRenderingContext {
    fun createVertexArray(): WebGLVertexArrayObject

    fun bindVertexArray(array: WebGLVertexArrayObject?)

    fun deleteVertexArray(array: WebGLVertexArrayObject?)

    fun vertexAttribDivisor(index: Int, divisor: Int)

    fun vertexAttribIPointer(index: Int, size: Int, type: Int, stride: Int, offset: Int)

    fun drawArraysInstanced(mode: Int, first: Int, count: Int, instances: Int)

    fun texStorage2D(target: Int, levels: Int, internalFormat: Int, width: Int, height: Int)

    fun texStorage3D(target: Int, levels: Int, internalFormat: Int, width: Int, height: Int, depth: Int)

    fun texSubImage3D(
        target: Int, level: Int, x: Int, y: Int, z: Int, width: Int, height: Int, depth: Int,
        format: Int, type: Int, pixels: ArrayBufferView,
    )

    fun renderbufferStorageMultisample(target: Int, samples: Int, internalFormat: Int, width: Int, height: Int)

    fun blitFramebuffer(
        sx0: Int, sy0: Int, sx1: Int, sy1: Int, dx0: Int, dy0: Int, dx1: Int, dy1: Int, mask: Int, filter: Int,
    )

    fun drawBuffers(buffers: Array<Int>)
}

external class WebGLVertexArrayObject

/** Constants, by their names in the specification. */
@Suppress("ktlint:standard:property-naming")
internal object G {
    const val POINTS = 0
    const val LINES = 1
    const val TRIANGLES = 4
    const val TRIANGLE_STRIP = 5
    const val DEPTH_BUFFER_BIT = 0x100
    const val COLOR_BUFFER_BIT = 0x4000
    const val ONE = 1
    const val ZERO = 0
    const val SRC_ALPHA = 0x302
    const val ONE_MINUS_SRC_ALPHA = 0x303
    const val BLEND = 0xBE2
    const val DEPTH_TEST = 0xB71
    const val CULL_FACE = 0xB44
    const val POLYGON_OFFSET_FILL = 0x8037
    const val LEQUAL = 0x203
    const val FRONT = 0x404
    const val BACK = 0x405
    const val BYTE = 0x1400
    const val UNSIGNED_BYTE = 0x1401
    const val UNSIGNED_SHORT = 0x1403
    const val UNSIGNED_INT = 0x1405
    const val FLOAT = 0x1406
    const val HALF_FLOAT = 0x140B
    const val RED = 0x1903
    const val RGBA = 0x1908
    const val DEPTH_COMPONENT = 0x1902
    const val R8 = 0x8229
    const val RGBA8 = 0x8058
    const val RGBA16F = 0x881A
    const val R11F_G11F_B10F = 0x8C3A
    const val DEPTH_COMPONENT24 = 0x81A6
    const val TEXTURE_2D = 0xDE1
    const val TEXTURE_3D = 0x806F
    const val TEXTURE0 = 0x84C0
    const val TEXTURE_MAG_FILTER = 0x2800
    const val TEXTURE_MIN_FILTER = 0x2801
    const val TEXTURE_WRAP_S = 0x2802
    const val TEXTURE_WRAP_T = 0x2803
    const val TEXTURE_WRAP_R = 0x8072
    const val TEXTURE_COMPARE_MODE = 0x884C
    const val TEXTURE_COMPARE_FUNC = 0x884D
    const val COMPARE_REF_TO_TEXTURE = 0x884E
    const val NEAREST = 0x2600
    const val LINEAR = 0x2601
    const val LINEAR_MIPMAP_LINEAR = 0x2703
    const val REPEAT = 0x2901
    const val CLAMP_TO_EDGE = 0x812F
    const val ARRAY_BUFFER = 0x8892
    const val ELEMENT_ARRAY_BUFFER = 0x8893
    const val STATIC_DRAW = 0x88E4
    const val DYNAMIC_DRAW = 0x88E8
    const val VERTEX_SHADER = 0x8B31
    const val FRAGMENT_SHADER = 0x8B30
    const val COMPILE_STATUS = 0x8B81
    const val LINK_STATUS = 0x8B82
    const val FRAMEBUFFER = 0x8D40
    const val READ_FRAMEBUFFER = 0x8CA8
    const val DRAW_FRAMEBUFFER = 0x8CA9
    const val RENDERBUFFER = 0x8D41
    const val COLOR_ATTACHMENT0 = 0x8CE0
    const val DEPTH_ATTACHMENT = 0x8D00
    const val FRAMEBUFFER_COMPLETE = 0x8CD5
    const val MAX_SAMPLES = 0x8D57
    const val UNPACK_FLIP_Y_WEBGL = 0x9240
    const val UNPACK_ALIGNMENT = 0xCF5
}

internal typealias Buffer = WebGLBuffer
internal typealias Texture = WebGLTexture
internal typealias Framebuffer = WebGLFramebuffer
internal typealias Renderbuffer = WebGLRenderbuffer
internal typealias RawProgram = WebGLProgram
