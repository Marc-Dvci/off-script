// The copy of the player that the machine expected: chalk on air, brighter at the edges.
in vec3 vWorld;
in vec3 vNormal;
uniform vec4 uGhost;   // colour, strength
uniform float uGone;   // 0 whole, 1 blown away
out vec4 outColour;

float grain(vec3 p) {
  return valueNoise(p.xy * 46. + p.z * 31.) * .6 + valueNoise(p.xy * 110. - p.z * 57.) * .4;
}

void main() {
  vec3 n = normalize(vNormal);
  vec3 v = normalize(uEye - vWorld);
  float facing = abs(dot(n, v));
  float g = grain(vWorld);
  if (uGone > 0. && g < uGone * 1.25 - .14) discard;
  float keep = smoothstep(uGone * 1.25 - .25, uGone * 1.25, g + .001);
  float edge = pow(max(1. - facing, 0.), 2.1);
  float chalk = .55 + .75 * g;
  float ember = uGone > 0. ? smoothstep(.16, 0., abs(g - uGone * 1.25 + .06)) * .8 : 0.;
  float light = (edge * 1.15 + .075) * chalk + ember * .4;
  outColour = vec4(uGhost.rgb * uGhost.a * light * keep, 0.);
}
