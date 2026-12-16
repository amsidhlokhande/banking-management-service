import http from 'k6/http';
import { check, sleep } from 'k6';
import { Rate, Trend, Counter } from 'k6/metrics';

/**
 * Grafana k6 Load Test for loan-service (:8082)
 *
 * Supports comma-separated LOAN_NUMBERS and ACCOUNT_PAIRS ("ACC1:CUST1,ACC2:CUST2")
 * so every VU rotates across seeded records cleanly.
 */

export const http529Errors = new Rate('http_529_errors');
export const http429Errors = new Rate('http_429_errors');
export const successfulRequests = new Counter('successful_requests');
export const endToEndDuration = new Trend('end_to_end_duration_ms', true);

const BASE_URL = __ENV.BASE_URL || 'http://localhost:8082';
const LOAN_POOL = (__ENV.LOAN_NUMBERS || __ENV.LOAN_NUMBER || '')
    .split(',')
    .map((s) => s.trim())
    .filter(Boolean);
const PAIR_POOL = (__ENV.ACCOUNT_PAIRS || '')
    .split(',')
    .map((s) => s.trim())
    .filter(Boolean)
    .map((pair) => {
        const [accountNumber, customerId] = pair.split(':');
        return { accountNumber, customerId };
    });
const FALLBACK_ACCOUNT = __ENV.ACCOUNT_NUMBER || 'ACC-100001';
const FALLBACK_CUSTOMER = __ENV.CUSTOMER_ID || 'CUST-1001';
const WRITE_RATIO = parseFloat(__ENV.WRITE_RATIO || '0.15');
const ACCEPT_LANG = __ENV.ACCEPT_LANGUAGE || 'en';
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

function pickPair(idx) {
    if (PAIR_POOL.length > 0) return PAIR_POOL[idx % PAIR_POOL.length];
    return { accountNumber: FALLBACK_ACCOUNT, customerId: FALLBACK_CUSTOMER };
}

export default function () {
    const correlationId = `k6-loan-${generateHex(8)}-${generateHex(4)}-${generateHex(12)}`;
    const traceId = generateHex(32);
    const spanId = generateHex(16);

    const headers = {
        'Content-Type': 'application/json',
        'Accept': 'application/json',
        'Accept-Language': ACCEPT_LANG,
        'X-Correlation-Id': correlationId,
        'traceparent': `00-${traceId}-${spanId}-01`,
    };

    const idx = __VU + __ITER;
    const pair = pickPair(idx);
    const loanNumber = LOAN_POOL.length > 0 ? LOAN_POOL[idx % LOAN_POOL.length] : '';
    const roll = Math.random();
    const startTime = Date.now();
    let response;

    if (roll < WRITE_RATIO && __ENV.ENABLE_WRITE === 'true') {
        const payload = JSON.stringify({
            accountNumber: pair.accountNumber,
            customerId: pair.customerId,
            loanType: 'PERSONAL',
            principalAmount: Number((50000 + Math.random() * 150000).toFixed(2)),
            tenureMonths: 24,
        });
        response = http.post(`${BASE_URL}/api/v1/loans/apply`, payload, {
            headers,
            tags: { name: 'POST /api/v1/loans/apply' },
        });
    } else if (loanNumber && roll < WRITE_RATIO + 0.45) {
        response = http.get(`${BASE_URL}/api/v1/loans/${loanNumber}`, {
            headers,
            tags: { name: 'GET /api/v1/loans/{loanNumber}' },
        });
    } else {
        response = http.get(`${BASE_URL}/api/v1/loans/account/${pair.accountNumber}?page=0&size=20`, {
            headers,
            tags: { name: 'GET /api/v1/loans/account/{accountNumber}' },
        });
    }

    endToEndDuration.add(Date.now() - startTime);
    http529Errors.add(response.status === 529);
    http429Errors.add(response.status === 429);

    if (response.status >= 200 && response.status < 300) {
        successfulRequests.add(1);
    }

    check(response, {
        'status is 2xx (200/201)': (r) => r.status >= 200 && r.status < 300,
        'response preserves X-Correlation-Id': (r) =>
            Boolean(r.headers['X-Correlation-Id'] || r.headers['x-correlation-id']),
        'status is NOT 5xx': (r) => r.status < 500,
    });

    sleep(0.01);
}
