(function() {
  if (window.__bpPrivacyShield) return;
  window.__bpPrivacyShield = true;
  var cfg = window.__bpPrivacyConfig || {};

  function defineReadonly(obj, prop, value) {
    try {
      Object.defineProperty(obj, prop, {
        get: function() { return value; },
        set: function() {},
        configurable: true,
        enumerable: true
      });
    } catch (e) {}
  }

  // --- Navigator / hardware (consistent common profile) ---
  if (cfg.hardware !== false) {
    defineReadonly(navigator, 'hardwareConcurrency', 4);
    defineReadonly(navigator, 'deviceMemory', 4);
    defineReadonly(navigator, 'platform', 'Linux armv8l');
    defineReadonly(navigator, 'maxTouchPoints', 5);
    try {
      defineReadonly(navigator, 'languages', Object.freeze(['en-US', 'en']));
      defineReadonly(navigator, 'language', 'en-US');
    } catch (e) {}
    try {
      if (navigator.userAgentData) {
        defineReadonly(navigator.userAgentData, 'mobile', true);
        defineReadonly(navigator.userAgentData, 'platform', 'Android');
      }
    } catch (e) {}
  }

  // --- Screen standardization ---
  if (cfg.screen !== false) {
    try {
      defineReadonly(screen, 'width', 412);
      defineReadonly(screen, 'height', 915);
      defineReadonly(screen, 'availWidth', 412);
      defineReadonly(screen, 'availHeight', 915);
      defineReadonly(screen, 'colorDepth', 24);
      defineReadonly(screen, 'pixelDepth', 24);
      defineReadonly(window, 'devicePixelRatio', 2.625);
      defineReadonly(window, 'outerWidth', 412);
      defineReadonly(window, 'outerHeight', 915);
    } catch (e) {}
  }

  // --- Canvas noise (session-stable seed from fixed constant, not per-user unique) ---
  if (cfg.canvas !== false) {
    try {
      var seed = 0x5F3759DF;
      function noise(v, i) { return (v ^ ((seed + i * 2654435761) >>> 0)) & 0xFF; }
      var toDataURL = HTMLCanvasElement.prototype.toDataURL;
      HTMLCanvasElement.prototype.toDataURL = function() {
        try {
          var ctx = this.getContext('2d');
          if (ctx && this.width > 0 && this.height > 0) {
            var w = Math.min(this.width, 16), h = Math.min(this.height, 16);
            var img = ctx.getImageData(0, 0, w, h);
            for (var i = 0; i < img.data.length; i += 4) {
              img.data[i] = noise(img.data[i], i);
            }
            ctx.putImageData(img, 0, 0);
          }
        } catch (e) {}
        return toDataURL.apply(this, arguments);
      };
      var toBlob = HTMLCanvasElement.prototype.toBlob;
      if (toBlob) {
        HTMLCanvasElement.prototype.toBlob = function() {
          try {
            var ctx = this.getContext('2d');
            if (ctx && this.width > 0) {
              var img = ctx.getImageData(0, 0, Math.min(this.width, 8), Math.min(this.height, 8));
              for (var i = 0; i < img.data.length; i += 4) img.data[i] = noise(img.data[i], i);
              ctx.putImageData(img, 0, 0);
            }
          } catch (e) {}
          return toBlob.apply(this, arguments);
        };
      }
    } catch (e) {}
  }

  // --- WebGL vendor/renderer spoof ---
  if (cfg.webgl !== false) {
    try {
      var getParam = WebGLRenderingContext.prototype.getParameter;
      WebGLRenderingContext.prototype.getParameter = function(p) {
        if (p === 37445) return 'Google Inc. (Privacy)'; // UNMASKED_VENDOR
        if (p === 37446) return 'ANGLE (Privacy, Generic GPU)'; // UNMASKED_RENDERER
        return getParam.apply(this, arguments);
      };
      if (window.WebGL2RenderingContext) {
        var getParam2 = WebGL2RenderingContext.prototype.getParameter;
        WebGL2RenderingContext.prototype.getParameter = function(p) {
          if (p === 37445) return 'Google Inc. (Privacy)';
          if (p === 37446) return 'ANGLE (Privacy, Generic GPU)';
          return getParam2.apply(this, arguments);
        };
      }
    } catch (e) {}
  }

  // --- AudioContext fingerprint mitigation ---
  if (cfg.audio !== false) {
    try {
      var origCreate = window.AudioContext || window.webkitAudioContext;
      if (origCreate) {
        var Offline = window.OfflineAudioContext || window.webkitOfflineAudioContext;
        // Slight fixed offset on AnalyserNode getFloatFrequencyData
        if (window.AnalyserNode) {
          var gff = AnalyserNode.prototype.getFloatFrequencyData;
          AnalyserNode.prototype.getFloatFrequencyData = function(arr) {
            gff.apply(this, arguments);
            for (var i = 0; i < arr.length; i++) arr[i] += 0.0001;
          };
        }
      }
    } catch (e) {}
  }

  // --- MediaDevices: empty enumerate when denied pattern ---
  if (cfg.media !== false) {
    try {
      if (navigator.mediaDevices && navigator.mediaDevices.enumerateDevices) {
        var origEnum = navigator.mediaDevices.enumerateDevices.bind(navigator.mediaDevices);
        navigator.mediaDevices.enumerateDevices = function() {
          return origEnum().then(function(list) {
            return list.map(function(d, i) {
              return {
                deviceId: 'bp-' + i,
                groupId: 'bp-group',
                kind: d.kind,
                label: ''
              };
            });
          });
        };
      }
    } catch (e) {}
  }

  // --- WebRTC: block local candidate leak via RTCPeerConnection patch ---
  if (cfg.webrtc !== false) {
    try {
      var RPC = window.RTCPeerConnection || window.webkitRTCPeerConnection;
      if (RPC) {
        var OrigPC = RPC;
        window.RTCPeerConnection = function(config, constraints) {
          if (config) {
            config.iceServers = config.iceServers || [];
            // Force only relay if policy set - strip host candidates later
          }
          var pc = new OrigPC(config, constraints);
          var origOnTrack = null;
          var origAddIce = pc.addIceCandidate.bind(pc);
          pc.addIceCandidate = function(c) {
            if (c && c.candidate && /(192\.168\.|10\.|172\.(1[6-9]|2\d|3[01])\.|candidate:.+ typ host)/.test(c.candidate)) {
              return Promise.resolve();
            }
            return origAddIce(c);
          };
          var origCreateOffer = pc.createOffer.bind(pc);
          pc.createOffer = function() {
            return origCreateOffer.apply(pc, arguments).then(function(offer) {
              if (offer && offer.sdp) {
                offer.sdp = offer.sdp.replace(/a=candidate:.*typ host.*\r\n/g, '');
              }
              return offer;
            });
          };
          return pc;
        };
        window.RTCPeerConnection.prototype = OrigPC.prototype;
        if (window.webkitRTCPeerConnection) window.webkitRTCPeerConnection = window.RTCPeerConnection;
      }
    } catch (e) {}
  }

  // --- Battery API ---
  if (cfg.battery !== false) {
    try {
      if (navigator.getBattery) {
        navigator.getBattery = function() {
          return Promise.resolve({
            charging: true, chargingTime: 0, dischargingTime: Infinity, level: 1,
            addEventListener: function() {}, removeEventListener: function() {}, onchargingchange: null
          });
        };
      }
    } catch (e) {}
  }

  // --- Permissions query reduce uniqueness ---
  // leave as-is to avoid breaking sites

  // --- Tracking query param strip helper for in-page links is limited; primary strip on Android ---

  // --- Referrer meta ---
  if (cfg.referrer !== false) {
    try {
      var meta = document.createElement('meta');
      meta.name = 'referrer';
      meta.content = 'strict-origin-when-cross-origin';
      (document.head || document.documentElement).appendChild(meta);
    } catch (e) {}
  }
})();
