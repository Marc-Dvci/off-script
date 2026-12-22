in vec3 vWorld;
in vec3 vNormal;
in vec3 vRest;
in vec3 vRestNormal;
flat in int vCloth;
uniform sampler2DShadow uBody;
uniform sampler2D uBack;
out vec4 outColour;

// Folds that gather where cloth bends: elbows, wrists, waist, knees and ankles. Worked out on the figure at rest, so they
// stay with the cloth when the figure moves.
float folds(vec3 r) {
  float side = r.x < 0. ? -1. : 1.;
  if (vCloth == 0) {
    vec2 arm = vec2(abs(r.x) - .16, 1.49 - r.y);
    float along = dot(arm, vec2(.678, .735));
    float round = atan(r.z, dot(arm, vec2(-.735, .678)));
    float much = .22 + 1.0 * exp(-squared((along - .285) / .075)) + .85 * exp(-squared((along - .495) / .045)) + .5 * exp(-squared((along - .03) / .06));
    float sleeve = ridge(vec2(along * 46. + sin(round * 2.) * 1.3, sin(round) * 2.1 + side * 9.)) * much * .0066;
    much = .20 + .95 * exp(-squared((r.y - 1.125) / .060)) + .45 * exp(-squared((r.y - 1.46) / .05));
    float chest = ridge(vec2(r.y * 30. + abs(r.x) * 34., r.x * 7. + r.z * 5.)) * much * .0070;
    return mix(chest, sleeve, smoothstep(.150, .215, abs(r.x)));
  }
  if (vCloth == 1) {
    float much = .20 + 1.0 * exp(-squared((r.y - .500) / .060)) + 1.1 * exp(-squared((r.y - .155) / .055)) + .7 * exp(-squared((r.y - .90) / .05));
    float round = atan(r.z, r.x - side * .096);
    return ridge(vec2(r.y * 40. + sin(round * 2. + side) * 1.5, sin(round) * 2.0 + side * 5.)) * much * .0085;
  }
  return 0.;
}

// Evening dress, drawn on the front of the jacket: satin lapels, studs down the shirt, and two buttons where it closes.
void evening(inout Matter m) {
  float x = abs(vRest.x), y = vRest.y, soft = fwidth(vRest.x) + .0004;
  float open = (y - 1.172) * .19;
  float broad = mix(.010, .043, smoothstep(1.172, 1.425, y)) * (1. - .52 * smoothstep(1.440, 1.530, y));
  float notch = smoothstep(.0035, .0015, abs(y - 1.437 - (x - open) * .30)) * step(open + broad * .45, x);
  float lapel = smoothstep(-soft, soft, x - open) * smoothstep(-soft, soft, open + broad - x) * step(1.172, y) * (1. - notch);
  m.albedo = mix(m.albedo, vec3(.013, .013, .016), lapel);
  m.shine = mix(m.shine, .78, lapel);
  m.fuzz *= 1. - .6 * lapel;
  m.albedo *= 1. - .55 * smoothstep(.0050, .0, abs(x - open - broad)) * step(1.172, y) * (1. - lapel);
  float studs = 1e3;
  for (int i = 0; i < 4; i++) studs = min(studs, length(vec2(x, y - 1.275 - float(i) * .062)) - .0042);
  float buttons = min(length(vec2(x, y - 1.155)), length(vec2(x, y - 1.108))) - .0078;
  float dark = max(smoothstep(soft, -soft, studs) * step(x, open), smoothstep(soft, -soft, buttons));
  m.albedo = mix(m.albedo, vec3(.012), dark);
  m.shine = mix(m.shine, .9, dark);
  m.albedo *= 1. - .5 * smoothstep(.0022, .0006, x) * step(y, 1.172) * (1. - dark);
}

// The mouth, with the corners up a little.
void mouth(inout Matter m) {
  float x = vRest.x / .0205;
  float y = vRest.y - 1.6225 - .0026 * x * x;
  float wide = max(1. - x * x, 0.);
  float upper = smoothstep(0., .0012, .0046 * wide * (1. - .22 * exp(-x * x * 40.)) - y) * step(0., y);
  float lower = smoothstep(0., .0016, .0062 * wide + y) * step(y, 0.);
  float lips = max(upper, lower) * step(abs(x), 1.);
  m.albedo = mix(m.albedo, vec3(.205, .068, .058), lips * .85);
  m.shine = mix(m.shine, .32, lips);
  m.albedo *= 1. - .80 * smoothstep(.0013, .0003, abs(y)) * smoothstep(1.12, .95, abs(x));
}

// Open eyes on the lids the head was sculpted with.
void eyes(inout Matter m) {
  vec2 c = vec2(abs(vRest.x) - .0300, vRest.y - 1.6735);
  vec2 e = vec2(c.x / .0128, (c.y - c.x * .10) / .0064);
  float almond = 1. - e.x * e.x - abs(e.y);
  float white = smoothstep(.0, .22, almond);
  float round = length(c - vec2(0., .0008));
  vec3 ball = mix(vec3(.40, .385, .37), vec3(.060, .030, .016), smoothstep(.0060, .0050, round));
  ball = mix(ball, vec3(.004), smoothstep(.0030, .0022, round));
  ball = mix(ball, vec3(1.6), smoothstep(.0016, .0008, length(c - vec2(-.0016, .0030))));
  ball *= .45 + .55 * smoothstep(1.0, -.2, e.y);
  m.albedo = mix(m.albedo, ball, white);
  m.shine = mix(m.shine, .85, white);
  m.fuzz *= 1. - white;
  m.albedo *= 1. - .82 * smoothstep(.26, .0, abs(almond - .02)) * step(0., e.y);
}

void main() {
  vec3 n = normalize(vNormal);
  Matter m;
  vec3 glow = vec3(0.);
  if (vCloth == 0) m = Matter(vec3(.30, .288, .268), .05, .55, .10);
  else if (vCloth == 1) m = Matter(vec3(.026, .027, .031), .05, .22, .05);
  else if (vCloth == 2) m = Matter(vec3(.235, .135, .092), .13, .20, .34);
  else if (vCloth == 3) m = Matter(vec3(.020, .021, .024), .85, .12, 0.);
  else if (vCloth == 4) m = Matter(vec3(.050, .052, .060), .35, .20, 0.);
  else if (vCloth == 5) m = Matter(vec3(.024, .016, .012), .26, .30, 0.);
  else if (vCloth == 6) m = Matter(vec3(.016, .017, .021), .70, .25, 0.);
  else if (vCloth == 7) m = Matter(vec3(.58, .57, .55), .22, .30, 0.);
  else if (vCloth == 8) { m = Matter(vec3(.4), .5, .3, 0.); glow = vec3(1., .90, .74) * 2.6; }
  else m = Matter(vec3(.225, .075, .066), .38, .15, .25);

  if (vCloth == 1) {
    // A satin stripe down the outside of each leg, as on evening trousers.
    float stripe = smoothstep(.0135, .0115, abs(vRest.z)) * smoothstep(.10, .5, abs(vRestNormal.x)) * step(.100, abs(vRest.x)) * step(vRest.y, 1.0);
    m.albedo = mix(m.albedo, vec3(.012), stripe);
    m.shine = mix(m.shine, .80, stripe);
  }
  if (vCloth <= 1) {
    n = bump(n, vWorld, folds(vRest));
    // A seam down the back and along the shoulder blades.
    if (vCloth == 0 && vRestNormal.z > .1) {
      float seam = smoothstep(.0030, .0008, abs(vRest.x)) * step(vRest.y, 1.40);
      m.albedo *= 1. - .45 * seam;
      // The part they play, printed across the back.
      vec2 uv = vec2(vRest.x / .250 + .5, (vRest.y - 1.400) / .0625 + .5);
      if (all(greaterThan(uv, vec2(0.))) && all(lessThan(uv, vec2(1.)))) {
        float ink = texture(uBack, uv).a;
        m.albedo = mix(m.albedo, vec3(.012), ink * .94);
        m.fuzz *= 1. - .7 * ink;
      }
    }
    if (vCloth == 0 && vRest.z < -.02 && abs(vRest.x) < .135) evening(m);
  } else if (vCloth == 5) {
    // Combed towards the tie: long fine strands, with a band of light across them.
    vec3 c = vRest - vec3(0., 1.72, .02);
    float round = atan(c.x, c.y + .02);
    vec2 comb = vec2(round * 13., c.z * 4.);
    float strand = ridge(comb) * .6 + .4 * ridge(comb * vec2(3.1, 1.)) ;
    n = bump(n, vWorld, strand * .0034 / (1. + fwidth(comb.x) * 5.));
    m.albedo *= .55 + .9 * strand;
  } else if (vCloth == 2 && vRest.y > 1.5) {
    // A little colour in the cheeks and round the eyes.
    vec3 f = vRest - vec3(0., 1.69, -.06);
    float cheek = exp(-dot(vec3(abs(f.x) - .043, f.y + .018, f.z * .5), vec3(abs(f.x) - .043, f.y + .018, f.z * .5)) * 2600.);
    float socket = exp(-dot(vec2(abs(f.x) - .030, f.y - .006), vec2(abs(f.x) - .030, f.y - .006)) * 3400.) * step(f.z, .0);
    m.albedo *= mix(vec3(1.), vec3(1.12, .86, .82), cheek * .8) * (1. - .62 * socket);
    if (vRest.z < -.05) {
      eyes(m);
      mouth(m);
    }
  }

  float shade = softShadow(uBody, vWorld + n * .012, .00012, .0016);
  vec3 colour = lightOn(m, n, vWorld, shade) + glow;
  outColour = vec4(throughHaze(colour, vWorld, .4), 1.);
}
