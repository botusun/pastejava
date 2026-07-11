(function() {
  var DATA_CODEWORDS = [0, 19, 34, 55, 80, 108];
  var ECC_CODEWORDS = [0, 7, 10, 15, 20, 26];
  var BYTE_CAPACITY = [0, 17, 32, 53, 78, 106];
  var ALIGNMENT = {
    2: [6, 18],
    3: [6, 22],
    4: [6, 26],
    5: [6, 30]
  };

  var exp = new Array(512);
  var log = new Array(256);
  var value = 1;
  for (var i = 0; i < 255; i += 1) {
    exp[i] = value;
    log[value] = i;
    value <<= 1;
    if (value & 0x100) {
      value ^= 0x11d;
    }
  }
  for (i = 255; i < 512; i += 1) {
    exp[i] = exp[i - 255];
  }

  function gfMul(a, b) {
    return a && b ? exp[log[a] + log[b]] : 0;
  }

  function generatorPoly(degree) {
    var poly = [1];
    for (var i = 0; i < degree; i += 1) {
      var next = new Array(poly.length + 1).fill(0);
      for (var j = 0; j < poly.length; j += 1) {
        next[j] ^= poly[j];
        next[j + 1] ^= gfMul(poly[j], exp[i]);
      }
      poly = next;
    }
    return poly.slice(1);
  }

  function reedSolomon(data, degree) {
    var gen = generatorPoly(degree);
    var result = new Array(degree).fill(0);
    data.forEach(function(byte) {
      var factor = byte ^ result.shift();
      result.push(0);
      for (var i = 0; i < degree; i += 1) {
        result[i] ^= gfMul(gen[i], factor);
      }
    });
    return result;
  }

  function BitBuffer() {
    this.bits = [];
  }

  BitBuffer.prototype.append = function(value, length) {
    for (var i = length - 1; i >= 0; i -= 1) {
      this.bits.push((value >>> i) & 1);
    }
  };

  function encodeUtf8(text) {
    return Array.prototype.slice.call(new TextEncoder().encode(text));
  }

  function chooseVersion(byteLength) {
    for (var version = 1; version < BYTE_CAPACITY.length; version += 1) {
      if (byteLength <= BYTE_CAPACITY[version]) {
        return version;
      }
    }
    return 0;
  }

  function makeCodewords(text, version) {
    var bytes = encodeUtf8(text);
    var bits = new BitBuffer();
    bits.append(0x4, 4);
    bits.append(bytes.length, 8);
    bytes.forEach(function(byte) { bits.append(byte, 8); });

    var capacityBits = DATA_CODEWORDS[version] * 8;
    bits.append(0, Math.min(4, capacityBits - bits.bits.length));
    while (bits.bits.length % 8) {
      bits.append(0, 1);
    }

    var data = [];
    for (var i = 0; i < bits.bits.length; i += 8) {
      var byte = 0;
      for (var j = 0; j < 8; j += 1) {
        byte = (byte << 1) | bits.bits[i + j];
      }
      data.push(byte);
    }

    var pad = 0xec;
    while (data.length < DATA_CODEWORDS[version]) {
      data.push(pad);
      pad = pad === 0xec ? 0x11 : 0xec;
    }

    return data.concat(reedSolomon(data, ECC_CODEWORDS[version]));
  }

  function makeMatrix(size) {
    var modules = [];
    var reserved = [];
    for (var y = 0; y < size; y += 1) {
      modules[y] = new Array(size).fill(false);
      reserved[y] = new Array(size).fill(false);
    }
    return { modules: modules, reserved: reserved };
  }

  function setCell(qr, x, y, dark, reserve) {
    if (x < 0 || y < 0 || y >= qr.modules.length || x >= qr.modules.length) {
      return;
    }
    qr.modules[y][x] = !!dark;
    if (reserve) {
      qr.reserved[y][x] = true;
    }
  }

  function drawFinder(qr, x, y) {
    for (var dy = -1; dy <= 7; dy += 1) {
      for (var dx = -1; dx <= 7; dx += 1) {
        var xx = x + dx;
        var yy = y + dy;
        var isFinder = dx >= 0 && dx <= 6 && dy >= 0 && dy <= 6 &&
          (dx === 0 || dx === 6 || dy === 0 || dy === 6 || (dx >= 2 && dx <= 4 && dy >= 2 && dy <= 4));
        setCell(qr, xx, yy, isFinder, true);
      }
    }
  }

  function drawAlignment(qr, cx, cy) {
    for (var dy = -2; dy <= 2; dy += 1) {
      for (var dx = -2; dx <= 2; dx += 1) {
        setCell(qr, cx + dx, cy + dy, Math.max(Math.abs(dx), Math.abs(dy)) !== 1, true);
      }
    }
  }

  function drawPatterns(qr, version) {
    var size = qr.modules.length;
    drawFinder(qr, 0, 0);
    drawFinder(qr, size - 7, 0);
    drawFinder(qr, 0, size - 7);

    for (var i = 8; i < size - 8; i += 1) {
      setCell(qr, i, 6, i % 2 === 0, true);
      setCell(qr, 6, i, i % 2 === 0, true);
    }

    (ALIGNMENT[version] || []).forEach(function(y) {
      (ALIGNMENT[version] || []).forEach(function(x) {
        if ((x === 6 && y === 6) || (x === 6 && y === size - 7) || (x === size - 7 && y === 6)) {
          return;
        }
        drawAlignment(qr, x, y);
      });
    });

    setCell(qr, 8, size - 8, true, true);
    for (i = 0; i < 9; i += 1) {
      setCell(qr, 8, i, false, true);
      setCell(qr, i, 8, false, true);
      setCell(qr, size - 1 - i, 8, false, true);
      setCell(qr, 8, size - 1 - i, false, true);
    }
  }

  function formatBits() {
    var data = 0x08;
    var bits = data << 10;
    for (var i = 14; i >= 10; i -= 1) {
      if ((bits >>> i) & 1) {
        bits ^= 0x537 << (i - 10);
      }
    }
    return ((data << 10) | bits) ^ 0x5412;
  }

  function drawFormat(qr) {
    var size = qr.modules.length;
    var bits = formatBits();
    for (var i = 0; i <= 5; i += 1) {
      setCell(qr, 8, i, (bits >>> i) & 1, true);
    }
    setCell(qr, 8, 7, (bits >>> 6) & 1, true);
    setCell(qr, 8, 8, (bits >>> 7) & 1, true);
    setCell(qr, 7, 8, (bits >>> 8) & 1, true);
    for (i = 9; i < 15; i += 1) {
      setCell(qr, 14 - i, 8, (bits >>> i) & 1, true);
    }
    for (i = 0; i < 8; i += 1) {
      setCell(qr, size - 1 - i, 8, (bits >>> i) & 1, true);
    }
    for (i = 8; i < 15; i += 1) {
      setCell(qr, 8, size - 15 + i, (bits >>> i) & 1, true);
    }
  }

  function mask(x, y) {
    return (x + y) % 2 === 0;
  }

  function drawData(qr, codewords) {
    var bits = [];
    codewords.forEach(function(byte) {
      for (var i = 7; i >= 0; i -= 1) {
        bits.push((byte >>> i) & 1);
      }
    });

    var size = qr.modules.length;
    var bitIndex = 0;
    var upward = true;
    for (var x = size - 1; x > 0; x -= 2) {
      if (x === 6) {
        x -= 1;
      }
      for (var offset = 0; offset < size; offset += 1) {
        var y = upward ? size - 1 - offset : offset;
        for (var dx = 0; dx < 2; dx += 1) {
          var xx = x - dx;
          if (qr.reserved[y][xx]) {
            continue;
          }
          var dark = bitIndex < bits.length && bits[bitIndex] === 1;
          if (mask(xx, y)) {
            dark = !dark;
          }
          setCell(qr, xx, y, dark, false);
          bitIndex += 1;
        }
      }
      upward = !upward;
    }
  }

  function toSvg(qr) {
    var size = qr.modules.length;
    var quiet = 4;
    var view = size + quiet * 2;
    var paths = [];
    for (var y = 0; y < size; y += 1) {
      for (var x = 0; x < size; x += 1) {
        if (qr.modules[y][x]) {
          paths.push('M' + (x + quiet) + ' ' + (y + quiet) + 'h1v1h-1z');
        }
      }
    }
    return '<svg viewBox="0 0 ' + view + ' ' + view + '" role="img" aria-label="QR code" xmlns="http://www.w3.org/2000/svg">' +
      '<rect width="' + view + '" height="' + view + '" fill="white"/>' +
      '<path d="' + paths.join('') + '" fill="black"/>' +
      '</svg>';
  }

  function renderQRCode(text) {
    var version = chooseVersion(encodeUtf8(text).length);
    if (!version) {
      return '';
    }
    var qr = makeMatrix(21 + (version - 1) * 4);
    drawPatterns(qr, version);
    drawData(qr, makeCodewords(text, version));
    drawFormat(qr);
    return toSvg(qr);
  }

  function renderAll() {
    document.querySelectorAll('[data-qr]').forEach(function(node) {
      var text = node.getAttribute('data-qr') || window.location.href;
      var svg = renderQRCode(text);
      if (svg) {
        node.innerHTML = svg;
      } else {
        node.hidden = true;
      }
    });
  }

  window.PastegoQR = {
    render: renderQRCode,
    renderAll: renderAll
  };

  renderAll();
})();
