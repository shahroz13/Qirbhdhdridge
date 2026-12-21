package com.example.server

/**
 * Self-contained HTML/CSS/ES5-JavaScript web interface served to iPhone 5s Safari (iOS 12.x).
 * Uses strictly ES5 syntax (var, function, XMLHttpRequest) and zero external CDNs so it works
 * offline on any local Wi-Fi network and fits cleanly on a 320px-wide iPhone 5s display.
 */
object WebPortalHtml {
  fun mainPage(deviceName: String, pinProtected: Boolean): String = """<!DOCTYPE html>
<html lang="en">
<head>
<meta charset="utf-8">
<meta name="viewport" content="width=device-width,initial-scale=1,maximum-scale=1,user-scalable=no">
<meta name="apple-mobile-web-app-capable" content="yes">
<meta name="apple-mobile-web-app-title" content="AirBridge">
<title>AirBridge • Local Transfer</title>
<style>
  * { box-sizing: border-box; -webkit-tap-highlight-color: transparent; }
  html, body {
    margin: 0; padding: 0;
    background: #F4F6FA;
    color: #0F172A;
    font-family: -apple-system, BlinkMacSystemFont, "Helvetica Neue", Helvetica, Arial, sans-serif;
    font-size: 15px; line-height: 1.4;
  }
  .wrap { max-width: 520px; margin: 0 auto; padding: 14px 12px 32px; }
  .header {
    background: #1D4ED8;
    color: #FFFFFF;
    border-radius: 16px;
    padding: 16px;
    margin-bottom: 12px;
  }
  .brand-row { display: -webkit-flex; display: flex; -webkit-align-items: center; align-items: center; -webkit-justify-content: space-between; justify-content: space-between; }
  .brand { font-size: 20px; font-weight: 700; letter-spacing: -0.3px; margin: 0; }
  .pill {
    display: inline-block;
    background: rgba(16, 185, 129, 0.24);
    border: 1px solid rgba(110, 231, 183, 0.55);
    color: #ECFDF5;
    font-size: 11px;
    font-weight: 600;
    padding: 3px 9px;
    border-radius: 99px;
  }
  .sub { font-size: 12px; color: #DBEAFE; margin: 4px 0 0; }
  .card {
    background: #FFFFFF;
    border-radius: 14px;
    padding: 14px;
    margin-bottom: 12px;
    border: 1px solid #E2E8F0;
  }
  .card-title {
    font-size: 13px;
    font-weight: 700;
    text-transform: uppercase;
    letter-spacing: 0.5px;
    color: #475569;
    margin: 0 0 10px;
  }
  .upload-btn {
    display: block;
    width: 100%;
    text-align: center;
    background: #1D4ED8;
    color: #FFFFFF;
    font-weight: 700;
    font-size: 16px;
    padding: 14px 12px;
    border-radius: 12px;
    border: none;
    cursor: pointer;
  }
  .upload-btn:active { background: #1E40AF; }
  .upload-btn.secondary {
    background: #EFF6FF;
    color: #1D4ED8;
    border: 1px solid #BFDBFE;
    margin-top: 8px;
    font-size: 14px;
    padding: 11px 12px;
  }
  .file-input { display: none; }
  .progress-wrap {
    display: none;
    margin-top: 12px;
    background: #F1F5F9;
    border-radius: 10px;
    padding: 10px;
  }
  .progress-label { font-size: 12px; color: #334155; font-weight: 600; margin-bottom: 6px; word-break: break-word; }
  .bar-bg { width: 100%; height: 8px; background: #CBD5E1; border-radius: 99px; overflow: hidden; }
  .bar-fill { height: 100%; width: 0%; background: #059669; border-radius: 99px; }
  .status-msg {
    display: none;
    margin-top: 10px;
    padding: 9px 11px;
    border-radius: 10px;
    font-size: 13px;
    font-weight: 600;
  }
  .status-ok { background: #ECFDF5; color: #065F46; border: 1px solid #A7F3D0; }
  .status-err { background: #FEF2F2; color: #991B1B; border: 1px solid #FECACA; }
  textarea {
    width: 100%;
    min-height: 68px;
    padding: 10px;
    border-radius: 10px;
    border: 1px solid #CBD5E1;
    font-size: 15px;
    font-family: inherit;
    color: #0F172A;
    resize: vertical;
    background: #F8FAFC;
  }
  .item {
    border-top: 1px solid #F1F5F9;
    padding: 10px 0;
    display: -webkit-flex; display: flex;
    -webkit-align-items: center; align-items: center;
  }
  .item:first-child { border-top: none; padding-top: 2px; }
  .item:last-child { padding-bottom: 2px; }
  .thumb {
    width: 44px; height: 44px;
    border-radius: 8px;
    object-fit: cover;
    background: #EFF6FF;
    color: #1D4ED8;
    font-size: 11px;
    font-weight: 700;
    line-height: 44px;
    text-align: center;
    margin-right: 10px;
    -webkit-flex-shrink: 0; flex-shrink: 0;
  }
  .item-body { -webkit-flex: 1; flex: 1; min-width: 0; }
  .item-name { font-size: 14px; font-weight: 600; color: #0F172A; word-break: break-word; }
  .item-meta { font-size: 12px; color: #64748B; margin-top: 2px; }
  .dl-btn {
    display: inline-block;
    background: #059669;
    color: #FFFFFF;
    text-decoration: none;
    font-size: 13px;
    font-weight: 700;
    padding: 8px 12px;
    border-radius: 9px;
    margin-left: 8px;
    -webkit-flex-shrink: 0; flex-shrink: 0;
  }
  .note-box {
    background: #F8FAFC;
    border: 1px solid #E2E8F0;
    border-radius: 10px;
    padding: 10px;
    margin-top: 8px;
    word-break: break-word;
    font-size: 14px;
    color: #0F172A;
  }
  .copy-small {
    margin-top: 6px;
    background: #EFF6FF;
    color: #1D4ED8;
    border: 1px solid #BFDBFE;
    border-radius: 8px;
    padding: 6px 10px;
    font-size: 12px;
    font-weight: 700;
  }
  .empty { font-size: 13px; color: #64748B; text-align: center; padding: 12px 4px; }
  .footer { text-align: center; font-size: 11px; color: #94A3B8; margin-top: 6px; }
</style>
</head>
<body>
<div class="wrap">
  <div class="header">
    <div class="brand-row">
      <div class="brand">AirBridge</div>
      <div class="pill">Connected</div>
    </div>
    <p class="sub">Direct Wi-Fi transfer with ${escapeHtml(deviceName)}${if (pinProtected) " • PIN protected" else ""}</p>
  </div>

  <div class="card">
    <div class="card-title">Send to Android</div>
    <label class="upload-btn" for="filePicker">Choose Photos, Videos, or Files</label>
    <input class="file-input" id="filePicker" type="file" multiple>
    <div class="progress-wrap" id="progressWrap">
      <div class="progress-label" id="progressLabel">Preparing upload...</div>
      <div class="bar-bg"><div class="bar-fill" id="barFill"></div></div>
    </div>
    <div class="status-msg" id="uploadStatus"></div>
  </div>

  <div class="card">
    <div class="card-title">Send Text or Link</div>
    <textarea id="noteInput" placeholder="Paste a link or short note for your Android phone..."></textarea>
    <button type="button" class="upload-btn secondary" id="sendNoteBtn">Send Note</button>
    <div class="status-msg" id="noteStatus"></div>
  </div>

  <div class="card">
    <div class="card-title">Files from Android</div>
    <div id="filesList"><div class="empty">Checking for shared files...</div></div>
  </div>

  <div class="card" id="notesCard" style="display:none;">
    <div class="card-title">Notes from Android</div>
    <div id="notesList"></div>
  </div>

  <div class="footer">Local network only • No internet used</div>
</div>

<script>
(function() {
  var filePicker = document.getElementById('filePicker');
  var progressWrap = document.getElementById('progressWrap');
  var progressLabel = document.getElementById('progressLabel');
  var barFill = document.getElementById('barFill');
  var uploadStatus = document.getElementById('uploadStatus');
  var noteInput = document.getElementById('noteInput');
  var sendNoteBtn = document.getElementById('sendNoteBtn');
  var noteStatus = document.getElementById('noteStatus');
  var filesList = document.getElementById('filesList');
  var notesCard = document.getElementById('notesCard');
  var notesList = document.getElementById('notesList');

  function showStatus(el, msg, isError) {
    el.className = 'status-msg ' + (isError ? 'status-err' : 'status-ok');
    el.innerHTML = '';
    el.appendChild(document.createTextNode(msg));
    el.style.display = 'block';
  }

  function formatBytes(bytes) {
    if (!bytes || bytes < 1024) return (bytes || 0) + ' B';
    if (bytes < 1048576) return (bytes / 1024).toFixed(1) + ' KB';
    if (bytes < 1073741824) return (bytes / 1048576).toFixed(1) + ' MB';
    return (bytes / 1073741824).toFixed(2) + ' GB';
  }

  function uploadFiles(files, index, doneCount) {
    if (index >= files.length) {
      progressWrap.style.display = 'none';
      barFill.style.width = '0%';
      filePicker.value = '';
      showStatus(uploadStatus, 'Sent ' + doneCount + ' file(s) to Android!', false);
      return;
    }
    var file = files[index];
    var form = new FormData();
    form.append('file', file, file.name || ('upload_' + Date.now()));

    var xhr = new XMLHttpRequest();
    xhr.open('POST', '/api/upload', true);

    progressWrap.style.display = 'block';
    barFill.style.width = '0%';
    progressLabel.innerHTML = '';
    progressLabel.appendChild(document.createTextNode(
      'Sending (' + (index + 1) + '/' + files.length + '): ' + (file.name || 'file')
    ));

    if (xhr.upload) {
      xhr.upload.onprogress = function(e) {
        if (e.lengthComputable) {
          var pct = Math.round((e.loaded / e.total) * 100);
          barFill.style.width = pct + '%';
        }
      };
    }

    xhr.onreadystatechange = function() {
      if (xhr.readyState !== 4) return;
      if (xhr.status === 401) {
        window.location.reload();
        return;
      }
      if (xhr.status >= 200 && xhr.status < 300) {
        uploadFiles(files, index + 1, doneCount + 1);
      } else {
        progressWrap.style.display = 'none';
        showStatus(uploadStatus, 'Upload failed for ' + (file.name || 'file') + '. Please retry.', true);
      }
    };
    xhr.send(form);
  }

  filePicker.onchange = function() {
    if (!filePicker.files || filePicker.files.length === 0) return;
    uploadStatus.style.display = 'none';
    uploadFiles(filePicker.files, 0, 0);
  };

  sendNoteBtn.onclick = function() {
    var text = noteInput.value.replace(/^\s+|\s+$/g, '');
    if (!text) return;
    sendNoteBtn.disabled = true;
    var xhr = new XMLHttpRequest();
    xhr.open('POST', '/api/note', true);
    xhr.setRequestHeader('Content-Type', 'text/plain;charset=UTF-8');
    xhr.onreadystatechange = function() {
      if (xhr.readyState !== 4) return;
      sendNoteBtn.disabled = false;
      if (xhr.status === 401) { window.location.reload(); return; }
      if (xhr.status >= 200 && xhr.status < 300) {
        noteInput.value = '';
        showStatus(noteStatus, 'Note delivered to Android!', false);
      } else {
        showStatus(noteStatus, 'Could not send note. Try again.', true);
      }
    };
    xhr.send(text);
  };

  function copyText(text, btn) {
    var ta = document.createElement('textarea');
    ta.value = text;
    ta.style.position = 'fixed';
    ta.style.left = '-9999px';
    document.body.appendChild(ta);
    ta.focus();
    ta.select();
    try {
      var ok = document.execCommand('copy');
      btn.innerHTML = ok ? 'Copied!' : 'Tap & hold to copy';
    } catch (err) {
      btn.innerHTML = 'Tap & hold to copy';
    }
    document.body.removeChild(ta);
    setTimeout(function() { btn.innerHTML = 'Copy text'; }, 1800);
  }

  function extLabel(name) {
    var idx = name.lastIndexOf('.');
    if (idx < 0) return 'FILE';
    var ext = name.substring(idx + 1).toUpperCase();
    return ext.length > 4 ? ext.substring(0, 4) : ext;
  }

  function renderState(data) {
    var files = data.files || [];
    var notes = data.notes || [];

    filesList.innerHTML = '';
    if (files.length === 0) {
      var empty = document.createElement('div');
      empty.className = 'empty';
      empty.appendChild(document.createTextNode('No files queued on Android yet. Add files in the Send tab.'));
      filesList.appendChild(empty);
    } else {
      for (var i = 0; i < files.length; i++) {
        var f = files[i];
        var row = document.createElement('div');
        row.className = 'item';

        if (f.mime && f.mime.indexOf('image/') === 0) {
          var img = document.createElement('img');
          img.className = 'thumb';
          img.src = '/api/thumb/' + encodeURIComponent(f.id);
          img.alt = f.name;
          row.appendChild(img);
        } else {
          var badge = document.createElement('div');
          badge.className = 'thumb';
          badge.appendChild(document.createTextNode(extLabel(f.name)));
          row.appendChild(badge);
        }

        var body = document.createElement('div');
        body.className = 'item-body';
        var title = document.createElement('div');
        title.className = 'item-name';
        title.appendChild(document.createTextNode(f.name));
        var meta = document.createElement('div');
        meta.className = 'item-meta';
        meta.appendChild(document.createTextNode(formatBytes(f.size)));
        body.appendChild(title);
        body.appendChild(meta);
        row.appendChild(body);

        var link = document.createElement('a');
        link.className = 'dl-btn';
        link.href = '/api/download/' + encodeURIComponent(f.id);
        link.appendChild(document.createTextNode('Save'));
        row.appendChild(link);

        filesList.appendChild(row);
      }
    }

    notesList.innerHTML = '';
    if (notes.length === 0) {
      notesCard.style.display = 'none';
    } else {
      notesCard.style.display = 'block';
      for (var j = 0; j < notes.length; j++) {
        (function(noteText) {
          var box = document.createElement('div');
          box.className = 'note-box';
          var textDiv = document.createElement('div');
          textDiv.appendChild(document.createTextNode(noteText));
          box.appendChild(textDiv);
          var btn = document.createElement('button');
          btn.type = 'button';
          btn.className = 'copy-small';
          btn.appendChild(document.createTextNode('Copy text'));
          btn.onclick = function() { copyText(noteText, btn); };
          box.appendChild(btn);
          notesList.appendChild(box);
        })(notes[j].text);
      }
    }
  }

  function poll() {
    var xhr = new XMLHttpRequest();
    xhr.open('GET', '/api/state?t=' + Date.now(), true);
    xhr.onreadystatechange = function() {
      if (xhr.readyState !== 4) return;
      if (xhr.status === 401) { window.location.reload(); return; }
      if (xhr.status === 200) {
        try { renderState(JSON.parse(xhr.responseText)); } catch (err) {}
      }
    };
    xhr.send();
  }

  poll();
  setInterval(poll, 4000);
})();
</script>
</body>
</html>"""

  fun pinPage(errorMessage: String? = null): String = """<!DOCTYPE html>
<html lang="en">
<head>
<meta charset="utf-8">
<meta name="viewport" content="width=device-width,initial-scale=1,maximum-scale=1,user-scalable=no">
<title>AirBridge • Enter PIN</title>
<style>
  * { box-sizing: border-box; }
  html, body {
    margin: 0; padding: 0; background: #F4F6FA; color: #0F172A;
    font-family: -apple-system, BlinkMacSystemFont, "Helvetica Neue", Helvetica, Arial, sans-serif;
  }
  .wrap { max-width: 360px; margin: 48px auto; padding: 0 16px; }
  .card { background: #FFFFFF; border-radius: 16px; padding: 24px 20px; border: 1px solid #E2E8F0; text-align: center; }
  h1 { margin: 0 0 6px; font-size: 22px; color: #1D4ED8; }
  p { margin: 0 0 18px; font-size: 14px; color: #64748B; }
  input[type=tel] {
    width: 100%; font-size: 26px; letter-spacing: 10px; text-align: center;
    padding: 12px; border-radius: 12px; border: 1px solid #CBD5E1; background: #F8FAFC;
    margin-bottom: 14px;
  }
  button {
    width: 100%; background: #1D4ED8; color: #FFFFFF; border: none; border-radius: 12px;
    padding: 14px; font-size: 16px; font-weight: 700;
  }
  .err { margin-top: 12px; font-size: 13px; color: #B91C1C; font-weight: 600; }
</style>
</head>
<body>
<div class="wrap">
  <div class="card">
    <h1>AirBridge</h1>
    <p>Enter the 4-digit PIN shown on your Android screen.</p>
    <form method="POST" action="/api/auth">
      <input type="tel" name="pin" maxlength="4" pattern="[0-9]{4}" placeholder="••••" autofocus required>
      <button type="submit">Unlock</button>
    </form>
    ${if (!errorMessage.isNullOrBlank()) "<div class=\"err\">${escapeHtml(errorMessage)}</div>" else ""}
  </div>
</div>
</body>
</html>"""

  private fun escapeHtml(input: String): String =
    input
      .replace("&", "&amp;")
      .replace("<", "&lt;")
      .replace(">", "&gt;")
      .replace("\"", "&quot;")
      .replace("'", "&#39;")
}
