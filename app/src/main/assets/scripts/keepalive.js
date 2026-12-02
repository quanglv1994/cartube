// Keeps the video playing when the phone screen is off or the page thinks it is hidden.
(function () {
  'use strict';
  if (window.__cartubeKeepAlive) return;
  window.__cartubeKeepAlive = true;

  // Always report the page as visible.
  const always = (name, value) => {
    try {
      Object.defineProperty(document, name, { configurable: true, get: () => value });
    } catch (e) { /* the property cannot be redefined on this engine */ }
  };
  always('hidden', false);
  always('visibilityState', 'visible');

  // Stop the page from hearing about visibility changes.
  const swallow = (event) => event.stopImmediatePropagation();
  ['visibilitychange', 'webkitvisibilitychange'].forEach((type) => {
    window.addEventListener(type, swallow, true);
    document.addEventListener(type, swallow, true);
  });

  // Answer the "Video paused. Continue watching?" box.
  setInterval(() => {
    const box = document.querySelector('yt-confirm-dialog-renderer, ytm-confirm-dialog-renderer');
    if (!box || box.offsetParent === null) return;
    const video = document.querySelector('video');
    if (!video || !video.paused) return;
    const button = box.querySelector('#confirm-button button, button:last-of-type');
    if (button) button.click();
  }, 3000);
})();
