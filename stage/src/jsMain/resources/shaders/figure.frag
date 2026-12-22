in vec3 vWorld;
in vec3 vNormal;
flat in float vCloth;
uniform sampler2DShadow uBody;
out vec4 outColour;

void main() {
  vec3 n = normalize(vNormal);
  vec3 v = normalize(uEye - vWorld);
  vec3 l = normalize(uSpotFrom - vWorld);
  int cloth = int(vCloth + .5);
  vec3 albedo = cloth == 0 ? vec3(.40, .39, .37) : cloth == 1 ? vec3(.030, .031, .035) : cloth == 2 ? vec3(.21, .135, .10)
    : cloth == 3 ? vec3(.022) : cloth == 4 ? vec3(.045) : vec3(.020, .016, .014);
  float shine = cloth == 3 ? .9 : cloth == 4 ? .7 : cloth == 2 ? .32 : cloth == 1 ? .16 : cloth == 5 ? .45 : .12;
  float facing = clamp(dot(n, v), 0., 1.);
  float rim = pow(1. - facing, cloth == 3 ? 2.2 : 3.2);

  float lit = spotAt(vWorld) * softShadow(uBody, vWorld + n * .012, .00012, .0016);
  float direct = max(dot(n, l), 0.);
  float edge = rim * smoothstep(-.35, .45, dot(n, l));
  vec3 h = normalize(l + v);
  float gloss = pow(max(dot(n, h), 0.), mix(18., 90., shine)) * shine;
  vec3 colour = uSpotColour * lit * (albedo * direct + edge * (.55 + shine) + gloss * 1.6);

  // Light thrown back up by the lit floor, only while the spot is on the performer.
  float bounce = spotAt(vec3(vWorld.x, 1., 0.));
  colour += uSpotColour * bounce * albedo * vec3(1., .84, .66) * (.006 + .020 * max(-n.y, 0.) + .004 * max(n.z, 0.));

  // Cool side light that keeps the figure readable outside the spot.
  float left = max(dot(n, normalize(vec3(-1., .42, .10))), 0.);
  float right = max(dot(n, normalize(vec3(1., .42, .10))), 0.);
  float top = max(n.y, 0.);
  colour += uCool * albedo * (left * left * 2.3 + right * right * 1.7 + top * .8 + .16);
  colour += uCool * rim * (left + right + top * .7) * (.95 + shine);
  vec3 roof = vec3(0.);
  for (int i = 0; i < BEAMS; i++) {
    vec3 r = normalize(uBeamFrom[i].xyz - vWorld);
    roof += uBeamColour * uBeamDir[i].w * (max(dot(n, r), 0.) * albedo + rim * .4) * cone(vWorld, uBeamFrom[i].xyz, uBeamDir[i].xyz, uBeamFrom[i].w, .5);
  }
  outColour = vec4(throughHaze(colour + roof * 6., vWorld, .4), 1.);
}
