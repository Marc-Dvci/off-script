#version 300 es
precision highp float;
in vec2 vUv;
uniform sampler2D uScene;
uniform sampler2D uBloom;
uniform sampler2D uWords;
uniform sampler2D uShafts;
uniform vec2 uScreen;
uniform float uTime;
uniform float uExposure;
uniform float uWordLight;
uniform float uFlash;
uniform vec3 uWordTint;
out vec4 outColour;

float hash(vec2 p) {
  vec3 q = fract(vec3(p.xyx) * .1031);
  q += dot(q, q.yzx + 33.33);
  return fract((q.x + q.y) * q.z);
}

vec3 film(vec3 x) {
  x *= .92;
  return clamp((x * (2.51 * x + .03)) / (x * (2.43 * x + .59) + .14), 0., 1.);
}

void main() {
  vec2 away = vUv - .5;
  float r2 = dot(away, away);
  vec2 split = away * r2 * .0065;
  vec3 scene = vec3(texture(uScene, vUv + split).r, texture(uScene, vUv).g, texture(uScene, vUv - split).b);
  vec3 bloom = texture(uBloom, vUv).rgb;
  vec4 words = texture(uWords, vUv);
  vec3 shafts = texture(uShafts, vUv).rgb;
  vec3 c = scene + bloom * .115;
  // A soft shade round the letters keeps them readable in front of the beam.
  float shade = textureLod(uWords, vUv, 3.).a * .45 + textureLod(uWords, vUv, 4.5).a * .55 + textureLod(uWords, vUv, 6.).a * .45;
  c = mix(c, min(c * .30, vec3(.085)), smoothstep(.0, .62, shade) * .96 * min(uWordLight, 1.));
  c += (pow(words.rgb, vec3(2.2)) * words.a * 1.75 + shafts * .85) * uWordTint * uWordLight;
  c += uFlash * vec3(1., .93, .82);
  c *= uExposure * (1. - r2 * .95);
  c = film(c);
  c = pow(c, vec3(1. / 2.2));
  float g = hash(vUv * uScreen + fract(uTime * 7.13) * 311.) + hash(vUv * uScreen * 1.03 + fract(uTime * 3.7) * 173.) - 1.;
  c += g * (.009 + .010 * (1. - c.g));
  outColour = vec4(c, 1.);
}
