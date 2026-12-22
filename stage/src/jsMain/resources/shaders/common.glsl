#version 300 es
precision highp float;
precision highp sampler3D;
precision highp sampler2DShadow;

#define BEAMS 6

uniform vec3 uEye;
uniform float uTime;

// The follow spot at the back of the house.
uniform vec3 uSpotFrom;
uniform vec3 uSpotDir;
uniform float uSpotSpread;
uniform vec3 uSpotColour;
uniform mat4 uSpotView;
uniform sampler2DShadow uShadow;

// The cool lights in the roof.
uniform vec4 uBeamFrom[BEAMS];
uniform vec4 uBeamDir[BEAMS];
uniform vec3 uBeamColour;

uniform vec3 uCool;

const vec3 HAZE = vec3(.0036, .0072, .0160);

// pow() of a negative number is undefined, and some graphics cards take that at its word.
float squared(float x) {
  return x * x;
}

float hash(vec2 p) {
  vec3 q = fract(vec3(p.xyx) * .1031);
  q += dot(q, q.yzx + 33.33);
  return fract((q.x + q.y) * q.z);
}

float valueNoise(vec2 p) {
  vec2 i = floor(p), f = fract(p);
  f = f * f * (3. - 2. * f);
  return mix(mix(hash(i), hash(i + vec2(1, 0)), f.x), mix(hash(i + vec2(0, 1)), hash(i + vec2(1, 1)), f.x), f.y);
}

float cone(vec3 p, vec3 from, vec3 dir, float spread, float soft) {
  vec3 d = p - from;
  float along = dot(d, dir);
  if (along <= 0.) return 0.;
  float r = length(d - dir * along) / (along * spread);
  return 1. - smoothstep(1. - soft, 1., r);
}

float spotAt(vec3 p) {
  vec3 d = p - uSpotFrom;
  float along = dot(d, uSpotDir);
  float r = length(d - uSpotDir * along) / (along * uSpotSpread);
  float edge = 1. - smoothstep(.93, 1., r);
  return edge * (.86 + .22 * smoothstep(.55, .92, r));
}

float shadowAt(sampler2DShadow map, vec3 p, float bias) {
  vec4 q = uSpotView * vec4(p, 1.);
  vec3 s = q.xyz / q.w * .5 + .5;
  if (any(lessThan(s.xy, vec2(0.))) || any(greaterThan(s.xy, vec2(1.)))) return 1.;
  return texture(map, vec3(s.xy, s.z - bias));
}

#ifdef FRAGMENT
float softShadow(sampler2DShadow map, vec3 p, float bias, float spread) {
  vec4 q = uSpotView * vec4(p, 1.);
  vec3 s = q.xyz / q.w * .5 + .5;
  if (any(lessThan(s.xy, vec2(0.))) || any(greaterThan(s.xy, vec2(1.)))) return 1.;
  float sum = 0.;
  float turn = hash(gl_FragCoord.xy) * 6.283;
  for (int i = 0; i < 8; i++) {
    float a = turn + float(i) * 2.39996;
    vec2 o = vec2(cos(a), sin(a)) * sqrt((float(i) + .5) / 8.) * spread;
    sum += texture(map, vec3(s.xy + o, s.z - bias));
  }
  return sum / 8.;
}
#endif

vec3 throughHaze(vec3 colour, vec3 p, float strength) {
  float far = length(p - uEye);
  return mix(HAZE, colour, exp(-far * .018 * strength));
}
