#version 300 es
precision highp float;
layout(location = 0) in vec3 aPosition;
layout(location = 1) in vec3 aNormal;
layout(location = 2) in vec4 aSkin;
uniform mat4 uView;
uniform mat4 uBones[16];
uniform vec3 uOffset;
out vec3 vWorld;
out vec3 vNormal;
out vec3 vRest;
out vec3 vRestNormal;
flat out int vCloth;
void main() {
  mat4 m = uBones[int(aSkin.x + .5)] * aSkin.z + uBones[int(aSkin.y + .5)] * (1. - aSkin.z);
  vec4 world = m * vec4(aPosition, 1.);
  vWorld = world.xyz + uOffset;
  vNormal = mat3(m) * aNormal;
  vRest = aPosition;
  vRestNormal = aNormal;
  vCloth = int(aSkin.w + .5);
  gl_Position = uView * vec4(vWorld, 1.);
}
