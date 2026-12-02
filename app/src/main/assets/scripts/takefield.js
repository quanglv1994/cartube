// Run after a tap: if a text box is focused, remember it and say what kind it is. The focus is
// removed because the web view cannot get a keyboard on the car display.
(function () {
  'use strict';
  const e = document.activeElement;
  if (!e || (e.tagName !== 'INPUT' && e.tagName !== 'TEXTAREA')) return null;
  const type = (e.getAttribute('type') || 'text').toLowerCase();
  if (!['text', 'search', 'email', 'password', 'tel', 'number', 'url'].includes(type)) return null;
  if (e.readOnly || e.disabled) return null;

  const youtube = /(^|\.)youtube\.com$/.test(location.hostname);
  const search = youtube && (type === 'search' || e.name === 'search_query' ||
    !!e.closest('form[action*="results"], [class*="searchbox"], [class*="Searchbox"]'));

  document.querySelectorAll('[data-cartube-field]')
    .forEach((old) => old.removeAttribute('data-cartube-field'));
  e.setAttribute('data-cartube-field', '');
  e.blur();

  let kind = 'text';
  if (search) kind = 'search';
  else if (type === 'password') kind = 'password';
  // Google's first sign-in box is a plain one that only its attributes give away.
  else if (type === 'email' || e.name === 'identifier' ||
    (e.getAttribute('autocomplete') || '').includes('username')) kind = 'email';
  return { kind: kind, origin: location.origin };
})();
