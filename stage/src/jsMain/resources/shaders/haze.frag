// Light made visible by the haze: walks each line of sight through the cones of light and adds up what the air returns.
in vec2 vUv;
uniform mat4 uInverse;
uniform sampler2D uDepth;
uniform sampler3D uNoise;
uniform float uMirrored;
uniform float uFrame;
uniform vec3 uGlow;
uniform float uVeil;
out vec4 outColour;

// Where a ray enters and leaves a cone.
bool enter(vec3 o, vec3 d, vec3 tip, vec3 axis, float spread, out float t0, out float t1) {
  float c2 = 1. / (1. + spread * spread);
  vec3 w = o - tip;
  float dv = dot(d, axis), wv = dot(w, axis);
  float a = dv * dv - c2;
  float b = 2. * (dv * wv - dot(d, w) * c2);
  float c = wv * wv - dot(w, w) * c2;
  float disc = b * b - 4. * a * c;
  if (disc < 0.) return false;
  float s = sqrt(disc);
  float r0 = (-b - s) / (2. * a), r1 = (-b + s) / (2. * a);
  if (r0 > r1) { float x = r0; r0 = r1; r1 = x; }
  bool in0 = wv + r0 * dv > 0., in1 = wv + r1 * dv > 0.;
  if (a < 0.) {
    if (!in0 && !in1) return false;
    t0 = r0; t1 = r1;
    return true;
  }
  if (in1 && !in0) { t0 = r1; t1 = 1e4; return true; }
  if (in0 && !in1) { t0 = -1e4; t1 = r0; return true; }
  if (in0 && in1) { t0 = r1; t1 = 1e4; return true; }
  return false;
}

float density(vec3 p) {
  vec3 q = p * vec3(.13, .19, .13) + vec3(uTime * .010, -uTime * .006, uTime * .016);
  float big = texture(uNoise, q).r;
  float small = texture(uNoise, q * 3.1 + vec3(0., uTime * .012, 0.)).r;
  float n = big * .68 + small * .32;
  return .16 + 1.95 * smoothstep(.30, .72, n);
}

float phase(float c, float g) {
  float g2 = g * g;
  return (1. - g2) / pow(1. + g2 - 2. * g * c, 1.5);
}

void main() {
  vec4 near = uInverse * vec4(vUv * 2. - 1., -1., 1.);
  vec4 far = uInverse * vec4(vUv * 2. - 1., 1., 1.);
  vec3 o = uEye;
  vec3 d = normalize(far.xyz / far.w - near.xyz / near.w);
  float end = 60.;
  float distant = 0.;  // how far away the picture is here, for laying the haze over it
  float begin = 0.;
  if (uMirrored > .5) {
    if (d.y <= 0.) { outColour = vec4(0.); return; }
    begin = max(-o.y / d.y, 0.);
  } else {
    float depth = texture(uDepth, vUv).r;
    distant = 2. * .3 * 80. / (80. + .3 - (depth * 2. - 1.) * (80. - .3));
    vec4 hit = uInverse * vec4(vec3(vUv, depth) * 2. - 1., 1.);
    end = min(length(hit.xyz / hit.w - o), 60.);
  }
  float jitter = fract(52.9829189 * fract(dot(gl_FragCoord.xy + 5.588238 * mod(uFrame, 32.), vec2(.06711056, .00583715))));
  vec3 sum = vec3(0.);

  float t0, t1;
  if (dot(uSpotColour, vec3(1.)) > .001 && enter(o, d, uSpotFrom, uSpotDir, uSpotSpread, t0, t1)) {
    t0 = max(t0, begin);
    t1 = min(t1, end);
    if (t1 > t0) {
      float span = (t1 - t0) / float(STEPS);
      float got = 0.;
      for (int i = 0; i < STEPS; i++) {
        vec3 p = o + d * (t0 + (float(i) + jitter) * span);
        float along = dot(p - uSpotFrom, uSpotDir);
        float wide = along * uSpotSpread;
        got += spotAt(p) * shadowAt(uShadow, p, .0002) * density(p) / pow(wide + .22, 1.35);
      }
      float c = dot(uSpotDir, -d);
      sum += uSpotColour * uVeil * got * span * .0066 * (.22 + .24 * phase(c, .64));
    }
  }
  for (int b = 0; b < BEAMS; b++) {
    if (uBeamDir[b].w < .002) continue;
    if (!enter(o, d, uBeamFrom[b].xyz, uBeamDir[b].xyz, uBeamFrom[b].w, t0, t1)) continue;
    t0 = max(t0, begin);
    t1 = min(t1, end);
    if (t1 <= t0) continue;
    float span = (t1 - t0) / float(BEAM_STEPS);
    float got = 0.;
    for (int i = 0; i < BEAM_STEPS; i++) {
      vec3 p = o + d * (t0 + (float(i) + jitter) * span);
      float along = dot(p - uBeamFrom[b].xyz, uBeamDir[b].xyz);
      if (p.y < 0. && uMirrored < .5) continue;
      got += cone(p, uBeamFrom[b].xyz, uBeamDir[b].xyz, uBeamFrom[b].w, .85) * density(p) / (along * uBeamFrom[b].w + .16) * exp(-along * .07);
    }
    float c = dot(uBeamDir[b].xyz, -d);
    sum += uBeamColour * uBeamDir[b].w * got * span * .16 * (.35 + .25 * phase(c, .5));
  }

  // The lamp itself: a hot lens with a wide halo in the haze, dimmed by whatever stands in front of it.
  vec3 toLamp = uSpotFrom - o;
  float lampFar = length(toLamp);
  float c = dot(d, toLamp / lampFar);
  float away = acos(clamp(c, -1., 1.));
  if (end > lampFar * .9 || uMirrored > .5) {
    sum += uSpotColour * (exp(-away * 95.) * .16 + exp(-away * 17.) * .012 + exp(-away * 4.6) * .0016);
  } else {
    sum += uSpotColour * exp(-away * 6.) * .0007;
  }
  sum += uGlow * exp(-away * 3.0) * .022 * (1. - exp(-end * .05));
  sum += HAZE * .55 * (1. - exp(-end * .05)) * (.7 + .6 * texture(uNoise, vec3(vUv * vec2(1.3, .8), uTime * .008)).r);
  outColour = vec4(sum, distant);
}
