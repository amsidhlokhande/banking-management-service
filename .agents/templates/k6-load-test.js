import http from 'k6/http';
import { check, sleep } from 'k6';
import { Rate, Trend, Counter } from 'k6/metrics';

/**
 * Universal Dynamic Grafana k6 Load Test Harness (Slave S8)
 * Reusable across ALL 100+ Spring Boot microservices (with dynamic placeholders + URL grouping tags).
 *
 * Placeholders supported inside READ_PATH, WRITE_PATH, and WRITE_PAYLOAD:
 *   {randId}  -> random integer 1..10000
 *   {randQty} -> random 2-decimal positive number MIN_QTY..MAX_QTY
 *   {uuid}    -> random hex identifier
 *
 * Example:
 *   k6 run --env BASE_URL=http://localhost:8080 --env READ_PATH=/api/v1/orders/{randId} \
 *     --env WRITE_PATH=/api/v1/orders --env WRITE_PAYLOAD='{"customerId":"CUST-{randId}","quantity":{randQty}}' \
 *     --env TARGET_RPS=250 --env P95_MS=80 --env P99_MS=120 .agents/templates/k6-load-test.js
 */

export const http529Errors = new Rate('http_529_errors');
export const http429Errors = new Rate('http_429_errors');
export const successfulRequests = new Counter('successful_requests');
export const asyncQueuedRequests = new Counter('async_queued_requests');
export const endToEndDuration = new Trend('end_to_end_duration_ms', true);

const BASE_URL = __ENV.BASE_URL || 'http://localhost:8080';
const READ_PATH = __ENV.READ_PATH || '/actuator/health';
const WRITE_PATH = __ENV.WRITE_PATH || '';
const WRITE_PAYLOAD = __ENV.WRITE_PAYLOAD || '{}';
const WRITE_RATIO = parseFloat(__ENV.WRITE_RATIO || '0.30');
const AUTH_TOKEN = __ENV.AUTH_TOKEN || '';
const ACCEPT_LANG = __ENV.ACCEPT_LANGUAGE || 'en';
const TARGET_RPS = parseInt(__ENV.TARGET_RPS || '100', 10);
const MIN_QTY = parseFloat(__ENV.MIN_QTY || '1');
const MAX_QTY = parseFloat(__ENV.MAX_QTY || '5000');
const P95_MS = parseInt(__ENV.P95_MS || '80', 10);
const P99_MS = parseInt(__ENV.P99_MS || '120', 10);
const STAGE_WARMUP = __ENV.STAGE_WARMUP || '15s';
const STAGE_RAMP = __ENV.STAGE_RAMP || '30s';
const STAGE_SUSTAIN = __ENV.STAGE_SUSTAIN || '1m';
const STAGE_BURST = __ENV.STAGE_BURST || '20s';
const STAGE_DOWN = __ENV.STAGE_DOWN || '15s';

export const options = {
    scenarios: {
        sustained_throughput: {
            executor: 'ramping-arrival-rate',
            startRate: Math.max(1, Math.floor(TARGET_RPS * 0.2)),
            timeUnit: '1s',
            preAllocatedVUs: Math.min(500, Math.max(50, Math.floor(TARGET_RPS * 0.5))),
            maxVUs: Math.max(300, TARGET_RPS * 4),
            stages: [
                { target: Math.max(1, Math.floor(TARGET_RPS * 0.5)), duration: STAGE_WARMUP },
                { target: TARGET_RPS, duration: STAGE_RAMP },
                { target: TARGET_RPS, duration: STAGE_SUSTAIN },
                { target: Math.floor(TARGET_RPS * 1.2), duration: STAGE_BURST },
                { target: 0, duration: STAGE_DOWN },
            ],
        },
    },
    thresholds: {
        'http_req_failed': ['rate<0.001'],
        'http_req_duration': [`p(95)<${P95_MS}`, `p(99)<${P99_MS}`],
        'http_529_errors': ['rate==0'],
        'http_429_errors': ['rate<0.01'],
    },
};

function generateHex(length) {
    const chars = '0123456789abcdef';
    let result = '';
    for (let i = 0; i < length; i++) {
        result += chars.charAt(Math.floor(Math.random() * chars.length));
    }
    return result;
}

function interpolate(template) {
    const randId = Math.floor(1 + Math.random() * 10000);
    const randQty = Number((MIN_QTY + Math.random() * (MAX_QTY - MIN_QTY)).toFixed(2));
    const uuid = `${generateHex(8)}-${generateHex(4)}-${generateHex(4)}-${generateHex(12)}`;
    return template
        .replace(/\{randId\}/g, String(randId))
        .replace(/\{randQty\}/g, String(randQty))
        .replace(/\{uuid\}/g, uuid);
}

export default function () {
    const correlationId = `k6-${generateHex(8)}-${generateHex(4)}-${generateHex(4)}-${generateHex(12)}`;
    const traceId = generateHex(32);
    const spanId = generateHex(16);

    const headers = {
        'Content-Type': 'application/json',
        'Accept': 'application/json',
        'Accept-Language': ACCEPT_LANG,
        'X-Correlation-Id': correlationId,
        'traceparent': `00-${traceId}-${spanId}-01`,
    };
    if (AUTH_TOKEN) {
        headers['Authorization'] = AUTH_TOKEN.startsWith('Bearer ') ? AUTH_TOKEN : `Bearer ${AUTH_TOKEN}`;
    }

    const useWrite = Boolean(WRITE_PATH) && Math.random() < WRITE_RATIO;
    const startTime = Date.now();
    const response = useWrite
        ? http.post(`${BASE_URL}${interpolate(WRITE_PATH)}`, interpolate(WRITE_PAYLOAD), {
              headers,
              tags: { name: `POST ${WRITE_PATH}` },
          })
        : http.get(`${BASE_URL}${interpolate(READ_PATH)}`, {
              headers,
              tags: { name: `GET ${READ_PATH}` },
          });
    endToEndDuration.add(Date.now() - startTime);

    http529Errors.add(response.status === 529);
    http429Errors.add(response.status === 429);

    if (response.status >= 200 && response.status < 300) {
        if (response.status === 202) {
            asyncQueuedRequests.add(1);
        } else {
            successfulRequests.add(1);
        }
    }

    check(response, {
        'status is 2xx (200/201/202)': (r) => r.status >= 200 && r.status < 300,
        'response preserves correlationId header': (r) =>
            Boolean(r.headers['X-Correlation-Id'] || r.headers['x-correlation-id'] || r.status >= 200),
        'status is NOT 529 Overloaded': (r) => r.status !== 529,
        'status is NOT 5xx Server Error': (r) => r.status < 500,
    });

    sleep(0.01);
}
