// The house: balcony fronts, the ring of LEDs, the roof. vExtra.x says which.
in vec3 vWorld;
in vec3 vExtra;
uniform sampler2D uRibbon;
uniform float uRibbonLight;
out vec4 outColour;

void main() {
  vec3 colour;
  float kind = vExtra.x;
  if (kind < .5) {
    float lip = smoothstep(.90, 1., vExtra.z) + .35 * smoothstep(.10, .0, vExtra.z);
    colour = uCool * (.05 + .30 * lip) * (.7 + .3 * valueNoise(vec2(vExtra.y * 160., 3.)));
    float centre = exp(-squared((vExtra.y - .5) * 5.));
    colour += uSpotColour * .0016 * centre * (.3 + lip);
  } else if (kind < 1.5) {
    vec2 uv = vec2(vExtra.y, vExtra.z);
    vec2 cells = vec2(1568., 40.);
    vec2 cell = (floor(uv * cells) + .5) / cells;
    vec2 dot2 = fract(uv * cells) - .5;
    float fine = clamp(1.3 - max(fwidth(uv.x * cells.x), fwidth(uv.y * cells.y)) * 2., 0., 1.);
    float led = mix(.42, smoothstep(.50, .22, length(dot2)), fine);
    vec4 text = mix(texture(uRibbon, uv), textureLod(uRibbon, cell, 1.), fine);
    colour = text.rgb * led * uRibbonLight * 2.2 + vec3(.0025, .0028, .0034) * led;
  } else {
    float light = vExtra.y;
    colour = uCool * (.045 + .10 * light) + uSpotColour * .0009;
  }
  outColour = vec4(throughHaze(colour, vWorld, .75), 1.);
}
