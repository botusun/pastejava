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
var downloadTextBtn = document.getElementById('download-text-btn');
var lineNumbers = null;

function getCodeSource() {
  return codeNode ? codeNode.dataset.source || codeNode.textContent : '';
}

function renderLineNumbers() {
  if (!codeNode || !textPreview) {
    return;
  }

  if (!lineNumbers) {
    lineNumbers = document.createElement('span');
    lineNumbers.className = 'line-numbers';
    lineNumbers.setAttribute('aria-hidden', 'true');
    textPreview.insertBefore(lineNumbers, codeNode);
  }

  var source = getCodeSource();
  var lineCount = source ? source.split('\n').length : 1;
  var numbers = [];
  for (var i = 1; i <= lineCount; i += 1) {
    numbers.push(i);
  }
  lineNumbers.textContent = numbers.join('\n');
}

function setLineNumbers(enabled) {
  if (!textPreview || !lineToggle) {
    return;
  }

  renderLineNumbers();
  textPreview.classList.toggle('has-line-numbers', enabled);
  lineToggle.setAttribute('aria-pressed', enabled ? 'true' : 'false');
  lineToggle.textContent = enabled ? 'Hide lines' : 'Lines';
  try {
    window.localStorage.setItem('pastego-line-numbers', enabled ? '1' : '0');
  } catch (error) {}
}

function setCodeLanguage(language) {
  if (!codeNode || !window.hljs) {
    return;
  }

  var source = getCodeSource();
  codeNode.dataset.source = source;
  codeNode.textContent = source;
  codeNode.removeAttribute('data-highlighted');

  if (language && window.hljs.getLanguage(language)) {
    codeNode.className = 'hljs language-' + language;
    codeNode.innerHTML = window.hljs.highlight(source, { language: language }).value;
    codeNode.dataset.language = language;
    return;
  }

  codeNode.className = 'hljs';
  codeNode.innerHTML = window.hljs.highlightAuto(source).value;
  codeNode.dataset.language = '';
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

if (codeNode && window.hljs) {
  var initialLanguage = codeNode.dataset.language || '';
  if (languageSwitch) {
    initialLanguage = languageSwitch.dataset.currentLanguage || initialLanguage;
    languageSwitch.value = window.hljs.getLanguage(initialLanguage) ? initialLanguage : '';
    languageSwitch.addEventListener('change', function() {
      setCodeLanguage(languageSwitch.value);
    });
  }
  setCodeLanguage(initialLanguage);
}

if (lineToggle && codeNode) {
  renderLineNumbers();
  var showLines = false;
  try {
    showLines = window.localStorage.getItem('pastego-line-numbers') === '1';
  } catch (error) {}
  setLineNumbers(showLines);
  lineToggle.addEventListener('click', function() {
    setLineNumbers(lineToggle.getAttribute('aria-pressed') !== 'true');
  });
}

if (downloadTextBtn && codeNode) {
  downloadTextBtn.addEventListener('click', downloadTextPaste);
}

var copyCodeBtn = document.getElementById('copy-code-btn');
if (copyCodeBtn) {
  copyCodeBtn.addEventListener('click', function() {
    var code = document.querySelector('.text-preview code');
    navigator.clipboard.writeText(code.dataset.source || code.textContent).then(function() {
      copyCodeBtn.textContent = 'Copied!';
      copyCodeBtn.classList.add('copied');
      setTimeout(function() {
        copyCodeBtn.textContent = 'Copy';
        copyCodeBtn.classList.remove('copied');
      }, 2000);
    });
  });
}
