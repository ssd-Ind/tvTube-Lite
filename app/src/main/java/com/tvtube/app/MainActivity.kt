package com.tvtube.app

import android.annotation.SuppressLint
import android.app.AlertDialog
import android.app.SearchManager
import android.content.Intent
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.StateListDrawable
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.util.Log
import android.view.Gravity
import android.view.KeyEvent
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import android.webkit.CookieManager
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Button
import android.widget.FrameLayout
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import java.io.ByteArrayInputStream
import java.net.HttpURLConnection
import java.net.URL
import org.json.JSONObject
import java.net.URLEncoder
import java.util.concurrent.ConcurrentHashMap

class MainActivity : AppCompatActivity() {

    private lateinit var webView: WebView
    private lateinit var bridge: TvTubeBridge
    private lateinit var skipSponsorButton: Button
    private val sponsorBlockManager = SponsorBlockManager()
    private val skippedSegmentUuids = ConcurrentHashMap.newKeySet<String>()
    @Volatile
    private var currentVideoId: String = ""
    @Volatile
    private var currentPositionSec: Double = -1.0
    @Volatile
    private var currentIsWatchPage: Boolean = false
    @Volatile
    private var currentActiveSegment: SponsorSegment? = null
    private var lastFocusedSegmentUuid: String? = null
    @Volatile
    private var sponsorBlockEnabled: Boolean = true
    @Volatile
    private var adBlockEnabled: Boolean = true
    @Volatile
    private var enabledCategories: Set<String> = setOf(
        "sponsor", "selfpromo", "exclusive_access", "interaction",
        "intro", "outro", "preview", "music_offtopic"
    )
    @Volatile
    private var manualSkipCategories: Set<String> = setOf(
        "sponsor", "selfpromo", "intro", "outro", "filler"
    )
    private val bundledUserScript: String by lazy {
        assets.open("tvtube_userscript.js").bufferedReader().use { it.readText() }
    }

    companion object {
        private const val YOUTUBE_TV_URL = "https://www.youtube.com/tv"
        private const val TV_USER_AGENT =
            "Mozilla/5.0 (Linux; Android 7.1.2; AFTMM) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/118.0.0.0 Safari/537.36 Cobalt/27.lts"
        private const val FIRETV_ENHANCEMENTS_JS = """
(function() {
  if (window.__tvTubeFireTvInit) return;
  window.__tvTubeFireTvInit = true;

  // 1. Force 4K display/viewport metrics + hardware VP9/H264 smooth@60fps (block software AV1)
  try { Object.defineProperty(window, 'devicePixelRatio', { get: function() { return 2; }, configurable: true }); } catch (e) {}
  try { Object.defineProperty(window, 'innerWidth', { get: function() { return 1920; }, configurable: true }); } catch (e) {}
  try { Object.defineProperty(window, 'innerHeight', { get: function() { return 1080; }, configurable: true }); } catch (e) {}
  try { Object.defineProperty(screen, 'width', { get: function() { return 3840; }, configurable: true }); } catch (e) {}
  try { Object.defineProperty(screen, 'height', { get: function() { return 2160; }, configurable: true }); } catch (e) {}
  try { Object.defineProperty(screen, 'availWidth', { get: function() { return 3840; }, configurable: true }); } catch (e) {}
  try { Object.defineProperty(screen, 'availHeight', { get: function() { return 2160; }, configurable: true }); } catch (e) {}

  try {
    if (window.MediaSource && MediaSource.isTypeSupported) {
      var origIsTypeSupported = MediaSource.isTypeSupported.bind(MediaSource);
      MediaSource.isTypeSupported = function(mime) {
        if (!mime) return false;
        if (/av01|av1|dvh1|dvhe|framerate=9999/i.test(mime)) return false;
        var cleanMime = mime.replace(/;\s*(framerate|width|height|bitrate|eotf|channels)=[^;]*/gi, '');
        return origIsTypeSupported(cleanMime);
      };
    }
  } catch (e) {}
  try {
    if (navigator.mediaCapabilities && navigator.mediaCapabilities.decodingInfo) {
      var origDecodingInfo = navigator.mediaCapabilities.decodingInfo.bind(navigator.mediaCapabilities);
      navigator.mediaCapabilities.decodingInfo = function(cfg) {
        var ct = (cfg && cfg.video && cfg.video.contentType) || '';
        if (/av01|av1|dvh1|dvhe/i.test(ct)) {
          return Promise.resolve({ supported: false, smooth: false, powerEfficient: false });
        }
        return origDecodingInfo(cfg).then(function(res) {
          if (/vp9|vp09\.00|avc1/i.test(ct)) {
            return { supported: true, smooth: true, powerEfficient: true };
          }
          return res;
        });
      };
    }
  } catch (e) {}

  // 1b. Enforce tvTube Ad Block on fetch() and XHR immediately from onPageStarted (eliminates race condition)
  function isAdBlockEnabled() {
    try {
      var raw = localStorage.getItem('ytaf-configuration');
      if (raw) {
        var cfg = window.JSON.parse(raw);
        if (cfg && typeof cfg.enableAdBlock === 'boolean') return cfg.enableAdBlock;
      }
    } catch (e) {}
    return true;
  }

  function stripAdsFromPayload(data) {
    try {
      if (!isAdBlockEnabled() || !data || typeof data !== 'object') return data;
      if (data.adPlacements) data.adPlacements = [];
      if (data.playerAds) data.playerAds = [];
      if (data.adSlots) data.adSlots = [];
      if (data.adBreakHeartbeatParams) delete data.adBreakHeartbeatParams;
      var tvBrowse = data.contents && data.contents.tvBrowseRenderer && data.contents.tvBrowseRenderer.content &&
        data.contents.tvBrowseRenderer.content.tvSurfaceContentRenderer &&
        data.contents.tvBrowseRenderer.content.tvSurfaceContentRenderer.content &&
        data.contents.tvBrowseRenderer.content.tvSurfaceContentRenderer.content.sectionListRenderer;
      if (tvBrowse && Array.isArray(tvBrowse.contents)) {
        tvBrowse.contents = tvBrowse.contents.filter(function(item) {
          return item && !item.adSlotRenderer;
        });
      }
    } catch (e) {}
    return data;
  }

  try {
    if (window.Response && Response.prototype && Response.prototype.json && !Response.prototype.__tvTubeAdHooked) {
      Response.prototype.__tvTubeAdHooked = true;
      Response.prototype.json = function() {
        return this.text().then(function(txt) {
          return stripAdsFromPayload(window.JSON.parse(txt));
        });
      };
    }
    if (window.XMLHttpRequest && XMLHttpRequest.prototype && !XMLHttpRequest.prototype.__tvTubeAdHooked) {
      XMLHttpRequest.prototype.__tvTubeAdHooked = true;
      var origOpen = XMLHttpRequest.prototype.open;
      XMLHttpRequest.prototype.open = function(method, url) {
        this.__tvTubeUrl = typeof url === 'string' ? url : '';
        return origOpen.apply(this, arguments);
      };
      var respDesc = Object.getOwnPropertyDescriptor(XMLHttpRequest.prototype, 'response');
      if (respDesc && respDesc.get) {
        Object.defineProperty(XMLHttpRequest.prototype, 'response', {
          configurable: true,
          get: function() {
            var val = respDesc.get.call(this);
            if (this.__tvTubeUrl && this.__tvTubeUrl.indexOf('/youtubei/v1/') !== -1 && val && typeof val === 'object') {
              stripAdsFromPayload(val);
            }
            return val;
          }
        });
      }
      var textDesc = Object.getOwnPropertyDescriptor(XMLHttpRequest.prototype, 'responseText');
      if (textDesc && textDesc.get) {
        Object.defineProperty(XMLHttpRequest.prototype, 'responseText', {
          configurable: true,
          get: function() {
            var txt = textDesc.get.call(this);
            if (this.__tvTubeUrl && this.__tvTubeUrl.indexOf('/youtubei/v1/') !== -1 && typeof txt === 'string' &&
                (txt.indexOf('adPlacements') !== -1 || txt.indexOf('adSlots') !== -1 || txt.indexOf('playerAds') !== -1 || txt.indexOf('adSlotRenderer') !== -1)) {
              try {
                if (isAdBlockEnabled()) {
                  return JSON.stringify(stripAdsFromPayload(window.JSON.parse(txt)));
                }
              } catch (e) {}
            }
            return txt;
          }
        });
      }
    }
  } catch (e) {}

  // 2. Lightweight CSS for 32-bit Fire TV smoothness + hide YouTube TV in-app A-Z keyboard
  try {
    var style = document.createElement('style');
    style.textContent = '*, *::before, *::after { backdrop-filter: none !important; -webkit-backdrop-filter: none !important; box-shadow: none !important; text-shadow: none !important; transition: none !important; animation: none !important; } ytlr-keyboard, .ytlr-keyboard, ytlr-search-keyboard, ytlr-on-screen-keyboard, ytlr-virtual-keyboard, ytlr-key-grid, [id*="keyboard"], [class*="keyboard"] { display: none !important; } [data-tvtube-top-search="1"].tvtube-search-focused, ytlr-search-text-box.tvtube-search-focused, [data-tvtube-top-search="1"]:focus, [data-tvtube-top-search="1"]:focus-within, [data-tvtube-top-search="1"][focused], [data-tvtube-top-search="1"][class*="focused"], ytlr-search-text-box[focused], ytlr-search-text-box[class*="focused"] { background: #f1f1f1 !important; color: #0f0f0f !important; outline: 3px solid #ffffff !important; outline-offset: 2px !important; border-radius: 9999px !important; } [data-tvtube-top-search="1"].tvtube-search-focused::before, [data-tvtube-top-search="1"].tvtube-search-focused::after, [data-tvtube-top-search="1"].tvtube-search-focused *, ytlr-search-text-box.tvtube-search-focused *, [data-tvtube-top-search="1"]:focus *, [data-tvtube-top-search="1"]:focus-within *, [data-tvtube-top-search="1"][focused] *, [data-tvtube-top-search="1"][class*="focused"] *, ytlr-search-text-box[focused] *, ytlr-search-text-box[class*="focused"] * { color: #0f0f0f !important; background: transparent !important; }';
    (document.head || document.documentElement).appendChild(style);
  } catch (e) {}

  function isInsideGuideMenu(el) {
    var p = el;
    for (var d = 0; d < 10 && p && p !== document.body; d++) {
      var tag = (p.tagName || '').toLowerCase();
      if (tag.indexOf('guide-entry') !== -1 || tag.indexOf('guide-section') !== -1) {
        return true;
      }
      p = p.parentElement;
    }
    return false;
  }

  function findTopSearchElement() {
    var selectors = [
      'ytlr-search-text-box',
      '[class*="search-text-box"]',
      '[class*="search-bar"]',
      '[aria-label="Search"]',
      '[aria-label="Click to speak or type"]'
    ];
    for (var s = 0; s < selectors.length; s++) {
      var list = document.querySelectorAll(selectors[s]);
      for (var i = 0; i < list.length; i++) {
        var el = list[i];
        if (!el || el.offsetParent === null) continue;
        if (!isInsideGuideMenu(el)) return el;
      }
    }
    return null;
  }

  function updateTopSearchBox() {
    try {
      var topSearch = findTopSearchElement();
      if (!topSearch) return;
      topSearch.setAttribute('data-tvtube-top-search', '1');
      if (topSearch.tabIndex < 0) topSearch.setAttribute('tabindex', '0');
      if (topSearch.tagName && topSearch.tagName.toLowerCase() === 'input') {
        topSearch.placeholder = 'Click to speak or type';
      }
      var textNodes = topSearch.querySelectorAll('yt-formatted-string, span, div, input');
      for (var i = 0; i < textNodes.length; i++) {
        var n = textNodes[i];
        if (n.tagName && n.tagName.toLowerCase() === 'input') {
          n.placeholder = 'Click to speak or type';
        } else if (n.children.length === 0 && n.textContent && n.textContent.trim().toLowerCase() === 'search') {
          n.textContent = 'Click to speak or type';
        }
      }
    } catch (e) {}
  }

  function hideYouTubeInAppKeyboard() {
    try {
      updateTopSearchBox();
      syncTopSearchFocusHighlight();
      var nodes = document.querySelectorAll('ytlr-button-renderer, yt-formatted-string, span, div, button');
      for (var i = 0; i < nodes.length; i++) {
        if (nodes[i].textContent && nodes[i].textContent.trim() === 'SPACE') {
          var p = nodes[i].parentElement;
          for (var d = 0; d < 8 && p && p !== document.body; d++) {
            var txt = p.textContent || '';
            if (txt.indexOf('CLEAR') !== -1 && txt.indexOf('SEARCH') !== -1 && txt.indexOf('A') !== -1 && txt.indexOf('Z') !== -1) {
              var parent = p.parentElement;
              // Stop at the keyboard column itself (don't hide the whole search page containing suggestions)
              if (parent && parent.children && parent.children.length >= 2 && txt.indexOf('latest') === -1) {
                p.style.setProperty('display', 'none', 'important');
              } else if (p.tagName && p.tagName.toLowerCase().indexOf('key') !== -1) {
                p.style.setProperty('display', 'none', 'important');
              }
            }
            p = p.parentElement;
          }
          break;
        }
      }
    } catch (e) {}
  }
  try {
    var obs = new MutationObserver(hideYouTubeInAppKeyboard);
    if (document.body) {
      obs.observe(document.body, { childList: true, subtree: true });
    } else {
      document.addEventListener('DOMContentLoaded', function() {
        document.body && obs.observe(document.body, { childList: true, subtree: true });
      });
    }
    hideYouTubeInAppKeyboard();
  } catch (e) {}

  // 3. Single top Search button -> directly open Amazon Fire TV keyboard (no intermediate screen)
  function isTopSearchTrigger(el) {
    var depth = 0;
    while (el && el !== document.body && depth < 10) {
      var tag = (el.tagName || '').toLowerCase();
      var role = (el.getAttribute && el.getAttribute('role')) || '';
      var label = ((el.getAttribute && (el.getAttribute('aria-label') || el.getAttribute('title'))) || '').trim().toLowerCase();
      var cls = (el.className && typeof el.className === 'string') ? el.className.toLowerCase() : '';
      if (tag.indexOf('guide-entry') !== -1 || tag.indexOf('guide-section') !== -1) {
        return false;
      }
      if (tag === 'input' || role === 'textbox' || (el.getAttribute && el.getAttribute('data-tvtube-top-search') === '1') || tag.indexOf('search-text') !== -1 || tag.indexOf('search-box') !== -1 || tag.indexOf('search-bar') !== -1 || cls.indexOf('search-input') !== -1 || cls.indexOf('search-box') !== -1 || label === 'search' || label === 'click to speak or type') {
        return true;
      }
      el = el.parentElement;
      depth++;
    }
    return false;
  }

  function triggerDirectSearch() {
    if (window.__tvTubeBridge && window.__tvTubeBridge.openNativeSearchKeyboard) {
      window.__tvTubeBridge.openNativeSearchKeyboard();
      return true;
    }
    return false;
  }

  function hasFocusedMarker(el) {
    if (!el) return false;
    if (el.hasAttribute && (el.hasAttribute('focused') || el.hasAttribute('is-focused'))) return true;
    var cls = (el.className && typeof el.className === 'string') ? el.className.toLowerCase().replace(/tvtube-search-focused/g, '') : '';
    return cls.indexOf('focused') !== -1;
  }

  function syncTopSearchFocusHighlight() {
    try {
      var pill = findTopSearchElement();
      var isFocused = false;
      if (pill && pill.classList) {
        if (!pill.getAttribute('data-tvtube-top-search')) {
          pill.setAttribute('data-tvtube-top-search', '1');
        }
        var active = document.activeElement;
        isFocused = !!(active && isTopSearchTrigger(active));
        if (!isFocused) {
          var cur = pill;
          for (var d = 0; d < 3 && cur && cur !== document.body; d++) {
            if (hasFocusedMarker(cur)) { isFocused = true; break; }
            cur = cur.parentElement;
          }
        }
        if (!isFocused && pill.querySelector && pill.querySelector('[focused], [is-focused], [class*="focused"]')) {
          isFocused = true;
        }
        if (!isFocused) {
          var sugg = document.querySelector('ytlr-search-suggestions');
          if (sugg && sugg.offsetParent !== null && !sugg.querySelector('[focused], [is-focused], [class*="focused"]')) {
            isFocused = true;
          }
        }
      }
      var prev = document.querySelectorAll('.tvtube-search-focused');
      for (var i = 0; i < prev.length; i++) {
        if (!isFocused || prev[i] !== pill) {
          prev[i].classList.remove('tvtube-search-focused');
          prev[i].style.removeProperty('background');
          prev[i].style.removeProperty('background-color');
          prev[i].style.removeProperty('color');
          prev[i].style.removeProperty('outline');
          prev[i].style.removeProperty('border-radius');
          var prevKids = prev[i].querySelectorAll('*');
          for (var pk = 0; pk < prevKids.length; pk++) {
            prevKids[pk].style.removeProperty('color');
            prevKids[pk].style.removeProperty('background');
            prevKids[pk].style.removeProperty('background-color');
          }
        }
      }
      if (isFocused && pill) {
        if (!pill.classList.contains('tvtube-search-focused')) {
          pill.classList.add('tvtube-search-focused');
        }
        pill.style.setProperty('background', '#f1f1f1', 'important');
        pill.style.setProperty('color', '#0f0f0f', 'important');
        pill.style.setProperty('outline', '3px solid #ffffff', 'important');
        pill.style.setProperty('border-radius', '9999px', 'important');
        var kids = pill.querySelectorAll('*');
        for (var k = 0; k < kids.length; k++) {
          kids[k].style.setProperty('color', '#0f0f0f', 'important');
          kids[k].style.setProperty('background', 'transparent', 'important');
        }
      }
    } catch (e) {}
  }

  document.addEventListener('focusin', function() {
    syncTopSearchFocusHighlight();
  }, true);

  document.addEventListener('focusout', function() {
    setTimeout(syncTopSearchFocusHighlight, 16);
  }, true);

  document.addEventListener('click', function(e) {
    if (isTopSearchTrigger(e.target)) {
      if (triggerDirectSearch()) {
        e.preventDefault();
        e.stopPropagation();
      }
    }
  }, true);

  document.addEventListener('keydown', function(e) {
    var code = e.keyCode || 0;
    if (code === 40 || code === 37 || code === 39) {
      if (document.activeElement && isTopSearchTrigger(document.activeElement) && document.activeElement.blur) {
        document.activeElement.blur();
      }
    }
    if (code >= 37 && code <= 40) {
      setTimeout(syncTopSearchFocusHighlight, 60);
      setTimeout(syncTopSearchFocusHighlight, 180);
    }
    if ((e.key === 'Enter' || code === 13 || code === 23) && (isTopSearchTrigger(document.activeElement) || document.querySelector('.tvtube-search-focused'))) {
      if (triggerDirectSearch()) {
        e.preventDefault();
        e.stopPropagation();
      }
      return;
    }
    if (e.key === 'ArrowUp' || code === 38) {
      var beforeUp = document.activeElement;
      if (beforeUp && !isTopSearchTrigger(beforeUp) && !isInsideGuideMenu(beforeUp)) {
        setTimeout(function() {
          if (document.activeElement === beforeUp) {
            var topSearch = findTopSearchElement();
            if (topSearch) {
              if (topSearch.tabIndex < 0) topSearch.setAttribute('tabindex', '0');
              topSearch.focus();
            }
          }
        }, 80);
      }
    } else if (e.key === 'ArrowDown' || code === 40) {
      var beforeDown = document.activeElement;
      if (beforeDown && isTopSearchTrigger(beforeDown)) {
        setTimeout(function() {
          if (document.activeElement === beforeDown) {
            var nextEl = document.querySelector('ytlr-search-suggestions [tabindex="0"], ytlr-search-suggestions ytlr-button-renderer, ytlr-tile-renderer [tabindex="0"], ytlr-tile-renderer');
            if (nextEl) {
              if (nextEl.tabIndex < 0) nextEl.setAttribute('tabindex', '0');
              nextEl.focus();
            }
          }
        }, 80);
      }
    }
  }, true);

  // 4. Polyfill Web Speech API so YouTube TV renders its Voice Search mic button
  function FireTvSpeechRecognition() {
    this.lang = 'en-US';
    this.interimResults = false;
    this.continuous = false;
    this.onresult = null;
    this.onerror = null;
    this.onend = null;
    this.onstart = null;
  }
  FireTvSpeechRecognition.prototype.start = function() {
    var self = this;
    if (self.onstart) try { self.onstart(); } catch (e) {}
    if (window.h5vcc && h5vcc.tvtube && h5vcc.tvtube.StartVoiceSearch) {
      h5vcc.tvtube.StartVoiceSearch();
      var tries = 0;
      var t = setInterval(function() {
        tries++;
        if (tries > 60) {
          clearInterval(t);
          if (self.onend) try { self.onend(); } catch (e) {}
          return;
        }
        var q = h5vcc.tvtube.ConsumeVoiceSearchResult();
        if (q && q.length > 0) {
          clearInterval(t);
          if (self.onresult) {
            try {
              self.onresult({ results: [[{ transcript: q, confidence: 1.0 }]], resultIndex: 0 });
            } catch (e) {}
          }
          if (self.onend) try { self.onend(); } catch (e) {}
        }
      }, 250);
    }
  };
  FireTvSpeechRecognition.prototype.stop = function() {};
  FireTvSpeechRecognition.prototype.abort = function() {};
  if (!window.SpeechRecognition) window.SpeechRecognition = FireTvSpeechRecognition;
  if (!window.webkitSpeechRecognition) window.webkitSpeechRecognition = FireTvSpeechRecognition;

  // 5. SponsorBlock playback monitor & settings sync
  window.__tvTubeSeekTo = function(sec) {
    try {
      var v = document.querySelector('video');
      if (v && typeof sec === 'number' && !isNaN(sec)) {
        v.currentTime = sec;
        return true;
      }
    } catch (e) {}
    return false;
  };

  var __lastCfgSent = '';
  function syncTvTubeConfigToBridge() {
    try {
      if (!window.__tvTubeBridge || !window.__tvTubeBridge.updateSettingsConfig) return;
      var raw = localStorage.getItem('ytaf-configuration') || '{}';
      if (raw !== __lastCfgSent) {
        __lastCfgSent = raw;
        window.__tvTubeBridge.updateSettingsConfig(raw);
      }
    } catch (e) {}
  }
  syncTvTubeConfigToBridge();
  window.addEventListener('configChange', syncTvTubeConfigToBridge);

  function getWatchVideoId() {
    try {
      var h = window.location.hash || '';
      var m = h.match(/[?&]v=([^&]+)/);
      if (m && m[1]) return decodeURIComponent(m[1]);
      var s = window.location.search || '';
      var ms = s.match(/[?&]v=([^&]+)/);
      if (ms && ms[1]) return decodeURIComponent(ms[1]);
    } catch (e) {}
    return '';
  }

  setInterval(function() {
    try {
      syncTvTubeConfigToBridge();
      if (!window.__tvTubeBridge || !window.__tvTubeBridge.onPlaybackProgress) return;
      var h = window.location.hash || '';
      var isWatch = h.indexOf('watch') !== -1;
      var isAd = !!document.querySelector('.ad-showing');
      if (isAd && isAdBlockEnabled()) {
        try {
          var skipAdBtn = document.querySelector('.ytp-ad-skip-button, .ytp-skip-ad-button, .ytp-ad-skip-button-modern');
          if (skipAdBtn) skipAdBtn.click();
          var av = document.querySelector('video');
          if (av && isFinite(av.duration) && av.duration > 0 && av.currentTime < av.duration - 0.5) {
            av.currentTime = av.duration;
          }
        } catch (e) {}
      }
      var vid = (isWatch && !isAd) ? getWatchVideoId() : '';
      var v = document.querySelector('video');
      var t = (isWatch && !isAd && v && !isNaN(v.currentTime)) ? v.currentTime : -1;
      window.__tvTubeBridge.onPlaybackProgress(vid, t, isWatch && !isAd);
    } catch (e) {}
  }, 500);
})();
"""
    }

    @SuppressLint("SetJavaScriptEnabled")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        hideSystemUi()

        webView = WebView(this).apply {
            id = View.generateViewId()
            setBackgroundColor(Color.BLACK)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                setRendererPriorityPolicy(WebView.RENDERER_PRIORITY_IMPORTANT, false)
            }
            isFocusable = true
            isFocusableInTouchMode = true
            requestFocus()
        }

        skipSponsorButton = createSkipSponsorButton()
        val rootContainer = FrameLayout(this).apply {
            setBackgroundColor(Color.BLACK)
            addView(
                webView,
                FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT
                )
            )
            val density = resources.displayMetrics.density
            val btnParams = FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT,
                Gravity.BOTTOM or Gravity.END
            ).apply {
                bottomMargin = (96 * density).toInt()
                marginEnd = (36 * density).toInt()
            }
            addView(skipSponsorButton, btnParams)
        }
        setContentView(rootContainer)

        bridge = TvTubeBridge(
            this,
            onVoiceQueryReady = { query -> navigateToSearch(query) },
            onSearchDialogClosed = {
                webView.evaluateJavascript("window.__tvTubeSuppressSearchPopupUntil = 0;", null)
            },
            onPlaybackProgressCallback = { videoId, positionSec, isWatchPage ->
                handlePlaybackProgress(videoId, positionSec, isWatchPage)
            },
            onSettingsConfigCallback = { json ->
                applySettingsConfig(json)
            }
        )

        configureWebView()
        webView.loadUrl(resolveInitialUrl(intent))
    }

    private fun createSkipSponsorButton(): Button {
        val density = resources.displayMetrics.density
        val cornerRadius = 24f * density
        val strokeWidth = (2 * density).toInt()

        val focusedDrawable = GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            this.cornerRadius = cornerRadius
            setColor(Color.parseColor("#F1F1F1"))
            setStroke(strokeWidth, Color.WHITE)
        }
        val normalDrawable = GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            this.cornerRadius = cornerRadius
            setColor(Color.parseColor("#CC141414"))
            setStroke(strokeWidth, Color.WHITE)
        }
        val stateBackground = StateListDrawable().apply {
            addState(intArrayOf(android.R.attr.state_focused), focusedDrawable)
            addState(intArrayOf(android.R.attr.state_pressed), focusedDrawable)
            addState(intArrayOf(), normalDrawable)
        }
        val textColors = ColorStateList(
            arrayOf(
                intArrayOf(android.R.attr.state_focused),
                intArrayOf(android.R.attr.state_pressed),
                intArrayOf()
            ),
            intArrayOf(Color.parseColor("#0F0F0F"), Color.parseColor("#0F0F0F"), Color.WHITE)
        )

        return Button(this).apply {
            text = "Skip Sponsor"
            isAllCaps = false
            textSize = 15f
            setTextColor(textColors)
            background = stateBackground
            setPadding(
                (22 * density).toInt(),
                (10 * density).toInt(),
                (22 * density).toInt(),
                (10 * density).toInt()
            )
            visibility = View.GONE
            isFocusable = true
            isFocusableInTouchMode = true
            nextFocusLeftId = webView.id
            nextFocusUpId = webView.id
            nextFocusDownId = webView.id
            nextFocusRightId = webView.id
            setOnClickListener { skipCurrentSponsorSegment() }
        }
    }

    private fun applySettingsConfig(json: String) {
        try {
            val obj = JSONObject(json)
            adBlockEnabled = obj.optBoolean("enableAdBlock", true)
            sponsorBlockEnabled = obj.optBoolean("enableSponsorBlock", true)

            val cats = HashSet<String>()
            if (obj.optBoolean("enableSponsorBlockSponsor", true)) cats.add("sponsor")
            if (obj.optBoolean("enableSponsorBlockIntro", true)) cats.add("intro")
            if (obj.optBoolean("enableSponsorBlockOutro", true)) cats.add("outro")
            if (obj.optBoolean("enableSponsorBlockInteraction", true)) cats.add("interaction")
            if (obj.optBoolean("enableSponsorBlockSelfPromo", true)) cats.add("selfpromo")
            if (obj.optBoolean("enableSponsorBlockExclusive", true)) cats.add("exclusive_access")
            if (obj.optBoolean("enableSponsorBlockPreview", true)) cats.add("preview")
            if (obj.optBoolean("enableSponsorBlockMusicOfftopic", true)) cats.add("music_offtopic")
            if (obj.optBoolean("enableSponsorBlockFiller", false)) cats.add("filler")
            enabledCategories = cats

            val manArr = obj.optJSONArray("sponsorBlockManualSkips")
            if (manArr != null) {
                val man = HashSet<String>()
                for (i in 0 until manArr.length()) {
                    val v = manArr.optString(i)
                    if (v.isNotBlank()) man.add(v)
                }
                manualSkipCategories = man
            }
            runOnUiThread { refreshSkipSponsorUi() }
        } catch (e: Exception) {
            Log.w("tvTubeConfig", "Failed to parse ytaf-configuration: ${e.message}")
        }
    }

    private fun handlePlaybackProgress(videoId: String, positionSec: Double, isWatchPage: Boolean) {
        if (videoId != currentVideoId) {
            skippedSegmentUuids.clear()
            lastFocusedSegmentUuid = null
        }
        currentVideoId = videoId
        currentPositionSec = positionSec
        currentIsWatchPage = isWatchPage

        if (isWatchPage && videoId.isNotBlank() && sponsorBlockEnabled) {
            sponsorBlockManager.fetchSegmentsIfNeeded(videoId) {
                runOnUiThread { refreshSkipSponsorUi() }
            }
        }
        runOnUiThread { refreshSkipSponsorUi() }
    }

    private fun refreshSkipSponsorUi() {
        if (!currentIsWatchPage || !sponsorBlockEnabled || currentVideoId.isBlank() || currentPositionSec < 0.0) {
            currentActiveSegment = null
            if (skipSponsorButton.visibility != View.GONE) {
                skipSponsorButton.visibility = View.GONE
                if (skipSponsorButton.hasFocus()) webView.requestFocus()
            }
            return
        }

        val active = sponsorBlockManager.findActiveSegment(
            currentVideoId,
            currentPositionSec,
            skippedSegmentUuids,
            enabledCategories
        )
        currentActiveSegment = active
        if (active != null) {
            if (active.category !in manualSkipCategories) {
                // Auto-skip enabled for this category
                skippedSegmentUuids.add(active.uuid)
                currentActiveSegment = null
                if (skipSponsorButton.visibility != View.GONE) {
                    skipSponsorButton.visibility = View.GONE
                }
                webView.evaluateJavascript("window.__tvTubeSeekTo(${active.endTime});", null)
                return
            }
            val label = SponsorBlockManager.skipButtonLabel(active.category)
            if (skipSponsorButton.text.toString() != label) {
                skipSponsorButton.text = label
            }
            if (skipSponsorButton.visibility != View.VISIBLE) {
                skipSponsorButton.visibility = View.VISIBLE
            }
            if (lastFocusedSegmentUuid != active.uuid) {
                lastFocusedSegmentUuid = active.uuid
                skipSponsorButton.requestFocus()
            }
        } else {
            if (skipSponsorButton.visibility != View.GONE) {
                skipSponsorButton.visibility = View.GONE
                if (skipSponsorButton.hasFocus()) webView.requestFocus()
            }
        }
    }

    private fun skipCurrentSponsorSegment() {
        val seg = currentActiveSegment ?: return
        skippedSegmentUuids.add(seg.uuid)
        currentActiveSegment = null
        skipSponsorButton.visibility = View.GONE
        webView.evaluateJavascript("window.__tvTubeSeekTo(${seg.endTime});", null)
        webView.requestFocus()
    }

    private fun navigateToSearch(query: String) {
        val clean = query.trim()
        if (clean.isEmpty()) return
        val jsonQuery = JSONObject.quote(clean)
        val encoded = URLEncoder.encode(clean, "UTF-8")
        val js = """
            (function() {
              window.__tvTubeSuppressSearchPopupUntil = Date.now() + 3000;
              var q = $jsonQuery;
              var resolved = false;
              if (window._yttv) {
                for (var k in window._yttv) {
                  var inst = window._yttv[k] && window._yttv[k].instance;
                  if (inst && inst.resolveCommand) {
                    inst.resolveCommand({ searchEndpoint: { query: q } });
                    resolved = true;
                    break;
                  }
                }
              }
              if (!resolved) {
                window.location.hash = '#/results?search_query=$encoded';
              }
              return resolved ? 'RESOLVED' : 'HASH_FALLBACK';
            })();
        """.trimIndent()
        runOnUiThread {
            webView.evaluateJavascript(js) { res ->
                Log.i("tvTubeSearch", "navigateToSearch($jsonQuery) -> $res")
            }
        }
    }

    @SuppressLint("SetJavaScriptEnabled")
    private fun configureWebView() {
        val settings = webView.settings
        settings.javaScriptEnabled = true
        settings.domStorageEnabled = true
        settings.mediaPlaybackRequiresUserGesture = false
        settings.userAgentString = TV_USER_AGENT
        settings.cacheMode = WebSettings.LOAD_DEFAULT
        settings.useWideViewPort = false
        settings.loadWithOverviewMode = false
        settings.setSupportZoom(false)
        settings.builtInZoomControls = false
        settings.displayZoomControls = false
        webView.setInitialScale(100)

        CookieManager.getInstance().setAcceptCookie(true)
        CookieManager.getInstance().setAcceptThirdPartyCookies(webView, true)

        webView.addJavascriptInterface(bridge, "__tvTubeBridge")

        webView.webChromeClient = object : WebChromeClient() {
            override fun onCloseWindow(window: WebView?) {
                finish()
            }
        }
        webView.webViewClient = object : WebViewClient() {
            override fun shouldInterceptRequest(
                view: WebView?,
                request: WebResourceRequest?
            ): WebResourceResponse? {
                if (adBlockEnabled) {
                    val u = request?.url?.toString().orEmpty().lowercase()
                    if (u.contains("/pagead/") ||
                        u.contains("doubleclick.net") ||
                        u.contains("googlesyndication.com") ||
                        u.contains("googleadservices.com") ||
                        u.contains("/api/stats/ads") ||
                        u.contains("/ptracking") ||
                        u.contains("/get_midroll_info") ||
                        u.contains("/youtubei/v1/player/ad_break")
                    ) {
                        return WebResourceResponse("text/plain", "utf-8", ByteArrayInputStream(ByteArray(0)))
                    }
                }
                return super.shouldInterceptRequest(view, request)
            }

            override fun shouldOverrideUrlLoading(
                view: WebView?,
                request: WebResourceRequest?
            ): Boolean {
                val host = request?.url?.host.orEmpty()
                return !(host.contains("youtube.com") || host.contains("google.com") || host.contains("accounts."))
            }

            override fun onPageStarted(view: WebView?, url: String?, favicon: android.graphics.Bitmap?) {
                super.onPageStarted(view, url, favicon)
                injectTvTubeScripts()
            }

            override fun onPageFinished(view: WebView?, url: String?) {
                super.onPageFinished(view, url)
                injectTvTubeScripts()
            }
        }
    }

    private fun injectTvTubeScripts() {
        webView.evaluateJavascript(
            "if(!window.__tvTubeInjected&&document.body){window.__tvTubeInjected=true;try{\n$bundledUserScript\n}catch(e){}}",
            null
        )
        webView.evaluateJavascript(FIRETV_ENHANCEMENTS_JS, null)
    }

    fun updateUserAgent(ua: String) {
        webView.settings.userAgentString = ua
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        val url = resolveInitialUrl(intent)
        if (url != YOUTUBE_TV_URL) {
            val hashIdx = url.indexOf('#')
            if (hashIdx != -1) {
                val hash = url.substring(hashIdx)
                webView.evaluateJavascript("window.location.hash = '$hash';", null)
            } else {
                webView.loadUrl(url)
            }
        }
    }

    private fun resolveInitialUrl(intent: Intent?): String {
        if (intent == null) return YOUTUBE_TV_URL
        val extrasDump = intent.extras?.let { b ->
            b.keySet().joinToString(", ") { k -> "$k=${b.get(k)}" }
        }.orEmpty()
        Log.i("tvTubeIntent", "action=${intent.action} data=${intent.data} extras=[$extrasDump]")
        val query = intent.getStringExtra(SearchManager.QUERY)
            ?: intent.getStringExtra("query")
            ?: intent.getStringExtra(Intent.EXTRA_TEXT)
            ?: intent.getStringExtra("search_query")
            ?: intent.data?.getQueryParameter("search_query")
            ?: ""
        if (query.isNotBlank()) {
            val encoded = URLEncoder.encode(query.trim(), "UTF-8")
            return "$YOUTUBE_TV_URL#/results?search_query=$encoded"
        }
        val data: Uri? = intent.data
        if (data != null && data.host?.contains("youtu") == true) {
            val videoId = data.getQueryParameter("v") ?: data.lastPathSegment
            if (!videoId.isNullOrBlank() && videoId != "watch" && videoId != "results") {
                return "$YOUTUBE_TV_URL#/watch?v=$videoId"
            }
        }
        return YOUTUBE_TV_URL
    }

    @Deprecated("Required for RecognizerIntent on older Fire OS / Android SDKs")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        if (requestCode == TvTubeBridge.VOICE_SEARCH_REQUEST_CODE) {
            bridge.onVoiceSearchResult(resultCode, data)
            return
        }
        @Suppress("DEPRECATION")
        super.onActivityResult(requestCode, resultCode, data)
    }

    override fun onKeyDown(keyCode: Int, event: KeyEvent?): Boolean {
        if (keyCode == KeyEvent.KEYCODE_SEARCH || keyCode == KeyEvent.KEYCODE_MENU) {
            bridge.openNativeSearchKeyboard()
            return true
        }
        return super.onKeyDown(keyCode, event)
    }

    @Deprecated("Handled by WebView navigation for Fire TV remote Back")
    override fun onBackPressed() {
        if (skipSponsorButton.visibility == View.VISIBLE && skipSponsorButton.hasFocus()) {
            currentActiveSegment?.let { skippedSegmentUuids.add(it.uuid) }
            skipSponsorButton.visibility = View.GONE
            webView.requestFocus()
            return
        }
        val checkJs = """
            (function() {
              var h = window.location.hash || '';
              var isHome = (h === '' || h === '#' || h === '#/' || h.indexOf('#/?') === 0);
              var hasOverlay = !!document.querySelector('[id^="tt-"], [role="dialog"], ytlr-popup-container > *, ytlr-modal-dialog');
              return (isHome && !hasOverlay) ? 'EXIT' : 'BACK';
            })();
        """.trimIndent()
        webView.evaluateJavascript(checkJs) { raw ->
            val action = raw?.trim('"') ?: "BACK"
            if (action == "EXIT") {
                AlertDialog.Builder(this)
                    .setTitle("Exit tvTube?")
                    .setPositiveButton("Exit") { _, _ -> finish() }
                    .setNegativeButton("Cancel", null)
                    .show()
            } else {
                // Send native Escape key event to close tvTube settings / menus / player
                webView.dispatchKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_ESCAPE))
                webView.dispatchKeyEvent(KeyEvent(KeyEvent.ACTION_UP, KeyEvent.KEYCODE_ESCAPE))
            }
        }
    }

    override fun onDestroy() {
        sponsorBlockManager.shutdown()
        webView.destroy()
        super.onDestroy()
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) hideSystemUi()
    }

    @Suppress("DEPRECATION")
    private fun hideSystemUi() {
        window.decorView.systemUiVisibility = (
            View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
                or View.SYSTEM_UI_FLAG_LAYOUT_STABLE
                or View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
                or View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
                or View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                or View.SYSTEM_UI_FLAG_FULLSCREEN
            )
    }
}
