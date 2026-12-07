attribute vec4 aPos;
attribute vec2 aUv;
uniform mat3 uM;
varying vec2 vUv;
void main(){
  vec3 p = uM * vec3(aPos.xy * 0.5, 1.0);
  gl_Position = vec4(p.xy, 0.0, 1.0);
  vUv = aUv;
}
