// Holds the video at the quality chosen on the car screen.
(function () {
  'use strict';
  if (window.__cartubeQuality) return;

  const order = ['highres', 'hd2880', 'hd2160', 'hd1440', 'hd1080', 'hd720',
    'large', 'medium', 'small', 'tiny'];
  let wanted = 'auto';
  let held = false;
  // With the battery saver, automatic quality stops at 480p: plenty for a car screen.
  let capped = false;
  // The video and choice already dealt with, and when quality was last asked for.
  let done = '';
  let asked = 0;
  // A choice made in YouTube's own menu, until the app has collected it.
  let picked = null;
  const levels = { 2160: 'hd2160', 1440: 'hd1440', 1080: 'hd1080', 720: 'hd720', 480: 'large',
    360: 'medium', 240: 'small', 144: 'tiny' };

  function apply() {
    const player = document.getElementById('movie_player');
    if (!player || !player.getAvailableQualityLevels || !player.setPlaybackQualityRange) return;
    // Best first, and without the "auto" entry.
    const available = player.getAvailableQualityLevels().filter((l) => order.includes(l));
    if (!available.length) return;

    if (wanted === 'auto' && capped) {
      const top = available.find((l) => order.indexOf(l) >= order.indexOf('large'));
      const info = (player.getVideoData && player.getVideoData()) || {};
      const mark = (info.video_id || location.href) + ' capped';
      if (top && done !== mark) {
        player.setPlaybackQualityRange(available[available.length - 1], top);
        done = mark;
        held = true;
      }
      return;
    }

    if (wanted === 'auto') {
      if (held) {
        player.setPlaybackQualityRange(available[available.length - 1], available[0]);
        held = false;
      }
      return;
    }
    // The chosen level, or the next lower one this video has.
    const target = available.find((l) => order.indexOf(l) >= order.indexOf(wanted))
      || available[available.length - 1];
    const data = (player.getVideoData && player.getVideoData()) || {};
    const key = (data.video_id || location.href) + ' ' + wanted;
    const matches = player.getPlaybackQuality() === target;
    if (matches && done === key) return;
    // Every new video is pinned once, and again whenever the player drifts away. The pause
    // between attempts keeps a player that cannot comply from being hammered.
    if (matches || Date.now() - asked >= 4000) {
      player.setPlaybackQualityRange(target, target);
      asked = Date.now();
      if (matches) done = key;
    }
    held = true;
  }

  // YouTube forgets a menu choice on the next video, so remember it here. The computer site
  // uses its player menu; the mobile site opens a sheet from the bottom of the screen.
  document.addEventListener('click', (event) => {
    const item = event.target.closest &&
      event.target.closest('.ytp-menuitem, yt-list-item-view-model');
    if (!item) return;
    const label = item.textContent.trim();
    const size = label.match(/^(\d{3,4})p/);
    let level = null;
    if (size) {
      level = levels[size[1]] || null;
    } else if (/^(tự động|auto)/i.test(label)) {
      // "Auto" also names other settings, so it counts only in the list of qualities.
      const sheet = item.closest('[class*="BottomSheet"]');
      if (item.closest('.ytp-quality-menu') || (sheet && /\d{3,4}p/.test(sheet.textContent))) {
        level = 'auto';
      }
    }
    if (!level) return;
    wanted = level;
    picked = level;
    done = '';
    asked = Date.now();
  }, true);

  // Apply as soon as a new video has data, without waiting for the timer.
  document.addEventListener('loadeddata', apply, true);

  window.__cartubeQuality = {
    set(level, saver) {
      wanted = level;
      capped = !!saver;
      done = '';
      asked = 0;
      apply();
    },
    takePick() {
      const level = picked;
      picked = null;
      return level;
    }
  };

  // Every new video starts on automatic quality again, so keep checking.
  setInterval(apply, 2000);
})();
