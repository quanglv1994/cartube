// On a video page, stretches the player over the whole screen.
(function () {
  'use strict';
  if (window.__cartubeFill) return;
  window.__cartubeFill = true;

  const on = 'html[data-cartube-fill]';
  const style = document.createElement('style');
  style.textContent = [
    on + ' { overflow: hidden !important }',
    on + ' #player-container-id { position: fixed !important; top: 0 !important;' +
      ' left: 0 !important; width: 100vw !important; height: 100vh !important;' +
      ' z-index: 4 !important; background: #000 !important }',
    // The player sits just under YouTube's pop-up sheets (level 5), where the settings and
    // quality menus open, so the page's bars have to be put away instead of covered.
    on + ' ytm-mobile-topbar-renderer, ' + on + ' ytm-pivot-bar-renderer' +
      ' { display: none !important }',
    // The player box keeps its shape with padding, so that has to go as well.
    on + ' #player-container-id #player, ' + on + ' #player-container-id #movie_player' +
      ' { width: 100vw !important; height: 100vh !important; padding: 0 !important;' +
      ' margin: 0 !important }',
    on + ' #player-container-id video { top: 0 !important; left: 0 !important;' +
      ' width: 100vw !important; height: 100vh !important; object-fit: contain !important }'
  ].join('\n');
  (document.head || document.documentElement).appendChild(style);

  // YouTube changes pages without reloading, so keep watching the address.
  setInterval(() => {
    const wanted = (location.pathname === '/watch' || location.pathname.startsWith('/live/'))
      && !!document.querySelector('#player-container-id video');
    const root = document.documentElement;
    if (root.hasAttribute('data-cartube-fill') === wanted) return;
    root.toggleAttribute('data-cartube-fill', wanted);
    // Lets the player lay its controls out again for the new size.
    window.dispatchEvent(new Event('resize'));
  }, 500);
})();
