(function () {
  document.querySelectorAll('form[data-confirm]').forEach(function (f) {
    f.addEventListener('submit', function (e) {
      if (!window.confirm(f.dataset.confirm)) { e.preventDefault(); return; }
      var b = f.querySelector('button[type=submit]');
      if (b) { setTimeout(function () { b.disabled = true; }, 0); }
    });
  });
  window.addEventListener('pageshow', function (e) {
    if (e.persisted) {
      document.querySelectorAll('form[data-confirm] button[type=submit]').forEach(function (b) { b.disabled = false; });
    }
  });

  var nowBtn = document.getElementById('btn-now');
  if (nowBtn) {
    nowBtn.addEventListener('click', function () {
      var d = new Date(), p = function (n) { return String(n).padStart(2, '0'); };
      document.getElementById(nowBtn.dataset.target).value =
        d.getFullYear() + '-' + p(d.getMonth() + 1) + '-' + p(d.getDate()) + 'T' + p(d.getHours()) + ':' + p(d.getMinutes());
    });
  }

  document.querySelectorAll('[data-copy]').forEach(function (btn) {
    btn.addEventListener('click', function () {
      var text = btn.dataset.copy;
      function done() {
        var old = btn.textContent;
        btn.textContent = btn.dataset.copied || 'OK';
        btn.classList.add('done');
        setTimeout(function () { btn.textContent = old; btn.classList.remove('done'); }, 1500);
      }
      function fallback() {
        var t = document.createElement('textarea');
        t.value = text; t.setAttribute('readonly', ''); t.className = 'sr';
        document.body.appendChild(t); t.select();
        try { if (document.execCommand('copy')) { done(); } } catch (err) { }
        document.body.removeChild(t);
      }
      if (navigator.clipboard && window.isSecureContext) {
        navigator.clipboard.writeText(text).then(done, fallback);
      } else { fallback(); }
    });
  });

  var qrSel = document.getElementById('qrName'), asSel = document.getElementById('assetCode');
  if (qrSel && asSel && qrSel.tagName === 'SELECT' && asSel.tagName === 'SELECT') {
    var syncAssets = function () {
      Array.prototype.forEach.call(asSel.options, function (o) {
        if (!o.value) return;
        var ok = o.dataset.andon === qrSel.value;
        o.disabled = !ok;
        o.hidden = !ok;
      });
      var cur = asSel.options[asSel.selectedIndex];
      if (cur && cur.value && cur.disabled) asSel.value = '';
    };
    qrSel.addEventListener('change', syncAssets);
    syncAssets();
  }

  var pw = document.querySelector('.pw-toggle');
  if (pw) {
    var input = document.getElementById(pw.getAttribute('aria-controls'));
    pw.addEventListener('click', function () {
      var show = input.type === 'password';
      input.type = show ? 'text' : 'password';
      pw.textContent = show ? pw.dataset.hide : pw.dataset.show;
      pw.setAttribute('aria-pressed', show ? 'true' : 'false');
    });
  }
  var lf = document.querySelector('form.login-form');
  if (lf) {
    lf.addEventListener('submit', function () {
      var b = lf.querySelector('button[type=submit]');
      if (b) { setTimeout(function () { b.disabled = true; }, 0); }
    });
    window.addEventListener('pageshow', function (e) {
      if (e.persisted) { var b = lf.querySelector('button[type=submit]'); if (b) b.disabled = false; }
    });
    var u = document.getElementById('username');
    if (u && window.matchMedia && window.matchMedia('(hover:hover) and (pointer:fine)').matches) { u.focus(); }
  }
})();

(function () {
  var form = document.querySelector('form[data-suggest]');
  var nameIn = document.getElementById('workerName');
  var codeIn = document.getElementById('empCode');
  if (!form || !nameIn || !codeIn || !window.fetch) return;
  var url = form.dataset.suggest;

  function attach(input) {
    var box = document.createElement('ul');
    box.className = 'sg';
    box.id = input.id + '-sg';
    box.setAttribute('role', 'listbox');
    box.hidden = true;
    input.parentNode.appendChild(box);
    input.setAttribute('role', 'combobox');
    input.setAttribute('aria-autocomplete', 'list');
    input.setAttribute('aria-controls', box.id);
    input.setAttribute('aria-expanded', 'false');

    var rows = [], active = -1, timer = null, seq = 0, ctrl = null;

    function close() {
      box.hidden = true;
      box.textContent = '';
      rows = []; active = -1;
      input.setAttribute('aria-expanded', 'false');
      input.removeAttribute('aria-activedescendant');
    }

    function setActive(i) {
      if (!rows.length) return;
      active = (i + rows.length) % rows.length;
      rows.forEach(function (r, k) {
        var on = k === active;
        r.el.classList.toggle('on', on);
        r.el.setAttribute('aria-selected', on ? 'true' : 'false');
        if (on) {
          input.setAttribute('aria-activedescendant', r.el.id);
          r.el.scrollIntoView({ block: 'nearest' });
        }
      });
    }

    function pick(item) {
      nameIn.value = item.name;
      codeIn.value = item.code;
      close();
      if (window.matchMedia && window.matchMedia('(pointer:coarse)').matches) input.blur();
    }

    function render(data) {
      box.textContent = '';
      rows = []; active = -1;
      if (!Array.isArray(data) || !data.length) { close(); return; }
      data.forEach(function (item, k) {
        var li = document.createElement('li');
        li.id = input.id + '-opt' + k;
        li.setAttribute('role', 'option');
        li.setAttribute('aria-selected', 'false');
        var n = document.createElement('span'); n.className = 'sg-n'; n.textContent = item.name;
        var c = document.createElement('span'); c.className = 'sg-c'; c.textContent = item.code;
        li.appendChild(n); li.appendChild(c);
        li.addEventListener('click', function () { pick(item); });
        li.addEventListener('mousemove', function () { if (active !== k) setActive(k); });
        box.appendChild(li);
        rows.push({ el: li, item: item });
      });
      box.hidden = false;
      input.setAttribute('aria-expanded', 'true');
    }

    function query() {
      var q = input.value.trim();
      if (!q) { seq++; close(); return; }
      var my = ++seq;
      if (ctrl) ctrl.abort();
      ctrl = window.AbortController ? new AbortController() : null;
      fetch(url + '?q=' + encodeURIComponent(q), {
        credentials: 'same-origin',
        headers: { 'Accept': 'application/json' },
        signal: ctrl ? ctrl.signal : undefined
      }).then(function (r) {
        if (!r.ok || (r.headers.get('content-type') || '').indexOf('json') < 0) throw new Error('bad');
        return r.json();
      }).then(function (data) {
        if (my === seq && document.activeElement === input) render(data);
      }).catch(function () {
        if (my === seq) close();
      });
    }

    input.addEventListener('input', function () {
      clearTimeout(timer);
      timer = setTimeout(query, 200);
    });
    input.addEventListener('keydown', function (e) {
      var open = !box.hidden && rows.length > 0;
      if (e.key === 'ArrowDown') {
        e.preventDefault();
        if (open) setActive(active + 1); else query();
      } else if (e.key === 'ArrowUp' && open) {
        e.preventDefault();
        setActive(active < 0 ? rows.length - 1 : active - 1);
      } else if (e.key === 'Enter' && open && active >= 0) {
        e.preventDefault();
        pick(rows[active].item);
      } else if (e.key === 'Escape' && open) {
        e.preventDefault();
        close();
      }
    });
    input.addEventListener('blur', function () {
      clearTimeout(timer);
      setTimeout(close, 150);
    });
    box.addEventListener('mousedown', function (e) { e.preventDefault(); });
  }

  attach(nameIn);
  attach(codeIn);
})();
