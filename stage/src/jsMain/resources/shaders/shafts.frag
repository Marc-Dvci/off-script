#version 300 es
precision highp float;
in vec2 vUv;
uniform sampler2D uWords;
uniform vec2 uLamp;
uniform float uReach;
out vec4 outColour;
float hash(vec2 p) { return fract(sin(dot(p, vec2(12.9898, 78.233))) * 43758.5453); }
void main() {
  vec2 toLamp = uLamp - vUv;
  float jitter = hash(gl_FragCoord.xy);
  vec4 sum = vec4(0.);
  float weight = 0.;
  for (int i = 0; i < 40; i++) {
    float t = (float(i) + jitter) / 40.;
    float w = pow(1. - t, 1.7);
    vec4 ink = textureLod(uWords, vUv + toLamp * t * uReach, 1.);
    sum += vec4(pow(ink.rgb, vec3(2.2)) * ink.a, ink.a) * w;
    weight += w;
  }
  outColour = sum / weight;
}
