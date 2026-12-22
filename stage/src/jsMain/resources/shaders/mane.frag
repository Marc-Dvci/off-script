in vec3 vWorld;
in vec3 vNormal;
in vec2 vWeave;      // along the hair, and round it
uniform sampler2DShadow uBody;
out vec4 outColour;

void main() {
  vec3 n = normalize(vNormal);
  vec2 comb = vec2(vWeave.y * 24., vWeave.x * 3. + vWeave.y * 2.);
  float strand = ridge(comb) * .6 + .4 * ridge(comb * vec2(2.7, 1.));
  // Towards the end the locks part.
  float lock = valueNoise(vec2(vWeave.y * 22., 3.)) * .7 + valueNoise(vec2(vWeave.y * 61., 9.)) * .3;
  if (vWeave.x > .70 + .42 * lock) discard;
  n = bump(n, vWorld, strand * .0040 / (1. + fwidth(comb.x) * 4.));
  Matter m = Matter(vec3(.020, .014, .011) * (.5 + 1.1 * strand), .45, .55, 0.);
  float shade = softShadow(uBody, vWorld + n * .012, .00012, .0016);
  vec3 colour = lightOn(m, n, vWorld, shade);
  vec3 l = normalize(uSpotFrom - vWorld);
  colour += uSpotColour * spotAt(vWorld) * shade * vec3(1., .62, .36) * .045 * squared(max(dot(-n, l), 0.)) * strand;
  outColour = vec4(throughHaze(colour, vWorld, .4), 1.);
}
