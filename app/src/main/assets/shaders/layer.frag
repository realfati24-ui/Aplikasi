#ifdef GL_FRAGMENT_PRECISION_HIGH
precision highp float;
#else
precision mediump float;
#endif
varying vec2 vUv;
uniform sampler2D uTex;     // hasil efek (atau bitmap layer jika tanpa efek)
uniform sampler2D uAlpha;   // bitmap asli layer; alpha-nya dipakai jika layer punya efek
uniform float uOpacity;
uniform float uHasFx;       // 1.0 = uTex hasil efek (rgb lurus), 0.0 = uTex premultiplied asli
void main(){
  vec4 o = texture2D(uAlpha, vUv);
  vec4 t = texture2D(uTex, vUv);
  if (uHasFx > 0.5) {
    float a = o.a * uOpacity;
    gl_FragColor = vec4(t.rgb * a, a);
  } else {
    gl_FragColor = o * uOpacity;
  }
}
