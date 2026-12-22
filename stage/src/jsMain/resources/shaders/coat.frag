in vec3 vWorld;
in vec3 vNormal;
in vec2 vWeave;
uniform sampler2DShadow uBody;
out vec4 outColour;

void main() {
  vec3 v = normalize(uEye - vWorld);
  vec3 n = normalize(vNormal);
  bool inside = dot(n, v) < 0.;
  if (inside) n = -n;
  float hem = max(smoothstep(.958, .972, vWeave.x), max(1. - smoothstep(.022, .036, vWeave.y), smoothstep(.966, .980, vWeave.y)));
  float stitch = smoothstep(.0045, .0015, abs(vWeave.x - .948)) * step(.5, fract(vWeave.y * 46.));
  n = bump(n, vWorld, ridge(vec2(vWeave.y * 15., vWeave.x * 5.)) * .0042 + hem * .0022);
  Matter m = Matter(vec3(.30, .288, .268) * (1. - .16 * hem) * (1. - .5 * stitch), .05, .55, .10);
  if (inside) { m.albedo *= vec3(.92, .88, .84); m.shine = .22; }

  vec3 l = normalize(uSpotFrom - vWorld);
  float shade = softShadow(uBody, vWorld + l * .02, .00012, .0022);
  vec3 colour = lightOn(m, n, vWorld, shade);

  // Seen from behind, the spot shines through the cloth, and the legs draw their shadow on it.
  float weave = .93 + .07 * sin(vWeave.y * 760.) * sin(vWeave.x * 900.);
  float back = max(dot(-n, l), 0.);
  vec3 through = vec3(1., .80, .58) * pow(back, .8) * .27 * weave * (1. - .50 * hem) * (.80 + .40 * ridge(vec2(vWeave.y * 15., vWeave.x * 5.)));
  colour += uSpotColour * spotAt(vWorld) * shade * through;
  // The same from a light that has landed beside the performer.
  vec3 k = normalize(uKick.xyz - vWorld);
  colour += uSpotColour * uKick.w * through * max(dot(-n, k), 0.) * .10 / (1. + dot(uKick.xyz - vWorld, uKick.xyz - vWorld));
  outColour = vec4(throughHaze(colour, vWorld, .4), 1.);
}
