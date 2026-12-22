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
    float much = .22 + 1.0 * exp(-pow((along - .285) / .075, 2.)) + .85 * exp(-pow((along - .495) / .045, 2.)) + .5 * exp(-pow((along - .03) / .06, 2.));
    float sleeve = ridge(vec2(along * 46. + sin(round * 2.) * 1.3, round * 1.6 + side * 9.)) * much * .0085;
    much = .20 + .95 * exp(-pow((r.y - 1.125) / .060, 2.)) + .45 * exp(-pow((r.y - 1.46) / .05, 2.));
    float chest = ridge(vec2(r.y * 30. + abs(r.x) * 34., r.x * 7. + r.z * 5.)) * much * .0070;
    return mix(chest, sleeve, smoothstep(.150, .215, abs(r.x)));
  }
  if (vCloth == 1) {
    float much = .20 + 1.0 * exp(-pow((r.y - .500) / .060, 2.)) + 1.1 * exp(-pow((r.y - .155) / .055, 2.)) + .7 * exp(-pow((r.y - .90) / .05, 2.));
    float round = atan(r.z, r.x - side * .096);
    return ridge(vec2(r.y * 40. + sin(round * 2. + side) * 1.5, round * 1.5 + side * 5.)) * much * .0085;
  }
  return 0.;
}

void main() {
  vec3 n = normalize(vNormal);
  Matter m;
  vec3 glow = vec3(0.);
  if (vCloth == 0) m = Matter(vec3(.30, .288, .268), .05, .55, .10);
  else if (vCloth == 1) m = Matter(vec3(.026, .027, .031), .10, .30, .05);
  else if (vCloth == 2) m = Matter(vec3(.235, .135, .092), .20, .28, .34);
  else if (vCloth == 3) m = Matter(vec3(.020, .021, .024), .85, .12, 0.);
  else if (vCloth == 4) m = Matter(vec3(.050, .052, .060), .35, .20, 0.);
  else if (vCloth == 5) m = Matter(vec3(.020, .014, .011), .45, .40, 0.);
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
  }

  float shade = softShadow(uBody, vWorld + n * .012, .00012, .0016);
  vec3 colour = lightOn(m, n, vWorld, shade) + glow;
  outColour = vec4(throughHaze(colour, vWorld, .4), 1.);
}
