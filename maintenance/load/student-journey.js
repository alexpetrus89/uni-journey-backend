// A student who signs in, looks at the career and books an exam: 15 requests with pauses in between,
// as the frontend sends them. The load is an open model: students arrive at a given pace whatever the
// backend does, so a slow backend gets more students at once, not fewer requests.
import http from 'k6/http';
import { check, sleep } from 'k6';
import exec from 'k6/execution';
import { Counter, Rate } from 'k6/metrics';

// not a parameter: this address exists only in the throwaway stack's network
const API = 'https://backend:8081/api/v1';
const STUDENTS = 5000;               // students.sql
const PASSWORD = 'UniJourney2026!';  // the dev seed's, public
const REQUESTS_PER_JOURNEY = 15;
const JSON_BODY = { 'Content-Type': 'application/json' };

// requests per second -> journeys per minute
const journeys = (requestsPerSecond) => Math.round((requestsPerSecond * 60) / REQUESTS_PER_JOURNEY);

// What each scenario asks: maintenance/load/README.md. "slo" = the latency objectives must hold too:
// with the smoke scenario's few requests one slow answer would decide the percentile.
const SCENARIOS = {
  smoke: { slo: false, warmUp: 2, start: 1, vus: 50, stages: [{ target: 1, duration: '1m' }] },
  expected: { slo: true, warmUp: 10, start: 10, vus: 200, stages: [{ target: 10, duration: '10m' }] },
  opening: { slo: true, warmUp: 5, start: 5, vus: 800, stages: [{ target: 50, duration: '30s' }, { target: 50, duration: '5m' }] },
};
const scenario = SCENARIOS[__ENV.SCENARIO];
if (!scenario) throw new Error(`Unknown scenario '${__ENV.SCENARIO}': ${Object.keys(SCENARIOS).join(', ')}`);

const serverErrors = new Rate('server_errors');         // 5xx or no answer
const refused = new Counter('refused_requests');        // 4xx: this script's fault, except the conflicts below
const confirmed = new Counter('bookings_confirmed');    // the database must hold exactly these
const conflicts = new Counter('booking_conflicts');     // 409: someone booked the same appeal at that moment
const nothingToBook = new Counter('nothing_to_book');

const arrivals = { executor: 'ramping-arrival-rate', timeUnit: '1m', gracefulStop: '90s', maxVUs: scenario.vus };

export const options = {
  insecureSkipTLSVerify: true,       // the stack's one-day CA
  summaryTrendStats: ['avg', 'med', 'p(90)', 'p(95)', 'p(99)', 'max'],
  scenarios: {
    // not measured: the JVM is still compiling, the pools are still opening connections
    warmUp: {
      ...arrivals, startRate: journeys(scenario.warmUp), preAllocatedVUs: 20, tags: { phase: 'warm-up' },
      stages: [{ target: journeys(scenario.warmUp), duration: '1m' }],
    },
    measure: {
      ...arrivals, startTime: '1m', startRate: journeys(scenario.start), preAllocatedVUs: Math.ceil(scenario.vus / 4), tags: { phase: 'measure' },
      stages: scenario.stages.map((stage) => ({ ...stage, target: journeys(stage.target) })),
    },
  },
  thresholds: {
    // the objectives of docker/observability/rules/slo.yml, seen from the caller
    'server_errors{phase:measure}': ['rate<0.005'],
    'http_req_duration{phase:measure,kind:read}': [scenario.slo ? 'p(95)<300' : 'p(95)<60000'],
    'http_req_duration{phase:measure,kind:write}': [scenario.slo ? 'p(95)<1000' : 'p(95)<60000'],
    'http_reqs{phase:measure}': ['count>0'],
    checks: ['rate>0.99'],
    // a test that did not send its load, or that booked nothing, proves nothing
    dropped_iterations: ['count==0'],
    bookings_confirmed: ['count>0'],
    refused_requests: ['count==0'],
  },
};

function send(method, path, { body = null, name = path, headers = {} } = {}) {
  const token = http.cookieJar().cookiesForURL(`${API}/`)['XSRF-TOKEN'];
  const kind = method === 'GET' ? 'read' : 'write';
  const response = http.request(method, `${API}/${path}`, body, {
    headers: { ...headers, ...(kind === 'write' && token ? { 'X-XSRF-TOKEN': token[0] } : {}) },
    tags: { kind, name: `${method} ${name}` },
    timeout: '30s',
  });
  serverErrors.add(response.status === 0 || response.status >= 500);
  // load-test.ps1 counts these lines by kind
  if (response.status !== 200 && response.status !== 409) console.warn(`unexpected ${response.status} ${response.error_code || ''} ${method} ${name}`);
  return response;
}

function read(path) {
  const response = send('GET', path);
  if (response.status >= 400 && response.status < 500) refused.add(1, { name: path });
  check(response, { 'page read': (r) => r.status === 200 });
  return response;
}

// one to three seconds, the time to look at a page
const pause = () => sleep(1 + 2 * Math.random());

function book(appeals) {
  // the exams of the first open session, where everybody of the same year books
  const first = appeals.filter((appeal) => appeal.date === appeals[0].date);
  const appeal = first[Math.floor(Math.random() * first.length)];
  const response = send('POST', `examination-appeal/${appeal.id}/booking`, { name: 'examination-appeal/{id}/booking' });
  if (response.status === 200) confirmed.add(1);
  else if (response.status === 409 && response.json('code') === 'CONCURRENT_MODIFICATION') conflicts.add(1);
  else if (response.status >= 400 && response.status < 500) refused.add(1, { name: 'booking' });
}

export default function () {
  // a different student each time; the warm-up takes them from the end of the list
  const turn = exec.scenario.iterationInTest % STUDENTS;
  const number = exec.scenario.name === 'warmUp' ? STUDENTS - turn : 1 + turn;
  const username = `load${String(number).padStart(5, '0')}@load.test`;

  read('degree-course/catalog');   // the public first page
  read('csrf');
  const login = send('POST', 'auth/login', { body: JSON.stringify({ username, password: PASSWORD }), headers: JSON_BODY });
  if (!check(login, { 'signed in': (r) => r.status === 200 })) return;   // the rest would be a series of 401
  read('auth/me');
  read('student/careers');
  read('notification/read/all');
  pause();
  read('study-plan');
  pause();
  read('examination/booklet');
  read('examination/booklet/partials');
  pause();
  const available = read('examination-appeal/available');
  read('examination-appeal/booked');
  pause();
  const appeals = available.status === 200 ? available.json('_embedded.appeals') : null;
  if (appeals && appeals.length) book(appeals);
  else nothingToBook.add(1);
  read('examination-appeal/available');
  read('examination-appeal/booked');
  pause();
  read('examination-outcome');
}

export function handleSummary(data) {
  return { '/results/summary.json': JSON.stringify(data, null, 2) };
}
