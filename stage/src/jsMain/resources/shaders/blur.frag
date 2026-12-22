#version 300 es
precision highp float;
in vec2 vUv;
uniform sampler2D uImage;
uniform vec2 uStep;
out vec4 outColour;
void main() {
  vec4 sum = texture(uImage, vUv) * .2270270;
  sum += (texture(uImage, vUv + uStep * 1.3846154) + texture(uImage, vUv - uStep * 1.3846154)) * .3162162;
  sum += (texture(uImage, vUv + uStep * 3.2307692) + texture(uImage, vUv - uStep * 3.2307692)) * .0702703;
  outColour = sum;
}
