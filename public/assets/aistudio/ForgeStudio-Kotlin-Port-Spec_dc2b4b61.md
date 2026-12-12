# Forge Studio -> Kotlin Port Spec (missing features add karne ke liye)

## 0. AI Studio / Gemini ke liye instructions (pehle ye padho)

Mera Android app **Kotlin (native)** me ban raha hai. Ye document ek purane web-based design editor "Forge Studio" (HTML5 Canvas + JS) ke saare features ki list hai. Mujhe wo features chahiye jo mere app me **abhi nahi hain**.

**SVG library mere app me already add ho chuki hai** (1,317 designs, 7 categories) — usko dobara mat banao, bas ye check karo ki "library se tap karke canvas par image layer add hona" sahi chal raha hai (F-04).

**Kaam ka tareeka (zaroor follow karo):**
1. **Step 1 — Audit:** mera existing project code padho. Neeche ki har feature-ID (F-xx) ke liye table banao: `ID | Feature | Status (✅ done / ⚠ partial / ❌ missing) | Existing file/class`. Abhi koi naya code mat likho.
2. **Step 2 — Plan:** sirf ❌ aur ⚠ items ko neeche ke phases ke hisaab se group karo, aur mujhse pooch lo kaunsa phase pehle.
3. **Step 3 — Build:** ek phase ek baar me. Existing code ko **rewrite mat karo**; jo file badalni ho uski **poori file** do (sirf changed hissa nahi). Comments kam aur chhote. Har phase ke baad risks/issues alag se bata do.
4. Mera existing architecture, naming, UI toolkit (Compose ya Views) aur theme follow karo. UI: **mobile-first, premium (glass/subtle), very rounded corners, light+dark theme, smooth transitions/micro-animations, empty states me friendly message + action button, toast + inline messages**.
5. Jahan kuch unclear ho wahan assumption likh ke aage badho, mujhe bar-bar mat roko.

---

## 1. Android implementation mapping (web -> Kotlin)

| Original (web) | Kotlin / Android equivalent |
|---|---|
| Canvas 2D, offscreen canvases | `android.graphics.Canvas` + `Bitmap` (ARGB_8888); custom `View` ya Compose `Canvas`/`drawIntoCanvas` |
| Per-object "art cache" | `LruCache<String, Bitmap>` (key = layer props hash); memory bachane ke liye recycle/downsample |
| Blend modes (16) | `android.graphics.BlendMode` (API 29+) ya `PorterDuff.Mode` + `ColorMatrix`; hue/saturation/color/luminosity ke liye custom shader/ColorMatrix |
| Gradients linear/radial/conic | `LinearGradient`, `RadialGradient`, `SweepGradient` (multi-stop, up to 10) |
| Pattern fill / texture | `BitmapShader` (REPEAT) + `Matrix` scale |
| Dashed/dotted/squares outlines | `DashPathEffect`, `Paint.Cap` |
| Shadow / glow | offscreen bitmap + `BlurMaskFilter` ya `Paint.setShadowLayer` / `RenderEffect.createBlurEffect` (API 31+) with fallback |
| Image adjust (brightness/contrast/saturation/hue/grayscale/sepia) | `ColorMatrix` / `ColorMatrixColorFilter` |
| Blur (gaussian/motion/radial) | `RenderEffect` (31+) ya custom box-blur on Bitmap; motion/radial = multi-draw accumulation |
| 3D tilt (rotX/rotY) | `android.graphics.Camera` + `Matrix` ya `Matrix.setPolyToPoly` |
| Curved text | `Path` + `Canvas.drawTextOnPath` ya per-character placement on arc |
| Text stroke (multi-borders), inner shadow, emboss | offscreen bitmaps + `PorterDuff.Mode.DST_OUT/DST_IN/SRC_ATOP`, `StaticLayout` for multi-line |
| Boolean ops | bitmap compositing (`DST_OUT`, `DST_IN`, `XOR`, union) then alpha-crop |
| Pointer events / pinch | `MotionEvent` multi-touch, `ScaleGestureDetector` + custom rotate detector |
| IndexedDB (designs, backups) | **Room** ya file-based storage (`filesDir`); thumbnails JPEG |
| localStorage (theme, colours, my shapes, grid prefs) | **DataStore (Preferences)** |
| Fonts (Google Fonts) | Downloadable Fonts (`FontsContractCompat`/Compose GoogleFont provider) ya bundled `res/font`; user font import via `Typeface.createFromFile` |
| PDF export | `android.graphics.pdf.PdfDocument` |
| Download/Share | `MediaStore.Downloads` (folder `Downloads/ForgeStudio`) + `FileProvider` + `Intent.ACTION_SEND` |
| Project file `.forge` | JSON (kotlinx.serialization/Gson) + assets (base64 ya zip); import/export via Storage Access Framework |
| Back button | `OnBackPressedDispatcher` (modal band -> editor se Home -> app exit) |
| Autosave on pause | `onPause`/`onStop` + debounce |

Memory caps jo original me the (follow karo): preview max 2400px, enhance max 3600px, export max 8000px long side, boolean ops 3072–4096px.

---

## 2. Feature list (IDs ke saath)

### A. Home / My designs
- **F-01 Home screen (My designs)**: start screen; grid of cards (thumbnail ~360px JPG, size badge `1080×1080`, name, "time-ago · N layers"), ⋮ menu: **Open / Rename / Duplicate / Delete** (delete confirm). Header: logo, "N designs" count, theme toggle. Empty state: illustration + "Abhi koi design nahi" + button.
- **F-02 New design sheet**: preset cards with aspect preview: Square 1:1 1080×1080, Portrait 4:5 1080×1350, Story 9:16 1080×1920, Landscape 16:9 1920×1080, Banner 3:1 1800×600, A4 1240×1754, Wallpaper 1080×2340, YouTube 1280×720, Poster 3:4 1800×2400; custom W×H (64–4000); optional name; FAB "+" to open.
- **F-03 Relative time** (Just now / N min / N hr / N d / date).
- **F-04 SVG library -> canvas** (library already done): tap = image layer add, SVG ko ~1600px par normalise; tint se recolor; user ki apni SVG upload bhi (EPS/AI unsupported message).

### B. Editor shell
- **F-05 Header**: Home, Undo, Redo, Zoom (shows `1.5×`), Layers, Theme, Project menu, Export. Page pill `▤ Page 1/3`.
- **F-06 Bottom panel + tabs**: collapsible sections bottom sheet (~42% height); tab bar: nothing selected -> `Add | Page`; selected -> `Edit | Copy | Delete | Done`; draw mode -> `Brush | Eraser | Done`.
- **F-07 Contextual tool bar** (horizontal scroll, icon+label) per layer type; tool tap = sirf wahi section dikhao. Extra buttons: Copy, Copy style, Paste style, Send, Lock, Delete, Done.
- **F-08 Undo/Redo** snapshot-based, 70 steps.
- **F-09 Theme toggle** light/dark, saved. Accent gold (`#8a6a2f` light / `#c9a24f` dark) ya mera existing accent.

### C. Page / Canvas
- **F-10 Page size** presets + custom (64–4000).
- **F-11 Background**: Solid · Gradient (linear/radial/conic, angle, up to 10 stops) · Pattern (dots, stripes, diagonal, checker, grid, zigzag; 2 colours + scale) · Photo (cover/contain + fill-behind colour).
- **F-12 Page effects**: Brightness, Contrast, Saturation, Hue, Noise/grain, Vignette (+colour), "apply to everything" toggle, Reset.
- **F-13 Grid & rulers & snap**: show grid, rulers (px labels), snap-to-grid, grid size 10–200.
- **F-14 Zoom/pan**: pinch 1×–8×, drag pan, double-tap reset.
- **F-15 Centre guides**: object canvas centre ke 8px andar aaye to cyan dashed guide + snap.
- **F-16 Checkerboard stage** background, auto fit-to-screen.

### D. Layer system & interaction
- **F-17 Layer types**: text, shape, image, paint, group, merged-image. Common props: `id, type, name, x, y, rot, scale, opacity(0-100), blend, visible, locked, flipX, flipY, rotX, rotY (3D tilt), blendIn`.
- **F-18 Layers panel** (floating overlay): eye toggle, thumbnail, name (tap = select), Open/Ungroup for groups, lock, delete.
- **F-19 Long-press (~380ms) + slide to reorder** layers with haptic + edge auto-scroll.
- **F-20 Transform handles** on selected: rotate (top), scale (bottom-right), delete (top-left), duplicate (bottom-left), lock badge. Drag move; **2-finger pinch = scale+rotate**; rotation snaps 0/45/90/135/180 (±4°); **double-tap text = edit**.
- **F-21 Arrange**: Opacity, 16 blend modes, **"Blend kahan dikhe" (blendIn)** = blend sirf ek chuni hui layer par apply, Position X/Y, Center H/V, Scale (5%–600%), Rotate (-180..180), Flip H/V, Front/Back, Duplicate (+30px offset), Lock, Delete.
- **F-22 Copy style / Paste style** (same type): text, shape, image, group.
- **F-23 Multi-select mode**: select multiple layers; combined bounding box + group rotate/scale handles + move together + pinch; top bar: All · Union · Cut · Intersect · Exclude · Photo in shape · Group · Merge · Send.
- **F-24 Align (6)**: left/centre/right/top/middle/bottom; **Distribute (2)**: even spacing H/V (min 3 layers).
- **F-25 Group / Open group / Exit / Ungroup**: group with padding; "Open" = andar ke layers edit with top bar `Group · N layers [⬅ Exit]`; nested groups; "Bahar" = layer ko group se bahar nikalna; group par outline/shadow/tilt/blur/remove-colour.
- **F-26 Boolean ops (raster)**: Union (single colour), Cut, Intersect, Exclude, **Photo in shape** (clip), **Merge** (flatten; kids saved -> "Open merged layers"/"Unmerge"); result alpha-crop hoke image layer.

### E. Text layer
- **F-27 Text basics**: multi-line text, size 10–700, Bold/Italic/Underline/Strike/ALL CAPS/RTL, align L/C/R, letter spacing -10..80, line height 0.6–2.5, wrap width (0=off, up to 2000).
- **F-28 Curve text** -100..100% (per-letter on arc; Urdu joining toot-ti hai — known limitation).
- **F-29 Fill**: Solid / Gradient (linear/radial/conic, up to 10 stops, angle) / Texture image (tile+scale) / Pattern (6 types).
- **F-30 Borders**: Border 1, 2, 3 + unlimited extra ("+ Add border (N)"), har ek colour + width 1–60, outward stacked.
- **F-31 Box behind text**: fill (same fill options), opacity, padding 0–200, corner radius 0–200.
- **F-32 Outer shadow/glow** + **F-33 Inner shadow**: colour, opacity, offset X/Y, blur.
- **F-34 3D extrude**: depth 1–120, direction 0–360°, colour mode Auto-shaded / Solid / Gradient, darken %.
- **F-35 Emboss/bevel**: intensity, bevel, hardness, light angle, include outline.
- **F-36 Reflection** (gap, length %, strength) **+ fade mask** (top->bottom, from/to %).
- **F-37 3D tilt** (Tilt X/Y -75..75°, perspective).
- **F-38 Fonts**: picker modal with tabs **English · اردو · العربية · System · Mine**, search, live preview in own face.
  - Preloaded (22): Anton, Bangers, Bebas Neue, Black Ops One, Caveat, Cinzel, Creepster, Fredoka, Lobster, Monoton, Noto Naskh Arabic, Noto Nastaliq Urdu, Orbitron, Oswald, Pacifico, Permanent Marker, Playfair Display, Press Start 2P, Righteous, Rubik Mono One, Satisfy, Special Elite.
  - More English: Montserrat, Poppins, Roboto, Raleway, Lato, Merriweather, Archivo Black, Abril Fatface, Dancing Script, Great Vibes, Sacramento, Bungee, Lilita One, Luckiest Guy, Shadows Into Light, Teko, Russo One, Staatliches, Alfa Slab One, Cormorant Garamond.
  - Urdu: Noto Nastaliq Urdu, Gulzar, Lateef, Noto Naskh Arabic, Scheherazade New, Amiri, Aref Ruqaa, Markazi Text.
  - Arabic: Amiri, Cairo, Tajawal, Almarai, Changa, El Messiri, Reem Kufi, Noto Kufi Arabic, Noto Naskh Arabic, Aref Ruqaa, Lalezar, Markazi Text, Rakkas, Katibeh, Mada, Lemonada, Jomhuria, Scheherazade New.
  - System: Impact, Arial Black, Arial, Helvetica, Georgia, Times New Roman, Courier New, Verdana, Trebuchet MS, Comic Sans MS, Palatino, Brush Script MT, Copperplate, Futura + generic families.
  - **Add any Google font by name**; **import font file** (.ttf/.otf/.woff/.woff2) jo project me embed ho; Urdu/Arabic font chunne par RTL auto-on.

### F. Shape layer
- **F-39 13 shapes**: rect, round, ellipse, triangle, diamond, hexagon, star, burst, heart, arrow, bubble, cross, line. Width/height 20–1800, corner radius, **each corner separately** (0–400), star/burst points 3–32 + inner size.
- **F-40 Style presets**: Fill only / Line only / Fill + Line; fill = solid/gradient/texture/pattern.
- **F-41 Outlines**: Border 1 + unlimited extras; colour, width 1–80, style (Solid, Dashed, Long, Dotted, Dash-dot, Squares), gap 0.5–8.
- **F-42 Shadow, tilt, blur, remove colours** on shapes.
- **F-43 Custom shape editor** (full-screen): modes Points (tap add, drag move, tap first = close) / Free (finger draw + RDP simplify); toggles Smooth (Catmull-Rom->Bezier), Closed, Snap (10×10); Undo, Clear, Cancel, Done (min 3 pts closed/2 open); open path = line-only; "Edit points" on existing; **Save to my shapes** (max 40, grid, "Remove…" mode).

### G. Paint
- **F-44 Brush/Eraser**: colour, size 1–200, opacity 5–100; paint layer auto-create / "New layer" / "Clear layer"; live stroke preview then commit on touch-up; paint layer page-to-page bhejne par image layer ban jaye.

### H. Image / Photo tools
- **F-45 Crop** (L/T/R/B 0–85%, anchor-stable, reset).
- **F-46 Remove background** (non-AI): dominant border colour detect -> flood-fill from edges (strength 5–80) -> edge feather; warnings "background nahi mila"/"poori photo hat rahi hai"; max 3000px working.
- **F-47 Adjust**: Brightness, Contrast, Saturation, Hue (-100..100), Grayscale, Sepia (0–100), Reset.
- **F-48 Corners & border**: rounded corners 0–100%, border colour+width.
- **F-49 Outline (unlimited)**: "+ Add outline"; colour + width; mode **Photo shape** (transparent edges follow — Euclidean distance transform, smooth AA, multi-colour rings) ya **Box** (rounded rect + dash styles); image aur group dono par; auto-detect mode.
- **F-50 Repeat as border (frame)**: image canvas ke chaaron kinaron par repeat (mitred corners): thickness 10–500, gap 0–300, flip inside/outside, round-corner radius + per-corner on/off.
- **F-51 Remove colour(s)** (text/shape/image/group): auto **dominant-colour chips** (up to 8), **pick from canvas** (continuous), list of removals each **tolerance 0–100 + edge softness 0–60**, per-item restore, Restore all.
- **F-52 Enhance quality (client-side)**: upscale Keep/2×/3×/4× (stepwise 1.6×), Sharpen (unsharp mask), Reduce noise (edge-preserving), Strong deblur (shock filter, progress), Clean cut-out edges; cap 3600px; **Restore original**.
- **F-53 Tint** (colour overlay, source-atop, strength).
- **F-54 Blur**: Gaussian / Motion (angle) / Radial (Zoom/Spin), amount 1–100%.
- **F-55 Image shadow, 3D tilt**.

### I. Pages
- **F-56 Multi-page**: Page pill -> Pages dialog: thumbnails, Open, **Bring as group**, **As layers**, Rename, Duplicate, Delete, "+ New page".
- **F-57 Send to page** (Copy/Move selected layers to another page).

### J. Colour picker
- **F-58 Custom picker**: HSV wheel + Saturation + Brightness sliders, hex input, RGB readout, **eyedropper from canvas with magnifier loupe** (11×11 zoom, hex label), **saved colours** (auto-save on OK, max 48, delete mode), live preview, Cancel = revert.

### K. Export / project / storage
- **F-59 Export**: **PNG / JPG / WebP / PDF**; long side 64–8000 (presets 1080, 2160, 4096, **5325 default**, 8000); live output size; file name; **Download** (MediaStore `Downloads/ForgeStudio`) + **Share** (FileProvider). Full-res re-render, open group flatten. PDF = current page only (`PdfDocument`).
- **F-60 Project file `.forge`**: JSON with doc + embedded assets + embedded fonts; Save / Open (SAF).
- **F-61 Autosave**: My designs me debounce ~1.2s har change par + app pause par; thumbnail update; persistent storage.
- **F-62 Backups**: auto ~90s (agar change hua) + on pause; rotation **12 auto + 30 manual**; kinds Auto / Manual / **Before change** (restore/open se pehle safety); dialog: Backup now, list (thumb, time, layer count, KB), **Restore** (confirm), **download as .forge**, delete.
- **F-63 Backup & Restore (file)**: "Backup now (.forge)", "Restore from file…", "Backup ALL restore points" (ek badi `.forge`); restore se pehle safety backup.
- **F-64 Project menu**: New design · My designs · Save project file · Open project · Backups.

### L. Android niceties
- **F-65 Back button handling**: modal band -> editor se Home -> Home par exit.
- **F-66 Toasts** (short, bottom) + confirm/prompt dialogs for rename/delete.
- **F-67 Safe-area insets** (notch/gesture bar), haptics for long-press reorder.

---

## 3. Phases (is order me build karwao)

1. **Phase 1 — Core editor**: F-05..F-09, F-10, F-11, F-16, F-17, F-18, F-20, F-21, F-27 (basic), F-39 (basic), image add (F-04), F-59 (PNG/JPG only).
2. **Phase 2 — Storage**: F-01, F-02, F-03, F-60, F-61, F-62, F-63, F-64, F-65.
3. **Phase 3 — Text power**: F-27 (full), F-28..F-38.
4. **Phase 4 — Image tools**: F-45..F-55.
5. **Phase 5 — Advanced layers**: F-19, F-22..F-26, F-12, F-13, F-14, F-15.
6. **Phase 6 — Extras**: F-40..F-44, F-56, F-57, F-58.
7. **Phase 7 — Polish**: F-59 (WebP/PDF/Share), F-66, F-67, performance (LruCache, bitmap downsampling), final audit of F-xx table.

---

## 4. Rendering architecture (reference)

- `Doc { w, h, bg, fx, layers[], fonts[], pages[], currentPage, groupStack }`.
- Har layer -> `renderArt(layer, scale)` offscreen `Bitmap` (text/shape/image/group) -> cache -> main canvas me draw with opacity, blend, shadow, flip, rotate, scale.
- Draw order: background (+page effects) -> layers in order -> (agar "apply to everything" on to effects last me).
- Overlay (selection box, handles, grid, rulers, guides) alag layer/draw pass me.
- Preview resolution cap 2400px; export full-res no-cache render.
- Undo = doc snapshots (JSON) — paint layers ke bitmaps assets ke roop me alag save.

## 5. Known limitations (original app ki)
- Curve text me Urdu/Arabic joining toot-ti hai.
- Remove background AI nahi hai (plain/ek-rang background par best).
- PDF sirf current page.
- Bade bitmap/enhance par phone memory out ho sakti hai — caps follow karo, `OutOfMemoryError` catch karke "lower the size" toast do.
- Google Fonts ko internet chahiye (offline me fallback font).
