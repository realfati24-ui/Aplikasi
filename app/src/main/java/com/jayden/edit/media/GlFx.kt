package com.jayden.edit.media

import android.content.Context
import android.opengl.GLES20
import androidx.media3.common.VideoFrameProcessingException
import androidx.media3.common.util.GlProgram
import androidx.media3.common.util.GlUtil
import androidx.media3.common.util.Size
import androidx.media3.common.util.UnstableApi
import androidx.media3.effect.BaseGlShaderProgram
import androidx.media3.effect.GlEffect
import androidx.media3.effect.GlShaderProgram

/**
 * Efek GLSL kustom (dipakai preview ExoPlayer DAN export Transformer).
 *
 * mode: 1 vignette, 2 pixelate/mosaic, 3 RGB split, 4 glitch, 5 noise, 6 sharpen, 7 blur, 8 wave warp,
 * 9 chromatic aberration, 10 shake, 11 glow, 12 zoom blur, 13 dip-to-black, 14 flash, 15 zoom, 16 spin,
 * 17 slide, 18 wipe, 19 opacity, 20 transform (posisi/skala/rotasi/flip, sadar-aspek),
 * 21 motion blur, 22 lens flare, 23 partikel, 24 sepia, 25 negatif, 26 cermin, 27 hitam-putih,
 * 28 sketsa, 29 bayangan.
 *
 * Semua callback menerima waktu RELATIF KLIP (ms):
 *  - preview : dari [clipClockMs] (jam timeline yang diset thread UI, dikurangi awal klip)
 *  - export  : selisih terhadap frame pertama yang diproses efek ini (tiap klip punya instance sendiri)
 *
 * [xform] mengembalikan [posX, posY, scale, rotasiRadian(CCW), flip(0/1)] saat mode 20.
 */
@UnstableApi
class FxEffect(
    private val mode: Int,
    private val clipClockMs: (() -> Long)? = null,
    private val xform: ((Long) -> FloatArray)? = null,
    private val intensity: (Long) -> Float = { 1f }
) : GlEffect {
    override fun toGlShaderProgram(context: Context, useHdr: Boolean): GlShaderProgram =
        FxProgram(mode, clipClockMs, xform, intensity, useHdr)
}

@UnstableApi
private class FxProgram(
    private val mode: Int,
    private val clock: (() -> Long)?,
    private val xform: ((Long) -> FloatArray)?,
    private val intensity: (Long) -> Float,
    useHdr: Boolean
) : BaseGlShaderProgram(useHdr, 1) {

    private val program: GlProgram
    private var w = 1
    private var h = 1
    private var originUs = Long.MIN_VALUE

    init {
        try {
            program = GlProgram(VERT, FRAG)
            program.setBufferAttribute("aFramePosition", GlUtil.getNormalizedCoordinateBounds(), GlUtil.HOMOGENEOUS_COORDINATE_VECTOR_SIZE)
        } catch (e: GlUtil.GlException) { throw VideoFrameProcessingException(e) }
    }

    override fun configure(inputWidth: Int, inputHeight: Int): Size { w = inputWidth; h = inputHeight; return Size(w, h) }

    private fun relMs(us: Long): Long {
        val c = clock
        if (c != null) return c()
        if (originUs == Long.MIN_VALUE) originUs = us
        return (us - originUs) / 1000
    }

    override fun drawFrame(inputTexId: Int, presentationTimeUs: Long) {
        try {
            val rel = relMs(presentationTimeUs)
            val xf = xform?.invoke(rel) ?: IDENT
            program.use()
            program.setSamplerTexIdUniform("uTexSampler", inputTexId, 0)
            program.setIntUniform("uMode", mode)
            program.setFloatUniform("uAmount", intensity(rel).coerceIn(0f, 1f))
            program.setFloatUniform("uTime", presentationTimeUs / 1_000_000f)
            program.setFloatsUniform("uSize", floatArrayOf(w.toFloat(), h.toFloat()))
            program.setFloatsUniform("uXf", floatArrayOf(xf[0], xf[1], xf[2], xf[3]))
            program.setFloatUniform("uFlip", xf[4])
            program.bindAttributesAndUniforms()
            GLES20.glDrawArrays(GLES20.GL_TRIANGLE_STRIP, 0, 4)
            GlUtil.checkGlError()
        } catch (e: GlUtil.GlException) { throw VideoFrameProcessingException(e, presentationTimeUs) }
    }

    override fun release() {
        super.release()
        try { program.delete() } catch (e: GlUtil.GlException) { throw VideoFrameProcessingException(e) }
    }

    companion object {
        private val IDENT = floatArrayOf(0f, 0f, 1f, 0f, 0f)

        const val VERT = """
attribute vec4 aFramePosition;
varying vec2 vTexSamplingCoord;
void main() {
  gl_Position = aFramePosition;
  vTexSamplingCoord = aFramePosition.xy * 0.5 + 0.5;
}"""
        const val FRAG = """
precision highp float;
uniform sampler2D uTexSampler;
uniform int uMode;
uniform float uAmount;
uniform float uTime;
uniform vec2 uSize;
uniform vec4 uXf;
uniform float uFlip;
varying vec2 vTexSamplingCoord;
float rnd(vec2 c){ return fract(sin(dot(c, vec2(12.9898, 78.233))) * 43758.5453); }
float lum(vec3 v){ return dot(v, vec3(0.299, 0.587, 0.114)); }
vec4 T(vec2 uv){ return texture2D(uTexSampler, uv); }
void main() {
  vec2 uv = vTexSamplingCoord;
  float a = uAmount;
  vec4 c = T(uv);
  if (uMode == 1) {
    float d = distance(uv, vec2(0.5));
    c.rgb *= 1.0 - smoothstep(0.25, 0.85, d) * a * 1.6;
  } else if (uMode == 2) {
    float px = mix(1.0, 80.0, a);
    vec2 g = uSize / px;
    c = T((floor(uv * g) + 0.5) / g);
  } else if (uMode == 3) {
    float o = a * 0.03;
    c.r = T(uv + vec2(o, 0.0)).r; c.b = T(uv - vec2(o, 0.0)).b;
  } else if (uMode == 4) {
    float tt = floor(uTime * 10.0);
    float line = floor(uv.y * 24.0);
    float on = step(0.75, rnd(vec2(line, tt)));
    float off = (rnd(vec2(line, tt + 3.0)) - 0.5) * a * 0.2 * on;
    vec2 u2 = vec2(uv.x + off, uv.y);
    c.r = T(u2 + vec2(a * 0.01, 0.0)).r; c.g = T(u2).g; c.b = T(u2 - vec2(a * 0.01, 0.0)).b;
  } else if (uMode == 5) {
    c.rgb += (rnd(uv * uSize + uTime) - 0.5) * a * 0.6;
  } else if (uMode == 6) {
    vec2 p = 1.0 / uSize;
    vec3 s = T(uv + vec2(p.x, 0.0)).rgb + T(uv - vec2(p.x, 0.0)).rgb + T(uv + vec2(0.0, p.y)).rgb + T(uv - vec2(0.0, p.y)).rgb;
    c.rgb = c.rgb * (1.0 + 4.0 * a) - s * a;
  } else if (uMode == 7 || uMode == 11) {
    vec2 p = a * 8.0 / uSize;
    vec3 s = vec3(0.0);
    for (int i = -2; i <= 2; i++) {
      for (int j = -2; j <= 2; j++) {
        s += T(uv + vec2(float(i), float(j)) * p).rgb;
      }
    }
    s /= 25.0;
    if (uMode == 7) { c.rgb = s; } else { c.rgb += s * a * 0.9; }
  } else if (uMode == 8) {
    uv.x += sin(uv.y * 20.0 + uTime * 4.0) * a * 0.04;
    uv.y += cos(uv.x * 20.0 + uTime * 3.0) * a * 0.02;
    c = T(uv);
  } else if (uMode == 9) {
    vec2 d = (uv - 0.5) * a * 0.06;
    c.r = T(uv + d).r; c.b = T(uv - d).b;
  } else if (uMode == 10) {
    c = T(uv + vec2(sin(uTime * 60.0), cos(uTime * 47.0)) * a * 0.025);
  } else if (uMode == 12) {
    vec3 s = vec3(0.0);
    for (int i = 0; i < 10; i++) {
      s += T(uv + (vec2(0.5) - uv) * a * 0.25 * float(i) / 10.0).rgb;
    }
    c.rgb = s / 10.0;
  } else if (uMode == 13) {
    c.rgb *= 1.0 - a;
  } else if (uMode == 14) {
    c.rgb += a;
  } else if (uMode == 15) {
    c = T((uv - 0.5) / (1.0 + a * 0.6) + 0.5); c.rgb *= 1.0 - a * 0.5;
  } else if (uMode == 16) {
    float an = a * 3.14159; vec2 q = uv - 0.5;
    c = T(vec2(q.x * cos(an) - q.y * sin(an), q.x * sin(an) + q.y * cos(an)) / (1.0 + a) + 0.5); c.rgb *= 1.0 - a * 0.6;
  } else if (uMode == 17) {
    vec2 u2 = vec2(uv.x + a, uv.y);
    c = u2.x > 1.0 ? vec4(0.0, 0.0, 0.0, 1.0) : T(u2);
  } else if (uMode == 18) {
    c = uv.x > 1.0 - a ? vec4(0.0, 0.0, 0.0, 1.0) : c;
  } else if (uMode == 19) {
    c.rgb *= a;
  } else if (uMode == 20) {
    float asp = uSize.x / uSize.y;
    vec2 p = (uv - 0.5) * vec2(asp, 1.0);
    p -= vec2(uXf.x * 0.5 * asp, uXf.y * 0.5);
    float co = cos(uXf.w);
    float si = sin(uXf.w);
    p = vec2(p.x * co + p.y * si, -p.x * si + p.y * co);
    p /= max(uXf.z, 0.01);
    if (uFlip > 0.5) { p.x = -p.x; }
    vec2 q = p / vec2(asp, 1.0) + 0.5;
    if (q.x < 0.0 || q.x > 1.0 || q.y < 0.0 || q.y > 1.0) { c = vec4(0.0, 0.0, 0.0, 1.0); } else { c = T(q); }
  } else if (uMode == 21) {
    vec3 s = vec3(0.0);
    for (int i = -4; i <= 4; i++) {
      s += T(uv + vec2(float(i) / 4.0 * a * 0.05, 0.0)).rgb;
    }
    c.rgb = s / 9.0;
  } else if (uMode == 22) {
    float asp = uSize.x / uSize.y;
    vec2 fp = vec2(0.5 + 0.3 * sin(uTime * 0.7), 0.6 + 0.2 * cos(uTime * 0.5));
    float d = distance(uv * vec2(asp, 1.0), fp * vec2(asp, 1.0));
    float g = exp(-d * 6.0) + exp(-abs(d - 0.25) * 30.0) * 0.35;
    c.rgb += vec3(1.0, 0.85, 0.6) * g * a;
  } else if (uMode == 23) {
    vec2 g = uv * vec2(uSize.x / uSize.y, 1.0) * 14.0;
    g.y += uTime * 1.5;
    vec2 id = floor(g);
    vec2 f = fract(g) - 0.5;
    vec2 off = (vec2(rnd(id + 1.7), rnd(id + 3.1)) - 0.5) * 0.6;
    float sp = (1.0 - smoothstep(0.0, 0.14, length(f - off))) * step(0.65, rnd(id));
    c.rgb += vec3(sp) * a;
  } else if (uMode == 24) {
    float l = lum(c.rgb);
    c.rgb = mix(c.rgb, vec3(l * 1.07, l * 0.74, l * 0.43), a);
  } else if (uMode == 25) {
    c.rgb = mix(c.rgb, 1.0 - c.rgb, a);
  } else if (uMode == 26) {
    vec2 u2 = uv;
    if (u2.x > 0.5) { u2.x = 1.0 - u2.x; }
    c = mix(c, T(u2), clamp(a * 4.0, 0.0, 1.0));
  } else if (uMode == 27) {
    c.rgb = mix(c.rgb, vec3(lum(c.rgb)), a);
  } else if (uMode == 28) {
    vec2 p = 1.0 / uSize;
    float e = abs(lum(T(uv + vec2(p.x, 0.0)).rgb) - lum(T(uv - vec2(p.x, 0.0)).rgb))
            + abs(lum(T(uv + vec2(0.0, p.y)).rgb) - lum(T(uv - vec2(0.0, p.y)).rgb));
    c.rgb = mix(c.rgb, vec3(1.0 - clamp(e * 4.0, 0.0, 1.0)), a);
  } else if (uMode == 29) {
    float s = 1.0 - smoothstep(0.0, 0.7, uv.y);
    c.rgb *= 1.0 - s * a * 0.85;
  }
  gl_FragColor = vec4(c.rgb, 1.0);
}"""
    }
}
