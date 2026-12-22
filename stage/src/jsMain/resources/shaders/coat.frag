in vec3 vWorld;
in vec3 vNormal;
in vec2 vWeave;
uniform sampler2DShadow uBody;
out vec4 outColour;

void main() {
  vec3 v = normalize(uEye - vWorld);
  vec3 n = normalize(vNormal);
  if (dot(n, v) < 0.) n = -n;
  vec3 l = normalize(uSpotFrom - vWorld);
  float hem = smoothstep(.965, .985, vWeave.x) + (1. - smoothstep(.012, .03, vWeave.y));
  vec3 albedo = vec3(.40, .39, .37) * (1. - .25 * min(hem, 1.));
  float lit = spotAt(vWorld) * softShadow(uBody, vWorld + l * .02, .00012, .0022);
  float front = max(dot(n, l), 0.);
  float back = max(dot(-n, l), 0.);
  float weave = .90 + .10 * sin(vWeave.y * 420.) * sin(vWeave.x * 520.);
  float rim = pow(1. - clamp(dot(n, v), 0., 1.), 3.);
  // Seen from behind, the spot shines through the cloth, and the legs draw their shadow on it.
  vec3 through = vec3(1., .80, .58) * pow(back, .8) * .26 * weave * (1. - .45 * min(hem, 1.));
  vec3 colour = uSpotColour * lit * (albedo * front + through + rim * .30);
  colour += uSpotColour * spotAt(vec3(vWorld.x, 1., 0.)) * albedo * vec3(1., .84, .66) * .008;
  float left = max(dot(n, normalize(vec3(-1., .35, .15))), 0.);
  float right = max(dot(n, normalize(vec3(1., .35, .15))), 0.);
  colour += uCool * albedo * (left * left * 2.3 + right * right * 1.7 + max(n.y, 0.) * .8 + .18);
  colour += uCool * rim * (left + right) * .9;
  for (int i = 0; i < BEAMS; i++) {
    vec3 r = normalize(uBeamFrom[i].xyz - vWorld);
    colour += uBeamColour * uBeamDir[i].w * 6. * (abs(dot(n, r)) * albedo * .6 + rim * .3) * cone(vWorld, uBeamFrom[i].xyz, uBeamDir[i].xyz, uBeamFrom[i].w, .5);
  }
  outColour = vec4(throughHaze(colour, vWorld, .4), 1.);
}
