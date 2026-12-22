#version 300 es
precision highp float;
// Lays the haze, worked out at half size, over the sharp picture without letting it bleed across outlines.
in vec2 vUv;
uniform sampler2D uScene;
uniform sampler2D uDepth;
uniform sampler2D uHaze;
uniform vec2 uHazeSize;
out vec4 outColour;

float distanceAt(vec2 uv) {
  float z = texture(uDepth, uv).r * 2. - 1.;
  return 2. * .3 * 80. / (80. + .3 - z * (80. - .3));
}

void main() {
  float here = distanceAt(vUv);
  vec2 base = floor(vUv * uHazeSize - 1.5) + .5;
  vec3 sum = vec3(0.);
  float weight = 0.;
  for (int y = 0; y < 4; y++) for (int x = 0; x < 4; x++) {
    vec2 at = (base + vec2(x, y)) / uHazeSize;
    vec2 off = (vUv - at) * uHazeSize;
    float w = exp(-dot(off, off) * .42);
    float apart = abs(distanceAt(at) - here) / (here * .04 + .05);
    w *= 1. / (1. + apart * apart * 8.) + 1e-4;
    sum += texture(uHaze, at).rgb * w;
    weight += w;
  }
  vec3 haze = sum / weight;
  vec3 scene = texture(uScene, vUv).rgb;
  outColour = vec4(scene * exp(-haze * .22) + haze, 1.);
}
