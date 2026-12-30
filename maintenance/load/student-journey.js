// A student who signs in, looks at the career and books an exam: 15 requests with pauses in between,
// as the frontend sends them. The load is an open model: students arrive at a given pace whatever the
// backend does, so a slow backend gets more students at once, not fewer requests.
import http from 'k6/http';
import { check, sleep } from 'k6';
import exec from 'k6/execution';
import { Counter, Rate } from 'k6/metrics';

// not parameters: these addresses exist only in the throwaway stack's network
const DIRECT = 'https://backend:8081/api/v1';
const THROUGH_NGINX = 'https://edge/api/v1';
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
  endurance: { slo: true, warmUp: 10, start: 10, vus: 200, stages: [{ target: 10, duration: '60m' }] },
  capacity: { steps: [50, 100, 150, 200, 250, 300, 350, 400, 500, 600], warmUp: 50, vus: 3000 },
  overload: { steps: [150, 200, 300, 600], warmUp: 50, vus: 3000 },
  classroom: { classroom: 30, warmUp: 5 },
};
// Capacity: the load goes up a step every two minutes. The first 45 seconds of a step belong to no
// step: the students of the previous one are still on their journey.
const STEP_SECONDS = 120;
const SETTLING_SECONDS = 45;
const WARM_UP_SECONDS = 60;

const scenario = SCENARIOS[__ENV.SCENARIO];
if (!scenario) throw new Error(`Unknown scenario '${__ENV.SCENARIO}': ${Object.keys(SCENARIOS).join(', ')}`);
const steps = scenario.steps || [];

const serverErrors = new Rate('server_errors');         // 5xx or no answer
const refused = new Counter('refused_requests');        // 4xx: this script's fault, except the two below
const confirmed = new Counter('bookings_confirmed');    // the database must hold exactly these
const attempts = new Counter('booking_attempts');       // sent, whatever came back
const denied = new Counter('bookings_denied');         // a clear no: 4xx
const conflicts = new Counter('booking_conflicts');     // 409: someone booked the same appeal at that moment
const tooMany = new Counter('too_many_requests');       // 429: nginx's limit for each address
const lockedOut = new Counter('students_locked_out');   // the 429 was on the sign-in
const nothingToBook = new Counter('nothing_to_book');

const arrivals = { executor: 'ramping-arrival-rate', timeUnit: '1m', gracefulStop: '90s' };

function measured() {
  if (scenario.classroom) {
    // "now open the app": everybody within half a minute
    return { executor: 'per-vu-iterations', vus: scenario.classroom, iterations: 1, maxDuration: '10m' };
  }
  const stages = steps.length
    ? steps.flatMap((step) => [{ target: journeys(step), duration: '1s' }, { target: journeys(step), duration: `${STEP_SECONDS - 1}s` }])
    : scenario.stages.map((stage) => ({ ...stage, target: journeys(stage.target) }));
  return { ...arrivals, startRate: journeys(steps[0] || scenario.start), preAllocatedVUs: Math.ceil(scenario.vus / 4), maxVUs: scenario.vus, stages };
}

function thresholds() {
  const always = {
    'http_req_duration{phase:measure,kind:read}': ['p(95)<60000'],
    'http_req_duration{phase:measure,kind:write}': ['p(95)<60000'],
    'server_errors{phase:measure}': ['rate<=1'],
    'http_reqs{phase:measure}': ['count>0'],
    // a test that booked nothing proves nothing
    bookings_confirmed: ['count>0'],
    refused_requests: ['count==0'],
  };
  // one row of figures for each step (times of the good answers only: a refusal is quick); load-test.ps1 decides where the objectives stop holding
  for (const step of steps) {
    always[`http_req_duration{step:${step},kind:read,expected_response:true}`] = ['p(95)<60000'];
    always[`http_req_duration{step:${step},kind:write,expected_response:true}`] = ['p(95)<60000'];
    always[`server_errors{step:${step}}`] = ['rate<=1'];
    always[`http_reqs{step:${step}}`] = ['count>0'];
    always[`booking_conflicts{step:${step}}`] = ['count>=0'];
  }
  if (steps.length) return always;
  return {
    ...always,
    // the objectives of docker/observability/rules/slo.yml, seen from the caller
    'server_errors{phase:measure}': ['rate<0.005'],
    ...(scenario.slo && {
      'http_req_duration{phase:measure,kind:read}': ['p(95)<300'],
      'http_req_duration{phase:measure,kind:write}': ['p(95)<1000'],
    }),
    ...(scenario.classroom && { too_many_requests: ['count==0'] }),
    checks: ['rate>0.99'],
    // nor does a test that did not send its load
    dropped_iterations: ['count==0'],
  };
}

export const options = {
  insecureSkipTLSVerify: true,       // the stack's one-day CA
  summaryTrendStats: ['avg', 'med', 'p(90)', 'p(95)', 'p(99)', 'max'],
  scenarios: {
    // not measured: the JVM is still compiling, the pools are still opening connections
    warmUp: {
      ...arrivals, startRate: journeys(scenario.warmUp), preAllocatedVUs: 20, maxVUs: 200, tags: { phase: 'warm-up' },
      stages: [{ target: journeys(scenario.warmUp), duration: `${WARM_UP_SECONDS}s` }],
    },
    measure: { ...measured(), startTime: `${WARM_UP_SECONDS}s`, tags: { phase: 'measure' } },
  },
  thresholds: thresholds(),
};

// the step a request belongs to, by the time it is sent
function stepNow() {
  const seconds = (Date.now() - exec.scenario.startTime) / 1000;
  const step = steps[Math.floor(seconds / STEP_SECONDS)];
  return exec.scenario.name === 'measure' && step && seconds % STEP_SECONDS >= SETTLING_SECONDS ? { step: String(step) } : {};
}

const api = () => (scenario.classroom && exec.scenario.name === 'measure' ? THROUGH_NGINX : DIRECT);

function send(method, path, { body = null, name = path, headers = {}, expected = 200 } = {}) {
  const token = http.cookieJar().cookiesForURL(`${api()}/`)['__Host-XSRF-TOKEN'];
  const kind = method === 'GET' ? 'read' : 'write';
  const step = stepNow();
  const response = http.request(method, `${api()}/${path}`, body, {
    headers: { ...headers, ...(kind === 'write' && token ? { 'X-XSRF-TOKEN': token[0] } : {}) },
    tags: { ...step, kind, name: `${method} ${name}` },
    timeout: '30s',
  });
  serverErrors.add(response.status === 0 || response.status >= 500, step);
  if (response.status === 429) tooMany.add(1);
  // load-test.ps1 counts these lines by kind
  if (![200, 409, 429, expected].includes(response.status)) console.warn(`unexpected ${response.status} ${response.error_code || ''} ${method} ${name}`);
  return response;
}

function read(path) {
  const response = send('GET', path);
  if (response.status >= 400 && response.status < 500 && response.status !== 429) refused.add(1);
  check(response, { 'page read': (r) => r.status === 200 });
  return response;
}

// one to three seconds, the time to look at a page
const pause = () => sleep(1 + 2 * Math.random());

function book(appeals) {
  // the exams of the first open session, where everybody of the same year books
  const first = appeals.filter((appeal) => appeal.date === appeals[0].date);
  const appeal = first[Math.floor(Math.random() * first.length)];
  // attempts - confirmed - denied = in doubt: a 5xx, no answer, or k6 stopped while waiting for one
  attempts.add(1);
  const response = send('POST', `examination-appeal/${appeal.id}/booking`, { name: 'examination-appeal/{id}/booking' });
  if (response.status === 200) confirmed.add(1);
  else if (response.status >= 400 && response.status < 500) denied.add(1);
  if (response.status === 409 && response.json('code') === 'CONCURRENT_MODIFICATION') conflicts.add(1, stepNow());
  else if (response.status >= 400 && response.status < 500 && response.status !== 429) refused.add(1);
}

export default function () {
  // a different student each time; the warm-up takes them from the end of the list
  if (scenario.classroom && exec.scenario.name === 'measure') sleep(30 * Math.random());
  const turn = exec.scenario.iterationInTest % STUDENTS;
  const number = exec.scenario.name === 'warmUp' ? STUDENTS - turn : 1 + turn;
  const username = `load${String(number).padStart(5, '0')}@load.test`;

  read('degree-course/catalog');   // the public first page
  read('csrf');
  // one student in three gets the password wrong the first time: their failures add up on one address
  if (scenario.classroom && exec.scenario.name === 'measure' && turn % 3 === 0) {
    const mistyped = send('POST', 'auth/login', { body: JSON.stringify({ username, password: 'Mistyped-1!' }), headers: JSON_BODY, expected: 401 });
    check(mistyped, { 'wrong password refused': (r) => r.status === 401 });
    pause();
  }
  const login = send('POST', 'auth/login', { body: JSON.stringify({ username, password: PASSWORD }), headers: JSON_BODY });
  if (login.status === 429) lockedOut.add(1);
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
  // the list also shows the exams not open to the student yet, without the link
  const appeals = available.status === 200 ? (available.json('_embedded.appeals') || []).filter((appeal) => appeal._links && appeal._links.book) : null;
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
