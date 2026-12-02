// Lays the computer page out wide enough for the video and the list to sit side by side;
// the web view then shrinks it to the car screen.
(function () {
  'use strict';
  if (window.__cartubeDesktop) return;
  window.__cartubeDesktop = true;

  const width = 'width=1280';

  // Android Auto fixes its own button in the top right corner and it cannot be moved, so the
  // page's top bar keeps clear of that corner.
  const style = document.createElement('style');
  style.textContent = 'ytd-masthead #end { margin-right: 128px !important }';
  (document.head || document.documentElement).appendChild(style);
  const apply = () => {
    let meta = document.querySelector('meta[name="viewport"]');
    if (!meta) {
      meta = document.createElement('meta');
      meta.name = 'viewport';
      (document.head || document.documentElement).appendChild(meta);
    }
    if (meta.content !== width) meta.content = width;
  };
  apply();
  // YouTube may put its own value back when it changes pages.
  setInterval(apply, 2000);
})();
