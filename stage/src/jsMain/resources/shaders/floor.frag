in vec3 vWorld;
in vec3 vExtra;
uniform sampler2D uMirror;
uniform sampler2D uMirrorHaze;
uniform vec2 uScreen;
uniform vec3 uTape;       // glow of the three crosses
uniform vec4 uFeet;       // the two feet on the floor: x, z, x, z
uniform vec2 uLift;       // how high each one is
uniform vec4 uRing;       // x, radius, strength, how much of the circle is left
out vec4 outColour;

float cross2(vec2 p, float reach, float thick) {
  vec2 a = abs(p);
  float d = min(max(a.x - reach, a.y - thick), max(a.y - reach, a.x - thick));
  return d;
}

void main() {
  vec3 p = vWorld;
  vec3 v = normalize(uEye - p);
  vec3 l = normalize(uSpotFrom - p);
  float scuff = valueNoise(p.xz * vec2(1.6, 7.)) * .5 + valueNoise(p.xz * vec2(5., 23.) + 7.) * .3 + valueNoise(p.xz * 61.) * .2;
  float seam = smoothstep(.006, .0, abs(fract(p.x / 1.6 + .5) - .5) * 1.6);
  vec3 albedo = vec3(.040, .042, .047) * (.72 + .55 * scuff) * (1. - .5 * seam);
  float rough = .30 + .22 * scuff;

  // Tape crosses, cut by hand: the edge wavers a little.
  float tape = 0.;
  float glow = 0.;
  for (int i = 0; i < 3; i++) {
    vec2 q = p.xz - vec2((float(i) - 1.) * 1.95, 0.);
    float a = .10 * (float(i) - 1.) + .06;
    q = mat2(cos(a), -sin(a), sin(a), cos(a)) * q;
    float d = cross2(q, .235, .026) + (valueNoise(q * 90.) - .5) * .006;
    float on = 1. - smoothstep(-.002, .004, d);
    tape = max(tape, on);
    float power = i == 0 ? uTape.x : i == 1 ? uTape.y : uTape.z;
    glow += on * power + exp(-max(d, 0.) * 14.) * power * .06;
  }
  albedo = mix(albedo, vec3(.66, .64, .60) * (.8 + .3 * valueNoise(p.xz * 40.)), tape);

  float lit = spotAt(p) * softShadow(uShadow, p, .00010, .0030);
  vec3 h = normalize(l + v);
  float a2 = rough * rough;
  a2 *= a2;
  float nh = h.y;
  float d2 = nh * nh * (a2 - 1.) + 1.;
  float specular = a2 / (3.1416 * d2 * d2) * .055 / max(l.y * v.y * 4., .05) * l.y;
  vec3 colour = uSpotColour * lit * (albedo * l.y * 1.35 + specular * (1. - tape));

  for (int i = 0; i < BEAMS; i++) {
    float c = cone(p, uBeamFrom[i].xyz, uBeamDir[i].xyz, uBeamFrom[i].w, .6);
    vec3 r = normalize(uBeamFrom[i].xyz - p);
    float s = pow(max(dot(vec3(0., 1., 0.), normalize(r + v)), 0.), 90.);
    colour += uBeamColour * uBeamDir[i].w * c * (albedo * r.y * 5. + s * .5);
  }
  vec2 middle = (uFeet.xy + uFeet.zw) * .5;
  colour += uCool * albedo * (.55 + 2.6 * exp(-dot(p.xz - middle, p.xz - middle) * 1.5));
  float under = exp(-dot(p.xz - uFeet.xy, p.xz - uFeet.xy) * 90.) * exp(-uLift.x * 9.) + exp(-dot(p.xz - uFeet.zw, p.xz - uFeet.zw) * 90.) * exp(-uLift.y * 9.);
  colour *= 1. - .80 * min(under, 1.);
  colour += vec3(.62, .80, .74) * glow;

  // The iris: a thin ring of light that closes round the player's feet as the time to move runs out.
  vec2 q = p.xz - vec2(uRing.x, 0.);
  float radius = length(q);
  float line = exp(-squared((radius - uRing.y) / .013)) + .16 * exp(-squared((radius - uRing.y) / .07));
  colour += vec3(1., .90, .76) * line * uRing.z;

  vec2 uv = gl_FragCoord.xy / uScreen;
  float bump = (scuff - .5) * .010;
  float fresnel = .055 + .60 * pow(max(1. - v.y, 0.), 5.);
  vec3 mirrored = texture(uMirror, uv + vec2(bump * .6, bump)).rgb + texture(uMirrorHaze, uv + vec2(bump * .6, bump)).rgb;
  colour += mirrored * fresnel * (1. - .8 * tape) * (.75 + .5 * scuff) * (1. - .55 * min(under, 1.));

  float edge = smoothstep(-3.6, -2.4, p.z);
  colour *= mix(.55, 1., edge);
  outColour = vec4(colour, 1.);
}
