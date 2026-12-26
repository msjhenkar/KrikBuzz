'use strict';
const el = id => document.getElementById(id);
const choices = [...document.querySelectorAll('[data-pick]')];
let board, account, pick, previousRun, previousRows, sending = false, online = false;

function drawRows(rows) {
  el('empty').hidden = rows.length > 0;
  el('empty').textContent = 'Rankings appear when the first predicted over ends.';
  el('rankings').replaceChildren(...rows.map(row => {
    const tr = document.createElement('tr');
    if (row.userId === account?.user.id) tr.className = 'mine';
    for (const value of [row.rank, row.name, row.correctPredictions + '/' + row.totalPredictions, row.points]) {
      tr.insertCell().textContent = value;
    }
    return tr;
  }));
}

function render() {
  el('account').textContent = account ? 'Sign out' : 'Sign in';
  const next = board?.next;
  const locked = next && pick?.runId === board.runId &&
    pick.innings === next.innings && pick.over === next.over;
  for (const button of choices) {
    button.disabled = !online || !next || locked || sending;
    button.classList.toggle('chosen', Boolean(locked && pick.bucket === button.dataset.pick));
  }
  if (!board) return;
  el('title').textContent = next ? 'Innings ' + next.innings + ' - Over ' + next.over : 'Picks closed';
  el('prompt').textContent = next ? 'How many runs, including extras?' : 'Waiting for the next innings.';
  el('notice').textContent = locked ? 'Your pick is locked in for this over.' :
    'One pick per over. Picks close on the first delivery.';
  el('previous').hidden = !previousRun;
  el('previous').textContent = previousRows ? 'Back to live' : 'Last match';
  drawRows(previousRows || board.leaderboard);
}

function connect() {
  const url = new URL('/ws?matchId=demo&leaderboard=true', location.href);
  url.protocol = location.protocol === 'https:' ? 'wss:' : 'ws:';
  const socket = new WebSocket(url);
  socket.onmessage = event => {
    const update = JSON.parse(event.data);
    if (update.type !== 'leaderboard') return;
    if (board && board.runId !== update.runId) {
      previousRun = board.runId;
      previousRows = null;
    }
    board = update;
    online = true;
    el('live').textContent = 'Live';
    render();
  };
  socket.onclose = () => {
    online = false;
    el('live').textContent = 'Reconnecting...';
    render();
    setTimeout(connect, 1500);
  };
}

el('previous').onclick = async () => {
  if (previousRows) { previousRows = null; render(); return; }
  const run = previousRun;
  try {
    const response = await fetch('/api/matches/demo/leaderboard?runId=' + run);
    if (!response.ok) throw Error();
    const rows = await response.json();
    if (run === previousRun) { previousRows = rows; render(); }
  } catch {
    el('notice').textContent = 'Could not load the last standings. Try again.';
  }
};

el('account').onclick = () => {
  if (account) { account = pick = null; render(); }
  else el('auth').showModal();
};
el('close').onclick = () => el('auth').close();
el('auth').onclose = () => { el('form').reset(); el('error').textContent = ''; };
el('switch').onclick = () => {
  const signup = el('nameLabel').hidden;
  el('nameLabel').hidden = !signup;
  el('name').required = signup;
  el('heading').textContent = signup ? 'Create an account' : 'Sign in to predict';
  el('submit').textContent = signup ? 'Sign up' : 'Sign in';
  el('switch').textContent = signup ? 'Already registered? Sign in' : 'Create an account';
  el('password').autocomplete = signup ? 'new-password' : 'current-password';
  el('error').textContent = '';
};

el('form').onsubmit = async event => {
  event.preventDefault();
  const signup = !el('nameLabel').hidden;
  const fields = {email: el('email').value, password: el('password').value};
  if (signup) fields.name = el('name').value;
  el('submit').disabled = true;
  try {
    const response = await fetch('/api/auth/' + (signup ? 'signup' : 'login'), {
      method: 'POST', headers: {'Content-Type':'application/json'}, body: JSON.stringify(fields)
    });
    const data = await response.json();
    if (!response.ok) { el('error').textContent = data.message || 'Check your details.'; return; }
    if (!el('auth').open) return;
    account = data;
    el('auth').close();
    render();
  } catch {
    el('error').textContent = 'Unable to connect. Please try again.';
  } finally {
    el('submit').disabled = false;
  }
};

for (const button of choices) button.onclick = async () => {
  if (!account) { el('auth').showModal(); return; }
  const session = account;
  const body = {...board.next, runId: board.runId, bucket: button.dataset.pick};
  sending = true;
  render();
  let error;
  try {
    const response = await fetch('/api/matches/demo/predictions', {
      method: 'POST', body: JSON.stringify(body),
      headers: {'Content-Type':'application/json', Authorization:'Bearer ' + session.token}
    });
    const data = await response.json();
    if (session !== account) return;
    if (response.ok) pick = data;
    else if (response.status === 401) {
      account = pick = null;
      error = 'Session expired. Sign in again.';
    } else error = data.message || 'Pick rejected. Check the current over.';
  } catch {
    error = 'Unable to confirm your prediction. Check your connection.';
  } finally {
    sending = false;
    render();
    if (error) el('notice').textContent = error;
  }
};

connect();
