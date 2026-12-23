in vec2 vQuad;
in vec3 vWorld;
flat in vec2 vPerson;
uniform float uCheer;
uniform vec3 uGlow;     // light in the haze behind the crowd
out vec4 outColour;

float smin(float a, float b, float k) {
  float h = max(k - abs(a - b), 0.) / k;
  return min(a, b) - h * h * k * .25;
}

float limb(vec2 p, vec2 a, vec2 b, float ra, float rb) {
  vec2 pa = p - a, ba = b - a;
  float t = clamp(dot(pa, ba) / dot(ba, ba), 0., 1.);
  return length(pa - ba * t) - mix(ra, rb, t);
}

float person(vec2 p) {
  float r1 = vPerson.x, r2 = fract(vPerson.x * 17.3), r3 = fract(vPerson.x * 41.7);
  p.x += (r2 - .5) * .10;
  p.y += (r3 - .5) * .12;
  float tilt = (r3 - .5) * .35;
  vec2 h = p - vec2(tilt * .12, .20);
  float head = length(h * vec2(1.22 - .16 * r2, 1.)) - .185;
  // Hair: some long, some tied up, some under a cap.
  if (r2 > .66) head = smin(head, limb(p, vec2(-.10, .16), vec2(-.15, -.16), .10, .07), .08), head = smin(head, limb(p, vec2(.10, .16), vec2(.15, -.16), .10, .07), .08);
  else if (r2 > .50) head = smin(head, length(h - vec2(.02, .22)) - .075, .04);
  else if (r2 > .40) head = min(head, max(abs(h.x) - .235, abs(h.y - .045) - .022));
  float wide = .30 + .10 * r1;
  float neck = limb(p, vec2(tilt * .1, .06), vec2(0., -.14), .085, .10);
  float back = limb(p, vec2(-wide + .10, -.27), vec2(wide - .10, -.27), .135, .135);
  float chest = max(abs(p.x) - wide - .02, p.y + .27);
  float d = smin(smin(head, neck, .05), min(back, chest), .13);
  float up = step(.70, vPerson.y) * smoothstep(.25, .8, uCheer);
  if (up > 0.) {
    float side = r1 > .5 ? 1. : -1.;
    vec2 elbow = vec2(side * (wide + .16), -.02 + .1 * r2), hand = vec2(side * (wide + .02 + .2 * r3), .42 + .4 * r2);
    d = min(d, limb(p, vec2(side * wide, -.30), elbow, .085, .062));
    d = min(d, limb(p, elbow, hand, .062, .048));
  }
  return d;
}

void main() {
  // Below the shoulders there is only the width of the chest, and no light reaches its edge.
  bool low = vQuad.y < -.72;
  float d = low ? abs(vQuad.x + (fract(vPerson.x * 17.3) - .5) * .10) - .32 - .10 * vPerson.x : person(vQuad);
  if (d > 0.) discard;
  float side = clamp(-vWorld.x * .06, -1., 1.);
  float edge = low ? -1. : person(vQuad + vec2(side * .055, .045));
  float rim = exp(min(edge, 0.) * 30.) * smoothstep(-.05, .02, edge + .03) * smoothstep(-.55, .1, vQuad.y);
  float far = length(vWorld - uEye);
  float middle = exp(-abs(vWorld.x) * .10);
  float each = .15 + .85 * fract(vPerson.x * 7.7) * fract(vPerson.x * 7.7);
  vec3 colour = uCool * .006;
  colour += (uCool * .050 + uGlow * .16 * middle) * rim * each;
  float tone = 1. - exp(-far * .030);
  colour += (HAZE * 1.0 + uGlow * .016 * middle) * tone;
  outColour = vec4(colour, 1.);
}
