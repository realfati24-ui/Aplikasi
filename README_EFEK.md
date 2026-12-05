# Paket Efek Jayden Edit

Isi paket:
- **42 efek** (shader GLSL ES 1.0) + thumbnail `fx_<id>.png`
- **12 transisi** + thumbnail `tr_<id>.png`
- **12 stiker** transparan `st_<id>.png`
- **4 overlay** `ov_<id>.png` (latar hitam, pakai blend mode **Screen**)
- `kotlin/EffectCatalog.kt`: daftar semua efek (id, nama Indonesia, kategori) + loader shader
- `preview/`: contact sheet semua gambar

## Pasang ke project
1. Salin isi `res/drawable-nodpi/` ke `app/src/main/res/drawable-nodpi/`
2. Salin folder `assets/shaders/` ke `app/src/main/assets/shaders/`
3. Salin `kotlin/EffectCatalog.kt` ke `app/src/main/java/com/jayden/edit/effects/`

## Pakai di UI
    val fx = EffectCatalog.byCategory(FxCategory.GLITCH)          // daftar efek per tab
    val res = EffectCatalog.drawableRes(context, "fx", "vhs")     // thumbnail (0 jika tidak ada)
    val frag = EffectCatalog.effectFragment(context, "vhs")       // source shader
    val vert = EffectCatalog.vertexShader(context)

## Kontrak shader
Vertex (`common.vert`): attribute `aPos` (vec4), `aUv` (vec2) -> varying `vUv`.

Efek (`fx_*.frag`) uniform:
| uniform | tipe | keterangan |
|---|---|---|
| uTex | sampler2D | frame video/gambar |
| uTime | float | detik (untuk efek `animated = true`) |
| uIntensity | float | 0..1, slider kekuatan efek |
| uRes | vec2 | ukuran frame dalam piksel |

Transisi (`tr_*.frag`): `uTexA`, `uTexB` (sampler2D), `uProgress` (0..1), `uRes`.

Pengaturan tekstur: `GL_CLAMP_TO_EDGE`, filter `GL_LINEAR`. Efek bisa ditumpuk dengan merender
berurutan ke FBO.

## Catatan jujur
- Thumbnail dibuat dengan versi Python dari rumus yang sama dengan shader, jadi tampilannya mewakili hasil aslinya.
  Tapi **shader belum dites di perangkat/emulator Android**. Jika ada satu yang gagal compile di GPU tertentu,
  cek log `glGetShaderInfoLog` dan kabari aku id-nya.
- Kalau renderer app kamu bukan OpenGL ES (mis. Media3 `GlEffect` atau AGSL), shader perlu disesuaikan,
  tapi rumus dan thumbnail tetap bisa dipakai.

---
# TAMBAHAN: 500 Preset Efek

Folder/file baru:
- `assets/presets/presets.json`: 500 preset (id, nama Indonesia, kategori, parameter)
- `assets/shaders/family/fx_*.frag`: 6 shader family (grade, glitch, distort, light, style, blur)
- `res/drawable-nodpi/fxp_<id>.jpg`: 500 thumbnail (dibuat otomatis dari preset)
- `kotlin/PresetCatalog.kt`: loader JSON + kirim uniform ke GL
- `preview/preset_*.png`: contact sheet 500 preset

Kategori: WARNA 260, GLITCH 60, DISTORSI 50, CAHAYA 40, STILISASI 40, BLUR 30, KOMBO 20 (2 layer ditumpuk).

Pakai:
    val list = PresetCatalog.byCategory(ctx, "GLITCH")
    val thumb = PresetCatalog.thumbRes(ctx, list[0])
    val frag  = PresetCatalog.familyFragment(ctx, list[0].layers[0].family)
    // setelah glUseProgram: PresetCatalog.applyUniforms(prog, layer, timeSec, intensity, w, h)

Catatan jujur: 500 preset ini adalah parameter berbeda di atas 6 shader family (bukan 500 algoritma terpisah).
Tampilannya benar-benar berbeda satu sama lain (lihat preview), dan gampang ditambah dengan menambah baris di JSON.
Shader belum dites di perangkat Android.
