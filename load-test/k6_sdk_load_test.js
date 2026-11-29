import http from 'k6/http';
import { check, sleep } from 'k6';

export const options = {
  stages: [
    { duration: '5s', target: 20 },
    { duration: '10s', target: 50 },
    { duration: '5s', target: 0 },
  ],
  thresholds: {
    http_req_duration: ['p(95)<50', 'p(99)<100'],
  },
};

const BASE_URL = __ENV.FLAGFORGE_URL || 'http://localhost:8080';
const API_KEY = __ENV.FLAGFORGE_API_KEY || 'ff_dev_sample_api_key_placeholder';

export default function () {
  const headers = {
    'Content-Type': 'application/json',
    'X-Environment-Key': API_KEY,
  };

  // 1. GET Snapshot with ETag
  const resSnapshot = http.get(`${BASE_URL}/api/v1/sdk/flags`, { headers });
  check(resSnapshot, {
    'snapshot status is 200 or 304': (r) => r.status === 200 || r.status === 304,
  });

  // 2. POST Single Flag Evaluation
  const payload = JSON.stringify({
    flagKey: 'new-checkout',
    userKey: `user-${__VU}-${__ITER}`,
    context: { tier: 'VIP', country: 'US' },
  });

  const resEval = http.post(`${BASE_URL}/api/v1/sdk/evaluate`, payload, { headers });
  check(resEval, {
    'evaluate status is 200 or 401': (r) => r.status === 200 || r.status === 401,
  });

  sleep(0.1);
}
