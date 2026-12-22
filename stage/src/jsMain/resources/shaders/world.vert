#version 300 es
precision highp float;
layout(location = 0) in vec3 aPosition;
layout(location = 1) in vec3 aExtra;
uniform mat4 uView;
out vec3 vWorld;
out vec3 vExtra;
void main() {
  vWorld = aPosition;
  vExtra = aExtra;
  gl_Position = uView * vec4(aPosition, 1.);
}
