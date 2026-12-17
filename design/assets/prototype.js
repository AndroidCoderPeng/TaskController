/* ===========================================================
   TaskController · 界面原型 v1 —— 交互脚本
   =========================================================== */
(function () {
  'use strict';

  const $ = (sel, root) => (root || document).querySelector(sel);
  const $$ = (sel, root) => Array.prototype.slice.call((root || document).querySelectorAll(sel));

  /* ---------------------------------------------------------
     状态
  --------------------------------------------------------- */
  const state = {
    screen: 'panel',
    navHistory: [],
    bound: true,
    deviceId: 'a3f1c8d2e7b14a09',
    ctlId: 'ctl-7b2e',
    broker: 'ssl://broker.emqx.io:8883',
    roomId: '9c21ab04e5d3',
    timeout: '180s',
    pending: {},      // cmdId -> 是否仍在流转，防止重复点击
    snapshot: {       // 受控端上报的状态快照（上线 / 每 5 分钟）
      online: true,
      execId: '5931ba21161efcf1060b2713df2a83db',
      proto: 1,
      taskRunning: false,
      notifListener: true,
      projection: false,
      battery: 68,
      endpoint: 'ssl://ge1f81aa.ala.cn-hangzhou.emqxsl.cn:8883',
      ts: 1797488232434
    }
  };

  /* 指令白名单：与 CommandPolicy.kt 一一对应
     idempotent=false → 不自动重试（CLOCK_IN）；autoRetryMax / timeoutSeconds 同真机 */
  const COMMANDS = {
    CLOCK_IN:      { idempotent: false, autoRetryMax: 0, timeoutSeconds: 180, hasReply: true },
    START_TASK:    { idempotent: true,  autoRetryMax: 2, timeoutSeconds: 60,  hasReply: true },
    STOP_TASK:     { idempotent: true,  autoRetryMax: 2, timeoutSeconds: 60,  hasReply: true },
    RECYCLE_ON:    { idempotent: true,  autoRetryMax: 2, timeoutSeconds: 60,  hasReply: true },
    RECYCLE_OFF:   { idempotent: true,  autoRetryMax: 2, timeoutSeconds: 60,  hasReply: true },
    SCREEN_OFF:    { idempotent: true,  autoRetryMax: 2, timeoutSeconds: 60,  hasReply: true },
    SCREEN_ON:     { idempotent: true,  autoRetryMax: 2, timeoutSeconds: 60,  hasReply: true },
    ATTENDANCE_LOG:{ idempotent: true,  autoRetryMax: 3, timeoutSeconds: 60,  hasReply: true },
    STATUS:        { idempotent: true,  autoRetryMax: 3, timeoutSeconds: 60,  hasReply: true },
    SCREENSHOT:    { idempotent: true,  autoRetryMax: 2, timeoutSeconds: 120, hasReply: true }
  };

  const REPLY_TEXT = {
    CLOCK_IN: '打卡指令已执行，未监听到打卡成功结果',
    START_TASK: '循环任务已启动，今日按配置时间点执行',
    STOP_TASK: '今日循环任务已停止',
    RECYCLE_ON: '周期循环标志位已开启',
    RECYCLE_OFF: '周期循环已永久暂停',
    SCREEN_OFF: '已进入伪装灭屏模式',
    SCREEN_ON: '已退出伪装灭屏模式',
    ATTENDANCE_LOG: '当天考勤记录已导出',
    STATUS: '电量 86% · 通知监听 正常 · 截屏服务 正常 · 版本 2.4.3.0',
    SCREENSHOT: '截图已回传（3 个分片重组完成）'
  };

  const PILL_CLASS = {
    ACKED: 'pill-acked', RUNNING: 'pill-running', SUCCESS: 'pill-success',
    FAILED: 'pill-failed', UNSUPPORTED: 'pill-unsupported', DENIED: 'pill-unsupported'
  };

  let cmdSeq = 0;

  /* ---------------------------------------------------------
     工具
  --------------------------------------------------------- */
  function nowTime() {
    const d = new Date();
    const p = n => String(n).padStart(2, '0');
    return p(d.getHours()) + ':' + p(d.getMinutes()) + ':' + p(d.getSeconds());
  }
  function nowShort() {
    const d = new Date();
    const p = n => String(n).padStart(2, '0');
    return p(d.getMonth() + 1) + '-' + p(d.getDate()) + ' ' + nowTime();
  }
  function shortId(id) { return id.slice(0, 8); }

  let toastTimer = null;
  function toast(text) {
    const el = $('#toast');
    el.textContent = text;
    el.hidden = false;
    clearTimeout(toastTimer);
    toastTimer = setTimeout(function () { el.hidden = true; }, 1800);
  }

  /* ---------------------------------------------------------
     深 / 浅色主题
  --------------------------------------------------------- */
  function applyTheme(dark) {
    document.body.classList.toggle('dark', dark);
    const btn = $('#themeBtn');
    if (btn) btn.setAttribute('aria-label', dark ? '切换到浅色主题' : '切换到深色主题');
    try { localStorage.setItem('tc-theme', dark ? 'dark' : 'light'); } catch (e) { /* file:// 下可能不可用 */ }
  }

  /* ---------------------------------------------------------
     页面导航（URL 同步放最后并容错，file:// 直接打开时可抛 SecurityError）
  --------------------------------------------------------- */
  function syncHash(screen) {
    if (location.hash.slice(1) === screen) return;
    try { history.replaceState(null, '', '#' + screen); }
    catch (e) { try { location.hash = screen; } catch (e2) { /* file:// 下忽略 */ } }
  }

  const TAB_SCREENS = ['panel', 'history', 'settings'];

  function goto(screen, noHistory) {
    if (!$('.screen[data-screen="' + screen + '"]')) return;
    if (state.screen === screen) { syncHash(screen); return; }
    if (!noHistory) state.navHistory.push(state.screen);
    state.screen = screen;
    $$('.screen').forEach(function (s) {
      s.classList.toggle('is-active', s.dataset.screen === screen);
    });
    $$('.nav-item').forEach(function (b) {
      b.classList.toggle('is-active', b.dataset.goto === screen);
    });
    // 底部 tab 高亮；扫码页为推入式独立页，隐藏 tabbar
    $$('.tab-item').forEach(function (b) {
      b.classList.toggle('is-active', b.dataset.goto === screen);
    });
    $('.phone').classList.toggle('no-tabbar', TAB_SCREENS.indexOf(screen) === -1);
    const active = $('.screen.is-active .scroll');
    if (active) active.scrollTop = 0;
    syncHash(screen);
  }

  function back() {
    goto(state.navHistory.pop() || 'panel', true);
  }

  /* ---------------------------------------------------------
     顶部时钟
  --------------------------------------------------------- */
  function tickClock() {
    const t = nowTime();
    $('#statusClock').textContent = t.slice(0, 5);
    const d = new Date();
    const week = ['日', '一', '二', '三', '四', '五', '六'][d.getDay()];
    $('#panelDate').textContent = d.getFullYear() + '年' + (d.getMonth() + 1) + '月' + d.getDate() + '日 星期' + week;
    $('#lastBeat').textContent = '刚刚';
  }

  /* ---------------------------------------------------------
     已绑设备卡
  --------------------------------------------------------- */
  function renderDevice() {
    $('#deviceId').textContent = shortId(state.deviceId);
    $('#ctlIdValue').textContent = state.ctlId;
    $('#brokerValue').textContent = state.broker;
    const pill = $('#connPill');
    const link = $('#linkStatus');
    pill.className = 'pill ' + (state.bound ? 'pill-online' : 'pill-offline');
    $('#connPillText').textContent = state.bound ? '在线' : '未绑定';
    link.className = 'link-status ' + (state.bound ? 'is-online' : 'is-offline');
    $('#linkStatusText').textContent = state.bound ? 'MQTT 已连接' : '等待扫码绑定';
  }

  /* ---------------------------------------------------------
     状态快照卡（受控端上报：online / taskRunning / battery / ts ...）
  --------------------------------------------------------- */
  function formatStamp(ts) {
    const d = new Date(ts);
    const p = n => String(n).padStart(2, '0');
    const week = ['日', '一', '二', '三', '四', '五', '六'][d.getDay()];
    return p(d.getMonth() + 1) + '-' + p(d.getDate()) + ' 周' + week + ' ' +
      p(d.getHours()) + ':' + p(d.getMinutes()) + ':' + p(d.getSeconds());
  }

  function setSnapshotState(el, on, onText, offText) {
    el.textContent = on ? onText : offText;
    el.className = 'snapshot-v ' + (on ? 'is-on' : 'is-off');
  }

  function renderSnapshot() {
    const s = state.snapshot;
    $('#snapshotExecId').textContent = s.execId;
    const online = $('#snapshotOnline');
    online.className = 'pill ' + (s.online ? 'pill-online' : 'pill-offline');
    $('#snapshotOnlineText').textContent = s.online ? '在线' : '离线';

    const battery = Math.max(0, Math.min(100, s.battery));
    const low = battery <= 20;
    const batteryEl = $('#snapshotBattery');
    batteryEl.textContent = battery + '%';
    batteryEl.className = 'snapshot-v' + (low ? ' is-low' : '');
    const bar = $('#snapshotBatteryBar');
    bar.classList.toggle('is-low', low);
    bar.firstElementChild.style.width = battery + '%';

    setSnapshotState($('#snapshotTask'), s.taskRunning, '运行中', '未运行');
    setSnapshotState($('#snapshotNotif'), s.notifListener, '正常', '未开启');
    setSnapshotState($('#snapshotProjection'), s.projection, '已开启', '未开启');

    $('#snapshotProto').textContent = 'v' + s.proto;
    $('#snapshotEndpoint').textContent = s.endpoint;
    $('#snapshotTime').textContent = formatStamp(s.ts);
  }

  /* ---------------------------------------------------------
     四态流转：sending → acked → running → 终态
     CLOCK_IN 不可自动重试，失败后直接终态不重发。
  --------------------------------------------------------- */
  const STEP_ORDER = ['sending', 'acked', 'running', 'done'];
  const STEP_PILL = {
    sending: ['pill-connecting', '发送中'],
    acked:   ['pill-acked', '已确认'],
    running: ['pill-running', '执行中'],
    done:    ['pill-success', '成功']
  };

  function renderTrace(cmd, step, terminalState) {
    const card = $('#traceCard');
    card.hidden = false;
    $('#traceCode').textContent = cmd;
    const idx = STEP_ORDER.indexOf(step);

    $$('#traceSteps .trace-step').forEach(function (el) {
      const i = STEP_ORDER.indexOf(el.dataset.step);
      el.classList.toggle('is-done', i < idx || (i === idx && step === 'done'));
      el.classList.toggle('is-current', i === idx && step !== 'done');
    });

    const pillCls = terminalState ? PILL_CLASS[terminalState] : STEP_PILL[step][0];
    const pillText = terminalState || STEP_PILL[step][1];
    $('#tracePill').className = 'pill ' + pillCls;
    $('#tracePillText').textContent = pillText;

    const note = $('#traceNote');
    note.classList.remove('is-warn');
    if (step === 'sending') note.textContent = '控制帧已加密，正在下发到订阅主题…';
    else if (step === 'acked') note.textContent = '受控端已确认收到指令，正在校验签名。';
    else if (step === 'running') note.textContent = '受控端正在执行，等待终态回执。';
    else {
      const p = COMMANDS[cmd];
      if (terminalState === 'SUCCESS') {
        note.textContent = '执行成功 · ' + REPLY_TEXT[cmd];
      } else {
        note.classList.add('is-warn');
        note.textContent = '执行失败 · ' + REPLY_TEXT[cmd] +
          (p && !p.idempotent ? '（一次性指令，不自动重试）' : '');
      }
    }
  }

  function setTileState(tile, step, terminalState) {
    tile.dataset.state = terminalState ? terminalState.toLowerCase() : step;
    const text = $('.cmd-state-text', tile);
    if (text) text.textContent = terminalState || STEP_PILL[step][1];
  }

  function addHistory(cmd, finalState, cost, retried) {
    const list = $('#historyList');
    const empty = $('#historyEmpty');
    if (empty) empty.hidden = true;
    if (!list) return;
    const item = document.createElement('div');
    item.className = 'history-item';
    const cls = PILL_CLASS[finalState] || 'pill-unsupported';
    let reply = REPLY_TEXT[cmd] || '';
    if (finalState !== 'SUCCESS') reply += (COMMANDS[cmd] && !COMMANDS[cmd].idempotent)
      ? '（一次性指令，未自动重试）' : '';
    const retryText = retried ? ' · 重试 1 次' : '';
    item.innerHTML =
      '<span class="history-code"></span>' +
      '<span class="pill ' + cls + '"><i class="dot"></i>' + finalState + '</span>' +
      '<span class="history-time"></span>' +
      '<div class="history-reply"></div>';
    $('.history-code', item).textContent = cmd;
    $('.history-time', item).textContent = nowShort() + ' · 耗时 ' + cost + 's' + retryText;
    $('.history-reply', item).textContent = reply;
    if (cmd === 'SCREENSHOT' && finalState === 'SUCCESS') {
      const shot = document.createElement('div');
      shot.className = 'history-shot';
      shot.innerHTML =
        '<span class="history-shot-thumb"><svg viewBox="0 0 24 24" width="16" height="16"><path d="M9 3L7.2 5H4a2 2 0 00-2 2v12a2 2 0 002 2h16a2 2 0 002-2V7a2 2 0 00-2-2h-3.2L15 3zm3 5a5 5 0 110 10 5 5 0 010-10z" fill="currentColor"/></svg></span>' +
        '<span>查看截图 · 128 KB WebP</span>';
      item.appendChild(shot);
    }
    list.insertBefore(item, list.firstChild);
  }

  function dispatchCommand(tile) {
    const cmd = tile.dataset.cmd;
    const p = COMMANDS[cmd];
    if (!p) return;
    if (state.pending[cmd]) { toast(cmd + ' 正在执行中'); return; }
    if (!state.bound) { toast('请先扫码绑定受控端'); return; }
    state.pending[cmd] = true;
    const id = ++cmdSeq;

    setTileState(tile, 'sending');
    renderTrace(cmd, 'sending');
    setTimeout(function () {
      if (id !== cmdSeq) return;
      setTileState(tile, 'acked');
      renderTrace(cmd, 'acked');
      setTimeout(function () {
        if (id !== cmdSeq) return;
        setTileState(tile, 'running');
        renderTrace(cmd, 'running');
        setTimeout(function () {
          if (id !== cmdSeq) return;
          // CLOCK_IN 固定失败演示（一次性指令不自动重试）；其余指令成功回执
          const finalState = cmd === 'CLOCK_IN' ? 'FAILED' : 'SUCCESS';
          const retried = cmd === 'START_TASK' && p.autoRetryMax > 0;
          setTileState(tile, finalState, finalState);
          renderTrace(cmd, 'done', finalState);
          addHistory(cmd, finalState, (1.2 + Math.random()).toFixed(1), retried);
          state.pending[cmd] = false;
        }, 900);
      }, 900);
    }, 600);
  }

  /* ---------------------------------------------------------
     扫码绑定模拟：解析 → 校验（v==1 && role=="executor"）→ 绑定
  --------------------------------------------------------- */
  function simulateScan() {
    goto('scan', true);
    $('#parseCard').hidden = false;
    $('#bindBtn').hidden = false;
    $('#parseV').textContent = 'v1';
    $('#parseRole').textContent = 'executor ✓';
    $('#parseExec').textContent = shortId(state.deviceId) + '…';
    $('#parseRoom').textContent = state.roomId.slice(0, 6) + '…';
    $('#parseBroker').textContent = state.broker;
    $('#parseAuth').textContent = '已携带凭据';
    toast('二维码校验通过（v1 · executor）');
  }

  function confirmBind() {
    openDialog({
      title: '确认绑定',
      msg: '将绑定受控端 <b>' + shortId(state.deviceId) + '</b>，并替换当前连接。原有 pairing 凭据同时失效。',
      okText: '确认绑定',
      onOk: function () {
        state.bound = true;
        renderDevice();
        $$('.cmd-tile').forEach(function (t) {
          delete t.dataset.state;
          const s = $('.cmd-state-text', t);
          if (s) s.textContent = '待发送';
        });
        toast('绑定成功，MQTT 通道已连接');
        goto('panel', true);
      }
    });
  }

  /* ---------------------------------------------------------
     对话框
  --------------------------------------------------------- */
  let dialogSeq = 0;
  function openDialog(opt) {
    const seq = ++dialogSeq;
    $('#dialogTitle').textContent = opt.title || '提示';
    $('#dialogMsg').innerHTML = opt.msg || '';
    $('#dialogMsg').hidden = false;
    const icon = $('#dialogIcon');
    if (icon) icon.hidden = true;
    $('#dialogOk').className = 'btn ' + (opt.danger ? 'btn-danger' : 'btn-primary');
    $('#dialogOk').textContent = opt.okText || '确定';
    $('#dialogCancel').textContent = opt.cancelText || '取消';
    $('#dialogCancel').style.display = opt.hideCancel ? 'none' : '';
    $('#dialogMask').hidden = false;
    $('#dialogOk').onclick = function () {
      $('#dialogMask').hidden = true;
      if (seq === dialogSeq && opt.onOk) opt.onOk();
    };
    $('#dialogCancel').onclick = function () {
      $('#dialogMask').hidden = true;
      if (seq === dialogSeq && opt.onCancel) opt.onCancel();
    };
  }

  /* ---------------------------------------------------------
     底部弹窗：终态超时
  --------------------------------------------------------- */
  function openTimeoutSheet() {
    $$('#timeoutOptions .opt').forEach(function (o) {
      const ok = $('span.ok', o);
      if (ok) ok.remove();
      if (o.dataset.value === state.timeout) {
        const span = document.createElement('span');
        span.className = 'ok';
        span.textContent = '✓';
        o.appendChild(span);
      }
    });
    $('#sheetTimeout').hidden = false;
  }

  /* ---------------------------------------------------------
     事件绑定
  --------------------------------------------------------- */
  document.addEventListener('click', function (e) {
    const gotoBtn = e.target.closest('[data-goto]');
    if (gotoBtn) { goto(gotoBtn.dataset.goto); return; }
    const backBtn = e.target.closest('[data-back]');
    if (backBtn) { back(); return; }
    const sheetClose = e.target.closest('[data-sheet-close]');
    if (sheetClose) { $('#sheetTimeout').hidden = true; return; }
  });

  $('#themeBtn').addEventListener('click', function () {
    applyTheme(!document.body.classList.contains('dark'));
  });

  $('#toScanBtn').addEventListener('click', function () { goto('scan'); });
  $('#scanBtn').addEventListener('click', simulateScan);
  $('#bindBtn').addEventListener('click', confirmBind);

  $('#cmdGrid').addEventListener('click', function (e) {
    const tile = e.target.closest('.cmd-tile');
    if (tile) dispatchCommand(tile);
  });

  $('#clearHistoryBtn').addEventListener('click', function () {
    openDialog({
      title: '清空历史',
      msg: '将清空本机保存的全部命令历史，此操作不可恢复。',
      okText: '清空',
      danger: true,
      onOk: function () {
        $('#historyList').innerHTML = '';
        $('#historyEmpty').hidden = false;
        toast('命令历史已清空');
      }
    });
  });

  $('#timeoutRow').addEventListener('click', openTimeoutSheet);
  $('#timeoutOptions').addEventListener('click', function (e) {
    const opt = e.target.closest('.opt');
    if (!opt) return;
    state.timeout = opt.dataset.value;
    $('#timeoutValue').textContent = state.timeout;
    $('#sheetTimeout').hidden = true;
    toast('终态超时已设为 ' + state.timeout);
  });

  $('#dialogMask').addEventListener('click', function (e) {
    if (e.target === $('#dialogMask')) $('#dialogMask').hidden = true;
  });
  $('#sheetTimeout').addEventListener('click', function (e) {
    if (e.target === $('#sheetTimeout')) $('#sheetTimeout').hidden = true;
  });

  /* ---------------------------------------------------------
     初始化
  --------------------------------------------------------- */
  function init() {
    let dark = false;
    try { dark = localStorage.getItem('tc-theme') === 'dark'; } catch (e) { /* file:// 下忽略 */ }
    applyTheme(dark);
    renderDevice();
    renderSnapshot();
    $('#cmdCount').textContent = String(Object.keys(COMMANDS).length);
    tickClock();
    setInterval(tickClock, 1000);

    const initial = location.hash.slice(1);
    if (initial && $('.screen[data-screen="' + initial + '"]')) {
      state.screen = '';
      goto(initial, true);
    }
  }

  init();
})();
