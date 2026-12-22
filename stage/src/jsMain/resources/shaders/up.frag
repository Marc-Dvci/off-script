#version 300 es
precision highp float;
in vec2 vUv;
uniform sampler2D uImage;
uniform vec2 uTexel;
uniform float uPower;
out vec4 outColour;
void main() {
  vec3 c = texture(uImage, vUv).rgb * 4.;
  for (int x = -1; x <= 1; x++) for (int y = -1; y <= 1; y++) {
    if (x == 0 && y == 0) continue;
    c += texture(uImage, vUv + vec2(x, y) * uTexel).rgb * (x == 0 || y == 0 ? 2. : 1.);
  }
  outColour = vec4(c / 16. * uPower, 1.);
}
