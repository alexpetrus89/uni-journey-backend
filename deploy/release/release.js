// What people do while a new version goes live: pages, reads, bookings with their cancellation, and an open
// connection for the notifications. check.sh starts this, updates the pods in the meantime and reads the result.
//
// No answer may be a 5xx or missing, no write may be in doubt, no notification may be lost. The live
// connection must break (its pod goes away): what counts is that it comes back by itself, as in the frontend's
// notification.store.ts, and that what happened in between is found in the list.
import http from 'k6/http';
import { WebSocket } from 'k6/websockets';
import { Counter, Trend } from 'k6/metrics';

const HOST = __ENV.HOST;
const SECONDS = Number(__ENV.SECONDS);
const API = `https://${HOST}/api/v1`;
const PASSWORD = 'UniJourney2026!';     // NOSONAR javascript:S2068: the dev seed's, public
const STUDENTS = 8;
const WRITERS = 3;                      // with the rest, below nginx's 20 requests a second for one address
const RECONNECT_MS = 5000;              // the frontend's reconnectDelay
const NOTIFICATION_MS = 60000;          // outbox, Kafka and delivery poll every few seconds; a consumer leaving adds some
const TOPICS = { EXAM_APPEAL_BOOKED: '/user/topic/exam-appeal-booked', EXAM_APPEAL_BOOKING_CANCELLED: '/user/topic/exam-appeal-booking-cancelled' };

const failed = new Counter('requests_failed');            // no answer or 5xx
const unexpected = new Counter('requests_unexpected');    // any other answer the script did not ask for
const written = new Counter('writes_confirmed');
const contradicted = new Counter('writes_contradicted');  // confirmed, and then not there
const notified = new Counter('notifications_seen');
const lost = new Counter('notifications_lost');
const reconnected = new Counter('live_reconnections');
const downtime = new Trend('live_downtime', true);
const delay = new Trend('notification_delay', true);

export const options = {
  insecureSkipTLSVerify: true,          // the name and its authority are checked by deploy/chart/check.sh
  hosts: { [HOST]: __ENV.ADDRESS || '127.0.0.1' },
  summaryTrendStats: ['med', 'p(95)', 'p(99)', 'max'],
  scenarios: {
    pages: { executor: 'constant-arrival-rate', exec: 'page', rate: 5, timeUnit: '1s', duration: `${SECONDS}s`, preAllocatedVUs: 20 },
    writers: { executor: 'per-vu-iterations', exec: 'writer', vus: WRITERS, iterations: 1, maxDuration: `${SECONDS + 60}s` },
    students: { executor: 'per-vu-iterations', exec: 'student', vus: STUDENTS, iterations: 1, maxDuration: `${SECONDS + 120}s` },
  },
  thresholds: {
    requests_failed: ['count==0'],
    requests_unexpected: ['count==0'],
    writes_contradicted: ['count==0'],
    notifications_lost: ['count==0'],
    // a check that wrote nothing and saw nothing proves nothing
    writes_confirmed: ['count>100'],
    notifications_seen: ['count>20'],
    dropped_iterations: ['count==0'],
    live_downtime: ['max<15000'],
  },
};

const wait = (ms) => new Promise((done) => setTimeout(done, ms));

function judge(response, name) {
  if (response.status === 0 || response.status >= 500) {
    failed.add(1);
    console.error(`${new Date().toISOString()} ${name}: ${response.status} ${response.error || ''}`);
  } else if (response.status !== 200 && response.status !== 204) {
    unexpected.add(1);
    console.error(`${new Date().toISOString()} ${name}: unexpected ${response.status} ${String(response.body).slice(0, 200)}`);
  }
  return response;
}

export function page() {
  judge(http.get(`https://${HOST}/`), 'GET /');
}

async function call(method, path, body = null) {
  const token = http.cookieJar().cookiesForURL(`${API}/`)['__Host-XSRF-TOKEN'];
  const headers = { 'Content-Type': 'application/json', ...(method !== 'GET' && token ? { 'X-XSRF-TOKEN': token[0] } : {}) };
  const name = `${method} ${path.replace(/\/\d+\//, '/{id}/')}`;
  return judge(await http.asyncRequest(method, `${API}/${path}`, body, { headers, tags: { name }, timeout: '30s' }), name);
}

// notification.store.ts, as far as it matters here
class LiveNotifications {
  seen = new Set();
  stopped = false;
  closedAt = null;

  open() {
    const cookies = http.cookieJar().cookiesForURL(`${API}/`);
    const cookie = Object.entries(cookies).map(([name, values]) => `${name}=${values[0]}`).join('; ');
    return new Promise((ready) => {
      const socket = new WebSocket(`wss://${HOST}/api/v1/ws/websocket`, null, { headers: { Cookie: cookie, Origin: `https://${HOST}` } });
      this.socket = socket;
      socket.onopen = () => socket.send(`CONNECT\naccept-version:1.2\nhost:${HOST}\nheart-beat:0,0\n\n\0`);
      socket.onmessage = (event) => {
        const frame = String(event.data);
        if (frame.startsWith('CONNECTED')) {
          Object.values(TOPICS).forEach((topic, index) => socket.send(`SUBSCRIBE\nid:${index}\ndestination:${topic}\n\n\0`));
          if (this.closedAt) {
            downtime.add(Date.now() - this.closedAt);
            reconnected.add(1);
            this.closedAt = null;
          }
          // on every connection, also after a break: what arrived in between is only in the list
          this.load().then(ready, (error) => {
            failed.add(1);
            console.error(`${new Date().toISOString()} notifications after connecting: ${error}`);
            ready();
          });
        } else if (frame.startsWith('MESSAGE')) {
          const { notification } = JSON.parse(frame.slice(frame.indexOf('\n\n') + 2, frame.lastIndexOf('\0')));
          this.seen.add(notification.id);
          this.live = (this.live || 0) + 1;
        }
      };
      socket.onerror = () => {};
      socket.onclose = () => {
        if (this.stopped) return;
        this.closedAt = this.closedAt || Date.now();
        setTimeout(() => this.open().then(ready), RECONNECT_MS);
      };
    });
  }

  async load() {
    const list = await call('GET', 'notification/read/all');
    if (list.status === 200) list.json().forEach((notification) => this.seen.add(notification.id));
  }

  close() {
    this.stopped = true;
    this.socket.close();
  }
}

async function signIn(number) {
  const username = `load${String(number).padStart(5, '0')}@load.test`;
  await wait(Math.random() * 3000); // NOSONAR javascript:S2245: it only spreads the sign-ins over time, nothing secret
  await call('GET', 'csrf');
  const answer = await call('POST', 'auth/login', JSON.stringify({ username, password: PASSWORD }));
  return answer.status === 200 ? username : null;
}

async function anAppeal() {
  const list = await call('GET', 'examination-appeal/available');
  const appeals = list.status === 200 ? (list.json('_embedded.appeals') || []).filter((appeal) => appeal._links && appeal._links.book) : null;
  return appeals?.length ? appeals[Math.floor(Math.random() * appeals.length)].id : null;
}

async function isBooked(id) {
  const list = await call('GET', 'examination-appeal/booked');
  return list.status === 200 ? (list.json('_embedded.appeals') || []).some((appeal) => appeal.id === id) : null;
}

// One small write after another, to meet the short moments in which a connection closes. Bookings would each
// make an e-mail and a notification: at this pace those would queue up, and hide what is measured here
export async function writer() {
  if (!(await signIn(200 + __VU))) return;
  const end = Date.now() + SECONDS * 1000;
  let id = null;
  while (!id && Date.now() < end) {
    const list = await call('GET', 'notification/read/all');
    if (list.status === 200 && list.json().length) id = list.json()[0].id;
    else {
      const appeal = await anAppeal();
      await call('POST', `examination-appeal/${appeal}/booking`);
      await wait(15000);
    }
  }
  if (!id) return;
  while (Date.now() < end) {
    if ((await call('POST', `notification/${id}/read`)).status < 300) written.add(1);
    await wait(300);
  }
}

export async function student() {
  const username = await signIn(100 + __VU);
  if (!username) return;

  const live = new LiveNotifications();
  await live.open();
  const end = Date.now() + SECONDS * 1000;

  // each write must bring one more notification
  const expect = async (what) => {
    const since = Date.now();
    const target = live.seen.size + 1;
    while (live.seen.size < target && Date.now() - since < NOTIFICATION_MS) await wait(100);
    if (live.seen.size < target) {
      lost.add(1);
      console.error(`${new Date().toISOString()} ${username}: no notification of ${what}`);
    } else {
      notified.add(1);
      delay.add(Date.now() - since);
    }
  };
  while (Date.now() < end) {
    const id = await anAppeal();
    if (!id) { await wait(1000); continue; }
    for (const [method, there] of [['POST', true], ['DELETE', false]]) {
      const arriving = expect(`${method} booking`);
      if ((await call(method, `examination-appeal/${id}/booking`)).status < 300) written.add(1);
      const state = await isBooked(id);
      if (state !== null && state !== there) contradicted.add(1);
      await call('GET', 'examination/booklet');
      await arriving;
      // the notifications leave in groups: without this all the students would go on together
      await wait(Math.random() * 2000);
    }
  }
  live.close();
}
