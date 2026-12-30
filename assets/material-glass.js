/* ==========================================================================
   VersCall × MaterialGlass WebGL Sandbox (m3e × LG)
   Faithful GLSL port of Rahkeen/MaterialGlass (MIT) AGSL shader & springs:
   - Exact sdRoundedRect, smoothUnion, sceneSDFTint, circular bevel height,
     4-tap normal, Snell refraction (1/1.5), RGB chromatic aberration,
     45° mirrored Fresnel rim lighting.
   - Actor/Reactor spring physics (PressShape 1.12x, 0.75 release threshold,
     neighbor shove k=60 ζ=0.45, travel merge bell 60*4t(1-t), crisp at rest).
   - 4 live interactive VersCall components: FloatingToolbar, CallControls
     (MediaControls), FabMenu, and ButtonGroup.
   ========================================================================== */
(() => {
  "use strict";

  const MAX_SHAPES = 8;

  // Damped harmonic oscillator with sub-stepped semi-implicit Euler for stability at any FPS.
  class Spring {
    constructor(value = 0, stiffness = 380, dampingRatio = 0.85) {
      this.value = value;
      this.target = value;
      this.velocity = 0;
      this.stiffness = stiffness;
      this.dampingRatio = dampingRatio;
    }
    setSpec(stiffness, dampingRatio) {
      this.stiffness = stiffness;
      this.dampingRatio = dampingRatio;
    }
    snapTo(v) {
      this.value = v;
      this.target = v;
      this.velocity = 0;
    }
    step(dt) {
      const k = this.stiffness;
      const c = 2 * this.dampingRatio * Math.sqrt(k);
      const subSteps = 4;
      const h = Math.min(dt, 0.05) / subSteps;
      for (let i = 0; i < subSteps; i++) {
        const force = -k * (this.value - this.target) - c * this.velocity;
        this.velocity += force * h;
        this.value += this.velocity * h;
      }
      if (Math.abs(this.value - this.target) < 0.0005 && Math.abs(this.velocity) < 0.0005) {
        this.value = this.target;
        this.velocity = 0;
      }
    }
    get settled() {
      return this.value === this.target && this.velocity === 0;
    }
  }

  // Exact PressShape formula from MaterialGlass/components/PressShape.kt
  const PRESS_SCALE = 1.12;
  const RELEASE_THRESHOLD = 0.75;
  const CORNER_STEPS = [
    [32, 8], [40, 12], [56, 16], [64, 16], [96, 20], [136, 24],
  ];
  function pressCorner(height) {
    if (height <= CORNER_STEPS[0][0]) return CORNER_STEPS[0][1];
    for (let i = 1; i < CORNER_STEPS.length; i++) {
      const [h1, c1] = CORNER_STEPS[i];
      if (height <= h1) {
        const [h0, c0] = CORNER_STEPS[i - 1];
        return c0 + (c1 - c0) * ((height - h0) / (h1 - h0));
      }
    }
    return CORNER_STEPS[CORNER_STEPS.length - 1][1];
  }
  function pressGrowth(len) {
    return len * (PRESS_SCALE - 1);
  }
  function scaleForPress(p) {
    return 1 + Math.max(0, p) * (PRESS_SCALE - 1);
  }
  function lerp(a, b, t) { return a + (b - a) * t; }
  function clamp(v, lo, hi) { return Math.max(lo, Math.min(hi, v)); }

  // Exact GlassAppearance.sizedFor(height) interpolation
  const SIZED_ANCHORS = [
    [32, 6, 2.5], [40, 8, 3], [56, 12, 4], [96, 20, 6],
  ];
  function sizedFor(base, height) {
    let lo, hi;
    if (height <= SIZED_ANCHORS[0][0]) {
      return {
        ...base,
        bevelWidth: (base.bevelWidth / 20) * SIZED_ANCHORS[0][1],
        extrusion: (base.extrusion / 6) * SIZED_ANCHORS[0][2],
      };
    }
    if (height >= SIZED_ANCHORS[SIZED_ANCHORS.length - 1][0]) {
      lo = SIZED_ANCHORS[SIZED_ANCHORS.length - 2];
      hi = SIZED_ANCHORS[SIZED_ANCHORS.length - 1];
    } else {
      for (let i = 0; i < SIZED_ANCHORS.length - 1; i++) {
        if (height <= SIZED_ANCHORS[i + 1][0]) { lo = SIZED_ANCHORS[i]; hi = SIZED_ANCHORS[i + 1]; break; }
      }
    }
    const t = (height - lo[0]) / (hi[0] - lo[0]);
    return {
      ...base,
      bevelWidth: (base.bevelWidth / 20) * lerp(lo[1], hi[1], t),
      extrusion: (base.extrusion / 6) * lerp(lo[2], hi[2], t),
    };
  }

  function hexToRgb01(hex) {
    const clean = hex.trim().replace("#", "");
    const num = parseInt(clean.length === 3 ? clean.split("").map((c) => c + c).join("") : clean, 16);
    return [((num >> 16) & 255) / 255, ((num >> 8) & 255) / 255, (num & 255) / 255];
  }

  function readThemeTokens() {
    const cs = getComputedStyle(document.documentElement);
    const isDark = document.documentElement.dataset.theme === "dark";
    const get = (name, fallback) => (cs.getPropertyValue(name).trim() || fallback);
    return {
      isDark,
      bg: get("--bg", isDark ? "#0B1F1D" : "#EBF6F4"),
      card: get("--card", isDark ? "#122C29" : "#FFFFFF"),
      container: get("--container", isDark ? "#00574F" : "#BCEEE8"),
      onContainer: get("--on-container", isDark ? "#BDF5EE" : "#003731"),
      primary: get("--primary", isDark ? "#00A595" : "#007A6E"),
      onPrimary: get("--on-primary", isDark ? "#04221E" : "#FFFFFF"),
      dot: get("--dot", isDark ? "rgba(0,196,178,0.40)" : "rgba(0,122,110,0.34)"),
      ink: get("--ink", isDark ? "#F4F7F7" : "#14181F"),
      ink2: get("--ink-2", isDark ? "#B9C8C7" : "#3F4B56"),
    };
  }

  // Exact GLSL port of Rahkeen/MaterialGlass GlassShaderSource
  const VERT_SRC = `
    attribute vec2 aPos;
    varying vec2 vUv;
    void main() {
      vUv = aPos * 0.5 + 0.5;
      gl_Position = vec4(aPos, 0.0, 1.0);
    }
  `;

  const FRAG_SRC = `
    precision highp float;
    uniform sampler2D uBgRaw;
    uniform sampler2D uBgBlur;
    uniform vec2 uRes;
    uniform float uDpr;
    uniform int uCount;
    uniform vec2 uCenters[${MAX_SHAPES}];
    uniform vec2 uHalfSizes[${MAX_SHAPES}];
    uniform vec4 uRadii[${MAX_SHAPES}];
    uniform vec4 uTints[${MAX_SHAPES}];
    uniform float uMerges[${MAX_SHAPES}];

    uniform float uExtrusion;
    uniform float uBevel;
    uniform float uStrength;
    uniform float uAberration;
    uniform float uLightAngle;
    uniform float uFresnelPower;
    uniform float uRimSharpness;
    uniform float uRimStrength;
    uniform float uRimFloor;
    uniform float uShadowAlpha;

    const int MAX_GLASS = ${MAX_SHAPES};
    const float EPS = 2.0;

    float sdRoundedRect(vec2 p, vec2 halfSize, vec4 radii) {
      vec2 side = p.x > 0.0 ? radii.yz : radii.xw;
      float r = p.y > 0.0 ? side.y : side.x;
      r = clamp(r, 0.0, min(halfSize.x, halfSize.y));
      vec2 q = abs(p) - halfSize + r;
      return -(length(max(q, 0.0)) + min(max(q.x, q.y), 0.0) - r);
    }

    float smoothUnion(float a, float b, float k) {
      if (k <= 0.0) return max(a, b);
      float h = clamp(0.5 + 0.5 * (a - b) / k, 0.0, 1.0);
      return mix(b, a, h) + k * h * (1.0 - h);
    }

    float sceneSDF(vec2 pt) {
      float d = -1.0e5;
      float nearest = -1.0e5;
      float nearestMerge = 0.0;
      for (int i = 0; i < MAX_GLASS; i++) {
        if (i >= uCount) break;
        float di = sdRoundedRect(pt - uCenters[i], uHalfSizes[i], uRadii[i]);
        float m = uMerges[i];
        d = smoothUnion(d, di, max(m, nearestMerge));
        if (di > nearest) {
          nearest = di;
          nearestMerge = m;
        }
      }
      return d;
    }

    float sceneSDFTint(vec2 pt, out vec4 tint) {
      float d = -1.0e5;
      float nearest = -1.0e5;
      float nearestMerge = 0.0;
      tint = vec4(0.0);
      for (int i = 0; i < MAX_GLASS; i++) {
        if (i >= uCount) break;
        float di = sdRoundedRect(pt - uCenters[i], uHalfSizes[i], uRadii[i]);
        float m = uMerges[i];
        float k = max(m, nearestMerge);
        float h = k <= 0.0 ? (d > di ? 1.0 : 0.0) : clamp(0.5 + 0.5 * (d - di) / k, 0.0, 1.0);
        tint = mix(uTints[i], tint, h);
        d = smoothUnion(d, di, k);
        if (di > nearest) {
          nearest = di;
          nearestMerge = m;
        }
      }
      return d;
    }

    float sceneHeight(vec2 pt) {
      float d = sceneSDF(pt);
      float t = clamp(d / max(uBevel, 1.0), 0.0, 1.0);
      return uExtrusion * sqrt(max(0.0, 1.0 - (1.0 - t) * (1.0 - t)));
    }

    vec3 sceneNormal(vec2 pt) {
      float hL = sceneHeight(pt - vec2(EPS, 0.0));
      float hR = sceneHeight(pt + vec2(EPS, 0.0));
      float hD = sceneHeight(pt - vec2(0.0, EPS));
      float hU = sceneHeight(pt + vec2(0.0, EPS));
      return normalize(vec3(hL - hR, hD - hU, 2.0 * EPS));
    }

    vec3 sampleBgRaw(vec2 pt) {
      vec2 uv = clamp(vec2(pt.x / uRes.x, pt.y / uRes.y), 0.001, 0.999);
      return texture2D(uBgRaw, uv).rgb;
    }

    vec3 sampleBgBlur(vec2 pt) {
      vec2 uv = clamp(vec2(pt.x / uRes.x, pt.y / uRes.y), 0.001, 0.999);
      return texture2D(uBgBlur, uv).rgb;
    }

    void main() {
      // Physical top-down pixel coordinates matching AGSL/Compose
      vec2 pt = vec2(gl_FragCoord.x, uRes.y - gl_FragCoord.y);
      vec3 bgRaw = sampleBgRaw(pt);

      // Soft contact drop shadow below the glass surface (outside stays razor-sharp!)
      float dShadow = sceneSDF(pt - vec2(0.0, 6.0 * uDpr));
      float shadow = smoothstep(-20.0 * uDpr, 3.0 * uDpr, dShadow) * uShadowAlpha;
      vec3 baseCol = mix(bgRaw, vec3(0.0), shadow);

      vec4 tint;
      float d = sceneSDFTint(pt, tint);
      float aa = 1.0 * uDpr;
      float mask = smoothstep(-aa, aa, d);
      if (mask <= 0.0) {
        gl_FragColor = vec4(baseCol, 1.0);
        return;
      }

      // Past the bevel the surface is flat — skip 4 normal SDF passes (same optimization as GlassShader.kt)
      // Uses blurred backdrop inside the glass while outside background remains crisp.
      if (d > uBevel + EPS) {
        vec3 flatCol = mix(sampleBgBlur(pt), tint.rgb, tint.a);
        gl_FragColor = vec4(mix(baseCol, flatCol, mask), 1.0);
        return;
      }

      vec3 n = sceneNormal(pt);
      vec3 viewDir = vec3(0.0, 0.0, 1.0);
      float eta = 1.0 / 1.5;
      vec3 refracted = refract(viewDir, n, eta);

      vec2 offset = refracted.xy * uStrength;
      vec2 abOffset = refracted.xy * uAberration;
      float r = sampleBgBlur(pt + offset + abOffset).r;
      float g = sampleBgBlur(pt + offset).g;
      float b = sampleBgBlur(pt + offset - abOffset).b;
      vec3 refrCol = vec3(r, g, b);

      vec3 tintedCol = mix(refrCol, tint.rgb, tint.a);

      // Exact mirrored directional Fresnel rim lighting from GlassShader.kt
      float fresnel = pow(max(0.0, 1.0 - dot(n, viewDir)), uFresnelPower);
      vec2 lightDir = vec2(cos(uLightAngle), sin(uLightAngle));
      vec2 rimDir = normalize(n.xy + vec2(1e-5, 0.0));
      float axis = dot(rimDir, lightDir);
      float directional = pow(abs(axis), uRimSharpness);
      float rim = fresnel * (uRimFloor + (1.0 - uRimFloor) * directional) * uRimStrength;
      vec3 lit = clamp(tintedCol + vec3(rim * 0.94), 0.0, 1.0);

      gl_FragColor = vec4(mix(baseCol, lit, mask), 1.0);
    }
  `;

  function compileShader(gl, type, src) {
    const sh = gl.createShader(type);
    gl.shaderSource(sh, src);
    gl.compileShader(sh);
    if (!gl.getShaderParameter(sh, gl.COMPILE_STATUS)) {
      console.warn("MaterialGlass shader error:", gl.getShaderInfoLog(sh));
      return null;
    }
    return sh;
  }

  function drawBackdrop(rawCanvas, blurCanvas, w, h, dpr, mode, blurPx) {
    const pw = Math.max(1, Math.round(w * dpr));
    const ph = Math.max(1, Math.round(h * dpr));
    rawCanvas.width = pw;
    rawCanvas.height = ph;
    blurCanvas.width = pw;
    blurCanvas.height = ph;
    const t = readThemeTokens();
    const rc = rawCanvas.getContext("2d");
    rc.save();
    rc.scale(dpr, dpr);

    rc.fillStyle = t.bg;
    rc.fillRect(0, 0, w, h);

    if (mode === "dots") {
      // Exact calibrated DotGrid from MaterialGlass/scenes/DotGrid.kt (24px apart, crisp theme dots)
      const gA = rc.createRadialGradient(w * 0.14, h * 0.16, 10, w * 0.14, h * 0.16, w * 0.62);
      gA.addColorStop(0, t.primary + (t.isDark ? "55" : "2e"));
      gA.addColorStop(1, "transparent");
      rc.fillStyle = gA;
      rc.fillRect(0, 0, w, h);

      const gB = rc.createRadialGradient(w * 0.88, h * 0.86, 10, w * 0.88, h * 0.86, w * 0.60);
      gB.addColorStop(0, t.isDark ? "rgba(251,146,60,0.22)" : "rgba(234,88,12,0.16)");
      gB.addColorStop(1, "transparent");
      rc.fillStyle = gB;
      rc.fillRect(0, 0, w, h);

      const step = 24;
      const sx = (w / 2) % step;
      const sy = (h / 2) % step;
      rc.fillStyle = t.isDark ? t.primary + "bb" : t.primary + "80";
      for (let y = sy; y < h; y += step) {
        for (let x = sx; x < w; x += step) {
          rc.beginPath();
          rc.arc(x, y, 2.7, 0, Math.PI * 2);
          rc.fill();
        }
      }
      // Crisp horizontal calibration rules make Snell refraction unmistakably obvious
      rc.strokeStyle = t.isDark ? "rgba(255,255,255,0.06)" : "rgba(0,0,0,0.06)";
      rc.lineWidth = 1;
      for (let y = sy; y < h; y += step * 2) {
        rc.beginPath(); rc.moveTo(0, y); rc.lineTo(w, y); rc.stroke();
      }
    } else if (mode === "aurora") {
      // Vivid geometric color scene showcasing bevel refraction & RGB chromatic fringing
      const bgGrad = rc.createLinearGradient(0, 0, w, h);
      if (t.isDark) {
        bgGrad.addColorStop(0, "#0F172A");
        bgGrad.addColorStop(0.45, "#1E1B4B");
        bgGrad.addColorStop(1, "#042F2E");
      } else {
        bgGrad.addColorStop(0, "#CCFBF1");
        bgGrad.addColorStop(0.5, "#E0E7FF");
        bgGrad.addColorStop(1, "#FFEDD5");
      }
      rc.fillStyle = bgGrad;
      rc.fillRect(0, 0, w, h);

      const orbs = t.isDark
        ? [[0.2, 0.28, 170, "#2DD4BF"], [0.55, 0.6, 210, "#A855F7"], [0.82, 0.25, 160, "#FB923C"], [0.76, 0.78, 150, "#F43F5E"]]
        : [[0.2, 0.28, 180, "#14B8A6"], [0.55, 0.58, 220, "#6366F1"], [0.82, 0.26, 170, "#F97316"], [0.75, 0.78, 150, "#EC4899"]];
      orbs.forEach(([ox, oy, rad, col]) => {
        const g = rc.createRadialGradient(w * ox, h * oy, 12, w * ox, h * oy, rad);
        g.addColorStop(0, col);
        g.addColorStop(1, col + "00");
        rc.fillStyle = g;
        rc.beginPath(); rc.arc(w * ox, h * oy, rad, 0, Math.PI * 2); rc.fill();
      });

      // High-contrast diagonal stripes for visible bending through glass edges
      rc.save();
      rc.globalAlpha = t.isDark ? 0.24 : 0.22;
      rc.fillStyle = t.isDark ? "#FFFFFF" : "#0F172A";
      for (let x = -h; x < w + h; x += 42) {
        rc.beginPath();
        rc.moveTo(x, 0); rc.lineTo(x + 12, 0); rc.lineTo(x + 12 - h * 0.5, h); rc.lineTo(x - h * 0.5, h);
        rc.closePath(); rc.fill();
      }
      rc.restore();
    } else {
      // Realistic VersCall Recents / Contacts list behind the floating glass!
      rc.fillStyle = t.bg;
      rc.fillRect(0, 0, w, h);
      const rows = [
        ["AS", "Amit Sharma", "+91 98765 43210 · 2m ago", "#E91E63"],
        ["JC", "Jio Care", "1800 896 9999 · HD Voice", "#00897B"],
        ["PV", "Pooja Verma", "91234 56789 · 14m ago", "#EF5350"],
        ["DC", "Demo Contact", "90001 23456 · O(1) Rust", "#1E88E5"],
        ["AF", "AirFiber ONT", "192.168.29.1 · TLS 5068", "#8E24AA"],
      ];
      const pad = Math.max(18, (w - 460) / 2);
      const cardW = Math.min(460, w - 36);
      let y = 26;
      rows.forEach(([ini, name, sub, col]) => {
        rc.fillStyle = t.card;
        rc.beginPath();
        if (rc.roundRect) rc.roundRect(pad, y, cardW, 60, 20);
        else rc.rect(pad, y, cardW, 60);
        rc.fill();

        rc.fillStyle = col;
        rc.beginPath(); rc.arc(pad + 32, y + 30, 19, 0, Math.PI * 2); rc.fill();
        rc.fillStyle = "#FFFFFF";
        rc.font = "700 13px Outfit, sans-serif";
        rc.textAlign = "center";
        rc.textBaseline = "middle";
        rc.fillText(ini, pad + 32, y + 30);

        rc.textAlign = "left";
        rc.fillStyle = t.ink;
        rc.font = "700 14.5px Outfit, sans-serif";
        rc.fillText(name, pad + 64, y + 23);
        rc.fillStyle = t.ink2;
        rc.font = "500 11.5px JetBrains Mono, monospace";
        rc.fillText(sub, pad + 64, y + 42);
        y += 70;
      });
    }

    rc.restore();

    // Produce blurred glass-only backdrop texture (0 per-frame GPU blur cost; outside stays crisp!)
    const bc = blurCanvas.getContext("2d");
    bc.clearRect(0, 0, pw, ph);
    if (blurPx > 0.05 && typeof bc.filter === "string") {
      bc.filter = `blur(${(blurPx * dpr).toFixed(2)}px)`;
      bc.drawImage(rawCanvas, 0, 0);
      bc.filter = "none";
    } else {
      bc.drawImage(rawCanvas, 0, 0);
    }
  }

  // Minimal consistent 2px SVG icons (matching pro-rules.md)
  const ICONS = {
    dial: `<svg viewBox="0 0 24 24" fill="currentColor" aria-hidden="true"><circle cx="6" cy="5" r="2"/><circle cx="12" cy="5" r="2"/><circle cx="18" cy="5" r="2"/><circle cx="6" cy="11" r="2"/><circle cx="12" cy="11" r="2"/><circle cx="18" cy="11" r="2"/><circle cx="12" cy="17" r="2"/></svg>`,
    recents: `<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" aria-hidden="true"><circle cx="12" cy="12" r="9"/><polyline points="12 7 12 12 15 15"/></svg>`,
    contacts: `<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" aria-hidden="true"><path d="M20 21v-2a4 4 0 0 0-4-4H8a4 4 0 0 0-4 4v2"/><circle cx="12" cy="7" r="4"/></svg>`,
    doctor: `<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" aria-hidden="true"><path d="M12 22s8-4 8-10V5l-8-3-8 3v7c0 6 8 10 8 10z"/></svg>`,
    call: `<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true"><path d="M22 16.92v3a2 2 0 0 1-2.18 2 19.79 19.79 0 0 1-8.63-3.07 19.5 19.5 0 0 1-6-6 19.79 19.79 0 0 1-3.07-8.67A2 2 0 0 1 4.11 2h3a2 2 0 0 1 2 1.72 12.84 12.84 0 0 0 .7 2.81 2 2 0 0 1-.45 2.11L8.09 9.91a16 16 0 0 0 6 6l1.27-1.27a2 2 0 0 1 2.11-.45 12.84 12.84 0 0 0 2.81.7A2 2 0 0 1 22 16.92z"/></svg>`,
    mic: `<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" aria-hidden="true"><path d="M12 1a3 3 0 0 0-3 3v8a3 3 0 0 0 6 0V4a3 3 0 0 0-3-3z"/><path d="M19 10v2a7 7 0 0 1-14 0v-2"/><line x1="12" y1="19" x2="12" y2="23"/></svg>`,
    speaker: `<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" aria-hidden="true"><polygon points="11 5 6 9 2 9 2 15 6 15 11 19 11 5"/><path d="M15.54 8.46a5 5 0 0 1 0 7.07"/><path d="M19.07 4.93a10 10 0 0 1 0 14.14"/></svg>`,
    video: `<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" aria-hidden="true"><polygon points="23 7 16 12 23 17 23 7"/><rect x="1" y="5" width="15" height="14" rx="2"/></svg>`,
    plus: `<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.4" stroke-linecap="round" aria-hidden="true"><line x1="12" y1="5" x2="12" y2="19"/><line x1="5" y1="12" x2="19" y2="12"/></svg>`,
    wifi: `<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" aria-hidden="true"><path d="M5 12.55a11 11 0 0 1 14.08 0"/><path d="M1.42 9a16 16 0 0 1 21.16 0"/><path d="M8.53 16.11a6 6 0 0 1 6.95 0"/><circle cx="12" cy="20" r="1"/></svg>`,
    rec: `<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" aria-hidden="true"><circle cx="12" cy="12" r="8"/><circle cx="12" cy="12" r="3" fill="currentColor"/></svg>`,
    dnd: `<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" aria-hidden="true"><circle cx="12" cy="12" r="9"/><line x1="8" y1="12" x2="16" y2="12"/></svg>`,
    hd: `<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" aria-hidden="true"><path d="M4 12h3l2-5 4 10 2-5h5"/></svg>`,
    sip: `<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" aria-hidden="true"><rect x="3" y="4" width="18" height="6" rx="2"/><rect x="3" y="14" width="18" height="6" rx="2"/></svg>`,
  };

  function initMaterialGlassLab() {
    const stage = document.getElementById("mg-stage");
    const canvas = document.getElementById("mg-canvas");
    const overlay = document.getElementById("mg-overlay");
    if (!stage || !canvas || !overlay) return;

    const statusEl = document.getElementById("mg-status");
    const gl = canvas.getContext("webgl", { alpha: false, antialias: false, premultipliedAlpha: false })
      || canvas.getContext("experimental-webgl", { alpha: false });
    if (!gl) {
      stage.classList.add("mg-no-webgl");
      if (statusEl) statusEl.textContent = "WebGL unavailable — CSS glass fallback active";
      return;
    }

    const vs = compileShader(gl, gl.VERTEX_SHADER, VERT_SRC);
    const fs = compileShader(gl, gl.FRAGMENT_SHADER, FRAG_SRC);
    if (!vs || !fs) return;
    const prog = gl.createProgram();
    gl.attachShader(prog, vs);
    gl.attachShader(prog, fs);
    gl.linkProgram(prog);
    if (!gl.getProgramParameter(prog, gl.LINK_STATUS)) return;
    gl.useProgram(prog);

    const buf = gl.createBuffer();
    gl.bindBuffer(gl.ARRAY_BUFFER, buf);
    gl.bufferData(gl.ARRAY_BUFFER, new Float32Array([-1, -1, 1, -1, -1, 1, 1, 1]), gl.STATIC_DRAW);
    const aPos = gl.getAttribLocation(prog, "aPos");
    gl.enableVertexAttribArray(aPos);
    gl.vertexAttribPointer(aPos, 2, gl.FLOAT, false, 0, 0);

    function makeTex() {
      const t = gl.createTexture();
      gl.bindTexture(gl.TEXTURE_2D, t);
      gl.texParameteri(gl.TEXTURE_2D, gl.TEXTURE_WRAP_S, gl.CLAMP_TO_EDGE);
      gl.texParameteri(gl.TEXTURE_2D, gl.TEXTURE_WRAP_T, gl.CLAMP_TO_EDGE);
      gl.texParameteri(gl.TEXTURE_2D, gl.TEXTURE_MIN_FILTER, gl.LINEAR);
      gl.texParameteri(gl.TEXTURE_2D, gl.TEXTURE_MAG_FILTER, gl.LINEAR);
      return t;
    }
    const texRaw = makeTex();
    const texBlur = makeTex();

    const U = {
      uBgRaw: gl.getUniformLocation(prog, "uBgRaw"),
      uBgBlur: gl.getUniformLocation(prog, "uBgBlur"),
      uRes: gl.getUniformLocation(prog, "uRes"),
      uDpr: gl.getUniformLocation(prog, "uDpr"),
      uCount: gl.getUniformLocation(prog, "uCount"),
      uCenters: gl.getUniformLocation(prog, "uCenters"),
      uHalfSizes: gl.getUniformLocation(prog, "uHalfSizes"),
      uRadii: gl.getUniformLocation(prog, "uRadii"),
      uTints: gl.getUniformLocation(prog, "uTints"),
      uMerges: gl.getUniformLocation(prog, "uMerges"),
      uExtrusion: gl.getUniformLocation(prog, "uExtrusion"),
      uBevel: gl.getUniformLocation(prog, "uBevel"),
      uStrength: gl.getUniformLocation(prog, "uStrength"),
      uAberration: gl.getUniformLocation(prog, "uAberration"),
      uLightAngle: gl.getUniformLocation(prog, "uLightAngle"),
      uFresnelPower: gl.getUniformLocation(prog, "uFresnelPower"),
      uRimSharpness: gl.getUniformLocation(prog, "uRimSharpness"),
      uRimStrength: gl.getUniformLocation(prog, "uRimStrength"),
      uRimFloor: gl.getUniformLocation(prog, "uRimFloor"),
      uShadowAlpha: gl.getUniformLocation(prog, "uShadowAlpha"),
    };

    const centersBuf = new Float32Array(MAX_SHAPES * 2);
    const halfBuf = new Float32Array(MAX_SHAPES * 2);
    const radiiBuf = new Float32Array(MAX_SHAPES * 4);
    const tintsBuf = new Float32Array(MAX_SHAPES * 4);
    const mergesBuf = new Float32Array(MAX_SHAPES);

    // Live appearance state mirroring GlassAppearance.kt defaults
    const cfg = {
      scene: "toolbar",       // toolbar | call | fab | group
      backdrop: "dots",       // dots | aurora | list
      bevelWidth: 20,
      extrusion: 6,
      strength: 100,
      aberration: 32,
      blurRadius: 2,
      tintAlpha: 0.72,
    };

    const reducedMotionMq = window.matchMedia ? window.matchMedia("(prefers-reduced-motion: reduce)") : null;
    let reducedMotion = Boolean(reducedMotionMq && reducedMotionMq.matches);
    if (reducedMotionMq) {
      const onMotionChange = (ev) => { reducedMotion = ev.matches; wake(); };
      if (reducedMotionMq.addEventListener) reducedMotionMq.addEventListener("change", onMotionChange);
      else if (reducedMotionMq.addListener) reducedMotionMq.addListener(onMotionChange);
    }

    let width = 720, height = 380, dpr = Math.min(window.devicePixelRatio || 1, 2);
    let bgDirty = true;
    let needsRender = true;
    let rafId = 0;
    const rawCanvas = document.createElement("canvas");
    const blurCanvas = document.createElement("canvas");
    let tokens = readThemeTokens();

    function wake() {
      needsRender = true;
      if (!rafId) {
        lastTs = performance.now();
        rafId = requestAnimationFrame(frame);
      }
    }

    function stepSpring(sp, dt) {
      if (reducedMotion) { sp.snapTo(sp.target); return; }
      sp.step(dt);
    }

    function resize() {
      const r = stage.getBoundingClientRect();
      width = Math.max(300, Math.round(r.width));
      height = Math.max(300, Math.round(r.height));
      dpr = Math.min(window.devicePixelRatio || 1, 2);
      canvas.width = Math.round(width * dpr);
      canvas.height = Math.round(height * dpr);
      gl.viewport(0, 0, canvas.width, canvas.height);
      bgDirty = true;
      wake();
    }

    function uploadBackdrop() {
      tokens = readThemeTokens();
      drawBackdrop(rawCanvas, blurCanvas, width, height, dpr, cfg.backdrop, cfg.blurRadius);
      gl.activeTexture(gl.TEXTURE0);
      gl.bindTexture(gl.TEXTURE_2D, texRaw);
      gl.texImage2D(gl.TEXTURE_2D, 0, gl.RGBA, gl.RGBA, gl.UNSIGNED_BYTE, rawCanvas);
      gl.activeTexture(gl.TEXTURE1);
      gl.bindTexture(gl.TEXTURE_2D, texBlur);
      gl.texImage2D(gl.TEXTURE_2D, 0, gl.RGBA, gl.RGBA, gl.UNSIGNED_BYTE, blurCanvas);
      bgDirty = false;
    }

    // ------------------------------------------------------------ PressHelper (0.75 threshold!)
    function makePressPair() {
      return {
        press: new Spring(0, 380, 0.85),
        shove: new Spring(0, 60, 0.45),
        squish: new Spring(0, 760, 0.86),
        held: false,
        pendingRelease: false,
        down() {
          this.held = true;
          this.pendingRelease = false;
          this.press.target = 1;
          this.shove.target = 1;
          this.squish.target = 1;
          wake();
        },
        up() {
          this.held = false;
          if (reducedMotion || this.press.value > RELEASE_THRESHOLD) {
            this.press.target = 0;
            this.shove.target = 0;
            this.squish.target = 0;
            this.pendingRelease = false;
          } else {
            this.pendingRelease = true;
          }
          wake();
        },
        step(dt) {
          stepSpring(this.press, dt);
          stepSpring(this.shove, dt);
          stepSpring(this.squish, dt);
          if (this.pendingRelease && this.press.value > RELEASE_THRESHOLD) {
            this.press.target = 0;
            this.shove.target = 0;
            this.squish.target = 0;
            this.pendingRelease = false;
          }
        },
        get settled() {
          return this.press.settled && this.shove.settled && this.squish.settled && !this.pendingRelease;
        },
      };
    }

    // ------------------------------------------------------------ Scene 1: FloatingToolbar
    const toolbarState = {
      selected: 0,
      showFab: true,
      expansion: new Spring(1, 120, 0.62),
      fabPress: makePressPair(),
      itemWidths: [new Spring(72, 380, 0.8), new Spring(48, 380, 0.8), new Spring(48, 380, 0.8), new Spring(48, 380, 0.8)],
      selLeft: new Spring(0, 700, 0.7),
      selRight: new Spring(72, 300, 0.8),
      initialized: false,
      select(idx) {
        const prev = this.selected;
        this.selected = idx;
        this.itemWidths.forEach((sp, i) => { sp.target = i === idx ? 72 : 48; });
        const goingRight = idx >= prev;
        this.selLeft.setSpec(goingRight ? 300 : 700, goingRight ? 0.8 : 0.7);
        this.selRight.setSpec(goingRight ? 700 : 300, goingRight ? 0.7 : 0.8);
        wake();
      },
      toggleFab() {
        this.showFab = !this.showFab;
        this.expansion.setSpec(120, this.showFab ? 0.62 : 1.0);
        this.expansion.target = this.showFab ? 1 : 0;
        wake();
      },
    };

    // ------------------------------------------------------------ Scene 2: CallControls (MediaControls)
    const callState = {
      active: false,
      expansion: new Spring(0, 120, 0.62),
      colorMix: new Spring(0, 320, 0.9),
      leftPress: makePressPair(),
      playPress: makePressPair(),
      rightPress: makePressPair(),
      muted: false,
      speaker: false,
      toggle() {
        this.active = !this.active;
        this.expansion.setSpec(120, this.active ? 0.62 : 1.0);
        this.expansion.target = this.active ? 1 : 0;
        this.colorMix.target = this.active ? 1 : 0;
        wake();
      },
    };

    // ------------------------------------------------------------ Scene 3: FabMenu (4 items beading out!)
    const FAB_ITEMS = [
      { id: "jio", label: "JioFiber", icon: "wifi" },
      { id: "airtel", label: "Airtel", icon: "call" },
      { id: "bsnl", label: "BSNL", icon: "sip" },
      { id: "sip", label: "Custom SIP", icon: "plus" },
    ];
    const fabState = {
      expanded: false,
      checked: new Spring(0, 120, 0.62),
      fabPress: makePressPair(),
      exps: FAB_ITEMS.map(() => new Spring(0, 120, 0.62)),
      presses: FAB_ITEMS.map(() => makePressPair()),
      timers: [],
      toggle() {
        this.expanded = !this.expanded;
        this.timers.forEach((id) => clearTimeout(id));
        this.timers = [];
        const target = this.expanded ? 1 : 0;
        const damp = this.expanded ? 0.62 : 1.0;
        this.checked.setSpec(120, damp);
        this.checked.target = target;
        const n = FAB_ITEMS.length;
        this.exps.forEach((sp, i) => {
          sp.setSpec(120, damp);
          const order = this.expanded ? i : (n - 1 - i);
          const waiting = Math.abs(sp.value - (1 - target)) < 0.05;
          if (!reducedMotion && waiting && order > 0) {
            this.timers.push(setTimeout(() => { sp.target = target; wake(); }, order * 40));
          } else {
            sp.target = target;
          }
        });
        wake();
      },
    };

    // ------------------------------------------------------------ Scene 4: ButtonGroup (Connected Toggles)
    const GROUP_ITEMS = [
      { id: "hd", label: "HD", icon: "hd", active: true },
      { id: "video", label: "Video", icon: "video", active: false },
      { id: "rec", label: "Rec", icon: "rec", active: false },
      { id: "dnd", label: "DND", icon: "dnd", active: false },
    ];
    const groupState = {
      presses: GROUP_ITEMS.map(() => makePressPair()),
      activeMix: GROUP_ITEMS.map((it) => new Spring(it.active ? 1 : 0, 500, 0.85)),
      toggle(i) {
        GROUP_ITEMS[i].active = !GROUP_ITEMS[i].active;
        this.activeMix[i].target = GROUP_ITEMS[i].active ? 1 : 0;
        wake();
      },
    };

    // Helper: create & bind interactive HTML overlay controls (rebuilt only on scene switch)
    let nodes = [];
    function clearOverlay() {
      overlay.innerHTML = "";
      nodes = [];
    }
    function makeBtn(cls, html, label, onPress, onRelease, onClick) {
      const b = document.createElement("button");
      b.type = "button";
      b.className = "mg-hit " + cls;
      b.innerHTML = html;
      b.setAttribute("aria-label", label);
      if (onPress) {
        b.addEventListener("pointerdown", (e) => {
          if (e.button !== 0 && e.pointerType === "mouse") return;
          b.setPointerCapture?.(e.pointerId);
          onPress(e);
        });
      }
      if (onRelease) {
        b.addEventListener("pointerup", (e) => onRelease(e, true));
        b.addEventListener("pointercancel", (e) => onRelease(e, false));
      }
      if (onClick) b.addEventListener("click", onClick);
      overlay.appendChild(b);
      return b;
    }

    let selIndicator = null;
    let sceneToggleBtn = null;

    function buildSceneOverlay() {
      clearOverlay();
      selIndicator = null;
      if (cfg.scene === "toolbar") {
        const tabs = [
          ["Dial", "dial"], ["Recents", "recents"], ["Contacts", "contacts"], ["Doctor", "doctor"],
        ];
        selIndicator = document.createElement("div");
        selIndicator.className = "mg-sel-pill";
        overlay.appendChild(selIndicator);
        tabs.forEach(([lbl, ic], i) => {
          const b = makeBtn("mg-tb-item", ICONS[ic], lbl, null, null, () => {
            toolbarState.select(i);
            nodes.slice(0, 4).forEach((el, j) => el.setAttribute("aria-pressed", String(j === i)));
            updateStatus(`FloatingToolbar · ${lbl} selected (dual-spring pill stretch)`);
          });
          b.setAttribute("aria-pressed", String(i === toolbarState.selected));
          nodes.push(b);
        });
        const fab = makeBtn(
          "mg-icon-btn",
          ICONS.call,
          "Call action FAB",
          () => toolbarState.fabPress.down(),
          () => toolbarState.fabPress.up(),
          () => { updateStatus("FAB pressed — 1.12× actor growth, pill shoved (k=60, ζ=0.45)"); },
        );
        nodes.push(fab);
        sceneToggleBtn = document.getElementById("mg-action-btn");
        if (sceneToggleBtn) sceneToggleBtn.textContent = toolbarState.showFab ? "Tuck Call FAB" : "Pop Out Call FAB";
        updateStatus("FloatingToolbar · crisp at rest (0 merge), gooey 4t(1-t) bridge mid-flight");
      } else if (cfg.scene === "call") {
        const left = makeBtn("mg-icon-btn", ICONS.mic, "Mute toggle",
          () => callState.leftPress.down(),
          () => callState.leftPress.up(),
          () => {
            callState.muted = !callState.muted;
            left.setAttribute("aria-pressed", String(callState.muted));
            wake();
            updateStatus(callState.muted ? "CallControls · Muted" : "CallControls · Mic live");
          });
        left.setAttribute("aria-pressed", String(callState.muted));
        const play = makeBtn("mg-icon-btn mg-hero-btn", ICONS.call, "Toggle active call controls",
          () => callState.playPress.down(),
          () => callState.playPress.up(),
          () => {
            callState.toggle();
            play.setAttribute("aria-expanded", String(callState.active));
            if (sceneToggleBtn) sceneToggleBtn.textContent = callState.active ? "Collapse Satellites" : "Expand Call Controls";
            updateStatus(callState.active ? "CallControls · Active — satellites beaded out!" : "CallControls · Collapsing smoothly (no bounce)");
          });
        play.setAttribute("aria-expanded", String(callState.active));
        const right = makeBtn("mg-icon-btn", ICONS.speaker, "Speaker toggle",
          () => callState.rightPress.down(),
          () => callState.rightPress.up(),
          () => {
            callState.speaker = !callState.speaker;
            right.setAttribute("aria-pressed", String(callState.speaker));
            wake();
            updateStatus(callState.speaker ? "CallControls · Speakerphone" : "CallControls · Earpiece");
          });
        right.setAttribute("aria-pressed", String(callState.speaker));
        nodes.push(left, play, right);
        sceneToggleBtn = document.getElementById("mg-action-btn");
        if (sceneToggleBtn) sceneToggleBtn.textContent = callState.active ? "Collapse Satellites" : "Expand Call Controls";
        updateStatus("CallControls · tap the center Call pill to shoot out Mute & Speaker");
      } else if (cfg.scene === "fab") {
        FAB_ITEMS.forEach((item, i) => {
          const b = makeBtn(
            "mg-fab-item",
            `${ICONS[item.icon]}<span>${item.label}</span>`,
            item.label,
            () => fabState.presses[i].down(),
            () => fabState.presses[i].up(),
            () => {
              updateStatus(`FabMenu · picked ${item.label}`);
              fabState.toggle();
              if (sceneToggleBtn) sceneToggleBtn.textContent = fabState.expanded ? "Close Bead Menu" : "Open Bead Menu";
            },
          );
          nodes.push(b);
        });
        const fab = makeBtn(
          "mg-icon-btn",
          `<span class="mg-rot">${ICONS.plus}</span>`,
          "Toggle provider FAB menu",
          () => fabState.fabPress.down(),
          () => fabState.fabPress.up(),
          () => {
            fabState.toggle();
            fab.setAttribute("aria-expanded", String(fabState.expanded));
            if (sceneToggleBtn) sceneToggleBtn.textContent = fabState.expanded ? "Close Bead Menu" : "Open Bead Menu";
            updateStatus(fabState.expanded ? "FabMenu · staggered 40ms circle→pill unroll!" : "FabMenu · collapsing top-first into FAB");
          },
        );
        fab.setAttribute("aria-expanded", String(fabState.expanded));
        nodes.push(fab);
        sceneToggleBtn = document.getElementById("mg-action-btn");
        if (sceneToggleBtn) sceneToggleBtn.textContent = fabState.expanded ? "Close Bead Menu" : "Open Bead Menu";
        updateStatus("FabMenu · tap + to bead out JioFiber, Airtel, BSNL & Custom SIP");
      } else {
        GROUP_ITEMS.forEach((item, i) => {
          const b = makeBtn(
            "mg-grp-item",
            `${ICONS[item.icon]}<span>${item.label}</span>`,
            item.label,
            () => groupState.presses[i].down(),
            () => groupState.presses[i].up(),
            () => {
              groupState.toggle(i);
              b.setAttribute("aria-pressed", String(GROUP_ITEMS[i].active));
              updateStatus(`ButtonGroup · ${item.label} ${GROUP_ITEMS[i].active ? "ON (pill)" : "OFF (connected)"}`);
            },
          );
          b.setAttribute("aria-pressed", String(item.active));
          nodes.push(b);
        });
        sceneToggleBtn = document.getElementById("mg-action-btn");
        if (sceneToggleBtn) sceneToggleBtn.textContent = "Pulse All Toggles";
        updateStatus("ButtonGroup · inner corners morph from 8dp → 16dp pressed → 28dp active pill");
      }
    }

    function updateStatus(msg) {
      if (statusEl) statusEl.textContent = msg;
    }

    function placeNode(el, cx, cy, w, h, color, alpha = 1, rotDeg = 0) {
      el.style.width = `${Math.max(0, w)}px`;
      el.style.height = `${Math.max(0, h)}px`;
      el.style.transform = `translate(${cx - w / 2}px, ${cy - h / 2}px)${rotDeg ? ` rotate(${rotDeg}deg)` : ""}`;
      el.style.color = color;
      el.style.opacity = String(clamp(alpha, 0, 1));
      el.style.pointerEvents = alpha > 0.25 ? "auto" : "none";
    }

    function pushShape(shapes, cx, cy, w, h, radii, rgb, alpha, merge) {
      if (shapes.length >= MAX_SHAPES || w <= 0.5 || h <= 0.5) return;
      shapes.push({
        cx, cy, hw: w / 2, hh: h / 2,
        r: Array.isArray(radii) ? radii : [radii, radii, radii, radii],
        rgb, a: alpha, merge: Math.max(0, merge),
      });
    }

    let lastTs = performance.now();
    function frame(ts) {
      rafId = 0;
      const dt = Math.min(0.05, Math.max(0.001, (ts - lastTs) / 1000));
      lastTs = ts;
      if (bgDirty) uploadBackdrop();
      let activeAnim = false;

      const cRgb = hexToRgb01(tokens.container);
      const pRgb = hexToRgb01(tokens.primary);
      const mixRgb = (a, b, t) => [lerp(a[0], b[0], t), lerp(a[1], b[1], t), lerp(a[2], b[2], t)];
      const shapes = [];
      let refHeight = 56;
      const midY = height / 2;
      const midX = width / 2;

      if (cfg.scene === "toolbar") {
        refHeight = 56;
        stepSpring(toolbarState.expansion, dt);
        toolbarState.fabPress.step(dt);
        toolbarState.itemWidths.forEach((sp) => stepSpring(sp, dt));

        const e = toolbarState.expansion.value;
        const collapse = 1 - e;
        const p = Math.max(0, toolbarState.fabPress.press.value);
        const s = toolbarState.fabPress.shove.value; // unclamped reactor!
        const fabSz = 56, pillH = 64, pad = 4, gap = 8;
        const totalItemW = toolbarState.itemWidths.reduce((a, sp) => a + sp.value, 0);
        const basePillW = totalItemW + pad * 2;
        const fabHalfGrow = pressGrowth(fabSz) / 2;
        const pillRightDelta = s * fabHalfGrow;
        const pillW = Math.max(80, basePillW - pillRightDelta);

        const totalRestW = basePillW + e * (gap + fabSz);
        const pillLeft = midX - totalRestW / 2;
        const pillCx = pillLeft + pillW / 2;

        // FAB emerges from behind trailing end of pill (travel merge bell 60*4t(1-t))
        const shrink = clamp((collapse - 0.35) / 0.65, 0, 1);
        const travel = clamp(4 * e * collapse, 0, 1);
        const fabScale = Math.max(0, 1 - shrink);
        const fabRestRight = pillLeft + basePillW + e * (gap + fabSz);
        const fabCx = fabRestRight - fabSz / 2;
        const fabDrawSz = (fabSz + p * fabHalfGrow * 2) * fabScale;
        const fabCorner = lerp(16, pressCorner(fabSz), clamp(toolbarState.fabPress.squish.value, 0, 1)) * fabScale;
        const fabAlpha = clamp(1 - collapse / 0.2, 0, 1);

        pushShape(shapes, pillCx, midY, pillW, pillH, pillH / 2, cRgb, cfg.tintAlpha, 0);
        if (fabDrawSz > 1) {
          pushShape(shapes, fabCx, midY, fabDrawSz, fabDrawSz, fabCorner, pRgb, Math.max(cfg.tintAlpha, 0.86), 58 * travel);
        }

        // Dual-spring selection indicator bounds
        let curX = pillLeft + pad;
        let selTargetL = curX, selTargetR = curX + 72;
        const itemBounds = [];
        for (let i = 0; i < 4; i++) {
          const w = toolbarState.itemWidths[i].value;
          itemBounds.push([curX, curX + w]);
          if (i === toolbarState.selected) { selTargetL = curX; selTargetR = curX + w; }
          curX += w;
        }
        if (!toolbarState.initialized) {
          toolbarState.selLeft.snapTo(selTargetL - pillLeft);
          toolbarState.selRight.snapTo(selTargetR - pillLeft);
          toolbarState.initialized = true;
        } else {
          toolbarState.selLeft.target = selTargetL - pillLeft;
          toolbarState.selRight.target = selTargetR - pillLeft;
          stepSpring(toolbarState.selLeft, dt);
          stepSpring(toolbarState.selRight, dt);
        }
        activeAnim = !toolbarState.expansion.settled
          || !toolbarState.fabPress.settled
          || toolbarState.itemWidths.some((sp) => !sp.settled)
          || !toolbarState.selLeft.settled
          || !toolbarState.selRight.settled;
        const sl = pillLeft + toolbarState.selLeft.value;
        const sr = pillLeft + toolbarState.selRight.value;
        if (selIndicator) {
          const clippedL = Math.max(pillLeft + pad, sl);
          const clippedR = Math.min(pillLeft + pillW - pad, sr);
          selIndicator.style.background = tokens.primary;
          selIndicator.style.width = `${Math.max(0, clippedR - clippedL)}px`;
          selIndicator.style.height = "56px";
          selIndicator.style.transform = `translate(${clippedL}px, ${midY - 28}px)`;
        }
        for (let i = 0; i < 4; i++) {
          const [l, r] = itemBounds[i];
          const overlap = Math.min(r, sr) - Math.max(l, sl);
          const cov = clamp(overlap / Math.max(1, r - l), 0, 1);
          placeNode(nodes[i], (l + r) / 2, midY, r - l, 56, cov > 0.5 ? tokens.onPrimary : tokens.onContainer, 1);
        }
        if (nodes[4]) {
          placeNode(nodes[4], fabCx, midY, Math.max(44, fabDrawSz), Math.max(44, fabDrawSz), tokens.onPrimary, fabAlpha);
        }
      } else if (cfg.scene === "call") {
        refHeight = 64;
        stepSpring(callState.expansion, dt);
        stepSpring(callState.colorMix, dt);
        callState.leftPress.step(dt);
        callState.playPress.step(dt);
        callState.rightPress.step(dt);
        activeAnim = !callState.expansion.settled
          || !callState.colorMix.settled
          || !callState.leftPress.settled
          || !callState.playPress.settled
          || !callState.rightPress.settled;

        const e = callState.expansion.value;
        const collapse = 1 - e;
        const shrink = clamp((collapse - 0.35) / 0.65, 0, 1);
        const travel = clamp(4 * e * collapse, 0, 1);
        const sideAlpha = clamp(1 - collapse / 0.2, 0, 1);

        const H = 90, sideW = 66, playW = 128, gap = 8;
        const pL = Math.max(0, callState.leftPress.press.value), sL = callState.leftPress.shove.value;
        const pP = Math.max(0, callState.playPress.press.value), sP = callState.playPress.shove.value;
        const pR = Math.max(0, callState.rightPress.press.value), sR = callState.rightPress.shove.value;
        const gSide = pressGrowth(sideW), gPlay = pressGrowth(playW), gH = pressGrowth(H);

        const wL = Math.max(20, sideW + pL * gSide - (e > 0.1 ? sP * gPlay / 2 : 0));
        const wP = Math.max(40, playW + pP * gPlay - (e > 0.1 ? sL * gSide + sR * gSide : 0));
        const wR = Math.max(20, sideW + pR * gSide - (e > 0.1 ? sP * gPlay / 2 : 0));
        const hL = H + pL * gH, hP = H + pP * gH, hR = H + pR * gH;

        const gapLP = Math.max(0, gap - (pL - sL) * gSide - (pP - sP) * (gPlay / 2));
        const gapPR = Math.max(0, gap - (pR - sR) * gSide - (pP - sP) * (gPlay / 2));

        const playCx = midX;
        const restLCx = playCx - wP / 2 - gapLP - wL / 2;
        const restRCx = playCx + wP / 2 + gapPR + wR / 2;
        const sideScale = Math.max(0, 1 - shrink);

        const lCx = lerp(playCx, restLCx, Math.max(0, e));
        const rCx = lerp(playCx, restRCx, Math.max(0, e));
        const playRestCorner = lerp(H / 2, 24, clamp(callState.colorMix.value, 0, 1));
        const playCorner = lerp(playRestCorner, pressCorner(H), clamp(callState.playPress.squish.value, 0, 1));
        const lCorner = lerp(Math.min(wL, H) / 2, pressCorner(H), clamp(callState.leftPress.squish.value, 0, 1)) * sideScale;
        const rCorner = lerp(Math.min(wR, H) / 2, pressCorner(H), clamp(callState.rightPress.squish.value, 0, 1)) * sideScale;
        const playRgb = mixRgb(cRgb, pRgb, clamp(callState.colorMix.value, 0, 1));
        const mRad = 60 * travel;

        if (wL * sideScale > 1) pushShape(shapes, lCx, midY, wL * sideScale, hL * sideScale, lCorner, callState.muted ? pRgb : cRgb, cfg.tintAlpha, mRad);
        if (wR * sideScale > 1) pushShape(shapes, rCx, midY, wR * sideScale, hR * sideScale, rCorner, callState.speaker ? pRgb : cRgb, cfg.tintAlpha, mRad);
        pushShape(shapes, playCx, midY, wP, hP, playCorner, playRgb, Math.max(cfg.tintAlpha, 0.80), mRad * 0.5);

        placeNode(nodes[0], lCx, midY, wL * sideScale, hL * sideScale, callState.muted ? tokens.onPrimary : tokens.onContainer, sideAlpha);
        placeNode(nodes[1], playCx, midY, wP, hP, callState.colorMix.value > 0.5 ? tokens.onPrimary : tokens.onContainer, 1);
        placeNode(nodes[2], rCx, midY, wR * sideScale, hR * sideScale, callState.speaker ? tokens.onPrimary : tokens.onContainer, sideAlpha);
      } else if (cfg.scene === "fab") {
        refHeight = 56;
        stepSpring(fabState.checked, dt);
        fabState.fabPress.step(dt);
        fabState.exps.forEach((sp) => stepSpring(sp, dt));
        fabState.presses.forEach((pr) => pr.step(dt));
        activeAnim = !fabState.checked.settled
          || !fabState.fabPress.settled
          || fabState.exps.some((sp) => !sp.settled)
          || fabState.presses.some((pr) => !pr.settled)
          || fabState.timers.length > 0 && !fabState.exps.every((sp) => sp.value === (fabState.expanded ? 1 : 0));

        const anchorRight = Math.min(width - 42, midX + 100);
        const fabSlot = 64;
        const closeSz = 52;
        const pC = fabState.checked.value;
        const pc = clamp(pC, 0, 1);
        const curFabSz = lerp(fabSlot, closeSz, pc);
        const itemH = 44, itemGap = 6, closeGap = 10;
        const fabBottom = height - 24;
        const fabTop = fabBottom - fabSlot;
        const fullWs = [138, 118, 114, 152];

        const linked = fabState.expanded;
        const fp = Math.max(0, fabState.fabPress.press.value);
        const fs = fabState.fabPress.shove.value;
        const fabGrow = pressGrowth(curFabSz);
        const fabDh = fp * fabGrow - (linked ? fabState.presses[0].shove.value * pressGrowth(itemH) / 2 : 0);
        const curFabH = Math.max(24, curFabSz + fabDh);
        const curFabW = Math.max(24, curFabSz + fp * fabGrow);
        const fabCx = anchorRight - curFabW / 2;
        const fabCy = fabTop + curFabH / 2;
        const fabRgb = mixRgb(cRgb, pRgb, pc);
        const fabRestCorner = lerp(20, closeSz / 2, pC);
        const fabCorner = lerp(fabRestCorner, pressCorner(curFabSz), clamp(fabState.fabPress.squish.value, 0, 1));

        // Stack items upward from close button top edge
        let floor = fabTop - (closeGap - (linked ? (fp - fs) * fabGrow / 2 : 0));
        for (let i = 0; i < FAB_ITEMS.length; i++) {
          const e = fabState.exps[i].value;
          const collapse = 1 - e;
          const shrink = clamp((collapse - 0.35) / 0.65, 0, 1);
          const widen = clamp((e - 0.6) / 0.4, 0, 1);
          const travel = clamp(4 * e * collapse, 0, 1);
          const contentA = clamp(1 - collapse / 0.2, 0, 1);
          const ip = Math.max(0, fabState.presses[i].press.value);
          const is = fabState.presses[i].shove.value;
          const belowShove = i === 0 ? fs * fabGrow / 2 : fabState.presses[i - 1].shove.value * pressGrowth(itemH) / 2;
          const aboveShove = i < FAB_ITEMS.length - 1 ? fabState.presses[i + 1].shove.value * pressGrowth(itemH) / 2 : 0;
          const ih = Math.max(12, itemH + ip * pressGrowth(itemH) - (linked ? (belowShove + aboveShove) * 0.45 : 0));
          const restTop = floor - ih;
          floor = restTop - itemGap;
          const top = lerp(fabTop, restTop, Math.max(0, e));
          const iw = lerp(itemH, fullWs[i], widen) * scaleForPress(ip);
          const sc = Math.max(0, 1 - shrink);
          const icx = anchorRight - (iw * sc) / 2;
          const icy = top + ih / 2;
          const corner = lerp(itemH / 2, pressCorner(itemH), clamp(fabState.presses[i].squish.value, 0, 1)) * sc;

          if (iw * sc > 1 && e > 0.01) {
            pushShape(shapes, icx, icy, iw * sc, ih * sc, corner, cRgb, cfg.tintAlpha, 48 * travel);
          }
          placeNode(nodes[i], icx, icy, Math.max(40, iw), ih, tokens.onContainer, contentA);
        }

        pushShape(shapes, fabCx, fabCy, curFabW, curFabH, fabCorner, fabRgb, Math.max(cfg.tintAlpha, 0.84), 0);
        const fabNode = nodes[FAB_ITEMS.length];
        if (fabNode) {
          placeNode(fabNode, fabCx, fabCy, curFabW, curFabH, pc > 0.5 ? tokens.onPrimary : tokens.onContainer, 1);
          const rot = fabNode.querySelector(".mg-rot");
          if (rot) rot.style.transform = `rotate(${(45 * pC).toFixed(2)}deg)`;
        }
      } else {
        // ButtonGroup: 4 connected toggles morphing corners cleanly on one SDF surface
        refHeight = 56;
        groupState.presses.forEach((pr) => pr.step(dt));
        groupState.activeMix.forEach((sp) => stepSpring(sp, dt));
        activeAnim = groupState.presses.some((pr) => !pr.settled)
          || groupState.activeMix.some((sp) => !sp.settled);

        const n = GROUP_ITEMS.length;
        const baseW = Math.min(108, (width - 72) / n);
        const H = 64, gap = 6;
        const gW = pressGrowth(baseW), gH = pressGrowth(H);
        const ws = [], hs = [], gaps = [];
        let totalW = 0;
        for (let i = 0; i < n; i++) {
          const p = Math.max(0, groupState.presses[i].press.value);
          const sL = i > 0 ? groupState.presses[i - 1].shove.value * gW / 2 : 0;
          const sR = i < n - 1 ? groupState.presses[i + 1].shove.value * gW / 2 : 0;
          const w = Math.max(40, baseW + p * gW - sL - sR);
          ws.push(w);
          hs.push(H + p * gH);
          totalW += w;
          if (i < n - 1) {
            const p0 = Math.max(0, groupState.presses[i].press.value) - groupState.presses[i].shove.value;
            const p1 = Math.max(0, groupState.presses[i + 1].press.value) - groupState.presses[i + 1].shove.value;
            const g = Math.max(0, gap - p0 * (gW / 2) - p1 * (gW / 2));
            gaps.push(g);
            totalW += g;
          }
        }
        let cxLeft = midX - totalW / 2;
        for (let i = 0; i < n; i++) {
          const w = ws[i], h = hs[i];
          const cx = cxLeft + w / 2;
          const sq = clamp(groupState.presses[i].squish.value, 0, 1);
          const am = clamp(groupState.activeMix[i].value, 0, 1);
          const outer = lerp(H / 2, pressCorner(H), sq);
          const innerRest = lerp(10, H / 2, am);
          const inner = lerp(innerRest, pressCorner(H), sq);
          const radii = [
            i === 0 ? outer : inner,
            i === n - 1 ? outer : inner,
            i === n - 1 ? outer : inner,
            i === 0 ? outer : inner,
          ];
          const rgb = mixRgb(cRgb, pRgb, am);
          pushShape(shapes, cx, midY, w, h, radii, rgb, Math.max(cfg.tintAlpha, am * 0.85), 0);
          placeNode(nodes[i], cx, midY, w, h, am > 0.5 ? tokens.onPrimary : tokens.onContainer, 1);
          cxLeft += w + (gaps[i] || 0);
        }
      }

      // Upload shape uniforms (scaled to physical px)
      const sized = sizedFor(cfg, refHeight);
      centersBuf.fill(0); halfBuf.fill(0); radiiBuf.fill(0); tintsBuf.fill(0); mergesBuf.fill(0);
      shapes.forEach((sh, i) => {
        centersBuf[i * 2] = sh.cx * dpr;
        centersBuf[i * 2 + 1] = sh.cy * dpr;
        halfBuf[i * 2] = sh.hw * dpr;
        halfBuf[i * 2 + 1] = sh.hh * dpr;
        radiiBuf[i * 4] = sh.r[0] * dpr;
        radiiBuf[i * 4 + 1] = sh.r[1] * dpr;
        radiiBuf[i * 4 + 2] = sh.r[2] * dpr;
        radiiBuf[i * 4 + 3] = sh.r[3] * dpr;
        tintsBuf[i * 4] = sh.rgb[0];
        tintsBuf[i * 4 + 1] = sh.rgb[1];
        tintsBuf[i * 4 + 2] = sh.rgb[2];
        tintsBuf[i * 4 + 3] = sh.a;
        mergesBuf[i] = sh.merge * dpr;
      });

      gl.uniform1i(U.uBgRaw, 0);
      gl.uniform1i(U.uBgBlur, 1);
      gl.uniform2f(U.uRes, canvas.width, canvas.height);
      gl.uniform1f(U.uDpr, dpr);
      gl.uniform1i(U.uCount, shapes.length);
      gl.uniform2fv(U.uCenters, centersBuf);
      gl.uniform2fv(U.uHalfSizes, halfBuf);
      gl.uniform4fv(U.uRadii, radiiBuf);
      gl.uniform4fv(U.uTints, tintsBuf);
      gl.uniform1fv(U.uMerges, mergesBuf);
      gl.uniform1f(U.uExtrusion, sized.extrusion * dpr);
      gl.uniform1f(U.uBevel, sized.bevelWidth * dpr);
      gl.uniform1f(U.uStrength, sized.strength * dpr * 0.85);
      gl.uniform1f(U.uAberration, sized.aberration * dpr * 0.85);
      gl.uniform1f(U.uLightAngle, Math.PI / 4);
      gl.uniform1f(U.uFresnelPower, 1.0);
      gl.uniform1f(U.uRimSharpness, 4.0);
      gl.uniform1f(U.uRimStrength, tokens.isDark ? 0.88 : 1.0);
      gl.uniform1f(U.uRimFloor, 0.15);
      gl.uniform1f(U.uShadowAlpha, tokens.isDark ? 0.34 : 0.14);

      gl.drawArrays(gl.TRIANGLE_STRIP, 0, 4);
      needsRender = false;
      if (activeAnim) {
        rafId = requestAnimationFrame(frame);
      }
    }

    // Wire UI controls + ArrowLeft/ArrowRight/Home/End keyboard navigation on tablist
    const sceneTabs = Array.from(document.querySelectorAll("[data-mg-scene]"));
    function activateSceneTab(btn) {
      cfg.scene = btn.dataset.mgScene;
      sceneTabs.forEach((b) => {
        const active = b === btn;
        b.setAttribute("aria-selected", String(active));
        b.tabIndex = active ? 0 : -1;
      });
      buildSceneOverlay();
      wake();
    }
    sceneTabs.forEach((btn, i) => {
      btn.tabIndex = btn.getAttribute("aria-selected") === "true" ? 0 : -1;
      btn.addEventListener("click", () => activateSceneTab(btn));
      btn.addEventListener("keydown", (e) => {
        let next = -1;
        if (e.key === "ArrowRight") next = (i + 1) % sceneTabs.length;
        else if (e.key === "ArrowLeft") next = (i - 1 + sceneTabs.length) % sceneTabs.length;
        else if (e.key === "Home") next = 0;
        else if (e.key === "End") next = sceneTabs.length - 1;
        if (next >= 0) {
          e.preventDefault();
          sceneTabs[next].focus();
          activateSceneTab(sceneTabs[next]);
        }
      });
    });

    document.querySelectorAll("[data-mg-bg]").forEach((btn) => {
      btn.addEventListener("click", () => {
        cfg.backdrop = btn.dataset.mgBg;
        document.querySelectorAll("[data-mg-bg]").forEach((b) => b.setAttribute("aria-pressed", String(b === btn)));
        bgDirty = true;
        wake();
      });
    });

    const actionBtn = document.getElementById("mg-action-btn");
    if (actionBtn) {
      actionBtn.addEventListener("click", () => {
        if (cfg.scene === "toolbar") {
          toolbarState.toggleFab();
          actionBtn.textContent = toolbarState.showFab ? "Tuck Call FAB" : "Pop Out Call FAB";
          updateStatus(toolbarState.showFab ? "FloatingToolbar · Call FAB popping out with 4t(1-t) bridge!" : "FloatingToolbar · tucking Call FAB cleanly behind pill");
        } else if (cfg.scene === "call") {
          callState.toggle();
          if (nodes[1]) nodes[1].setAttribute("aria-expanded", String(callState.active));
          actionBtn.textContent = callState.active ? "Collapse Satellites" : "Expand Call Controls";
          updateStatus(callState.active ? "CallControls · Mute & Speaker beaded out!" : "CallControls · collapsing smoothly");
        } else if (cfg.scene === "fab") {
          fabState.toggle();
          const fabEl = nodes[FAB_ITEMS.length];
          if (fabEl) fabEl.setAttribute("aria-expanded", String(fabState.expanded));
          actionBtn.textContent = fabState.expanded ? "Close Bead Menu" : "Open Bead Menu";
          updateStatus(fabState.expanded ? "FabMenu · items unrolling circle → pill!" : "FabMenu · collapsing top-first");
        } else {
          GROUP_ITEMS.forEach((_, i) => {
            const delay = reducedMotion ? 0 : i * 85;
            setTimeout(() => {
              groupState.toggle(i);
              if (nodes[i]) nodes[i].setAttribute("aria-pressed", String(GROUP_ITEMS[i].active));
            }, delay);
          });
          updateStatus("ButtonGroup · cascading toggle morph across SDF surface");
        }
      });
    }

    const bindSlider = (id, outId, key, fmt) => {
      const el = document.getElementById(id);
      const out = document.getElementById(outId);
      if (!el) return;
      el.addEventListener("input", () => {
        cfg[key] = parseFloat(el.value);
        if (out) out.textContent = fmt(cfg[key]);
        if (key === "blurRadius") bgDirty = true;
        wake();
      });
    };
    bindSlider("mg-str", "mg-o-str", "strength", (v) => String(Math.round(v)));
    bindSlider("mg-ab", "mg-o-ab", "aberration", (v) => String(Math.round(v)));
    bindSlider("mg-bev", "mg-o-bev", "bevelWidth", (v) => `${Math.round(v)}dp`);
    bindSlider("mg-ext", "mg-o-ext", "extrusion", (v) => `${v.toFixed(1)}dp`);
    bindSlider("mg-blur", "mg-o-blur", "blurRadius", (v) => `${v.toFixed(1)}dp`);
    bindSlider("mg-alpha", "mg-o-alpha", "tintAlpha", (v) => `${Math.round(v * 100)}%`);

    // Watch root theme/palette mutations so glass tints & DotGrid re-color instantly!
    const mo = new MutationObserver(() => { bgDirty = true; wake(); });
    mo.observe(document.documentElement, { attributes: true, attributeFilter: ["data-theme", "data-palette"] });
    window.addEventListener("resize", resize);

    resize();
    buildSceneOverlay();
    frame(performance.now());
  }

  if (document.readyState === "loading") {
    document.addEventListener("DOMContentLoaded", initMaterialGlassLab);
  } else {
    initMaterialGlassLab();
  }
})();
