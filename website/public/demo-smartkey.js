/* Demo interaktif ringan khusus etalase Sarama SmartKey (tanpa kode inti perangkat) */
(function () {
  "use strict";

  var ROOT_ID = "smartkey-demo-app";
  var CONNECT_MAX_M = 12;
  var PROX_LOCK_M = 10;
  var PROX_UNLOCK_M = 4;

  var ICONS = {
    motor_antitheft: ["24 24", '<path d="M20 13c0 5-3.5 7.5-7.66 8.95a1 1 0 0 1-.67-.01C7.5 20.5 4 18 4 13V6a1 1 0 0 1 1-1c2 0 4.5-1.2 6.24-2.72a1.17 1.17 0 0 1 1.52 0C14.51 3.81 17 5 19 5a1 1 0 0 1 1 1z" fill="none" stroke="currentColor" stroke-width="2.2" stroke-linecap="square" stroke-linejoin="miter"/><path d="m9 12 2 2 4-4" fill="none" stroke="currentColor" stroke-width="2.2" stroke-linecap="square" stroke-linejoin="miter"/>'],
    motor_ignition: ["24 24", '<path d="M2.586 17.414A2 2 0 0 0 2 18.828V21a1 1 0 0 0 1 1h3a1 1 0 0 0 1-1v-1a1 1 0 0 1 1-1h1a1 1 0 0 0 1-1v-1a1 1 0 0 1 1-1h.172a2 2 0 0 0 1.414-.586l.814-.814a6.5 6.5 0 1 0-4-4z" fill="none" stroke="currentColor" stroke-width="2.2" stroke-linecap="square" stroke-linejoin="miter"/><path d="M16,7.5a0.5,0.5 0 1,0 1,0a0.5,0.5 0 1,0 -1,0" fill="none" stroke="currentColor" stroke-width="2.2" stroke-linecap="square" stroke-linejoin="miter"/>'],
    motor_start: ["24 24", '<path d="M12 2v10" fill="none" stroke="currentColor" stroke-width="2.2" stroke-linecap="square" stroke-linejoin="miter"/><path d="M18.4 6.6a9 9 0 1 1-12.77.04" fill="none" stroke="currentColor" stroke-width="2.2" stroke-linecap="square" stroke-linejoin="miter"/>'],
    hud_power_off: ["24 24", '<path d="M13,3h-2v10h2V3zM17.83,5.17l-1.42,1.42C17.99,7.86 19,9.81 19,12c0,3.87 -3.13,7 -7,7s-7,-3.13 -7,-7c0,-2.19 1.01,-4.14 2.58,-5.42L6.17,5.17C4.23,6.82 3,9.26 3,12c0,4.97 4.03,9 9,9s9,-4.03 9,-9c0,-2.74 -1.23,-5.18 -3.17,-6.83z" fill="currentColor"/>'],
    act_find_bike: ["24 24", '<path d="M11 5L6 9H2v6h4l5 4V5z" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"/><path d="M15.54 8.46a5 5 0 0 1 0 7.07" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"/><path d="M19.07 4.93a10 10 0 0 1 0 14.14" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"/>'],
    quick_warmup: ["24 24", '<path d="M10 2h4" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"/><path d="M12 14l3-3" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"/><path d="M12 14m-8 0a8 8 0 1 0 16 0a8 8 0 1 0-16 0" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"/>'],
    act_autostart: ["24 24", '<path d="M12 12m-2 0a2 2 0 1 0 4 0a2 2 0 1 0-4 0" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"/><path d="M8.46 8.46a5 5 0 0 0 0 7.08" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"/><path d="M15.54 8.46a5 5 0 0 1 0 7.08" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"/><path d="M5.64 5.64a9 9 0 0 0 0 12.72" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"/><path d="M18.36 5.64a9 9 0 0 1 0 12.72" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"/>'],
    act_shock: ["24 24", '<path d="M9 7h6v10H9z" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"/><path d="M5 9v6" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"/><path d="M2 10.5v3" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"/><path d="M19 9v6" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"/><path d="M22 10.5v3" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"/>'],
    act_silent: ["24 24", '<path d="M11 5L6 9H2v6h4l5 4V5z" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"/><path d="M22 9l-6 6" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"/><path d="M16 9l6 6" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"/>'],
    act_batt_saver: ["24 24", '<path d="M2 7h16a2 2 0 0 1 2 2v6a2 2 0 0 1-2 2H2a1 1 0 0 1-1-1V8a1 1 0 0 1 1-1z" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"/><path d="M22 11v2" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"/><path d="M7 12h6" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"/><path d="M10 9v6" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"/>'],
    security_system: ["24 24", '<path d="M12 2.5l7.5 3v5.7c0 4.8-3.1 8.8-7.5 10.3-4.4-1.5-7.5-5.5-7.5-10.3V5.5z M8.6 9.3h6.8 M13.2 7.8v3 M8.6 14h6.8 M10.8 12.5v3" fill="none" stroke="currentColor" stroke-width="1.9" stroke-linecap="round" stroke-linejoin="round"/>'],
    util_workshop: ["24 24", '<path d="M14.7 6.3a1 1 0 0 0 0 1.4l1.6 1.6a1 1 0 0 0 1.4 0l3.77-3.77a6 6 0 0 1-7.94 7.94l-6.91 6.91a2.12 2.12 0 0 1-3-3l6.91-6.91a6 6 0 0 1 7.94-7.94l-3.76 3.76z" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"/>'],
    vehicle_motor: ["24 24", '<path d="M2,16a3,3 0,1 0,6 0a3,3 0,1 0,-6 0" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"/><path d="M16,16a3,3 0,1 0,6 0a3,3 0,1 0,-6 0" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"/><path d="M7.5,14h5l4,-4h-10.5m1.5,4l4,-4" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"/><path d="M13,6h2l1.5,3l2,4" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"/>'],
    vehicle_car: ["24 24", '<path d="M5,17a2,2 0,1 0,4 0a2,2 0,1 0,-4 0" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"/><path d="M15,17a2,2 0,1 0,4 0a2,2 0,1 0,-4 0" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"/><path d="M5,17h-2v-6l2,-5h9l4,5h1a2,2 0,0 1,2 2v4h-2m-4,0h-6m-6,-6h15m-6,0v-5" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"/>'],
    car_start: ["24 24", '<path d="M12 2v10" fill="none" stroke="currentColor" stroke-width="1.75" stroke-linecap="round" stroke-linejoin="round"/><path d="M18.4 6.6a9 9 0 1 1-12.77.04" fill="none" stroke="currentColor" stroke-width="1.75" stroke-linecap="round" stroke-linejoin="round"/>'],
    car_lock: ["24 24", '<path d="M5,11h14a2,2 0 0,1 2,2v7a2,2 0 0,1 -2,2h-14a2,2 0 0,1 -2,-2v-7a2,2 0 0,1 2,-2Z" fill="none" stroke="currentColor" stroke-width="1.75" stroke-linecap="round" stroke-linejoin="round"/><path d="M7 11V7a5 5 0 0 1 10 0v4" fill="none" stroke="currentColor" stroke-width="1.75" stroke-linecap="round" stroke-linejoin="round"/>'],
    car_unlock: ["24 24", '<path d="M5,11h14a2,2 0 0,1 2,2v7a2,2 0 0,1 -2,2h-14a2,2 0 0,1 -2,-2v-7a2,2 0 0,1 2,-2Z" fill="none" stroke="currentColor" stroke-width="1.75" stroke-linecap="round" stroke-linejoin="round"/><path d="M7 11V7a5 5 0 0 1 9.9-1" fill="none" stroke="currentColor" stroke-width="1.75" stroke-linecap="round" stroke-linejoin="round"/>'],
    car_climate: ["24 24", '<path d="M10.827 16.379a6.082 6.082 0 0 1-8.618-7.002l5.412 1.45a6.082 6.082 0 0 1 7.002-8.618l-1.45 5.412a6.082 6.082 0 0 1 8.618 7.002l-5.412-1.45a6.082 6.082 0 0 1-7.002 8.618z" fill="none" stroke="currentColor" stroke-width="1.75" stroke-linecap="round" stroke-linejoin="round"/><path d="M12 12v.01" fill="none" stroke="currentColor" stroke-width="1.75" stroke-linecap="round" stroke-linejoin="round"/>'],
    car_siren: ["24 24", '<path d="M7 18v-6a5 5 0 1 1 10 0v6" fill="none" stroke="currentColor" stroke-width="1.75" stroke-linecap="round" stroke-linejoin="round"/><path d="M5 21a1 1 0 0 0 1 1h12a1 1 0 0 0 1-1v-1a2 2 0 0 0-2-2H7a2 2 0 0 0-2 2z" fill="none" stroke="currentColor" stroke-width="1.75" stroke-linecap="round" stroke-linejoin="round"/><path d="M21 12h1M18.5 4.5 18 5M2 12h1M12 2v1m-7.071 1.929.707.707M12 12v6" fill="none" stroke="currentColor" stroke-width="1.75" stroke-linecap="round" stroke-linejoin="round"/>'],
    car_silent: ["24 24", '<path d="M8.7,5.4A5.5,5.5 0,0 1,17.5 9.8v3.1l1.5,2.1H7.5M10.2,18.5a2,2 0,0 0,3.6 0M3.5,3.5l17,17" fill="none" stroke="currentColor" stroke-width="1.9" stroke-linecap="round" stroke-linejoin="round"/>'],
    dial_contact: ["24 24", '<path d="M2 18v3c0 .6.4 1 1 1h4v-3h3v-3h2l1.4-1.4a6.5 6.5 0 1 0-4-4Z" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"/><path d="M16.5 7.5a1 1 0 1 0 0 .01" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"/>'],
    btn_parking_pin: ["24 24", '<path d="M12,2C8.13,2 5,5.13 5,9c0,5.25 7,13 7,13s7,-7.75 7,-13c0,-3.87 -3.13,-7 -7,-7zM10,12V7h2.5a1.5,1.5 0 0,1 0,3H10" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"/>'],
    net_wifi_ota: ["24 24", '<path d="M5 12.55a11 11 0 0 1 14.08 0" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"/><path d="M1.42 9a16 16 0 0 1 21.16 0" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"/><path d="M8.53 16.11a6 6 0 0 1 6.95 0" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"/><path d="M12 20h.01" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"/>'],
    set_kunci_rem: ["24 24", '<path fill="currentColor" fill-rule="evenodd" d="M20 3H10.2L4 9.8V21h7.5v-2H6v-7h12v1.2h2z M18 10H7.3l3.8-5H18z M19 17.2v-.7a2 2 0 0 0-4 0v.7a1 1 0 0 0-1 1V21a1 1 0 0 0 1 1h4a1 1 0 0 0 1-1v-2.8a1 1 0 0 0-1-1z M16 16.5a1 1 0 0 1 2 0v.7h-2z"/>']
  };

  var DASH_ICONS = {
    kiri: ["#22e36d", '<path fill="currentColor" d="M2 12l9-8v5h11v6H11v5z"/>'],
    kanan: ["#22e36d", '<path fill="currentColor" d="M22 12l-9-8v5H2v6h11v5z"/>'],
    aki: ["#ff4a3d", '<path fill="none" stroke="currentColor" stroke-width="2" d="M2 8h20v12H2zM5 8V5h4v3m6 0V5h4v3M5 14h4m6 0h4m-2-2v4"/>'],
    mesin: ["#ffb020", '<path fill="none" stroke="currentColor" stroke-width="2" stroke-linejoin="round" d="M7 8h8l2 3h2v-2h3v9h-3v-2h-2l-2 3H8l-3-3H2V9h3zM8 5h6"/>'],
    immo: ["#ff4a3d", '<path fill="none" stroke="currentColor" stroke-width="2" d="M5 11h14v9H5zm3 0V8a4 4 0 0 1 8 0v3"/><circle cx="12" cy="15.5" r="1.6" fill="currentColor"/>'],
    rem: ["#ff4a3d", '<circle cx="12" cy="12" r="7" fill="none" stroke="currentColor" stroke-width="2"/><path stroke="currentColor" stroke-width="2" stroke-linecap="round" fill="none" d="M3 6a11 11 0 0 0 0 12M21 6a11 11 0 0 1 0 12M12 8.5v4.2m0 2.3v.2"/>'],
    pintu: ["#ff4a3d", '<path fill="none" stroke="currentColor" stroke-width="2" stroke-linejoin="round" d="M8 3h8l1 7v10H7V10zM7 11L2 15m15-4l5 4"/>'],
    bt: ["#38bdf8", '<path fill="none" stroke="currentColor" stroke-width="2" stroke-linejoin="round" d="M6 7l12 10-6 5V2l6 5L6 17"/>']
  };

  var VARIANTS = {
    bikora: {
      id: "bikora",
      label: "Bikora",
      sub: "Motor • Hotspot Wi-Fi",
      type: "motor",
      theme: "Cyber Halo • Bikora",
      connLabel: "Hotspot Wi-Fi",
      connShort: "Wi-Fi",
      hasTelemetry: false,
      hasSein: false,
      photo: "img/motor.webp",
      lampu: [[338, 189, 70], [284, 182, 42]],
      sein: [[368, 244, 34], [289, 230, 30], [637, 183, 34]],
      bunyi: [440, 60]
    },
    "bikora-pro": {
      id: "bikora-pro",
      label: "Bikora Pro",
      sub: "Motor • Bluetooth 5.0 + Wi-Fi",
      type: "motor",
      theme: "Cyber Halo • Bikora Pro",
      connLabel: "Bluetooth 5.0 + Wi-Fi",
      connShort: "BT",
      hasTelemetry: true,
      hasSein: true,
      tempBase: 34,
      photo: "img/motor.webp",
      lampu: [[338, 189, 70], [284, 182, 42]],
      sein: [[368, 244, 34], [289, 230, 30], [637, 183, 34]],
      bunyi: [440, 60]
    },
    "autora-pro": {
      id: "autora-pro",
      label: "Autora Pro",
      sub: "Mobil • Bluetooth 5.0 + Wi-Fi",
      type: "mobil",
      theme: "Executive Champagne • Autora Pro",
      connLabel: "Bluetooth 5.0 + Wi-Fi",
      connShort: "BT",
      hasTelemetry: true,
      hasSein: true,
      tempBase: 36,
      photo: "img/mobil.webp",
      lampu: [[548, 270, 78], [729, 263, 44]],
      sein: [[590, 279, 34], [738, 268, 26], [342, 206, 24], [162, 215, 26]],
      bunyi: [420, 105]
    }
  };

  var KEY_ANGLE = { OFF: 0, ACC: 40, ON: 80, START: 120 };

  function ik(name, cls) {
    var d = ICONS[name];
    if (!d) return "";
    return '<svg class="' + (cls || "skd-ik") + '" viewBox="0 0 ' + d[0] + '" aria-hidden="true">' + d[1] + "</svg>";
  }

  function ikG(name, x, y, s, id) {
    var d = ICONS[name];
    if (!d) return "";
    return '<svg x="' + (x - s / 2) + '" y="' + (y - s / 2) + '" width="' + s + '" height="' + s + '" viewBox="0 0 ' + d[0] + '"' + (id ? ' id="' + id + '"' : "") + ">" + d[1] + "</svg>";
  }

  function pt(cx, cy, r, deg) {
    var rad = deg * Math.PI / 180;
    return [cx + r * Math.cos(rad), cy + r * Math.sin(rad)];
  }

  function sectorPath(cx, cy, r1, r2, d0, sw) {
    var pad = 3.2;
    var p1 = pt(cx, cy, r2, d0 + pad);
    var p2 = pt(cx, cy, r2, d0 + sw - pad);
    var p3 = pt(cx, cy, r1, d0 + sw - pad);
    var p4 = pt(cx, cy, r1, d0 + pad);
    return "M" + p1[0] + " " + p1[1] +
      "A" + r2 + " " + r2 + " 0 0 1 " + p2[0] + " " + p2[1] +
      "L" + p3[0] + " " + p3[1] +
      "A" + r1 + " " + r1 + " 0 0 0 " + p4[0] + " " + p4[1] + "Z";
  }

  function setText(el, val) {
    if (el && el.textContent !== val) el.textContent = val;
  }

  function setAttr(el, k, v) {
    if (!el) return;
    var sv = String(v);
    if (el.getAttribute(k) !== sv) el.setAttribute(k, sv);
  }

  function toggleCls(el, k, on) {
    if (!el) return;
    var b = !!on;
    if (el.classList.contains(k) !== b) el.classList.toggle(k, b);
  }

  function mmss(ms) {
    var d = Math.max(0, Math.ceil(ms / 1000));
    return Math.floor(d / 60) + ":" + String(d % 60).padStart(2, "0");
  }

  function bindPress(btn, onDown, onUp) {
    if (!btn) return;
    var release = function () {
      if (btn.classList.contains("is-down")) {
        btn.classList.remove("is-down");
        if (onUp) onUp();
      }
    };
    btn.addEventListener("pointerdown", function (e) {
      if (btn.disabled) return;
      e.preventDefault();
      try { btn.setPointerCapture(e.pointerId); } catch (err) { /* ignore */ }
      btn.classList.add("is-down");
      if (onDown) onDown();
    });
    ["pointerup", "pointercancel", "lostpointercapture", "blur"].forEach(function (ev) {
      btn.addEventListener(ev, release);
    });
    btn.addEventListener("keydown", function (e) {
      if (e.key !== " " && e.key !== "Enter") return;
      e.preventDefault();
      if (!e.repeat && !btn.disabled) {
        btn.classList.add("is-down");
        if (onDown) onDown();
      }
    });
    btn.addEventListener("keyup", function (e) {
      if (e.key === " " || e.key === "Enter") release();
    });
    btn.addEventListener("contextmenu", function (e) { e.preventDefault(); });
  }

  var root = document.getElementById(ROOT_ID);
  if (!root) return;

  var pagePanel = document.getElementById("page-smartkey");
  var st = null;
  var audioCtx = null;
  var rafId = null;
  var lastFrame = 0;

  function isMotor() { return VARIANTS[st.variantId].type === "motor"; }
  function V() { return VARIANTS[st.variantId]; }
  function isConnected() { return st.phoneOn && st.distance <= CONNECT_MAX_M; }

  function freshState(variantId) {
    var v = VARIANTS[variantId] || VARIANTS["bikora-pro"];
    var motor = v.type === "motor";
    return {
      variantId: v.id,
      phoneOn: true,
      distance: 2,
      prevDistance: 2,
      locked: true,          // Mode Aman / Pintu Terkunci
      acc: false,            // Mobil ACC / Audio
      ign: false,            // Kontak listrik hidup
      engine: false,         // Mesin hidup
      starterUntil: 0,       // Waktu selesai crank starter (performance.now)
      starterManual: false,
      keyPos: "OFF",         // OFF, ACC, ON
      sideStandDown: motor,  // Motor: default turun saat parkir
      handbrakeUp: !motor,   // Mobil: default rem tangan aktif saat parkir
      brakePedal: false,
      doorOpen: false,
      throttle: false,
      speed: 0,
      rpm: 0,
      volt: 12.6,
      temp: v.tempBase || 34,
      proxEnabled: true,
      shockEnabled: true,
      silentMode: false,
      powerSave: false,
      workshopMode: false,
      autoBrakeLock: true,
      tamper: false,
      shakingUntil: 0,
      alarmUntil: 0,
      alarmReason: "",
      bannerDismissed: false,
      finderUntil: 0,
      seinPulseUntil: 0,
      seinPulses: 0,
      chirpUntil: 0,
      chirpCount: 0,
      warmupMs: 0,
      antiBegalStage: 0,     // 0=aman, 1/2=peringatan, 3=terputus terkunci
      antiBegalTimerMs: 0,
      rfLedUntil: 0,
      sheetOpen: false,
      toastText: "",
      toastUntil: 0,
      narration: "",
      clickTimes: [],
      dialHoldStart: 0,
      dialHoldDur: 900,
      dialHoldTimer: 0,
      dialHolding: false,
      fobHoldTimer: 0,
      fobHoldDone: false,
      soundOn: false,
      clockMs: 0,
      parkedAt: null,
      lastConnected: true
    };
  }

  function ensureAudio() {
    if (!st.soundOn) return null;
    if (!audioCtx) {
      try {
        var Ctx = window.AudioContext || window.webkitAudioContext;
        if (!Ctx) return null;
        var ctx = new Ctx();
        var sOsc = ctx.createOscillator();
        var sGain = ctx.createGain();
        sOsc.type = "square";
        sOsc.frequency.value = 1100;
        sGain.gain.value = 0;
        sOsc.connect(sGain).connect(ctx.destination);
        sOsc.start();

        var eOsc = ctx.createOscillator();
        var eGain = ctx.createGain();
        eOsc.type = "sawtooth";
        eOsc.frequency.value = 34;
        eGain.gain.value = 0;
        eOsc.connect(eGain).connect(ctx.destination);
        eOsc.start();

        audioCtx = { ctx: ctx, sOsc: sOsc, sGain: sGain, eOsc: eOsc, eGain: eGain };
      } catch (err) {
        audioCtx = null;
      }
    }
    if (audioCtx && audioCtx.ctx.state === "suspended") {
      audioCtx.ctx.resume().catch(function () {});
    }
    return audioCtx;
  }

  function closeAudio() {
    if (audioCtx) {
      try { audioCtx.ctx.close(); } catch (err) { /* ignore */ }
      audioCtx = null;
    }
  }

  function chirp(count, force) {
    if (st.silentMode && !force) return;
    var now = performance.now();
    st.chirpCount = count || 1;
    st.chirpUntil = now + st.chirpCount * 190;
  }

  function flashSein(pulses) {
    if (!V().hasSein) return;
    var now = performance.now();
    st.seinPulses = pulses || 2;
    st.seinPulseUntil = now + st.seinPulses * 340;
  }

  function say(text) {
    st.narration = text;
  }

  function toast(text, durMs) {
    st.toastText = text;
    st.toastUntil = performance.now() + (durMs || 2300);
  }

  function isAlarmActive(now) {
    return now < st.alarmUntil || st.antiBegalStage >= 1;
  }

  function isSirenOn(now) {
    if (now < st.alarmUntil) {
      return Math.floor(now / 220) % 2 === 0;
    }
    if (st.antiBegalStage === 1) {
      return Math.floor(now / 360) % 2 === 0;
    }
    if (st.antiBegalStage === 2) {
      return Math.floor(now / 200) % 2 === 0;
    }
    if (now < st.finderUntil) {
      var elapsed = (st.finderUntil - now) % 900;
      return elapsed > 200;
    }
    if (now < st.chirpUntil) {
      var rem = st.chirpUntil - now;
      return (rem % 190) > 75;
    }
    return false;
  }

  function isSeinOn(now) {
    if (!V().hasSein) return false;
    if (now < st.alarmUntil || st.antiBegalStage >= 2) {
      return Math.floor(now / 280) % 2 === 0;
    }
    if (now < st.finderUntil) {
      return Math.floor(now / 260) % 2 === 0;
    }
    if (now < st.seinPulseUntil) {
      return ((st.seinPulseUntil - now) % 340) > 150;
    }
    return false;
  }

  function stopEngineAndReset() {
    st.engine = false;
    st.starterUntil = 0;
    st.starterManual = false;
    st.throttle = false;
    st.warmupMs = 0;
    if (st.antiBegalStage < 3) {
      st.antiBegalStage = 0;
      st.antiBegalTimerMs = 0;
    }
  }

  function lockVehicle(fromProx) {
    if (st.engine && !fromProx) {
      stopEngineAndReset();
    }
    st.ign = false;
    st.acc = false;
    st.keyPos = "OFF";
    st.locked = true;
    st.alarmUntil = 0;
    st.alarmReason = "";
    st.antiBegalStage = 0;
    st.antiBegalTimerMs = 0;
    st.tamper = false;
    st.bannerDismissed = false;
    chirp(1);
    flashSein(1);
    var msg = isMotor()
      ? (fromProx ? "Auto Kunci: Anda menjauh, Mode Aman aktif." : "Mode Aman aktif. Kelistrikan kunci kontak utama terblokir.")
      : (fromProx ? "Auto Kunci: Anda menjauh, pintu & True Immobilizer terkunci." : "Pintu terkunci & True Immobilizer aktif.");
    say(msg);
    toast(isMotor() ? "Mode Aman aktif" : "Pintu terkunci");
  }

  function unlockVehicle(fromProx) {
    st.locked = false;
    st.alarmUntil = 0;
    st.alarmReason = "";
    st.antiBegalStage = 0;
    st.antiBegalTimerMs = 0;
    st.tamper = false;
    st.bannerDismissed = false;
    st.powerSave = false;
    chirp(2);
    flashSein(2);
    var msg = isMotor()
      ? (fromProx ? "Auto Buka: Anda mendekat, Mode Normal siap dipakai." : "Mode Normal aktif. Motor siap dinyalakan dari aplikasi atau kontak fisik.")
      : (fromProx ? "Auto Buka: Anda mendekat, pintu terbuka & siap jalan." : "Pintu terbuka & True Immobilizer nonaktif. Mobil siap digunakan.");
    say(msg);
    toast(isMotor() ? "Mode Normal aktif" : "Pintu terbuka");
  }

  function triggerFinder() {
    var now = performance.now();
    if (isAlarmActive(now)) {
      st.alarmUntil = 0;
      st.alarmReason = "";
      st.antiBegalStage = 0;
      st.antiBegalTimerMs = 0;
      st.finderUntil = 0;
      st.tamper = false;
      say("Sirene dihentikan. Kendaraan tetap berada dalam pengamanan.");
      toast("Alarm dihentikan");
      return;
    }
    st.finderUntil = now + 2700;
    if (V().hasSein) flashSein(4);
    say(isMotor() ? "Cari Motor aktif: sirene berbunyi" + (V().hasSein ? " & lampu sein berkedip." : ".") : "Cari Mobil aktif: sirene berbunyi & lampu hazard berkedip.");
    toast(isMotor() ? "Cari Motor aktif" : "Cari Mobil aktif");
  }

  function startCrank(durationMs) {
    if (st.locked) {
      toast(isMotor() ? "Buka Mode Aman dulu" : "Buka pintu dulu");
      say("Tidak bisa starter saat masih terkunci.");
      return;
    }
    if (!st.ign) {
      st.ign = true;
      st.keyPos = "ON";
      if (!isMotor()) st.acc = true;
    }
    st.starterUntil = performance.now() + (durationMs || 850);
    st.powerSave = false;
    say(isMotor() ? "Starter berputar menghidupkan mesin..." : "Starter berputar menghidupkan mesin mobil...");
  }

  function startWarmup() {
    if (st.warmupMs > 0) {
      stopEngineAndReset();
      st.ign = false;
      st.acc = false;
      st.keyPos = "OFF";
      say("Pemanasan Mesin dibatalkan. Mesin dimatikan dengan aman.");
      toast("Pemanasan dibatalkan");
      return;
    }
    if (!isMotor() && !st.handbrakeUp) {
      say("Pemanasan Mesin ditolak demi keamanan: tarik Rem Tangan dulu.");
      toast("Tarik Rem Tangan dulu");
      return;
    }
    if (isMotor() && !st.sideStandDown) {
      say("Pemanasan Mesin berjalan — turunkan standar samping agar mati otomatis saat waktu habis.");
    }
    st.locked = false;
    st.powerSave = false;
    st.tamper = false;
    st.ign = true;
    if (!isMotor()) st.acc = true;
    st.warmupMs = 180000;
    startCrank(900);
    if (!isMotor() && st.autoBrakeLock) {
      st.locked = true;
      toast("Pemanasan 3:00 (pintu aman terkunci)");
    } else {
      toast("Pemanasan Mesin 3:00");
    }
    say("Start Jarak Jauh & Pemanasan Mesin 3:00 aktif. Mesin otomatis berhenti saat selesai.");
  }

  function toggleShockTest() {
    var now = performance.now();
    st.shakingUntil = now + 1100;
    if (st.workshopMode) {
      say("Mode Bengkel aktif: getaran diabaikan agar teknisi nyaman bekerja.");
      toast("Mode Bengkel aktif");
      return;
    }
    if (!st.shockEnabled) {
      say("Sensor Getar sedang dinonaktifkan di menu Keamanan & Sistem.");
      toast("Sensor Getar OFF");
      return;
    }
    if (!st.locked) {
      st.locked = true;
      st.ign = false;
      st.acc = false;
      st.keyPos = "OFF";
      stopEngineAndReset();
    }
    st.alarmUntil = now + 7000;
    st.alarmReason = "vibration";
    st.bannerDismissed = false;
    say("Guncangan terdeteksi saat terkunci! Alarm Getar & Sirene berbunyi" + (V().hasSein ? " disertai lampu sein/hazard." : "."));
    toast("ALARM GETAR AKTIF!");
  }

  function toggleTamperTest() {
    var now = performance.now();
    if (st.workshopMode) {
      say("Mode Bengkel aktif: kontak fisik dapat diputar normal tanpa alarm.");
      toast("Mode Bengkel aktif");
      return;
    }
    if (!st.locked) {
      st.locked = true;
      st.ign = false;
      st.acc = false;
      st.keyPos = "OFF";
      stopEngineAndReset();
    }
    st.tamper = true;
    st.alarmUntil = now + 8000;
    st.alarmReason = "tamper";
    st.bannerDismissed = false;
    if (isMotor()) {
      say("Sabotase kontak! Mode Aman memblokir jalur kontak utama — mesin tetap mati & Sirene berbunyi!");
      toast("KONTAK TERBLOKIR!");
    } else {
      say("KONTAK PAKSA! Jumper kabel terdeteksi — True Immobilizer memutus jalur mesin, Sirene & hazard menyala!");
      toast("KONTAK PAKSA!");
    }
  }

  function setPhysicalKey(pos) {
    var prev = st.keyPos;
    st.keyPos = pos;
    if (pos === prev) return;
    if (pos === "OFF") {
      stopEngineAndReset();
      st.ign = false;
      st.acc = false;
      st.tamper = false;
      say("Kunci kontak fisik diputar ke OFF.");
      return;
    }
    if (st.locked && !st.workshopMode) {
      if (isMotor() || pos === "ON") {
        st.tamper = true;
        st.alarmUntil = performance.now() + 8000;
        st.alarmReason = "tamper";
        st.bannerDismissed = false;
        say(isMotor()
          ? "Kunci kontak dipaksa ON saat Mode Aman! Kelistrikan utama tetap terblokir & Sirene aktif."
          : "KONTAK PAKSA! Kunci diputar ON saat terkunci — True Immobilizer aktif & Sirene menyala.");
        toast(isMotor() ? "KONTAK TERBLOKIR!" : "KONTAK PAKSA!");
      }
      return;
    }
    if (pos === "ACC") {
      st.acc = true;
      st.ign = false;
      stopEngineAndReset();
      say("Kunci kontak di posisi ACC (Audio & kelistrikan aksesori aktif).");
    } else if (pos === "ON") {
      st.ign = true;
      if (!isMotor()) st.acc = true;
      say(isMotor()
        ? "Kunci kontak ON. Tahan tombol Starter stang untuk menghidupkan mesin."
        : "Kunci kontak ON. Tekan Pedal Rem lalu tekan Engine Start-Stop.");
    }
  }

  function handleStarterStangClick() {
    var now = performance.now();
    st.clickTimes = st.clickTimes.filter(function (t) { return now - t < 1100; });
    st.clickTimes.push(now);
    if (st.clickTimes.length >= 3) {
      st.clickTimes = [];
      if (!isConnected()) {
        say("Starter fisik 3× klik: ponsel pemilik tidak terdeteksi di dekat motor.");
        toast("Ponsel belum terhubung");
        return;
      }
      if (st.locked) {
        unlockVehicle(false);
        st.ign = true;
        st.keyPos = "ON";
        say("Starter fisik 3× klik berhasil! Kontak ON otomatis, tahan starter untuk hidupkan mesin.");
        toast("3× Klik: Kontak ON");
      } else if (!st.engine) {
        lockVehicle(false);
        say("Starter fisik 3× klik: kontak dimatikan & Mode Aman kembali aktif.");
      }
    }
  }

  function remotePress(btn) {
    st.rfLedUntil = performance.now() + 260;
    if (btn === "kunci") {
      lockVehicle(false);
    } else if (btn === "buka") {
      unlockVehicle(false);
    } else if (btn === "cari") {
      triggerFinder();
    } else if (btn === "mesin") {
      if (st.engine) {
        stopEngineAndReset();
        st.ign = false;
        st.acc = false;
        st.keyPos = "OFF";
        chirp(1);
        say("Remote: mesin dimatikan dengan aman.");
        toast("Mesin dimatikan");
      } else {
        startWarmup();
      }
    }
  }

  function handlePhoneRequireConn() {
    if (!isConnected()) {
      toast((isMotor() ? "Motor" : "Mobil") + " belum terhubung");
      return false;
    }
    return true;
  }

  // ---------- Rendering skeleton ----------
  function buildSkeleton() {
    var v = V();
    var m = isMotor();

    var switcherHtml = '<div class="skd-top">' +
      '<div class="skd-variants" role="tablist" aria-label="Pilih varian simulasi">' +
      Object.keys(VARIANTS).map(function (id) {
        var item = VARIANTS[id];
        var active = id === st.variantId;
        var accent = id === "autora-pro" ? "is-rose" : "is-violet";
        return '<button type="button" role="tab" aria-selected="' + active + '" data-skd-var="' + id + '" class="skd-var-btn ' + (active ? "is-active " + accent : "") + '">' +
          '<span>' + item.label + '</span>' +
          '<small>' + item.sub + '</small>' +
          '</button>';
      }).join("") +
      '</div>' +
      '<div class="skd-top-actions">' +
      '<button type="button" id="skd-sound" aria-pressed="' + st.soundOn + '" class="skd-tool-btn">' +
      ik("act_find_bike", "skd-ik-sm") + '<span>' + (st.soundOn ? "Suara ON" : "Suara") + '</span></button>' +
      '<button type="button" id="skd-reset" class="skd-tool-btn">Ulang</button>' +
      '</div></div>';

    var lampsSvg = v.lampu.map(function (l) {
      return '<circle cx="' + l[0] + '" cy="' + l[1] + '" r="' + l[2] + '" fill="url(#skd-gsorot)"/>';
    }).join("");
    var seinSvg = v.sein.map(function (s) {
      return '<circle cx="' + s[0] + '" cy="' + s[1] + '" r="' + s[2] + '" fill="url(#skd-gsein)"/>';
    }).join("");
    var bx = v.bunyi[0], by = v.bunyi[1];
    var bunyiSvg = [30, 52, 74].map(function (r) {
      return '<path d="M' + (bx - r) + " " + (by - r * 0.55) + "a" + r + " " + r + " 0 0 0 0 " + (r * 1.1) + "M" + (bx + r) + " " + (by - r * 0.55) + "a" + r + " " + r + " 0 0 1 0 " + (r * 1.1) + '"/>';
    }).join("");

    var stageHtml = '<div class="skd-stage-card">' +
      '<div id="skd-scene" class="skd-scene' + (m ? "" : " skd-flip-wind") + '">' +
      '<svg viewBox="0 6 880 480" preserveAspectRatio="xMidYMid meet" role="img" aria-label="Peragaan ' + (m ? "motor" : "mobil") + ' ' + v.label + '">' +
      '<defs>' +
      '<radialGradient id="skd-gsorot"><stop offset="0" stop-color="#fffbe6"/><stop offset=".25" stop-color="#fff2b8" stop-opacity=".75"/><stop offset="1" stop-color="#fff2b8" stop-opacity="0"/></radialGradient>' +
      '<radialGradient id="skd-gsein"><stop offset="0" stop-color="#fff0c0"/><stop offset=".3" stop-color="#ffa21f" stop-opacity=".88"/><stop offset="1" stop-color="#ff8a00" stop-opacity="0"/></radialGradient>' +
      '</defs>' +
      '<g class="skd-wind" stroke="#cfefff" stroke-opacity=".48" stroke-width="3" stroke-linecap="round"><path d="M20 150h120M690 120h150"/><path d="M-20 300h170M700 330h160"/><path d="M60 430h200M560 450h220"/></g>' +
      '<image id="skd-photo" href="' + v.photo + '" width="880" height="495"/>' +
      '<g id="skd-lamps" opacity="0">' + lampsSvg + "</g>" +
      '<g id="skd-sein" opacity="0">' + seinSvg + "</g>" +
      '<g id="skd-waves" opacity="0">' + bunyiSvg + "</g>" +
      "</svg></div>" +
      '<div class="skd-dist-row">' +
      '<label for="skd-dist" id="skd-dist-label" class="skd-dist-label"></label>' +
      '<input id="skd-dist" class="skd-slider" type="range" min="1" max="45" value="' + st.distance + '">' +
      "</div>" +
      '<p id="skd-narration" class="skd-narration" aria-live="polite"></p>' +
      '<div id="skd-summary" class="skd-summary"></div>' +
      "</div>";

    var dashInner = m
      ? '<rect x="6" y="6" width="508" height="178" rx="26" fill="#0c1318" stroke="#48535a" stroke-width="2"/><rect x="62" y="22" width="396" height="146" rx="14" fill="#04070a"/>' +
        '<g id="skd-lcd"><path d="M84 142q8-88 116-96h232" fill="none" stroke="#1a2a33" stroke-width="13"/>' +
        '<path id="skd-rpmbar" d="M84 142q8-88 116-96h232" fill="none" stroke="#00d2ff" stroke-width="13" pathLength="100" stroke-dasharray="0 200"/>' +
        '<text id="skd-spd" x="306" y="136" text-anchor="end" font-size="78" fill="#f4fbff">0</text>' +
        '<text x="316" y="136" font-size="16" fill="#9fb0ba">km/jam</text>' +
        '<text id="skd-volt" x="446" y="76" text-anchor="end" font-size="17" fill="#cfe6f0"></text>' +
        '<text id="skd-pos" x="446" y="154" text-anchor="end" font-size="14" fill="#9fb0ba"></text>' +
        '<text x="112" y="154" font-size="13" fill="#9fb0ba">rpm</text></g>' +
        dashLamp("kiri", 34, 40, 26) + dashLamp("kanan", 486, 40, 26) +
        dashLamp("mesin", 34, 82, 22) + dashLamp("aki", 34, 118, 22) +
        dashLamp("immo", 486, 82, 22) + dashLamp("bt", 486, 118, 22)
      : '<rect x="4" y="4" width="512" height="182" rx="60" fill="#0c0f12" stroke="#5e5138" stroke-width="2"/>' +
        '<g id="skd-lcd">' + gauge("skd-jrpm", 98, 96, 74, 8, 1, "x1000 rpm") + gauge("skd-jkec", 422, 96, 74, 200, 40, "km/jam") +
        '<text id="skd-spd" x="260" y="88" text-anchor="middle" font-size="42" fill="#fff8ea">0</text>' +
        '<text x="260" y="105" text-anchor="middle" font-size="12" fill="#bcb09b">km/jam</text>' +
        '<text id="skd-volt" x="260" y="128" text-anchor="middle" font-size="15" fill="#e5c07b"></text>' +
        '<text id="skd-pos" x="260" y="176" text-anchor="middle" font-size="14" fill="#bcb09b"></text></g>' +
        dashLamp("kiri", 208, 26, 22) + dashLamp("kanan", 312, 26, 22) +
        dashLamp("immo", 244, 26, 19) + dashLamp("bt", 277, 26, 19) +
        dashLamp("mesin", 204, 148, 20) + dashLamp("aki", 232, 148, 20) +
        dashLamp("rem", 260, 148, 20) + dashLamp("pintu", 288, 148, 20);

    var keyPositions = m ? ["OFF", "ON"] : ["OFF", "ACC", "ON"];
    var keyLabels = keyPositions.map(function (p) {
      var xy = pt(100, 100, 88, KEY_ANGLE[p] - 90);
      return '<text x="' + xy[0] + '" y="' + (xy[1] + 5) + '" text-anchor="middle" font-size="14" font-weight="700" fill="currentColor">' + p + "</text>";
    }).join("");

    var controlsHtml = '<div class="skd-panel">' +
      '<svg id="skd-dash" viewBox="0 0 520 190" role="img" aria-label="Panel instrumen">' + dashInner + "</svg>" +
      '<div class="skd-phys">' +
        '<div class="skd-key-col">' +
          '<svg id="skd-key-cyl" class="skd-key-cyl" viewBox="14 -2 184 176" role="button" tabindex="0" aria-label="Kunci kontak putar">' +
            '<circle cx="100" cy="100" r="68" fill="#22282d"/><circle cx="100" cy="100" r="64" fill="#12161a" stroke="#98a3aa" stroke-width="3"/>' +
            '<circle cx="100" cy="100" r="48" fill="#aab3b8"/><circle cx="100" cy="100" r="43" fill="#5b646a"/>' +
            '<g id="skd-key-turn"><circle cx="100" cy="100" r="38" fill="#c3cacf"/><path d="M92 58h16l6 14v60q0 26-14 26t-14-26V72z" fill="#14181b"/><path d="M96 66h8v44h-8z" fill="#8e999f"/><path d="M100 57l-6 9h12z" fill="var(--skd-ak)"/></g>' +
            keyLabels +
          "</svg>" +
          '<div class="skd-pos-btns">' +
          keyPositions.map(function (p) {
            return '<button type="button" data-skd-key="' + p + '" id="skd-kk-' + p + '">' + p + "</button>";
          }).join("") +
          "</div>" +
          '<span class="skd-hint">' + (m ? "Kunci kontak fisik" : "Kunci putar asli") + "</span>" +
        "</div>" +
        '<div class="skd-start-col">' +
          (m
            ? '<button type="button" id="skd-start-btn" class="skd-start is-motor" aria-label="Tombol starter stang">' + ik("motor_start", "skd-ik-lg") + "<span>STARTER</span></button>" +
              '<span class="skd-hint">Klik 3× cepat saat dekat untuk buka, atau tahan untuk starter</span>'
            : '<button type="button" id="skd-start-btn" class="skd-start is-car" aria-label="Tombol Start Stop">ENGINE<br>START<br>STOP<i></i></button>' +
              '<span class="skd-hint">Injak Rem + tekan untuk hidup/mati</span>') +
        "</div>" +
      "</div>" +
      '<div class="skd-switches">' +
      (m
        ? '<button type="button" id="skd-sw-stand">Standar Samping: <b>Turun</b></button>' +
          '<button type="button" id="skd-sw-gas">Tarik Gas</button>'
        : '<button type="button" id="skd-sw-brake">Pedal Rem</button>' +
          '<button type="button" id="skd-sw-hb">Rem Tangan</button>' +
          '<button type="button" id="skd-sw-door">Pintu</button>' +
          '<button type="button" id="skd-sw-gas">Pedal Gas</button>') +
      "</div>" +
      "</div>";

    var remoteAndSecurityHtml = '<div class="skd-side-grid">' +
      '<div class="skd-panel">' +
        '<div class="skd-panel-head"><h4>Remote Fisik 4 Tombol</h4><span class="skd-badge-mini">Cadangan Praktis</span></div>' +
        '<div class="skd-fob" id="skd-fob">' +
          '<div class="skd-fob-top"><span>SARAMA</span><i id="skd-rf-led"></i></div>' +
          '<div class="skd-fob-grid">' +
            '<button type="button" data-skd-rf="kunci">' + ik(m ? "motor_antitheft" : "car_lock", "skd-ik-sm") + "<span>Kunci</span></button>" +
            '<button type="button" data-skd-rf="buka">' + ik(m ? "motor_ignition" : "car_unlock", "skd-ik-sm") + "<span>Buka</span></button>" +
            '<button type="button" data-skd-rf="cari">' + ik(m ? "act_find_bike" : "car_siren", "skd-ik-sm") + "<span>Cari</span></button>" +
            '<button type="button" data-skd-rf="mesin">' + ik("motor_start", "skd-ik-sm") + "<span>Mesin</span></button>" +
          "</div>" +
        "</div>" +
        '<p class="skd-hint">Gunakan tombol Mesin untuk Start Jarak Jauh / Pemanasan atau mematikan mesin.</p>' +
      "</div>" +
      '<div class="skd-panel">' +
        '<div class="skd-panel-head"><h4>Uji Keamanan Instan</h4><span class="skd-badge-mini is-danger">Simulasi</span></div>' +
        '<div class="skd-test-btns">' +
          '<button type="button" id="skd-test-shake">' + ik("act_shock", "skd-ik-sm") + "<span>" + (m ? "Goyang Motor" : "Goyang Mobil") + "</span></button>" +
          '<button type="button" id="skd-test-tamper" class="is-danger">' + ik("security_system", "skd-ik-sm") + "<span>" + (m ? "Coba Bobol Kontak" : "Coba Jumper Kontak") + "</span></button>" +
        "</div>" +
        '<p class="skd-hint">' + (m
          ? "Saat Mode Aman, guncangan memicu Sirene & kontak paksa tetap terblokir."
          : "Uji sabotase kabel kontak: True Immobilizer memutus mesin, Sirene & hazard aktif.") + "</p>" +
      "</div>" +
      "</div>";

    var phoneHtml = '<div class="skd-phone-wrap">' +
      '<div class="skd-phone-frame">' +
        '<button type="button" id="skd-phone-pwr" class="skd-phone-pwr" aria-label="Matikan atau nyalakan ponsel" title="Matikan atau nyalakan ponsel"></button>' +
        '<div class="skd-phone-screen' + (m ? "" : " is-car") + '" id="skd-screen">' +
          '<div class="skd-statusbar"><span id="skd-clock">08.00</span><span id="skd-netstat">BT • 86%</span></div>' +
          '<div class="skd-app-body">' + buildPhoneBody() + "</div>" +
          '<button type="button" id="skd-offline-pill" class="skd-offline-pill" hidden></button>' +
          '<div id="skd-banner" class="skd-banner" hidden>' +
            '<b>PERINGATAN MODE AMAN!</b>' +
            '<p id="skd-banner-msg"></p>' +
            '<div class="skd-banner-acts">' +
              '<button type="button" id="skd-banner-lock">Hentikan &amp; Kunci</button>' +
              '<button type="button" id="skd-banner-close">Tutup</button>' +
            "</div>" +
          "</div>" +
          '<div id="skd-toast" class="skd-toast" role="status" hidden></div>' +
          '<div id="skd-sheet" class="skd-sheet" hidden></div>' +
          '<div id="skd-phone-off" class="skd-phone-off" hidden>' +
            '<svg width="56" height="28" viewBox="0 0 58 30" aria-hidden="true"><rect x="1.5" y="1.5" width="49" height="27" rx="6" fill="none" stroke="#69747c" stroke-width="3"/><path d="M54 10v10" stroke="#69747c" stroke-width="4" stroke-linecap="round"/><rect x="6" y="6" width="6" height="18" rx="2" fill="#ff5a52"/></svg>' +
            '<span>Ponsel pemilik mati</span>' +
            '<button type="button" id="skd-phone-on">Nyalakan Ponsel</button>' +
          "</div>" +
        "</div>" +
      "</div>" +
      '<p class="skd-hint skd-phone-hint">Tampilan ponsel menyerupai tema bawaan aplikasi • Tekan tombol samping kanan untuk simulasi ponsel mati</p>' +
      "</div>";

    root.className = "skd-root " + (m ? "is-motor" : "is-mobil");
    root.innerHTML = switcherHtml +
      '<div class="skd-grid">' +
        '<div class="skd-main-col">' + stageHtml + controlsHtml + remoteAndSecurityHtml + "</div>" +
        phoneHtml +
      "</div>";

    wireEvents();
    syncVisuals(performance.now());
  }

  function dashLamp(name, x, y, s) {
    var d = DASH_ICONS[name];
    return '<g class="skd-lamp" id="skd-l-' + name + '" style="--lc:' + d[0] + '"><svg x="' + (x - s / 2) + '" y="' + (y - s / 2) + '" width="' + s + '" height="' + s + '" viewBox="0 0 24 24">' + d[1] + "</svg></g>";
  }

  function gauge(id, cx, cy, r, max, step, unit) {
    var out = '<circle cx="' + cx + '" cy="' + cy + '" r="' + (r + 9) + '" fill="#0b1015" stroke="#5b656c" stroke-width="2"/>';
    for (var val = 0; val <= max; val += step / 2) {
      var deg = 140 + (val / max) * 260;
      var big = val % step === 0;
      var p1 = pt(cx, cy, r, deg);
      var p2 = pt(cx, cy, r - (big ? 10 : 5), deg);
      out += '<path d="M' + p1[0] + " " + p1[1] + "L" + p2[0] + " " + p2[1] + '" stroke="#e8eef2" stroke-width="' + (big ? 2.2 : 1.1) + '"/>';
      if (big) {
        var tp = pt(cx, cy, r - 20, deg);
        out += '<text x="' + tp[0] + '" y="' + (tp[1] + 4) + '" font-size="11" text-anchor="middle" fill="#dfe7ec">' + val + "</text>";
      }
    }
    return out + '<text x="' + cx + '" y="' + (cy + r * 0.58) + '" font-size="10.5" text-anchor="middle" fill="#9fb0ba">' + unit + "</text>" +
      '<g id="' + id + '" transform="rotate(140 ' + cx + " " + cy + ')"><path d="M' + (cx - 10) + " " + cy + "L" + (cx + r - 9) + " " + cy + '" stroke="#ff4a3d" stroke-width="3.2" stroke-linecap="round"/></g>' +
      '<circle cx="' + cx + '" cy="' + cy + '" r="8" fill="#252c31"/>';
  }

  function buildPhoneBody() {
    var v = V();
    var m = isMotor();
    var head = '<div class="skd-p-head"><div><b>AUTORA ' + (m ? "MOTOR" : "MOBIL") + '</b><small>' + v.theme + "</small></div>" +
      '<span class="skd-p-badge-veh">' + ik(m ? "vehicle_motor" : "vehicle_car", "skd-ik-sm") + "</span></div>" +
      '<div class="skd-p-hero"><img src="' + v.photo + '" alt="">' +
        '<div class="skd-p-hero-row is-top"><span class="skd-pil" id="skd-p-aman"></span><span class="skd-pil" id="skd-p-mesin"></span></div>' +
        '<div class="skd-p-hero-row is-bot"><span class="skd-pil" id="skd-p-hub"></span>' +
          '<span class="skd-p-hero-right">' +
            (v.hasTelemetry ? '<span class="skd-pil is-plain" id="skd-p-aki" style="color:#10e88a"></span>' : "") +
            (!m ? '<span class="skd-pil is-plain" id="skd-p-rem" style="color:#e5c07b"></span>' : "") +
          "</span></div>" +
      "</div>";

    if (m) {
      var cx = 170, cy = 98;
      var axy = pt(cx, cy, 73, 235);
      var nxy = pt(cx, cy, 73, 305);
      var fxy = pt(cx, cy, 101, 174);
      var wxy = pt(cx, cy, 101, 6);
      return head +
        '<div class="skd-kokpit" id="skd-kokpit">' +
          '<div class="skd-sek">KONTROL UTAMA</div>' +
          '<svg class="skd-halo" viewBox="0 0 340 176">' +
            '<defs>' +
              '<linearGradient id="skd-sy1"><stop offset="0" stop-color="#173147" stop-opacity="0"/><stop offset="1" stop-color="#1d4260"/></linearGradient>' +
              '<linearGradient id="skd-sy2" x1="1" x2="0"><stop offset="0" stop-color="#173147" stop-opacity="0"/><stop offset="1" stop-color="#1d4260"/></linearGradient>' +
              '<linearGradient id="skd-sg1"><stop offset="0" stop-color="#7dd3fc" stop-opacity="0"/><stop offset="1" stop-color="#7dd3fc"/></linearGradient>' +
              '<linearGradient id="skd-sg2" x1="1" x2="0"><stop offset="0" stop-color="#7dd3fc" stop-opacity="0"/><stop offset="1" stop-color="#7dd3fc"/></linearGradient>' +
              '<radialGradient id="skd-dial-bg" cy=".35"><stop offset="0" stop-color="#17303f"/><stop offset="1" stop-color="#050b12"/></radialGradient>' +
            '</defs>' +
            '<g role="button" tabindex="0" id="skd-h-aman" aria-label="Mode Aman"><rect x="2" y="2" width="160" height="72" fill="transparent"/><path d="' + sectorPath(cx, cy, 58, 88, 206, 58) + '" stroke-width="2" stroke-linejoin="round"/>' + ikG("motor_antitheft", axy[0], axy[1], 20) + '<text x="4" y="18">MODE AMAN</text></g>' +
            '<g role="button" tabindex="0" id="skd-h-normal" aria-label="Mode Normal"><rect x="178" y="2" width="160" height="72" fill="transparent"/><path d="' + sectorPath(cx, cy, 58, 88, 276, 58) + '" stroke-width="2" stroke-linejoin="round"/>' + ikG("motor_ignition", nxy[0], nxy[1], 20) + '<text x="336" y="18" text-anchor="end">MODE NORMAL</text></g>' +
            '<g role="button" tabindex="0" id="skd-h-cari" aria-label="Cari Motor"><path d="' + sectorPath(cx, cy, 58, 154, 150, 48) + '" fill="url(#skd-sy1)" stroke="url(#skd-sg1)" stroke-width="1.6"/><g color="#00e5ff">' + ikG("act_find_bike", fxy[0], fxy[1] - 10, 21) + '</g><text x="' + (fxy[0] - 4) + '" y="' + (fxy[1] + 16) + '" text-anchor="middle">CARI MOTOR</text></g>' +
            '<g role="button" tabindex="0" id="skd-h-panas" aria-label="Pemanasan Mesin"><path d="' + sectorPath(cx, cy, 58, 154, -18, 48) + '" fill="url(#skd-sy2)" stroke="url(#skd-sg2)" stroke-width="1.6"/><g color="#00e5ff" id="skd-panas-ik">' + ikG("quick_warmup", wxy[0], wxy[1] - 10, 21) + '</g><text x="' + (wxy[0] + 2) + '" y="' + (wxy[1] + 16) + '" text-anchor="middle" id="skd-panas-t">PANASKAN</text></g>' +
            '<g role="button" tabindex="0" id="skd-dial-m" aria-label="Kontak dan Starter">' +
              '<circle cx="170" cy="98" r="50" fill="#0a1420" stroke="#475569" stroke-width="1.6"/>' +
              '<circle cx="170" cy="98" r="43" fill="url(#skd-dial-bg)"/>' +
              '<circle id="skd-dc" cx="170" cy="98" r="42" fill="none" stroke="#ff8a2b" stroke-width="3.4"/>' +
              '<circle id="skd-dtahan" cx="170" cy="98" r="47" fill="none" stroke="#10e88a" stroke-width="4" stroke-linecap="round" pathLength="100" stroke-dasharray="0 200" transform="rotate(-90 170 98)"/>' +
              ikG("motor_start", 170, 88, 26, "skd-dik1") +
              ikG("hud_power_off", 170, 88, 26, "skd-dik2") +
              '<text id="skd-dt" x="170" y="115" text-anchor="middle" style="font-weight:800"></text>' +
            "</g>" +
          "</svg>" +
          '<button type="button" class="skd-card-btn skd-auto-btn" id="skd-auto-btn">' + ik("act_autostart", "skd-ik-sm") + '<span>Auto Buka / Kunci (Proximity)</span></button>' +
          '<button type="button" class="skd-card-btn skd-aman-bar" id="skd-open-sheet">' + ik("security_system", "skd-ik-sm") + '<span><b>KEAMANAN &amp; SISTEM</b><small id="skd-aman-sub"></small></span><em>4 fitur ›</em></button>' +
          '<div class="skd-dock"><span><b id="skd-dock-title">' + (v.hasTelemetry ? "Pantauan Aktif" : "Mode Offline") + '</b><small id="skd-dock-sub"></small></span><button type="button" class="skd-mini-btn" id="skd-park-btn">Simpan Parkir</button></div>' +
        "</div>";
    }

    var ticks = "";
    for (var i = 0; i < 60; i++) {
      var a = pt(67, 67, 57, i * 6);
      var b = pt(67, 67, i % 15 === 0 ? 50 : (i % 5 === 0 ? 52.5 : 54.5), i * 6);
      ticks += '<path d="M' + a[0] + " " + a[1] + "L" + b[0] + " " + b[1] + '" stroke="#e5c07b" stroke-opacity="' + (i % 5 === 0 ? 1 : 0.45) + '" stroke-width="' + (i % 15 === 0 ? 2.2 : 1.1) + '"/>';
    }
    var mTopR = 'style="--m:radial-gradient(circle 74px at calc(100% + 50px) 99.5%,#0000 98%,#000)"';
    var mTopL = 'style="--m:radial-gradient(circle 74px at -50px 99.5%,#0000 98%,#000)"';
    var mBotR = 'style="--m:radial-gradient(circle 74px at calc(100% + 50px) .5%,#0000 98%,#000)"';
    var mBotL = 'style="--m:radial-gradient(circle 74px at -50px .5%,#0000 98%,#000)"';

    return head +
      '<div class="skd-kokpit" id="skd-kokpit">' +
        '<div class="skd-tele" id="skd-tele"></div>' +
        '<div class="skd-sek">AKSES CEPAT</div>' +
        '<div class="skd-tiga">' +
          '<button type="button" class="skd-tk" id="skd-c-panas">' + ik("quick_warmup", "skd-ik-sm") + "<span>PANASKAN</span></button>" +
          '<button type="button" class="skd-tk" id="skd-c-cari">' + ik("car_siren", "skd-ik-sm") + "<span>CARI MOBIL</span></button>" +
          '<button type="button" class="skd-tk" id="skd-c-senyap">' + ik("car_silent", "skd-ik-sm") + "<span>SENYAP</span></button>" +
        "</div>" +
        '<div class="skd-jam">' +
          '<button type="button" class="skd-tk" id="skd-c-kunci" ' + mTopR + ">" + ik("car_lock", "skd-ik-sm") + "<span>KUNCI PINTU</span></button>" +
          '<button type="button" class="skd-tk" id="skd-c-acc" ' + mTopL + ">" + ik("car_climate", "skd-ik-sm") + "<span>ACC / AUDIO</span></button>" +
          '<button type="button" class="skd-tk" id="skd-c-buka" ' + mBotR + ">" + ik("car_unlock", "skd-ik-sm") + "<span>BUKA PINTU</span></button>" +
          '<button type="button" class="skd-tk" id="skd-c-kontak" ' + mBotL + ">" + ik("dial_contact", "skd-ik-sm") + "<span>KONTAK</span></button>" +
          '<svg class="skd-car-dial" id="skd-dial-c" viewBox="0 0 134 134" role="button" tabindex="0" aria-label="Mesin Mobil">' +
            '<defs><radialGradient id="skd-dl" cy=".3"><stop offset="0" stop-color="#2a251d"/><stop offset="1" stop-color="#09090b"/></radialGradient></defs>' +
            '<circle cx="67" cy="67" r="64" fill="#0d0c0b" stroke="#c59b5f" stroke-width="3"/>' + ticks +
            '<circle cx="67" cy="67" r="46" fill="url(#skd-dl)" stroke="#e5c07b" stroke-opacity=".6"/>' +
            '<circle id="skd-dtahan" cx="67" cy="67" r="61" fill="none" stroke="#10e88a" stroke-width="4.5" stroke-linecap="round" pathLength="100" stroke-dasharray="0 200" transform="rotate(-90 67 67)"/>' +
            ikG("car_start", 67, 50, 29, "skd-dw") +
            '<text id="skd-dj" x="67" y="82">MESIN</text>' +
            '<text id="skd-dt" x="67" y="96" style="font-size:9px;font-weight:700;fill:#c9bda6"></text>' +
          "</svg>" +
        "</div>" +
        '<button type="button" class="skd-card-btn skd-aman-bar" id="skd-open-sheet">' + ik("security_system", "skd-ik-sm") + '<span><b>KEAMANAN &amp; SISTEM</b><small id="skd-aman-sub"></small></span><em>4 fitur ›</em></button>' +
        '<div class="skd-dock"><span><b id="skd-dock-title">Pantauan Aktif</b><small id="skd-dock-sub"></small></span><button type="button" class="skd-mini-btn" id="skd-park-btn">Simpan Parkir</button></div>' +
      "</div>";
  }

  function renderSheet() {
    var sheet = document.getElementById("skd-sheet");
    if (!sheet) return;
    if (!st.sheetOpen || !isConnected()) {
      sheet.hidden = true;
      sheet.innerHTML = "";
      return;
    }
    var m = isMotor();
    var row = function (id, icon, title, desc, on, color) {
      return '<button type="button" class="skd-jl' + (on ? " is-on" : "") + '" id="' + id + '" style="--ta:' + color + '">' +
        ik(icon, "skd-ik-sm") +
        "<span><b>" + title + "</b><small>" + desc + "</small></span>" +
        "<i>" + (on ? "ON" : "OFF") + "</i></button>";
    };
    var rows = m
      ? [
          row("skd-q-shock", "act_shock", "Sensor Getar", st.shockEnabled ? "Aktif memantau guncangan saat Mode Aman" : "Nonaktif sementara", st.shockEnabled, "#ff5a52"),
          row("skd-q-silent", "act_silent", "Mode Senyap", st.silentMode ? "Tanpa bunyi konfirmasi sirene" : "Bunyi konfirmasi normal", st.silentMode, "#00d2ff"),
          row("skd-q-save", "act_batt_saver", "Mode Hemat Daya", st.powerSave ? "Aktif untuk parkir lama" : "Nonaktif (respons instan)", st.powerSave, "#10e88a"),
          row("skd-q-work", "util_workshop", "Mode Bengkel", st.workshopMode ? "Alarm dinonaktifkan saat servis" : "Nonaktif", st.workshopMode, "#facc15")
        ]
      : [
          row("skd-q-prox", "act_autostart", "Auto Buka / Kunci", st.proxEnabled ? "Aktif (mendekat buka, menjauh kunci)" : "Nonaktif", st.proxEnabled, "#10e88a"),
          row("skd-q-shock", "act_shock", "Sensor Getar", st.shockEnabled ? "Aktif memantau guncangan & pintu" : "Nonaktif sementara", st.shockEnabled, "#ff5a52"),
          row("skd-q-brakelk", "set_kunci_rem", "Kunci Rem Otomatis", st.autoBrakeLock ? "Pintu mengunci saat rem diinjak" : "Nonaktif", st.autoBrakeLock, "#e5c07b"),
          row("skd-q-work", "util_workshop", "Mode Bengkel", st.workshopMode ? "Alarm dinonaktifkan saat servis" : "Nonaktif", st.workshopMode, "#facc15")
        ];

    sheet.hidden = false;
    sheet.innerHTML = '<div class="skd-sheet-box" role="dialog" aria-label="Keamanan dan Sistem">' +
      "<h4>Keamanan &amp; Sistem " + (m ? "Motor" : "Mobil") + "</h4>" +
      rows.join("") +
      '<button type="button" class="skd-mini-btn" id="skd-q-close">Tutup</button>' +
      "</div>";

    var bind = function (id, fn) {
      var el = document.getElementById(id);
      if (el) el.addEventListener("click", function () { fn(); renderSheet(); syncVisuals(performance.now()); });
    };
    bind("skd-q-prox", function () {
      st.proxEnabled = !st.proxEnabled;
      toast("Auto Buka / Kunci " + (st.proxEnabled ? "ON" : "OFF"));
      say("Auto Buka / Kunci (Proximity) " + (st.proxEnabled ? "diaktifkan." : "dinonaktifkan."));
    });
    bind("skd-q-shock", function () {
      st.shockEnabled = !st.shockEnabled;
      toast("Sensor Getar " + (st.shockEnabled ? "ON" : "OFF"));
      say("Sensor Getar " + (st.shockEnabled ? "diaktifkan." : "dinonaktifkan."));
    });
    bind("skd-q-silent", function () {
      st.silentMode = !st.silentMode;
      toast("Mode Senyap " + (st.silentMode ? "ON" : "OFF"));
      say("Mode Senyap " + (st.silentMode ? "diaktifkan." : "dinonaktifkan."));
    });
    bind("skd-q-save", function () {
      st.powerSave = !st.powerSave;
      if (st.powerSave) { st.locked = true; stopEngineAndReset(); st.ign = false; st.keyPos = "OFF"; }
      toast("Mode Hemat Daya " + (st.powerSave ? "ON" : "OFF"));
      say(st.powerSave ? "Mode Hemat Daya aktif: kendaraan terkunci hemat aki untuk parkir lama." : "Mode Hemat Daya dimatikan.");
    });
    bind("skd-q-brakelk", function () {
      st.autoBrakeLock = !st.autoBrakeLock;
      toast("Kunci Rem Otomatis " + (st.autoBrakeLock ? "ON" : "OFF"));
      say("Kunci Rem Otomatis " + (st.autoBrakeLock ? "diaktifkan." : "dinonaktifkan."));
    });
    bind("skd-q-work", function () {
      st.workshopMode = !st.workshopMode;
      if (st.workshopMode) {
        st.alarmUntil = 0;
        st.antiBegalStage = 0;
        st.tamper = false;
      }
      toast("Mode Bengkel " + (st.workshopMode ? "ON" : "OFF"));
      say(st.workshopMode ? "Mode Bengkel aktif: alarm & Anti-Begal sementara nonaktif untuk servis." : "Mode Bengkel dimatikan. Keamanan kembali siaga.");
    });
    var closeBtn = document.getElementById("skd-q-close");
    if (closeBtn) closeBtn.addEventListener("click", function () { st.sheetOpen = false; renderSheet(); });
  }

  function wireEvents() {
    root.querySelectorAll("[data-skd-var]").forEach(function (btn) {
      btn.addEventListener("click", function () {
        var nextId = btn.getAttribute("data-skd-var");
        if (!VARIANTS[nextId] || nextId === st.variantId) return;
        var keepSound = st.soundOn;
        st = freshState(nextId);
        st.soundOn = keepSound;
        say(isMotor()
          ? V().label + " siap & ponsel terhubung (" + V().connLabel + "). Coba Mode Aman, Start Jarak Jauh, atau Uji Keamanan."
          : "Autora Pro siap & ponsel terhubung. Coba Kunci/Buka Pintu, Start Jarak Jauh, atau Uji Jumper Kontak.");
        buildSkeleton();
      });
    });

    var soundBtn = document.getElementById("skd-sound");
    if (soundBtn) {
      soundBtn.addEventListener("click", function () {
        st.soundOn = !st.soundOn;
        if (st.soundOn) {
          ensureAudio();
          chirp(1, true);
        } else {
          closeAudio();
        }
        setAttr(soundBtn, "aria-pressed", st.soundOn);
        var sp = soundBtn.querySelector("span");
        if (sp) sp.textContent = st.soundOn ? "Suara ON" : "Suara";
      });
    }

    var resetBtn = document.getElementById("skd-reset");
    if (resetBtn) {
      resetBtn.addEventListener("click", function () {
        var keepSound = st.soundOn;
        st = freshState(st.variantId);
        st.soundOn = keepSound;
        say("Simulasi diulang ke posisi awal parkir aman.");
        buildSkeleton();
      });
    }

    var distEl = document.getElementById("skd-dist");
    if (distEl) {
      distEl.addEventListener("input", function () {
        st.prevDistance = st.distance;
        st.distance = +distEl.value;
        handleDistanceChange();
      });
    }

    root.querySelectorAll("[data-skd-key]").forEach(function (btn) {
      btn.addEventListener("click", function () {
        setPhysicalKey(btn.getAttribute("data-skd-key"));
      });
    });

    var keyCyl = document.getElementById("skd-key-cyl");
    if (keyCyl) {
      var rotateNext = function () {
        var order = isMotor() ? ["OFF", "ON"] : ["OFF", "ACC", "ON"];
        var idx = order.indexOf(st.keyPos);
        setPhysicalKey(order[(idx + 1) % order.length]);
      };
      keyCyl.addEventListener("click", rotateNext);
      keyCyl.addEventListener("keydown", function (e) {
        if (e.key === " " || e.key === "Enter") { e.preventDefault(); rotateNext(); }
      });
    }

    var startBtn = document.getElementById("skd-start-btn");
    if (startBtn) {
      if (isMotor()) {
        bindPress(startBtn, function () {
          handleStarterStangClick();
          if (st.ign && !st.engine && !st.locked) {
            st.starterManual = true;
            st.starterUntil = performance.now() + 900;
            say("Tombol starter stang ditekan...");
          }
        }, function () {
          st.starterManual = false;
        });
      } else {
        startBtn.addEventListener("click", function () {
          if (st.locked && !st.workshopMode) {
            toast("Buka pintu dulu");
            say("Tombol Start-Stop terkunci selama pintu & True Immobilizer aktif.");
            return;
          }
          if (st.engine) {
            stopEngineAndReset();
            st.ign = false;
            st.acc = false;
            st.keyPos = "OFF";
            say("Mesin mobil dimatikan lewat tombol Start-Stop.");
          } else if (st.brakePedal) {
            st.locked = false;
            st.ign = true;
            st.acc = true;
            st.keyPos = "ON";
            startCrank(900);
          } else if (!st.acc) {
            st.acc = true;
            st.ign = false;
            st.keyPos = "ACC";
            say("Mode ACC aktif. Injak Pedal Rem lalu tekan Start-Stop untuk hidupkan mesin.");
          } else if (!st.ign) {
            st.ign = true;
            st.keyPos = "ON";
            say("Kontak ON aktif. Injak Pedal Rem lalu tekan Start-Stop untuk hidupkan mesin.");
          } else {
            st.ign = false;
            st.acc = false;
            st.keyPos = "OFF";
            say("Kontak dimatikan.");
          }
        });
      }
    }

    var swStand = document.getElementById("skd-sw-stand");
    if (swStand) {
      swStand.addEventListener("click", function () {
        st.sideStandDown = !st.sideStandDown;
        if (st.sideStandDown) {
          st.throttle = false;
          if (st.engine) {
            stopEngineAndReset();
            say("Standar samping diturunkan: mesin otomatis mati demi keamanan.");
          } else {
            say("Standar samping diturunkan.");
          }
        } else {
          say("Standar samping dinaikkan. Motor siap melaju saat mesin hidup.");
        }
      });
    }

    var swBrake = document.getElementById("skd-sw-brake");
    if (swBrake) {
      swBrake.addEventListener("click", function () {
        st.brakePedal = !st.brakePedal;
        if (st.brakePedal && st.engine && st.autoBrakeLock && !st.locked) {
          st.locked = true;
          chirp(1);
          say("Pedal rem diinjak saat mesin hidup: Kunci Rem Otomatis mengunci pintu.");
        } else {
          say(st.brakePedal ? "Pedal rem diinjak." : "Pedal rem dilepas.");
        }
      });
    }

    var swHb = document.getElementById("skd-sw-hb");
    if (swHb) {
      swHb.addEventListener("click", function () {
        st.handbrakeUp = !st.handbrakeUp;
        if (st.handbrakeUp) st.throttle = false;
        say(st.handbrakeUp ? "Rem tangan ditarik (siap untuk Start Jarak Jauh / Pemanasan)." : "Rem tangan diturunkan.");
      });
    }

    var swDoor = document.getElementById("skd-sw-door");
    if (swDoor) {
      swDoor.addEventListener("click", function () {
        st.doorOpen = !st.doorOpen;
        if (st.doorOpen && st.locked && !st.workshopMode) {
          st.alarmUntil = performance.now() + 7000;
          st.alarmReason = "door";
          st.bannerDismissed = false;
          say("Pintu dibuka paksa saat terkunci! Alarm Pintu & Sirene berbunyi!");
          toast("ALARM PINTU!");
        } else {
          say(st.doorOpen ? "Pintu mobil dibuka." : "Pintu mobil ditutup.");
        }
      });
    }

    var swGas = document.getElementById("skd-sw-gas");
    if (swGas) {
      swGas.addEventListener("click", function () {
        if (!st.engine) {
          toast("Hidupkan mesin dulu");
          return;
        }
        if (isMotor() && st.sideStandDown) {
          toast("Naikkan standar samping dulu");
          return;
        }
        if (!isMotor() && st.handbrakeUp) {
          toast("Turunkan rem tangan dulu");
          return;
        }
        st.throttle = !st.throttle;
        say(st.throttle ? (isMotor() ? "Motor melaju! Coba jauhkan jarak ponsel untuk uji Anti-Begal." : "Mobil melaju! Coba jauhkan jarak ponsel untuk uji Anti-Begal 3 tahap.") : "Gas dilepas, kendaraan berhenti.");
      });
    }

    root.querySelectorAll("[data-skd-rf]").forEach(function (btn) {
      btn.addEventListener("click", function () {
        remotePress(btn.getAttribute("data-skd-rf"));
      });
    });

    var shakeBtn = document.getElementById("skd-test-shake");
    if (shakeBtn) shakeBtn.addEventListener("click", toggleShockTest);

    var tamperBtn = document.getElementById("skd-test-tamper");
    if (tamperBtn) tamperBtn.addEventListener("click", toggleTamperTest);

    // Phone side power button & wake button
    var pwrToggle = function () {
      st.phoneOn = !st.phoneOn;
      say(st.phoneOn ? "Ponsel pemilik dinyalakan kembali." : "Ponsel pemilik mati! Jika mesin sedang hidup, Anti-Begal akan memantau.");
      handleDistanceChange();
    };
    var pwrBtn = document.getElementById("skd-phone-pwr");
    var wakeBtn = document.getElementById("skd-phone-on");
    if (pwrBtn) pwrBtn.addEventListener("click", pwrToggle);
    if (wakeBtn) wakeBtn.addEventListener("click", pwrToggle);

    var bLock = document.getElementById("skd-banner-lock");
    if (bLock) bLock.addEventListener("click", function () { st.bannerDismissed = true; lockVehicle(false); });
    var bClose = document.getElementById("skd-banner-close");
    if (bClose) bClose.addEventListener("click", function () { st.bannerDismissed = true; });

    var sheet = document.getElementById("skd-sheet");
    if (sheet) {
      sheet.addEventListener("click", function (e) {
        if (e.target === sheet) { st.sheetOpen = false; renderSheet(); }
      });
    }

    var openSheet = document.getElementById("skd-open-sheet");
    if (openSheet) openSheet.addEventListener("click", function () { if (handlePhoneRequireConn()) { st.sheetOpen = true; renderSheet(); } });

    var parkBtn = document.getElementById("skd-park-btn");
    if (parkBtn) {
      parkBtn.addEventListener("click", function () {
        st.parkedAt = st.parkedAt ? null : new Date();
        toast(st.parkedAt ? "Lokasi parkir tersimpan" : "Lokasi parkir dihapus");
      });
    }

    // Motor phone actions
    var hAman = document.getElementById("skd-h-aman");
    if (hAman) hAman.addEventListener("click", function () { if (handlePhoneRequireConn()) lockVehicle(false); });
    var hNormal = document.getElementById("skd-h-normal");
    if (hNormal) hNormal.addEventListener("click", function () { if (handlePhoneRequireConn()) unlockVehicle(false); });
    var hCari = document.getElementById("skd-h-cari");
    if (hCari) hCari.addEventListener("click", function () { if (handlePhoneRequireConn()) triggerFinder(); });
    var hPanas = document.getElementById("skd-h-panas");
    if (hPanas) hPanas.addEventListener("click", function () { if (handlePhoneRequireConn()) startWarmup(); });
    var autoBtn = document.getElementById("skd-auto-btn");
    if (autoBtn) {
      autoBtn.addEventListener("click", function () {
        if (!handlePhoneRequireConn()) return;
        st.proxEnabled = !st.proxEnabled;
        toast("Auto Buka / Kunci " + (st.proxEnabled ? "ON" : "OFF"));
        say("Auto Buka / Kunci (Proximity) " + (st.proxEnabled ? "diaktifkan." : "dinonaktifkan."));
      });
    }
    var dialM = document.getElementById("skd-dial-m");
    if (dialM) {
      dialM.addEventListener("click", function () {
        if (!handlePhoneRequireConn()) return;
        if (st.engine) {
          stopEngineAndReset();
          st.ign = false;
          st.keyPos = "OFF";
          say("Kontak & mesin motor dimatikan dari aplikasi.");
          toast("Mesin dimatikan");
        } else if (!st.ign) {
          if (st.locked) {
            st.locked = false;
            st.tamper = false;
            st.alarmUntil = 0;
          }
          st.ign = true;
          st.keyPos = "ON";
          chirp(2);
          flashSein(2);
          say("Kontak ON! Ketuk dial tengah sekali lagi untuk memutar starter.");
          toast("Kontak ON");
        } else {
          startCrank(850);
          toast("Starter...");
        }
      });
    }

    // Car phone actions
    var cPanas = document.getElementById("skd-c-panas");
    if (cPanas) cPanas.addEventListener("click", function () { if (handlePhoneRequireConn()) startWarmup(); });
    var cCari = document.getElementById("skd-c-cari");
    if (cCari) cCari.addEventListener("click", function () { if (handlePhoneRequireConn()) triggerFinder(); });
    var cSenyap = document.getElementById("skd-c-senyap");
    if (cSenyap) {
      cSenyap.addEventListener("click", function () {
        if (!handlePhoneRequireConn()) return;
        st.silentMode = !st.silentMode;
        toast("Mode Senyap " + (st.silentMode ? "ON" : "OFF"));
        say("Mode Senyap " + (st.silentMode ? "diaktifkan." : "dinonaktifkan."));
      });
    }
    var cKunci = document.getElementById("skd-c-kunci");
    if (cKunci) cKunci.addEventListener("click", function () { if (handlePhoneRequireConn()) lockVehicle(false); });
    var cBuka = document.getElementById("skd-c-buka");
    if (cBuka) cBuka.addEventListener("click", function () { if (handlePhoneRequireConn()) unlockVehicle(false); });
    var cAcc = document.getElementById("skd-c-acc");
    if (cAcc) {
      cAcc.addEventListener("click", function () {
        if (!handlePhoneRequireConn()) return;
        if (st.locked && !st.workshopMode) { toast("Buka pintu dulu"); return; }
        st.acc = !st.acc;
        if (!st.ign) st.keyPos = st.acc ? "ACC" : "OFF";
        toast("ACC / Audio " + (st.acc ? "ON" : "OFF"));
        say("ACC / Audio " + (st.acc ? "dinyalakan." : "dimatikan."));
      });
    }
    var cKontak = document.getElementById("skd-c-kontak");
    if (cKontak) {
      cKontak.addEventListener("click", function () {
        if (!handlePhoneRequireConn()) return;
        if (st.locked && !st.workshopMode) { toast("Buka pintu dulu"); return; }
        if (st.ign) {
          stopEngineAndReset();
          st.ign = false;
          st.keyPos = st.acc ? "ACC" : "OFF";
          toast("Kontak OFF");
          say("Kontak mobil dimatikan.");
        } else {
          st.ign = true;
          st.acc = true;
          st.keyPos = "ON";
          toast("Kontak ON");
          say("Kontak mobil ON. Ketuk dial MESIN untuk menyalakan.");
        }
      });
    }
    var dialC = document.getElementById("skd-dial-c");
    if (dialC) {
      dialC.addEventListener("click", function () {
        if (!handlePhoneRequireConn()) return;
        if (st.engine) {
          stopEngineAndReset();
          st.ign = false;
          st.acc = false;
          st.keyPos = "OFF";
          say("Mesin mobil dimatikan dari aplikasi.");
          toast("Mesin dimatikan");
        } else if (!st.handbrakeUp) {
          say("Start Jarak Jauh ditolak demi keamanan: tarik Rem Tangan dulu.");
          toast("Tarik Rem Tangan dulu");
        } else {
          st.locked = false;
          st.ign = true;
          st.acc = true;
          startCrank(900);
          toast("Menyalakan mesin...");
        }
      });
    }
  }

  function handleDistanceChange() {
    var conn = isConnected();
    if (!conn && st.lastConnected) {
      if (st.engine && !st.workshopMode && st.antiBegalStage === 0) {
        st.antiBegalStage = 1;
        st.antiBegalTimerMs = isMotor() ? 5000 : 4000;
        say(isMotor()
          ? "Koneksi putus saat mesin hidup! Anti-Begal menghitung mundur 5 detik..."
          : "Koneksi putus saat mesin hidup! Anti-Begal Tahap 1 aktif (peringatan 4 detik)...");
      } else if (!st.engine && st.proxEnabled && !st.locked && st.distance >= PROX_LOCK_M) {
        lockVehicle(true);
      }
    } else if (conn && !st.lastConnected) {
      if (st.antiBegalStage === 1 || st.antiBegalStage === 2) {
        st.antiBegalStage = 0;
        st.antiBegalTimerMs = 0;
        say("Ponsel pemilik terhubung kembali! Peringatan Anti-Begal dibatalkan.");
        toast("Anti-Begal dibatalkan");
      }
    }

    if (conn && !st.engine && st.proxEnabled) {
      if (st.distance >= PROX_LOCK_M && st.prevDistance < PROX_LOCK_M && !st.locked) {
        lockVehicle(true);
      } else if (st.distance <= PROX_UNLOCK_M && st.prevDistance > PROX_UNLOCK_M && st.locked && st.antiBegalStage < 3) {
        unlockVehicle(true);
      }
    }
    st.lastConnected = conn;
  }

  function tick(dtMs, now) {
    // Starter auto completion
    if (st.starterUntil > 0 && now >= st.starterUntil) {
      st.starterUntil = 0;
      if (st.ign && (!st.locked || st.warmupMs > 0)) {
        st.engine = true;
        st.keyPos = "ON";
        if (st.warmupMs > 0) {
          say("Mesin hidup! Pemanasan Mesin berjalan " + mmss(st.warmupMs) + ".");
        } else {
          say(isMotor() ? "Mesin motor hidup! Coba Tarik Gas atau geser jarak ponsel." : "Mesin mobil hidup! Turunkan Rem Tangan lalu tekan Pedal Gas untuk simulasi melaju.");
        }
        toast("Mesin hidup");
      }
    }

    // Warmup timer
    if (st.warmupMs > 0 && st.engine) {
      st.warmupMs = Math.max(0, st.warmupMs - dtMs);
      if (st.warmupMs === 0) {
        var safeToStop = isMotor() ? st.sideStandDown : st.handbrakeUp;
        if (safeToStop) {
          stopEngineAndReset();
          st.ign = false;
          st.acc = false;
          st.keyPos = "OFF";
          st.locked = true;
          chirp(1);
          say("Pemanasan Mesin selesai! Mesin otomatis mati & kendaraan terkunci aman.");
          toast("Pemanasan selesai");
        } else {
          say("Waktu pemanasan habis, namun mesin tetap menyala karena kendaraan sedang siaga jalan.");
        }
      }
    }

    // Anti-Begal progression
    if (st.antiBegalStage === 1 || st.antiBegalStage === 2) {
      st.antiBegalTimerMs = Math.max(0, st.antiBegalTimerMs - dtMs);
      if (st.antiBegalTimerMs === 0) {
        if (isMotor()) {
          st.antiBegalStage = 3;
          st.engine = false;
          st.ign = false;
          st.keyPos = "OFF";
          st.throttle = false;
          st.locked = true;
          st.warmupMs = 0;
          st.alarmUntil = now + 8000;
          st.alarmReason = "begal";
          say("ANTI-BEGAL AKTIF! Mesin motor dimatikan & Mode Aman terkunci permanen disertai Sirene.");
        } else if (st.antiBegalStage === 1) {
          st.antiBegalStage = 2;
          st.antiBegalTimerMs = 4000;
          say("ANTI-BEGAL TAHAP 2! Sirene & lampu hazard aktif, bersiap memutus jalur mesin...");
        } else {
          st.antiBegalStage = 3;
          st.engine = false;
          st.ign = false;
          st.acc = false;
          st.keyPos = "OFF";
          st.throttle = false;
          st.locked = true;
          st.warmupMs = 0;
          st.alarmUntil = now + 8000;
          st.alarmReason = "begal";
          say("ANTI-BEGAL TAHAP 3! Mesin mobil mati & True Immobilizer terkunci total!");
        }
      }
    }

    // Speed, RPM, Volt, Temp smoothing
    var dt = dtMs / 1000;
    var m = isMotor();
    var targetSpeed = (st.engine && st.throttle) ? (m ? 45 : 62) : 0;
    st.speed += (targetSpeed - st.speed) * Math.min(1, dt / (st.throttle ? 1.6 : 0.7));
    if (st.speed < 0.3) st.speed = 0;

    var cranking = now < st.starterUntil;
    var targetRpm = st.engine
      ? (m ? 1500 : 850) + st.speed * (m ? 92 : 34)
      : (cranking ? 300 : 0);
    st.rpm += (targetRpm - st.rpm) * Math.min(1, dt / 0.18);

    var targetVolt = cranking ? 10.6 : st.engine ? (m ? 14.1 : 14.2) : (st.ign ? 12.1 : 12.6);
    st.volt += (targetVolt - st.volt) * Math.min(1, dt / 0.35);

    var baseT = V().tempBase || 34;
    var targetTemp = st.engine ? baseT + 4 : baseT;
    st.temp += (targetTemp - st.temp) * Math.min(1, dt / 3.0);

    // Optional Web Audio feedback
    if (audioCtx && st.soundOn) {
      var t = audioCtx.ctx.currentTime;
      var siren = isSirenOn(now);
      audioCtx.sGain.gain.setTargetAtTime(siren ? 0.045 : 0, t, 0.01);
      audioCtx.eGain.gain.setTargetAtTime(st.engine ? 0.035 : (cranking ? 0.05 : 0), t, 0.03);
      audioCtx.eOsc.frequency.setTargetAtTime(st.engine ? 26 + st.rpm / 55 : 19, t, 0.05);
    }
  }

  function syncVisuals(now) {
    var m = isMotor();
    var v = V();
    var conn = isConnected();
    var cranking = now < st.starterUntil;
    var siren = isSirenOn(now);
    var sein = isSeinOn(now);
    var alarm = isAlarmActive(now);

    var scene = document.getElementById("skd-scene");
    toggleCls(scene, "skd-jalan", st.speed > 5);
    toggleCls(scene, "skd-getar", st.engine);
    toggleCls(scene, "skd-goyang", now < st.shakingUntil);

    setAttr(document.getElementById("skd-lamps"), "opacity", st.ign ? (cranking ? 0.35 : (st.engine ? 1 : 0.6)) : 0);
    setAttr(document.getElementById("skd-photo"), "opacity", st.ign ? 1 : 0.84);
    setAttr(document.getElementById("skd-sein"), "opacity", sein ? 1 : 0);
    setAttr(document.getElementById("skd-waves"), "opacity", siren ? 1 : 0);

    var distLabel = document.getElementById("skd-dist-label");
    setText(distLabel, !st.phoneOn ? "Ponsel mati" : "Jarak ponsel: " + st.distance + " m (" + (conn ? "Terhubung" : "Terputus") + ")");
    var distInput = document.getElementById("skd-dist");
    if (distInput && +distInput.value !== st.distance) distInput.value = st.distance;

    setText(document.getElementById("skd-narration"), st.narration);

    var sumEl = document.getElementById("skd-summary");
    if (sumEl) {
      var modeText = st.workshopMode ? "Mode Bengkel" : st.antiBegalStage === 3 ? "Terkunci (Anti-Begal)" : st.antiBegalStage > 0 ? "Anti-Begal T" + st.antiBegalStage : st.locked ? (m ? "Mode Aman" : "Terkunci") : (m ? "Mode Normal" : "Terbuka");
      var parts = [
        ["Mesin", st.engine ? "Hidup" : "Mati", false],
        ["Kontak", st.ign ? "ON" : (st.acc ? "ACC" : "OFF"), false],
        ["Mode", modeText, st.antiBegalStage > 0 || st.tamper],
        ["Sirene", siren ? "Aktif" : "Diam", siren]
      ];
      if (st.antiBegalStage === 1 || st.antiBegalStage === 2) {
        parts.unshift(["Hitung Mundur", Math.ceil(st.antiBegalTimerMs / 1000) + " dtk", true]);
      }
      var html = parts.map(function (p) {
        return "<span>" + p[0] + ' <b class="' + (p[2] ? "is-warn" : "") + '">' + p[1] + "</b></span>";
      }).join("");
      if (sumEl.dataset.h !== html) {
        sumEl.dataset.h = html;
        sumEl.innerHTML = html;
      }
    }

    // Dashboard SVG
    setAttr(document.getElementById("skd-lcd"), "opacity", st.ign ? (cranking ? 0.55 : 1) : 0.18);
    setText(document.getElementById("skd-spd"), String(Math.round(st.speed)));
    setText(document.getElementById("skd-volt"), (st.ign && v.hasTelemetry) ? st.volt.toFixed(1) + " V" : "");
    setText(document.getElementById("skd-pos"), st.ign ? "ON" : (st.acc ? "ACC" : "OFF"));
    if (m) {
      setAttr(document.getElementById("skd-rpmbar"), "stroke-dasharray", ((st.rpm / 9000) * 100).toFixed(1) + " 200");
    } else {
      setAttr(document.getElementById("skd-jrpm"), "transform", "rotate(" + (140 + (st.rpm / 8000) * 260).toFixed(1) + " 98 96)");
      setAttr(document.getElementById("skd-jkec"), "transform", "rotate(" + (140 + (st.speed / 200) * 260).toFixed(1) + " 422 96)");
    }

    var lampMap = {
      kiri: sein,
      kanan: sein,
      mesin: st.ign && !st.engine,
      aki: st.ign && !st.engine && v.hasTelemetry,
      immo: st.locked && Math.floor(now / 650) % 2 === 0,
      bt: conn,
      rem: (st.ign || st.acc) && st.handbrakeUp,
      pintu: st.doorOpen
    };
    Object.keys(lampMap).forEach(function (k) {
      toggleCls(document.getElementById("skd-l-" + k), "is-on", lampMap[k]);
    });

    // Key cylinder & buttons
    var turn = document.getElementById("skd-key-turn");
    var ang = "rotate(" + (KEY_ANGLE[st.keyPos] || 0) + "deg)";
    if (turn && turn.style.transform !== ang) turn.style.transform = ang;
    root.querySelectorAll("[data-skd-key]").forEach(function (btn) {
      setAttr(btn, "aria-pressed", btn.getAttribute("data-skd-key") === st.keyPos);
    });

    if (!m) {
      var sb = document.getElementById("skd-start-btn");
      toggleCls(sb, "is-acc", (st.acc || st.ign) && !st.engine);
      toggleCls(sb, "is-run", st.engine);
    }

    // Switches
    if (m) {
      var standBtn = document.getElementById("skd-sw-stand");
      if (standBtn) {
        setAttr(standBtn, "aria-pressed", st.sideStandDown);
        var bEl = standBtn.querySelector("b");
        if (bEl) setText(bEl, st.sideStandDown ? "Turun" : "Naik");
      }
    } else {
      setAttr(document.getElementById("skd-sw-brake"), "aria-pressed", st.brakePedal);
      setAttr(document.getElementById("skd-sw-hb"), "aria-pressed", st.handbrakeUp);
      setAttr(document.getElementById("skd-sw-door"), "aria-pressed", st.doorOpen);
    }
    var gasBtn = document.getElementById("skd-sw-gas");
    if (gasBtn) {
      gasBtn.disabled = !st.engine || (m ? st.sideStandDown : st.handbrakeUp);
      setAttr(gasBtn, "aria-pressed", st.throttle);
    }

    // Remote LED
    var rfLed = document.getElementById("skd-rf-led");
    toggleCls(rfLed, "is-on", now < st.rfLedUntil);

    // Phone screen chrome
    var offLayer = document.getElementById("skd-phone-off");
    if (offLayer) offLayer.hidden = st.phoneOn;

    var screen = document.getElementById("skd-screen");
    toggleCls(screen, "is-offline", !conn);

    var pillOff = document.getElementById("skd-offline-pill");
    if (pillOff) {
      pillOff.hidden = conn || !st.phoneOn;
      setText(pillOff, (m ? "Motor" : "Mobil") + " belum terhubung");
    }

    var clockDate = new Date();
    setText(document.getElementById("skd-clock"), clockDate.toLocaleTimeString("id-ID", { hour: "2-digit", minute: "2-digit" }).replace(":", "."));
    setText(document.getElementById("skd-netstat"), conn ? v.connShort + " • 86%" : "86%");

    var toastEl = document.getElementById("skd-toast");
    if (toastEl) {
      var showToast = st.toastText && now < st.toastUntil;
      toastEl.hidden = !showToast;
      if (showToast) setText(toastEl, st.toastText);
    }

    var bannerEl = document.getElementById("skd-banner");
    if (bannerEl) {
      if (!alarm) st.bannerDismissed = false;
      bannerEl.hidden = !(conn && alarm && !st.bannerDismissed);
      if (!bannerEl.hidden) {
        var rText = {
          vibration: "Getaran terdeteksi pada kendaraan.",
          tamper: m ? "Kunci kontak dipaksa ON saat Mode Aman — jalur kontak utama tetap diblokir." : "Jumper kontak terdeteksi — True Immobilizer terkunci.",
          door: "Pintu mobil dibuka paksa saat terkunci.",
          begal: "Ponsel terputus saat mesin berjalan — pengamanan Anti-Begal aktif."
        }[st.alarmReason] || "Terdeteksi aktivitas mencurigakan pada kendaraan.";
        setText(document.getElementById("skd-banner-msg"), rText);
      }
    }

    // Phone hero pills
    var setPill = function (id, txt, color) {
      var el = document.getElementById(id);
      if (!el) return;
      setText(el, txt);
      if (el.style.color !== color) el.style.color = color;
    };
    setPill(
      "skd-p-aman",
      st.workshopMode ? "MODE BENGKEL" : (st.locked ? (m ? "MODE AMAN AKTIF" : "PINTU TERKUNCI") : "SISTEM SIAGA"),
      st.workshopMode ? "rgb(250, 204, 21)" : (st.locked ? (m ? "rgb(0, 210, 255)" : "rgb(229, 192, 123)") : "rgb(16, 232, 138)")
    );
    setPill("skd-p-mesin", st.engine ? "MESIN HIDUP" : "MESIN MATI", st.engine ? "rgb(16, 232, 138)" : "rgb(255, 122, 108)");
    setPill("skd-p-hub", conn ? "TERHUBUNG" : "TERPUTUS", conn ? "rgb(16, 232, 138)" : "rgb(255, 122, 108)");
    if (v.hasTelemetry) {
      setText(document.getElementById("skd-p-aki"), "AKI " + st.volt.toFixed(1) + "V");
    }
    if (!m) {
      setText(document.getElementById("skd-p-rem"), st.handbrakeUp ? "REM TANGAN" : "REM LEPAS");
    }

    var activeFlags = [
      st.workshopMode && "BENGKEL",
      st.silentMode && "SENYAP",
      st.powerSave && "HEMAT DAYA",
      !st.shockEnabled && "GETAR OFF"
    ].filter(Boolean).join(" • ");
    setText(document.getElementById("skd-aman-sub"), activeFlags || (m ? "Getar, Senyap, Hemat Daya, Bengkel" : "Proximity, Getar, Kunci Rem, Bengkel"));

    setText(document.getElementById("skd-dock-sub"), st.parkedAt
      ? "Parkir disimpan " + st.parkedAt.toLocaleTimeString("id-ID", { hour: "2-digit", minute: "2-digit" })
      : (v.hasTelemetry ? "Suhu " + Math.round(st.temp) + "°C • Siap pakai" : "100% Offline tanpa kuota"));
    setText(document.getElementById("skd-park-btn"), st.parkedAt ? "Hapus Lokasi" : "Simpan Parkir");

    // Dial progress ring while cranking
    var ringDash = cranking ? (100 - Math.max(0, (st.starterUntil - now) / 900) * 100).toFixed(1) + " 200" : "0 200";
    setAttr(document.getElementById("skd-dtahan"), "stroke-dasharray", ringDash);
    setAttr(document.getElementById("skd-dtahan"), "opacity", cranking ? 1 : 0);

    if (m) {
      var paintArc = function (id, active, color) {
        var g = document.getElementById(id);
        if (!g) return;
        var p = g.querySelector("path");
        setAttr(p, "fill", active ? color + "55" : "#101f2e");
        setAttr(p, "stroke", active ? color : "#334e68");
        setAttr(g, "color", active ? color : "#94a3b8");
        var tx = g.lastElementChild;
        if (tx && tx.style.fill !== (active ? color : "")) tx.style.fill = active ? color : "";
      };
      paintArc("skd-h-aman", st.locked, "#00e5ff");
      paintArc("skd-h-normal", !st.locked, "#10e88a");

      var dState = cranking ? 3 : (!st.ign ? 0 : (st.engine ? 2 : 1));
      var dCol = ["#ff8a2b", "#ffb020", "#ff5252", "#10e88a"][dState];
      setAttr(document.getElementById("skd-dc"), "stroke", dCol);
      setText(document.getElementById("skd-dt"), ["KONTAK ON", "STARTER", "KONTAK OFF", "STARTER…"][dState]);
      setAttr(document.getElementById("skd-dik1"), "color", dState === 0 ? "#00e5ff" : dCol);
      setAttr(document.getElementById("skd-dik2"), "color", dCol);
      setAttr(document.getElementById("skd-dik1"), "display", dState === 2 ? "none" : "");
      setAttr(document.getElementById("skd-dik2"), "display", dState === 2 ? "" : "none");

      toggleCls(document.getElementById("skd-auto-btn"), "is-on", st.proxEnabled);
      setText(document.getElementById("skd-panas-t"), st.warmupMs > 0 ? mmss(st.warmupMs) : "PANASKAN");
      setAttr(document.getElementById("skd-panas-ik"), "color", st.warmupMs > 0 ? "#ff9800" : "#00e5ff");
    } else {
      var setTk = function (id, on, label, col) {
        var el = document.getElementById(id);
        if (!el) return;
        toggleCls(el, "is-on", on);
        if (label) setText(el.querySelector("span"), label);
        if (col && el.style.getPropertyValue("--ta") !== col) el.style.setProperty("--ta", col);
      };
      setTk("skd-c-panas", st.warmupMs > 0, st.warmupMs > 0 ? mmss(st.warmupMs) : "PANASKAN");
      setTk("skd-c-cari", alarm || now < st.finderUntil, (alarm || now < st.finderUntil) ? "HENTIKAN" : "CARI MOBIL", (alarm || now < st.finderUntil) ? "#f43f5e" : "#e5c07b");
      setTk("skd-c-senyap", st.silentMode);
      setTk("skd-c-kunci", st.locked);
      setTk("skd-c-buka", !st.locked, null, "#10b981");
      setTk("skd-c-acc", st.acc);
      setTk("skd-c-kontak", st.ign);

      var dwCol = cranking ? "#10e88a" : (st.ign ? "#c59b5f" : "#e5c07b");
      setAttr(document.getElementById("skd-dw"), "color", dwCol);
      setText(document.getElementById("skd-dj"), (st.ign && !st.engine) ? "STARTER" : "MESIN");
      setText(document.getElementById("skd-dt"), cranking ? "MEMUTAR…" : (st.engine ? "KETUK: MATI" : "KETUK: NYALA"));

      var teleEl = document.getElementById("skd-tele");
      if (teleEl) {
        var pills = [
          st.tamper && ["KONTAK PAKSA!", "#ff7a6c"],
          st.antiBegalStage > 0 && ["ANTI-BEGAL T" + st.antiBegalStage, "#ff7a6c"],
          (st.locked && !st.engine && st.warmupMs === 0) && ["IMMO AKTIF", "#ffb35c"],
          sein && ["HAZARD AKTIF", "#ffb35c"],
          v.hasTelemetry && ["SUHU " + Math.round(st.temp) + "°C", "#e5c07b"]
        ].filter(Boolean).slice(0, 3);
        var th = pills.map(function (p) {
          return '<span class="skd-pil" style="color:' + p[1] + '">' + p[0] + "</span>";
        }).join("");
        if (teleEl.dataset.h !== th) {
          teleEl.dataset.h = th;
          teleEl.innerHTML = th;
        }
      }
    }

    if (!conn && st.sheetOpen) {
      st.sheetOpen = false;
      renderSheet();
    }
  }

  function frame(now) {
    if (!pagePanel || !pagePanel.classList.contains("is-active")) {
      rafId = null;
      return;
    }
    var dt = lastFrame ? Math.min(now - lastFrame, 100) : 16;
    lastFrame = now;
    tick(dt, now);
    syncVisuals(now);
    rafId = requestAnimationFrame(frame);
  }

  function startLoop() {
    if (rafId !== null) return;
    if (!pagePanel || !pagePanel.classList.contains("is-active")) return;
    lastFrame = 0;
    rafId = requestAnimationFrame(frame);
  }

  function init() {
    st = freshState("bikora-pro");
    say("Bikora Pro siap & ponsel terhubung (Bluetooth 5.0 + Wi-Fi). Coba Mode Aman, Start Jarak Jauh, atau Uji Keamanan.");
    buildSkeleton();

    if (pagePanel && typeof MutationObserver !== "undefined") {
      var obs = new MutationObserver(function () {
        if (pagePanel.classList.contains("is-active")) {
          startLoop();
        } else if (rafId !== null) {
          cancelAnimationFrame(rafId);
          rafId = null;
          if (audioCtx) closeAudio();
        }
      });
      obs.observe(pagePanel, { attributes: true, attributeFilter: ["class"] });
    }
    startLoop();
  }

  if (document.readyState === "loading") {
    document.addEventListener("DOMContentLoaded", init);
  } else {
    init();
  }
})();
