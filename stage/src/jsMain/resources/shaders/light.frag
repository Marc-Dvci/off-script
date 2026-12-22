#version 300 es
precision highp float;
in float vPower;
in vec2 vQuad;
uniform vec3 uTint;
out vec4 outColour;
void main() {
  float r = dot(vQuad, vQuad);
  float glow = exp(-r * 5.5) + .22 * exp(-r * 1.8) * (1. - smoothstep(.7, 1., r));
  outColour = vec4(uTint * vPower * glow * (1. - smoothstep(.85, 1., r)), 0.);
}
