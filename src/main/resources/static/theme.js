(function() {
  var storageKey = 'pastego-theme';
  var root = document.documentElement;
  var media = window.matchMedia ? window.matchMedia('(prefers-color-scheme: dark)') : null;

  function savedTheme() {
    try {
      var value = window.localStorage.getItem(storageKey);
      return value === 'dark' || value === 'light' ? value : '';
    } catch (error) {
      return '';
    }
  }

  function systemTheme() {
    return media && media.matches ? 'dark' : 'light';
  }

  function activeTheme() {
    return savedTheme() || systemTheme();
  }

  function applyTheme(theme) {
    if (theme) {
      root.dataset.theme = theme;
    } else {
      root.removeAttribute('data-theme');
    }
    updateControls();
  }

  function setSavedTheme(theme) {
    try {
      if (theme) {
        window.localStorage.setItem(storageKey, theme);
      } else {
        window.localStorage.removeItem(storageKey);
      }
    } catch (error) {}
    applyTheme(theme);
  }

  function updateHighlightTheme(theme) {
    var light = document.getElementById('hljs-light-theme');
    var dark = document.getElementById('hljs-dark-theme');
    if (!light || !dark) {
      return;
    }

    if (theme === 'dark') {
      light.media = 'not all';
      dark.media = 'all';
    } else if (theme === 'light') {
      light.media = 'all';
      dark.media = 'not all';
    } else {
      light.media = '(prefers-color-scheme: light), (prefers-color-scheme: no-preference)';
      dark.media = '(prefers-color-scheme: dark)';
    }
  }

  function updateControls() {
    var saved = savedTheme();
    var current = activeTheme();
    updateHighlightTheme(saved);
    document.querySelectorAll('.theme-toggle').forEach(function(button) {
      button.textContent = current === 'dark' ? 'Light' : 'Dark';
      button.setAttribute('aria-pressed', current === 'dark' ? 'true' : 'false');
      button.setAttribute('title', saved ? 'Theme: ' + current : 'Theme: system ' + current);
    });
  }

  function mountToggle() {
    if (document.querySelector('.theme-toggle')) {
      updateControls();
      return;
    }

    var button = document.createElement('button');
    button.className = 'theme-toggle';
    button.type = 'button';
    button.addEventListener('click', function() {
      setSavedTheme(activeTheme() === 'dark' ? 'light' : 'dark');
    });

    var newLink = document.querySelector('.topbar .new-link');
    if (newLink && newLink.parentNode) {
      newLink.parentNode.insertBefore(button, newLink);
    } else {
      document.body.appendChild(button);
    }
    updateControls();
  }

  applyTheme(savedTheme());

  if (document.readyState === 'loading') {
    document.addEventListener('DOMContentLoaded', mountToggle);
  } else {
    mountToggle();
  }

  if (media && media.addEventListener) {
    media.addEventListener('change', function() {
      if (!savedTheme()) {
        updateControls();
      }
    });
  }
})();
