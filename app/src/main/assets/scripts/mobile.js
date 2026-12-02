// Android Auto fixes its own button in the top right corner and it cannot be moved. On the
// mobile site that corner holds the player's settings gear (where video quality is chosen)
// and the search button, so both rows are moved out of its way.
(function () {
  'use strict';
  if (window.__cartubeMobile) return;
  window.__cartubeMobile = true;

  const style = document.createElement('style');
  style.textContent = '.player-controls-top { margin-right: 88px !important }\n' +
    '.mobile-topbar-header-content { margin-right: 80px !important }';
  (document.head || document.documentElement).appendChild(style);
})();
