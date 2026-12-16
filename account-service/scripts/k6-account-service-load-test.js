import http from 'k6/http';
import { check, sleep } from 'k6';
import { Rate, Trend, Counter } from 'k6/metrics';

/**
 * Grafana k6 Load Test Harness for account-service (:8081)
 *
 * Default SLA Targets (from docs/PROJECT_CHARTER.md):
 *   - Throughput : 100 RPS
 *   - P95 Latency: < 150 ms
 *   - P99 Latency: < 250 ms
 *   - Error Rate : < 0.1%
 *
 * Supports comma-separated ACCOUNT_NUMBERS pool (or single ACCOUNT_NUMBER) to avoid
 * single-row optimistic-lock contention under high concurrency.
 */

export const http529Errors = new Rate('http_529_errors');
export const http429Errors = new Rate('http_429_errors');
export const successfulRequests = new Counter('successful_requests');
export const endToEndDuration = new Trend('end_to_end_duration_ms', true);

const BASE_URL = __ENV.BASE_URL || 'http://localhost:8081';
const ACCOUNT_POOL = (__ENV.ACCOUNT_NUMBERS || __ENV.ACCOUNT_NUMBER || '')
    .split(',')
    .map((s) => s.trim())
    .filter(Boolean);
const WRITE_RATIO = parseFloat(__ENV.WRITE_RATIO || '0.20');
const TARGET_RPS = parseInt(__ENV.TARGET_RPS || '100', 10);
const P95_MS = parseInt(__ENV.P95_MS || '150', 10);
const P99_MS = parseInt(__ENV.P99_MS || '250', 10);

export const options = {
    scenarios: {
        sustained_throughput: {
            executor: 'ramping-arrival-rate',
            startRate: Math.max(1, Math.floor(TARGET_RPS * 0.2)),
            timeUnit: '1s',
            preAllocatedVUs: Math.min(500, Math.max(50, Math.floor(TARGET_RPS * 0.5))),
            maxVUs: Math.max(300, TARGET_RPS * 4),
            stages: [
                { target: Math.max(1, Math.floor(TARGET_RPS * 0.5)), duration: __ENV.STAGE_WARMUP || '15s' },
                { target: TARGET_RPS, duration: __ENV.STAGE_RAMP || '30s' },
                { target: TARGET_RPS, duration: __ENV.STAGE_SUSTAIN || '1m' },
                { target: Math.floor(TARGET_RPS * 1.2), duration: __ENV.STAGE_BURST || '20s' },
                { target: 0, duration: __ENV.STAGE_DOWN || '15s' },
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

function pickAccount(vuIter) {
    if (ACCOUNT_POOL.length === 0) return '';
    return ACCOUNT_POOL[vuIter % ACCOUNT_POOL.length];
}

export default function () {
    const correlationId = `k6-acct-${generateHex(8)}-${generateHex(4)}-${generateHex(12)}`;
    const traceId = generateHex(32);
    const spanId = generateHex(16);

    const headers = {
        'Content-Type': 'application/json',
        'Accept': 'application/json',
        'X-Correlation-Id': correlationId,
        'traceparent': `00-${traceId}-${spanId}-01`,
    };

    const accountNumber = pickAccount(__VU + __ITER);
    const roll = Math.random();
    const startTime = Date.now();
    let response;

    if (accountNumber && roll < WRITE_RATIO) {
        const payload = JSON.stringify({
            txnType: 'CREDIT',
            amount: Number((10 + Math.random() * 500).toFixed(2)),
            channel: 'API',
            description: 'k6 load test deposit',
            transactionRef: `K6-${generateHex(12)}`,
        });
        response = http.post(`${BASE_URL}/api/v1/accounts/${accountNumber}/transactions`, payload, {
            headers,
            tags: { name: 'POST /api/v1/accounts/{accountNumber}/transactions' },
        });
    } else if (accountNumber && roll < WRITE_RATIO + 0.45) {
        response = http.get(`${BASE_URL}/api/v1/accounts/${accountNumber}/validation`, {
            headers,
            tags: { name: 'GET /api/v1/accounts/{accountNumber}/validation' },
        });
    } else {
        response = http.get(`${BASE_URL}/api/v1/accounts?page=0&size=10`, {
            headers,
            tags: { name: 'GET /api/v1/accounts' },
        });
    }
    endToEndDuration.add(Date.now() - startTime);

    http529Errors.add(response.status === 529);
    http429Errors.add(response.status === 429);
    if (response.status >= 200 && response.status < 300) {
        successfulRequests.add(1);
    }

    check(response, {
        'status is 2xx': (r) => r.status >= 200 && r.status < 300,
        'response returns X-Correlation-Id': (r) => Boolean(r.headers['X-Correlation-Id'] || r.headers['x-correlation-id']),
        'status is NOT 5xx': (r) => r.status < 500,
    });

    sleep(0.01);
}
