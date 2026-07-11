(function() {
  function pad(value) {
    return String(value).padStart(2, '0');
  }

  function formatOffset(date) {
    var offsetMinutes = -date.getTimezoneOffset();
    if (offsetMinutes === 0) {
      return 'Z';
    }

    var sign = offsetMinutes < 0 ? '-' : '+';
    var absolute = Math.abs(offsetMinutes);
    var hours = Math.floor(absolute / 60);
    var minutes = absolute % 60;
    return sign + pad(hours) + ':' + pad(minutes);
  }

  function formatLocalRFC3339(date) {
    return date.getFullYear() + '-' +
      pad(date.getMonth() + 1) + '-' +
      pad(date.getDate()) + 'T' +
      pad(date.getHours()) + ':' +
      pad(date.getMinutes()) + ':' +
      pad(date.getSeconds()) +
      formatOffset(date);
  }

  document.querySelectorAll('time.local-time[datetime]').forEach(function(node) {
    var iso = node.getAttribute('datetime');
    var date = new Date(iso);
    if (iso && !Number.isNaN(date.getTime())) {
      var local = formatLocalRFC3339(date);
      node.textContent = local;
      node.title = local;
    }
  });
})();
