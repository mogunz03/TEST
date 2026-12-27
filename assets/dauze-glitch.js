/* DAUZE text glitch: on hover, a link's letters scramble and settle from left to right (a horizontal sweep).
   Only text changes, never the markup. Mouse/trackpad only; off when the visitor asks for reduced motion. */
(function () {
  if (!window.matchMedia || !matchMedia('(hover: hover) and (pointer: fine)').matches) return;
  if (matchMedia('(prefers-reduced-motion: reduce)').matches) return;

  var TARGETS = '.dzh__item, .dzh__menu a, .dz-ctx a, a.dz-ctx, .dz-big, .dzl__chip a, .dzli__card, .dzf__item, .dzf__bar a, [data-dz-glitch]';
  var GLYPHS = 'ABCDEFGHIJKLMNOPQRSTUVWXYZ0123456789/\\_-=+<>#*';
  var DURATION = 380; // ms for the sweep to cross the whole text
  var running = new WeakMap();

  function textNodes(el) {
    var out = [], w = document.createTreeWalker(el, NodeFilter.SHOW_TEXT, {
      acceptNode: function (n) { return n.data.trim() ? NodeFilter.FILTER_ACCEPT : NodeFilter.FILTER_REJECT; }
    });
    while (w.nextNode()) out.push(w.currentNode);
    return out;
  }

  function glitch(el) {
    if (running.has(el)) return;
    var nodes = textNodes(el);
    if (!nodes.length) return;
    var originals = nodes.map(function (n) { return n.data; });
    var total = originals.join('').length;
    var start = performance.now();
    running.set(el, true);
    // hold the width so changing letters never push the neighbours
    var lock = getComputedStyle(el).display !== 'inline';
    var prevW = el.style.width, prevO = el.style.overflow;
    if (lock) { el.style.width = el.getBoundingClientRect().width + 'px'; el.style.overflow = 'hidden'; }

    function frame(now) {
      var t = Math.min(1, (now - start) / DURATION);
      var settled = Math.floor(t * total); // letters left of the sweep are final
      var pos = 0;
      nodes.forEach(function (n, i) {
        var src = originals[i], s = '';
        for (var k = 0; k < src.length; k++, pos++) {
          var c = src[k];
          s += (pos < settled || c === ' ' || pos > settled + 6) ? c : GLYPHS[(Math.random() * GLYPHS.length) | 0];
        }
        n.data = s;
      });
      if (t < 1) requestAnimationFrame(frame);
      else {
        nodes.forEach(function (n, i) { n.data = originals[i]; });
        if (lock) { el.style.width = prevW; el.style.overflow = prevO; }
        running.delete(el);
      }
    }
    requestAnimationFrame(frame);
  }

  document.addEventListener('mouseover', function (e) {
    var el = e.target.closest && e.target.closest(TARGETS);
    if (!el || (e.relatedTarget && el.contains(e.relatedTarget))) return;
    glitch(el);
  });
})();
