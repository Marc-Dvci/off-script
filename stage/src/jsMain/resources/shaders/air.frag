#version 300 es
precision highp float;
// Lays the haze, worked out at half size, over the sharp picture without letting it bleed across outlines.
in vec2 vUv;
uniform sampler2D uScene;
uniform sampler2D uDepth;
uniform sampler2D uHaze;
uniform vec2 uHazeSize;
uniform vec2 uBlur;
out vec4 outColour;

float distanceAt(vec2 uv) {
  float z = texture(uDepth, uv).r * 2. - 1.;
  return 2. * .3 * 80. / (80. + .3 - z * (80. - .3));
}

// One pixel that is not a number would be spread by the glow into a black square. Told by its bits, because some compilers drop isnan.
vec3 sound(vec3 c) {
  uvec3 bits = floatBitsToUint(c) & 0x7f800000u;
  return any(equal(bits, uvec3(0x7f800000u))) ? vec3(0.) : c;
}

void main() {
  float here = distanceAt(vUv);
  vec2 base = floor(vUv * uHazeSize - .5 * float(WIDE - 1)) + .5;
  vec3 sum = vec3(0.);
  float weight = 0.;
  for (int y = 0; y < WIDE; y++) for (int x = 0; x < WIDE; x++) {
    vec2 at = (base + vec2(x, y)) / uHazeSize;
    vec2 off = (vUv - at) * uHazeSize;
    float w = exp(-dot(off, off) * .42);
    vec4 air = texture(uHaze, at);
    float apart = abs(air.a - here) / (here * .04 + .05);
    w *= 1. / (1. + apart * apart * 8.) + 1e-4;
    sum += air.rgb * w;
    weight += w;
  }
  vec3 haze = sum / weight;
  vec3 scene = texture(uScene, vUv).rgb;
  // The house is a little out of focus. Only far points are mixed, so nothing near spreads into it.
  float soft = smoothstep(9., 17., here);
  if (soft > 0.) {
    float weight2 = 1.;
    for (int i = 0; i < TAPS; i++) {
      float a = float(i) * 2.39996;
      vec2 at = vUv + vec2(cos(a), sin(a)) * sqrt((float(i) + .6) / float(TAPS)) * uBlur * soft;
      float w = smoothstep(8., 10., distanceAt(at));
      scene += min(texture(uScene, at).rgb, vec3(24.)) * w;
      weight2 += w;
    }
    scene /= weight2;
  }
  outColour = vec4(sound(scene * exp(-haze * .22) + haze), 1.);
}
