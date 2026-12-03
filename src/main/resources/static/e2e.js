(function() {
  var HEADER = 'PASTEJAVA-E2E-V1';

  function isSupported() {
    return !!(window.crypto && window.crypto.subtle && window.TextEncoder && window.TextDecoder);
  }

  function bytesToBase64(bytes) {
    var chunkSize = 0x8000;
    var parts = [];
    for (var i = 0; i < bytes.length; i += chunkSize) {
      parts.push(String.fromCharCode.apply(null, bytes.subarray(i, i + chunkSize)));
    }
    return btoa(parts.join(''));
  }

  function base64ToBytes(b64) {
    var binary = atob(b64);
    var out = new Uint8Array(binary.length);
    for (var i = 0; i < binary.length; i += 1) {
      out[i] = binary.charCodeAt(i);
    }
    return out;
  }

  function bytesToBase64Url(bytes) {
    return bytesToBase64(bytes).replace(/\+/g, '-').replace(/\//g, '_').replace(/=+$/g, '');
  }

  function base64UrlToBytes(str) {
    var normalized = str.replace(/-/g, '+').replace(/_/g, '/');
    while (normalized.length % 4) {
      normalized += '=';
    }
    return base64ToBytes(normalized);
  }

  function isEnvelope(text) {
    return typeof text === 'string' && text.indexOf(HEADER + '\n') === 0;
  }

  async function encryptPayload(payload) {
    if (!isSupported()) {
      throw new Error('Web Crypto API is unavailable (requires HTTPS or localhost).');
    }

    var key = await window.crypto.subtle.generateKey(
      { name: 'AES-GCM', length: 256 },
      true,
      ['encrypt', 'decrypt']
    );
    var iv = window.crypto.getRandomValues(new Uint8Array(12));
    var plaintext = new TextEncoder().encode(JSON.stringify(payload));
    var cipherBuf = await window.crypto.subtle.encrypt(
      { name: 'AES-GCM', iv: iv },
      key,
      plaintext
    );

    var cipherBytes = new Uint8Array(cipherBuf);
    var combined = new Uint8Array(iv.length + cipherBytes.length);
    combined.set(iv, 0);
    combined.set(cipherBytes, iv.length);

    var rawKey = new Uint8Array(await window.crypto.subtle.exportKey('raw', key));
    return {
      envelope: HEADER + '\n' + bytesToBase64(combined),
      key: bytesToBase64Url(rawKey)
    };
  }

  async function decryptEnvelope(text, keyStr) {
    if (!isSupported()) {
      throw new Error('Web Crypto API is unavailable (requires HTTPS or localhost).');
    }
    if (!isEnvelope(text)) {
      throw new Error('Not a valid encrypted paste.');
    }
    if (!keyStr) {
      throw new Error('Missing decryption key.');
    }

    var body = text.slice(HEADER.length + 1).trim();
    var combined = base64ToBytes(body);
    if (combined.length < 13) {
      throw new Error('Corrupted encrypted payload.');
    }

    var iv = combined.subarray(0, 12);
    var ciphertext = combined.subarray(12);
    var rawKey = base64UrlToBytes(keyStr.trim());
    var key = await window.crypto.subtle.importKey(
      'raw',
      rawKey,
      { name: 'AES-GCM' },
      false,
      ['decrypt']
    );

    var plainBuf = await window.crypto.subtle.decrypt(
      { name: 'AES-GCM', iv: iv },
      key,
      ciphertext
    );
    var json = new TextDecoder().decode(plainBuf);
    return JSON.parse(json);
  }

  window.PastegoE2E = {
    HEADER: HEADER,
    isSupported: isSupported,
    isEnvelope: isEnvelope,
    encryptPayload: encryptPayload,
    decryptEnvelope: decryptEnvelope,
    bytesToBase64: bytesToBase64,
    base64ToBytes: base64ToBytes
  };
})();
