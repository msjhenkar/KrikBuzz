'use strict';

(() => {
  const log = el('messages');
  const input = el('chatText');
  const notice = el('chatNotice');
  const send = el('send');
  const unread = el('newMessages');
  const stamp = new Intl.DateTimeFormat(undefined, {hour:'numeric', minute:'2-digit'});
  let lastId = 0, connected = false, posting = false, limited = false, delay = 1000;

  function enableSend() {
    send.disabled = !connected || posting || limited;
  }

  function scrollEnd() {
    log.scrollTop = log.scrollHeight;
    unread.hidden = true;
  }

  function append(message) {
    if (message.type !== 'chat' || message.matchId !== 'demo' || message.id <= lastId) return;
    const follow = log.scrollHeight - log.scrollTop - log.clientHeight < 45;
    const article = document.createElement('article');
    const name = document.createElement('strong');
    const time = document.createElement('time');
    const body = document.createElement('p');
    name.textContent = message.name;
    time.dateTime = message.createdAt;
    time.textContent = stamp.format(new Date(message.createdAt));
    body.textContent = message.text;
    article.append(name, time, body);
    log.append(article);
    lastId = message.id;
    el('chatEmpty').hidden = true;
    while (log.childElementCount > 150) log.firstElementChild.remove();
    if (follow || message.userId === account?.user.id) scrollEnd();
    else unread.hidden = false;
  }

  unread.onclick = scrollEnd;
  log.onscroll = () => {
    if (log.scrollHeight - log.scrollTop - log.clientHeight < 10) unread.hidden = true;
  };

  function connectChat() {
    const url = new URL('/ws?matchId=demo&chat=true', location.href);
    url.protocol = location.protocol === 'https:' ? 'wss:' : 'ws:';
    if (lastId) url.searchParams.set('since', lastId);
    const socket = new WebSocket(url);
    socket.onopen = () => {
      connected = true;
      delay = 1000;
      el('chatStatus').textContent = 'Live';
      enableSend();
    };
    socket.onmessage = event => append(JSON.parse(event.data));
    socket.onclose = () => {
      connected = false;
      el('chatStatus').textContent = 'Reconnecting...';
      enableSend();
      setTimeout(connectChat, delay);
      delay = Math.min(15000, delay * 2);
    };
  }

  el('compose').onsubmit = async event => {
    event.preventDefault();
    if (send.disabled) return;
    const session = account;
    if (!session) { el('auth').showModal(); return; }
    const text = input.value.trim();
    if (!text) { notice.textContent = 'Enter a message.'; return; }
    posting = true;
    enableSend();
    notice.textContent = 'Checking message...';
    try {
      const response = await fetch('/api/matches/demo/chat', {
        method: 'POST',
        headers: {'Content-Type': 'application/json', Authorization: 'Bearer ' + session.token},
        body: JSON.stringify({text})
      });
      const result = await response.json();
      if (session !== account) return;
      if (response.ok) {
        // Only the ordered socket stream renders messages, including our own.
        if (input.value.trim() === text) input.value = '';
        notice.textContent = '';
      } else if (response.status === 429) {
        const seconds = Number(response.headers.get('Retry-After')) || 10;
        limited = true;
        notice.textContent = 'Slow down. Try again in ' + seconds + ' s.';
        setTimeout(() => { limited = false; notice.textContent = ''; enableSend(); }, seconds * 1000);
      } else if (response.status === 401) {
        account = pick = null;
        render();
        notice.textContent = 'Session expired. Sign in again.';
      } else if (response.status === 503) {
        notice.textContent = 'Moderation is unavailable. Please try again later.';
      } else {
        notice.textContent = result.message || 'Message rejected.';
      }
    } catch {
      notice.textContent = 'Could not confirm delivery. Check the chat before retrying.';
    } finally {
      posting = false;
      enableSend();
    }
  };
  connectChat();
})();
