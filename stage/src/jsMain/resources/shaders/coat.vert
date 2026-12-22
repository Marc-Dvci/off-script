#version 300 es
precision highp float;
layout(location = 0) in vec3 aPosition;
layout(location = 1) in vec3 aNormal;
layout(location = 2) in vec2 aWeave;
uniform mat4 uView;
uniform vec3 uOffset;
out vec3 vWorld;
out vec3 vNormal;
out vec2 vWeave;
void main() {
  vWorld = aPosition + uOffset;
  vNormal = aNormal;
  vWeave = aWeave;
  gl_Position = uView * vec4(vWorld, 1.);
}
