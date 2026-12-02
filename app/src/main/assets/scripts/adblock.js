// Hides ad boxes and skips video ads in the YouTube player.
(function () {
  'use strict';
  if (window.__cartubeAdBlock) return;
  window.__cartubeAdBlock = true;

  const hidden = [
    'ytd-ad-slot-renderer',
    'ytd-in-feed-ad-layout-renderer',
    'ytd-banner-promo-renderer',
    'ytd-promoted-sparkles-web-renderer',
    'ytd-companion-slot-renderer',
    'ytm-promoted-sparkles-web-renderer',
    'ytm-promoted-video-renderer',
    'ytm-companion-ad-renderer',
    'ad-slot-renderer',
    '#masthead-ad',
    '#player-ads',
    '.ytp-ad-overlay-container'
  ];
  const style = document.createElement('style');
  style.textContent = hidden.join(',') + '{display:none !important}';
  (document.head || document.documentElement).appendChild(style);

  const skipButtons = '.ytp-skip-ad-button, .ytp-ad-skip-button, .ytp-ad-skip-button-modern';
  let mutedByUs = false;

  setInterval(() => {
    const player = document.querySelector('.html5-video-player');
    const video = player && player.querySelector('video');
    if (!video) return;

    if (player.classList.contains('ad-showing') || player.classList.contains('ad-interrupting')) {
      if (!video.muted) {
        video.muted = true;
        mutedByUs = true;
      }
      if (Number.isFinite(video.duration) && video.duration > 0) {
        video.currentTime = video.duration;
      }
      const button = document.querySelector(skipButtons);
      if (button) button.click();
    } else if (mutedByUs) {
      video.muted = false;
      mutedByUs = false;
    }
  }, 500);
})();
