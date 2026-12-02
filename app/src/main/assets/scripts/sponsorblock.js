// Skips the segments that the app looked up for the current video.
(function () {
  'use strict';
  if (window.__cartubeSponsor) return;

  let videoId = null;
  let segments = [];

  window.__cartubeSponsor = {
    set(id, list) {
      videoId = id;
      segments = list;
    }
  };

  const currentId = () => {
    const url = new URL(location.href);
    if (url.pathname === '/watch') return url.searchParams.get('v');
    const match = url.pathname.match(/^\/(?:shorts|live|embed)\/([\w-]{11})/);
    return match ? match[1] : null;
  };

  setInterval(() => {
    if (!segments.length || currentId() !== videoId) return;
    // Times belong to the video itself, never to an ad playing in the same player.
    if (document.querySelector('.html5-video-player.ad-showing')) return;
    const video = document.querySelector('video');
    if (!video || video.paused) return;
    const time = video.currentTime;
    const hit = segments.find(([start, end]) => time >= start && time < end - 0.5);
    if (hit) {
      const end = Number.isFinite(video.duration) ? Math.min(hit[1], video.duration) : hit[1];
      video.currentTime = end;
    }
  }, 500);
})();
