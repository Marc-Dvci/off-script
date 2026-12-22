// Light on the performer, shared by the body, the coat and the hair.
uniform vec4 uKick;      // the lit floor under the light: where, and how strong
uniform float uFront;    // the warm light from the player's side, for the bow
uniform float uAura;     // the glow of the leaps that hang in the air between the acts

const vec3 WARM = vec3(1., .84, .66);

struct Matter {
  vec3 albedo;
  float shine;     // 0 felt, 1 lacquer
  float fuzz;      // how much the edge of the cloth glows against the light
  float soft;      // how far light creeps round, for skin
};

vec3 lightOn(Matter m, vec3 n, vec3 p, float shade) {
  vec3 v = normalize(uEye - p);
  float facing = clamp(dot(n, v), 0., 1.);
  float edge = pow(1. - facing, 3.);
  float power = mix(12., 110., m.shine);

  // The follow spot.
  vec3 l = normalize(uSpotFrom - p);
  float lit = spotAt(p) * shade;
  float direct = max((dot(n, l) + m.soft) / (1. + m.soft), 0.);
  float gloss = pow(max(dot(n, normalize(l + v)), 0.), power) * m.shine;
  vec3 colour = uSpotColour * lit * (m.albedo * direct * .62 + edge * smoothstep(-.35, .45, dot(n, l)) * (m.fuzz + m.shine * .8) + gloss * 1.5);

  // What the lit floor and the haze throw back, from wherever the light has landed.
  vec3 k = uKick.xyz - p;
  float near = 1. / (1. + dot(k, k) * .85);
  k = normalize(k);
  float kick = max((dot(n, k) + .25) / 1.25, 0.);
  colour += uSpotColour * WARM * uKick.w * near * (m.albedo * kick * .115 + edge * max(dot(n, k) + .3, 0.) * (m.fuzz + m.shine) * .060);

  if (uAura > .001) {
    vec3 a = vec3(0., 1.5, -1.9) - p;
    float close = 1. / (1. + dot(a, a) * .28);
    a = normalize(a);
    colour += WARM * uAura * close * (m.albedo * max(dot(n, a) + .2, 0.) * 2.6 + edge * max(dot(n, a) + .3, 0.) * (m.fuzz + m.shine) * 1.1);
  }

  if (uFront > .001) {
    vec3 f = normalize(vec3(-.62, .50, .80));
    float key = max((dot(n, f) + m.soft * .6) / (1. + m.soft * .6), 0.);
    float spark = pow(max(dot(n, normalize(f + v)), 0.), power) * m.shine;
    colour += vec3(1., .88, .74) * uFront * (m.albedo * key * 1.25 + spark * .5);
  }

  // Two cool lights in the wings, a little in front of the performer: they draw the outline and leave the middle dark.
  for (int i = 0; i < 2; i++) {
    vec3 w = normalize(vec3(i == 0 ? -1. : 1., .42, -.34));
    float side = max((dot(n, w) + m.soft) / (1. + m.soft), 0.);
    float spark = pow(max(dot(n, normalize(w + v)), 0.), power * .6) * m.shine;
    colour += uCool * (i == 0 ? 1. : .78) * (m.albedo * side * 5.4 + spark * 2.4 + edge * max(dot(n, w) + .25, 0.) * (m.fuzz * 1.7 + m.shine));
  }
  // The sky over the stage, and a breath of everything else.
  colour += uCool * m.albedo * (max(n.y, 0.) * 1.15 + .26 + .20 * max(n.z, 0.));

  for (int i = 0; i < BEAMS; i++) {
    vec3 r = normalize(uBeamFrom[i].xyz - p);
    float c = uBeamDir[i].w * cone(p, uBeamFrom[i].xyz, uBeamDir[i].xyz, uBeamFrom[i].w, .5);
    colour += uBeamColour * c * 6. * (max(dot(n, r), 0.) * m.albedo + edge * m.fuzz * .6 + pow(max(dot(n, normalize(r + v)), 0.), power) * m.shine * .3);
  }
  return colour;
}

// Tilts a normal by a height given at each point of the surface.
vec3 bump(vec3 n, vec3 p, float height) {
  vec3 dx = dFdx(p), dy = dFdy(p);
  vec3 r1 = cross(dy, n), r2 = cross(n, dx);
  float det = dot(dx, r1);
  vec3 g = sign(det) * (dFdx(height) * r1 + dFdy(height) * r2);
  return normalize(abs(det) * n - g + 1e-9);
}

float ridge(vec2 p) {
  float a = valueNoise(p), b = valueNoise(p * 2.1 + 7.3);
  return a * .68 + b * .32;
}
