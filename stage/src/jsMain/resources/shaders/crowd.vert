#version 300 es
precision highp float;
layout(location = 0) in vec4 aSeat;    // where, and size
layout(location = 1) in vec2 aPerson;  // a number of its own, how keen
uniform mat4 uView;
uniform float uTime;
uniform float uCheer;
out vec2 vQuad;
out vec3 vWorld;
flat out vec2 vPerson;
void main() {
  vec2 corner = vec2(gl_VertexID & 1, gl_VertexID >> 1) * 2. - 1.;
  // Long enough at the bottom to hide the floor between two rows.
  if (corner.y < 0.) corner.y = -2.4;
  // No wider and no taller than a person, unless an arm is up.
  if (aPerson.y < .70 || uCheer <= .25) corner = vec2(corner.x * .56, min(corner.y, .62));
  float beat = sin(uTime * (3.5 + 3. * aPerson.x) + aPerson.x * 40.);
  vec3 p = aSeat.xyz + vec3(sin(uTime * .7 + aPerson.x * 90.) * .02, max(beat, 0.) * .10 * uCheer * aPerson.y, 0.);
  p += vec3(corner.x, corner.y, 0.) * aSeat.w;
  vQuad = corner;
  vWorld = p;
  vPerson = aPerson;
  gl_Position = uView * vec4(p, 1.);
}
