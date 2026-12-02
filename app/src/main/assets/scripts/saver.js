// Battery saver, run before the page's own scripts: asks YouTube for video the phone can
// decode cheaply (H.264 only, no more than 30 frames a second) and turns off the glow drawn
// around the player.
(function () {
  'use strict';
  if (window.__cartubeSaver) return;
  if (!/(^|\.)youtube\.com$/.test(location.hostname)) return;
  window.__cartubeSaver = true;

  const costly = (type) => {
    const text = String(type).toLowerCase();
    // Only H.264 is left, which every phone decodes in hardware. VP9 and AV1 can end up
    // being decoded in software, HDR video above all, which heats the phone.
    if (/av01|vp9|vp09|vp8/.test(text)) return true;
    const rate = text.match(/framerate=(\d+)/);
    return !!rate && Number(rate[1]) > 30;
  };

  const source = window.MediaSource;
  if (source && source.isTypeSupported) {
    const supported = source.isTypeSupported.bind(source);
    source.isTypeSupported = (type) => !costly(type) && supported(type);
  }

  const canPlay = HTMLMediaElement.prototype.canPlayType;
  HTMLMediaElement.prototype.canPlayType = function (type) {
    return costly(type) ? '' : canPlay.call(this, type);
  };

  const capabilities = navigator.mediaCapabilities;
  if (capabilities && capabilities.decodingInfo) {
    const decodingInfo = capabilities.decodingInfo.bind(capabilities);
    capabilities.decodingInfo = (query) => {
      const video = query && query.video;
      if (video && (costly(video.contentType) || video.framerate > 30)) {
        return Promise.resolve({ supported: false, smooth: false, powerEfficient: false });
      }
      return decodingInfo(query);
    };
  }

  const style = document.createElement('style');
  style.textContent = '#cinematics, #cinematics-container { display: none !important }';
  const add = () => (document.head || document.documentElement).appendChild(style);
  if (document.documentElement) add();
  else document.addEventListener('DOMContentLoaded', add);
})();
