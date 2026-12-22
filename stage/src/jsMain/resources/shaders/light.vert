// Points of light: phones in the crowd, lamps, dust.
layout(location = 0) in vec4 aPlace;
layout(location = 1) in vec2 aSelf;
uniform mat4 uView;
uniform float uPixels;
uniform int uKind;      // 0 phones, 1 dust, 2 the puff of a landing
uniform float uOn;      // share of the phones that are lit
uniform float uWind;
uniform vec4 uPuff;     // where, how long ago, how hard
uniform vec2 uLens;
out float vPower;
out vec2 vQuad;
void main() {
  vec2 corner = vec2(gl_VertexID & 1, gl_VertexID >> 1) * 2. - 1.;
  vec3 p = aPlace.xyz;
  float size;
  if (uKind == 0) {
    float on = smoothstep(aSelf.x, aSelf.x + .02, uOn);
    p.x += sin(uTime * 1.1 + aPlace.z * .35 + aPlace.x * .22) * .13;
    p.y += sin(uTime * 2.2 + aSelf.y * 30.) * .03;
    vPower = on * (.55 + .75 * aSelf.y) * (.88 + .12 * sin(uTime * 7. + aSelf.y * 60.));
    size = .052 + .030 * aSelf.y;
  } else if (uKind == 2) {
    float age = uPuff.z * (.8 + .5 * aSelf.x);
    float way = aPlace.x * 6.2832;
    float far = (.10 + .75 * aPlace.y) * (1. - exp(-age * 5.));
    p = vec3(uPuff.x + cos(way) * far, .015 + aPlace.z * .26 * (1. - exp(-age * 3.5)), uPuff.y + sin(way) * far * .8);
    float gone = max(0., 1. - age / .75);
    float lit = spotAt(p) * shadowAt(uShadow, p, .0002);
    vPower = uPuff.w * gone * gone * (.045 + lit * .55) * (.3 + aSelf.y);
    size = .012 + .055 * age * (.4 + aSelf.x);
  } else {
    vec3 box = vec3(7.6, 3.6, 8.);
    vec3 drift = vec3(.05 + uWind * .5, -.018, .035) * uTime * (.5 + aSelf.x);
    p = mod(aPlace.xyz * box + drift + vec3(sin(uTime * .31 + aSelf.y * 50.), sin(uTime * .23 + aSelf.x * 70.), 0.) * .16, box) - vec3(3.8, 0., 4.6);
    float lit = spotAt(p) * shadowAt(uShadow, p, .0002);
    float roof = 0.;
    for (int i = 0; i < BEAMS; i++) roof += uBeamDir[i].w * cone(p, uBeamFrom[i].xyz, uBeamDir[i].xyz, uBeamFrom[i].w, .5);
    vPower = (lit * length(uSpotColour) * .034 + roof * .10) * (.25 + aSelf.x * aSelf.x * 1.6);
    size = .0026 + .0046 * aSelf.y * aSelf.y;
  }
  vec4 clip = uView * vec4(p, 1.);
  float least = 1.1 / uPixels * clip.w;
  float grown = max(size, least);
  vPower *= (size * size) / (grown * grown);
  if (vPower < .0005) grown = 0.;
  clip.xy += corner * grown * vec2(uLens.x, uLens.y) * 1.6;
  vQuad = corner;
  gl_Position = clip;
}
