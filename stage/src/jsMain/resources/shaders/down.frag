#version 300 es
precision highp float;
in vec2 vUv;
uniform sampler2D uImage;
uniform vec2 uTexel;
uniform float uFirst;
out vec4 outColour;
vec3 tap(vec2 o) {
  vec3 c = texture(uImage, vUv + o * uTexel).rgb;
  return uFirst > .5 ? min(c, vec3(40.)) / (1. + max(c.r, max(c.g, c.b)) * .25) : c;
}
void main() {
  vec3 c = tap(vec2(0.)) * .125;
  c += (tap(vec2(-2, -2)) + tap(vec2(2, -2)) + tap(vec2(-2, 2)) + tap(vec2(2, 2))) * .03125;
  c += (tap(vec2(0, -2)) + tap(vec2(-2, 0)) + tap(vec2(2, 0)) + tap(vec2(0, 2))) * .0625;
  c += (tap(vec2(-1, -1)) + tap(vec2(1, -1)) + tap(vec2(-1, 1)) + tap(vec2(1, 1))) * .125;
  outColour = vec4(c, 1.);
}
