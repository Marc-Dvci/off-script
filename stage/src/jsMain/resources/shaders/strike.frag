// A red pencil line, drawn across the copy that turned out wrong.
in vec3 vWorld;
in vec3 vExtra;       // along the stroke, across it, seed
uniform float uDrawn;
uniform float uFade;
out vec4 outColour;
void main() {
  if (vExtra.x > uDrawn) discard;
  float across = abs(vExtra.y);
  float grain = valueNoise(vec2(vExtra.x * 420., vExtra.y * 9. + vExtra.z * 7.)) * .6 + valueNoise(vec2(vExtra.x * 90., vExtra.y * 22. + vExtra.z)) * .4;
  float press = .74 + .26 * sin(vExtra.x * 9. + vExtra.z * 5.);
  float body = smoothstep(1., .55, across + (grain - .5) * .7) * smoothstep(.18, .46, grain * press + .16);
  float tip = smoothstep(0., .02, vExtra.x) * smoothstep(0., .02, uDrawn - vExtra.x + .02);
  float a = body * tip * uFade;
  // Wax covers what is under it, even the brightest light.
  float cover = smoothstep(0., .55, a);
  outColour = vec4(vec3(1.35, .030, .036) * cover, cover);
}
