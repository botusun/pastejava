var copyBtn = document.getElementById('copy-btn');
if (copyBtn) {
  copyBtn.addEventListener('click', function() {
    navigator.clipboard.writeText(window.location.href).then(function() {
      copyBtn.textContent = 'Copied!';
      copyBtn.classList.add('copied');
      setTimeout(function() {
        copyBtn.textContent = 'Copy link';
        copyBtn.classList.remove('copied');
      }, 2000);
    });
  });
}

var codeNode = document.querySelector('.text-preview code');
var textPreview = document.querySelector('.text-preview');
var languageSwitch = document.getElementById('language-switch');
var lineToggle = document.getElementById('line-toggle');
var wrapToggle = document.getElementById('wrap-toggle');
var downloadTextBtn = document.getElementById('download-text-btn');
var anchorLine = null;

function getCodeSource() {
  return codeNode ? (codeNode.dataset.source !== undefined ? codeNode.dataset.source : codeNode.textContent) : '';
}

function escapeHtml(text) {
  return text
    .replace(/&/g, '&amp;')
    .replace(/</g, '&lt;')
    .replace(/>/g, '&gt;');
}

/**
 * Splits highlight.js HTML into per-line HTML fragments while properly closing
 * and reopening any multi-line <span> elements so every line is valid HTML.
 */
function splitHighlightedLines(html) {
  var openTags = [];
  var lines = [];
  var current = '';
  var tokenRe = /(<\/?span\b[^>]*>|\n)/g;
  var lastIndex = 0;
  var match;

  while ((match = tokenRe.exec(html)) !== null) {
    current += html.slice(lastIndex, match.index);
    var token = match[0];
    if (token === '\n') {
      for (var i = openTags.length - 1; i >= 0; i -= 1) {
        current += '</span>';
      }
      lines.push(current);
      current = openTags.join('');
    } else if (token.indexOf('</') === 0) {
      openTags.pop();
      current += token;
    } else {
      openTags.push(token);
      current += token;
    }
    lastIndex = tokenRe.lastIndex;
  }

  current += html.slice(lastIndex);
  lines.push(current);
  return lines;
}

function parseHashState() {
  var raw = (window.location.hash || '').replace(/^#/, '');
  var state = { e2e: '', start: null, end: null };
  if (!raw) {
    return state;
  }
  raw.split('&').forEach(function(part) {
    if (part.indexOf('e2e=') === 0) {
      state.e2e = part.slice(4);
      return;
    }
    var m = /^L(\d+)(?:-L?(\d+))?$/i.exec(part);
    if (m) {
      var a = parseInt(m[1], 10);
      var b = m[2] ? parseInt(m[2], 10) : a;
      if (a >= 1 && b >= 1) {
        state.start = Math.min(a, b);
        state.end = Math.max(a, b);
      }
    }
  });
  return state;
}

function buildHash(e2eKey, start, end) {
  var parts = [];
  if (e2eKey) {
    parts.push('e2e=' + e2eKey);
  }
  if (start) {
    parts.push(end && end !== start ? 'L' + start + '-L' + end : 'L' + start);
  }
  return parts.length ? '#' + parts.join('&') : '';
}

function updateLineHash(start, end) {
  var state = parseHashState();
  var nextHash = buildHash(state.e2e, start, end);
  var nextUrl = window.location.pathname + window.location.search + nextHash;
  if (window.history && typeof window.history.replaceState === 'function') {
    window.history.replaceState(null, '', nextUrl);
  } else {
    window.location.hash = nextHash;
  }
}

function applyLineHighlight(shouldScroll) {
  if (!codeNode) {
    return;
  }
  var state = parseHashState();
  var rows = codeNode.querySelectorAll('.code-line');
  var firstHighlighted = null;

  rows.forEach(function(row) {
    var num = parseInt(row.dataset.line, 10);
    var active = state.start !== null && num >= state.start && num <= state.end;
    row.classList.toggle('is-highlighted', active);
    if (active && !firstHighlighted) {
      firstHighlighted = row;
    }
  });

  if (state.start !== null && textPreview && !textPreview.classList.contains('has-line-numbers')) {
    setLineNumbers(true, false);
  }
  if (shouldScroll && firstHighlighted) {
    firstHighlighted.scrollIntoView({ block: 'center', behavior: 'smooth' });
  }
}

function renderCodeLines(highlightedHtml) {
  if (!codeNode || !textPreview) {
    return;
  }
  var lines = splitHighlightedLines(highlightedHtml);
  // Drop a single trailing empty line if the source ended with a newline.
  if (lines.length > 1 && lines[lines.length - 1] === '') {
    lines.pop();
  }

  var digits = String(lines.length).length;
  textPreview.style.setProperty('--line-num-width', Math.max(2.6, digits * 0.65 + 1.65) + 'rem');

  var state = parseHashState();
  var html = lines.map(function(lineHtml, index) {
    var lineNum = index + 1;
    var href = buildHash(state.e2e, lineNum, lineNum);
    return '<span class="code-line" data-line="' + lineNum + '">' +
      '<a class="line-num" href="' + href + '" data-line="' + lineNum + '">' + lineNum + '</a>' +
      '<span class="line-text">' + (lineHtml || ' ') + '</span>' +
      '</span>';
  }).join('');

  codeNode.innerHTML = html;
  applyLineHighlight(false);
}

function setLineNumbers(enabled, persist) {
  if (!textPreview || !lineToggle) {
    return;
  }

  textPreview.classList.toggle('has-line-numbers', enabled);
  lineToggle.setAttribute('aria-pressed', enabled ? 'true' : 'false');
  lineToggle.textContent = enabled ? 'Hide lines' : 'Lines';
  if (persist !== false) {
    try {
      window.localStorage.setItem('pastego-line-numbers', enabled ? '1' : '0');
    } catch (error) {}
  }
}

function setWordWrap(enabled) {
  if (!textPreview || !wrapToggle) {
    return;
  }

  textPreview.classList.toggle('is-wrapped', enabled);
  wrapToggle.setAttribute('aria-pressed', enabled ? 'true' : 'false');
  wrapToggle.textContent = enabled ? 'No wrap' : 'Wrap';
  try {
    window.localStorage.setItem('pastego-word-wrap', enabled ? '1' : '0');
  } catch (error) {}
}

function setCodeLanguage(language) {
  if (!codeNode) {
    return;
  }

  var source = getCodeSource();
  codeNode.dataset.source = source;
  codeNode.removeAttribute('data-highlighted');

  var highlighted;
  if (window.hljs) {
    if (language && window.hljs.getLanguage(language)) {
      codeNode.className = 'hljs language-' + language;
      highlighted = window.hljs.highlight(source, { language: language }).value;
      codeNode.dataset.language = language;
    } else {
      codeNode.className = 'hljs';
      highlighted = window.hljs.highlightAuto(source).value;
      codeNode.dataset.language = '';
    }
  } else {
    highlighted = escapeHtml(source);
    codeNode.dataset.language = language || '';
  }

  renderCodeLines(highlighted);
}

function filenameExtension(language) {
  var extensions = {
    bash: 'sh',
    c: 'c',
    cpp: 'cpp',
    csharp: 'cs',
    css: 'css',
    diff: 'diff',
    go: 'go',
    html: 'html',
    java: 'java',
    javascript: 'js',
    json: 'json',
    kotlin: 'kt',
    markdown: 'md',
    php: 'php',
    python: 'py',
    ruby: 'rb',
    rust: 'rs',
    sql: 'sql',
    swift: 'swift',
    typescript: 'ts',
    xml: 'xml',
    yaml: 'yaml'
  };
  return extensions[language] || 'txt';
}

function downloadTextPaste() {
  if (!downloadTextBtn || !codeNode) {
    return;
  }

  var title = downloadTextBtn.dataset.title || 'paste';
  var language = downloadTextBtn.dataset.language || codeNode.dataset.language || '';
  var base = title.replace(/[\\/:*?"<>|]+/g, '-').replace(/\s+/g, '-').replace(/^-+|-+$/g, '') || 'paste';
  if (!/\.[A-Za-z0-9]{1,8}$/.test(base)) {
    base += '.' + filenameExtension(language);
  }

  var blob = new Blob([getCodeSource()], { type: 'text/plain;charset=utf-8' });
  var url = window.URL.createObjectURL(blob);
  var link = document.createElement('a');
  link.href = url;
  link.download = base;
  document.body.appendChild(link);
  link.click();
  link.remove();
  window.URL.revokeObjectURL(url);
}

if (codeNode) {
  var rawInitialSource = codeNode.textContent;
  codeNode.dataset.source = rawInitialSource;

  codeNode.addEventListener('click', function(e) {
    var link = e.target.closest('.line-num');
    if (!link) {
      return;
    }
    e.preventDefault();
    var line = parseInt(link.dataset.line, 10);
    if (!line) {
      return;
    }
    var state = parseHashState();
    if (e.shiftKey && anchorLine !== null) {
      var start = Math.min(anchorLine, line);
      var end = Math.max(anchorLine, line);
      updateLineHash(start, end);
    } else if (state.start === line && state.end === line) {
      anchorLine = null;
      updateLineHash(null, null);
    } else {
      anchorLine = line;
      updateLineHash(line, line);
    }
    applyLineHighlight(false);
  });

  window.addEventListener('hashchange', function() {
    applyLineHighlight(true);
  });

  var initialLanguage = codeNode.dataset.language || '';
  if (languageSwitch) {
    initialLanguage = languageSwitch.dataset.currentLanguage || initialLanguage;
    if (window.hljs) {
      languageSwitch.value = window.hljs.getLanguage(initialLanguage) ? initialLanguage : '';
    }
    languageSwitch.addEventListener('change', function() {
      setCodeLanguage(languageSwitch.value);
    });
  }

  if (window.PastegoE2E && window.PastegoE2E.isEnvelope(rawInitialSource)) {
    initEncryptedPaste(rawInitialSource);
  } else {
    setCodeLanguage(initialLanguage);
  }
}

function initEncryptedPaste(envelope) {
  var notice = document.getElementById('e2e-notice');
  var viewer = document.querySelector('.viewer');
  var codeWrap = document.querySelector('.code-wrap');
  var titleEl = document.querySelector('.paste-title');
  var rawBtn = document.querySelector('.button-raw');
  var decryptedBlobUrl = null;

  if (notice) {
    notice.hidden = false;
  }

  function showDecryptPrompt(errorMsg) {
    if (codeWrap) {
      codeWrap.hidden = true;
    }
    var existing = viewer ? viewer.querySelector('.e2e-decrypt') : null;
    if (existing) {
      existing.remove();
    }
    if (!viewer) {
      return;
    }
    var box = document.createElement('div');
    box.className = 'e2e-decrypt';
    box.innerHTML =
      '<h2>End-to-end encrypted paste</h2>' +
      '<p>This paste was encrypted in the browser. Enter the decryption key from the original share link to view it.</p>' +
      (errorMsg ? '<div class="lock-error"></div>' : '') +
      '<form class="lock-form">' +
        '<div class="lock-row">' +
          '<input class="lock-input" type="text" placeholder="Decryption key" autocomplete="off" required>' +
          '<button class="button" type="submit">Decrypt</button>' +
        '</div>' +
      '</form>';
    if (errorMsg) {
      box.querySelector('.lock-error').textContent = errorMsg;
    }
    var decryptForm = box.querySelector('form');
    var keyInput = box.querySelector('input');
    decryptForm.addEventListener('submit', function(e) {
      e.preventDefault();
      var k = keyInput.value.trim();
      if (!k) {
        return;
      }
      var state = parseHashState();
      var nextHash = buildHash(k, state.start, state.end);
      if (window.history && typeof window.history.replaceState === 'function') {
        window.history.replaceState(null, '', window.location.pathname + window.location.search + nextHash);
      }
      attemptDecrypt(k);
    });
    viewer.appendChild(box);
  }

  function renderDecryptedPayload(payload) {
    var existing = viewer ? viewer.querySelector('.e2e-decrypt') : null;
    if (existing) {
      existing.remove();
    }

    var title = (payload && payload.title) || 'Untitled';
    if (titleEl) {
      titleEl.textContent = title;
    }
    document.title = title + ' · Pastego';

    if (payload.kind === 'file') {
      var bytes = window.PastegoE2E.base64ToBytes(payload.data || '');
      var mime = payload.mime || 'application/octet-stream';
      var filename = payload.filename || title || 'file';

      if (mime.indexOf('text/') === 0) {
        var decodedText = new TextDecoder().decode(bytes);
        if (codeWrap) {
          codeWrap.hidden = false;
        }
        codeNode.dataset.source = decodedText;
        if (downloadTextBtn) {
          downloadTextBtn.dataset.title = filename;
        }
        setCodeLanguage('');
        applyLineHighlight(true);
        return;
      }

      if (decryptedBlobUrl) {
        window.URL.revokeObjectURL(decryptedBlobUrl);
      }
      var blob = new Blob([bytes], { type: mime });
      decryptedBlobUrl = window.URL.createObjectURL(blob);
      window.addEventListener('pagehide', function() {
        if (decryptedBlobUrl) {
          window.URL.revokeObjectURL(decryptedBlobUrl);
        }
      });

      if (rawBtn) {
        rawBtn.href = decryptedBlobUrl;
        rawBtn.download = filename;
        rawBtn.textContent = 'Download decrypted';
      }

      if (codeWrap) {
        codeWrap.remove();
      }
      if (!viewer) {
        return;
      }

      if (mime.indexOf('image/') === 0) {
        var img = document.createElement('img');
        img.className = 'image-preview';
        img.src = decryptedBlobUrl;
        img.alt = title;
        viewer.appendChild(img);
      } else if (mime === 'application/pdf') {
        var obj = document.createElement('object');
        obj.className = 'pdf-preview';
        obj.data = decryptedBlobUrl;
        obj.type = 'application/pdf';
        viewer.appendChild(obj);
      } else {
        var fb = document.createElement('div');
        fb.className = 'fallback';
        var p = document.createElement('p');
        p.textContent = 'Decrypted file ready: ' + filename;
        var a = document.createElement('a');
        a.className = 'button';
        a.href = decryptedBlobUrl;
        a.download = filename;
        a.textContent = 'Download file';
        fb.appendChild(p);
        fb.appendChild(a);
        viewer.appendChild(fb);
      }
      return;
    }

    // Default: text payload
    if (codeWrap) {
      codeWrap.hidden = false;
    }
    var lang = payload.language || '';
    codeNode.dataset.source = payload.text || '';
    if (downloadTextBtn) {
      downloadTextBtn.dataset.title = title;
      downloadTextBtn.dataset.language = lang;
    }
    if (languageSwitch && window.hljs) {
      languageSwitch.value = window.hljs.getLanguage(lang) ? lang : '';
    }
    if (rawBtn) {
      rawBtn.textContent = 'Raw (encrypted)';
    }
    setCodeLanguage(lang);
    applyLineHighlight(true);
  }

  function attemptDecrypt(keyStr) {
    if (!keyStr) {
      showDecryptPrompt('');
      return;
    }
    window.PastegoE2E.decryptEnvelope(envelope, keyStr)
      .then(renderDecryptedPayload)
      .catch(function() {
        showDecryptPrompt('Unable to decrypt paste with this key.');
      });
  }

  attemptDecrypt(parseHashState().e2e);
}

if (lineToggle && codeNode) {
  var showLines = false;
  try {
    showLines = window.localStorage.getItem('pastego-line-numbers') === '1';
  } catch (error) {}
  if (parseHashState().start !== null) {
    showLines = true;
  }
  setLineNumbers(showLines, false);
  lineToggle.addEventListener('click', function() {
    setLineNumbers(lineToggle.getAttribute('aria-pressed') !== 'true', true);
  });
}

if (wrapToggle && codeNode) {
  var wrapEnabled = false;
  try {
    wrapEnabled = window.localStorage.getItem('pastego-word-wrap') === '1';
  } catch (error) {}
  setWordWrap(wrapEnabled);
  wrapToggle.addEventListener('click', function() {
    setWordWrap(wrapToggle.getAttribute('aria-pressed') !== 'true');
  });
}

if (codeNode && parseHashState().start !== null) {
  applyLineHighlight(true);
}

if (downloadTextBtn && codeNode) {
  downloadTextBtn.addEventListener('click', downloadTextPaste);
}

var copyCodeBtn = document.getElementById('copy-code-btn');
if (copyCodeBtn) {
  copyCodeBtn.addEventListener('click', function() {
    navigator.clipboard.writeText(getCodeSource()).then(function() {
      copyCodeBtn.textContent = 'Copied!';
      copyCodeBtn.classList.add('copied');
      setTimeout(function() {
        copyCodeBtn.textContent = 'Copy';
        copyCodeBtn.classList.remove('copied');
      }, 2000);
    });
  });
}
