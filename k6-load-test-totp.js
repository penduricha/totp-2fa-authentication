import http from 'k6/http';
import { check, sleep } from 'k6';
import { Counter, Rate, Trend } from 'k6/metrics';

// Custom metrics to evaluate MariaDB and Redis latency impact
export const totpVerifyDuration = new Trend('totp_verify_duration_ms');
export const totpVerifySuccess = new Rate('totp_verify_success_rate');
export const replayBlockedRate = new Rate('totp_replay_blocked_rate');
export const rateLimitHitRate = new Rate('totp_rate_limit_hit_rate');

export const options = {
  stages: [
    { duration: '30s', target: 100 },  // Ramp up to 100 VUs
    { duration: '1m',  target: 500 },  // Ramp up to 500 VUs
    { duration: '2m',  target: 1000 }, // Peak load: 1,000 VUs simulating concurrent TOTP verification
    { duration: '1m',  target: 500 },  // Scale down to 500 VUs
    { duration: '30s', target: 0 },    // Ramp down to 0
  ],
  thresholds: {
    http_req_failed: ['rate<0.01'],              // Less than 1% errors allowed
    http_req_duration: ['p(95)<300', 'p(99)<500'],// 95% of requests under 300ms, 99% under 500ms
    totp_verify_duration_ms: ['p(95)<250'],       // Custom TOTP verify endpoint latency threshold
    totp_verify_success_rate: ['rate>0.98'],     // >98% success rate
  },
};

const BASE_URL = __ENV.BASE_URL || 'http://localhost:8081';

export default function () {
  // Test User credentials (pre-configured with TOTP active)
  const payload = JSON.stringify({
    username: 'admin_test',
    password: 'Password123!',
    totpCode: '123456', // Simulated code
  });

  const params = {
    headers: {
      'Content-Type': 'application/json',
      'User-Agent': 'k6-LoadTest-Runner/1.0',
    },
  };

  const start = Date.now();
  const res = http.post(`${BASE_URL}/api/web/auth/login-2fa`, payload, params);
  const latency = Date.now() - start;

  totpVerifyDuration.add(latency);

  // Check responses
  const isSuccess = check(res, {
    'status is 200 or 401 or 429': (r) => [200, 401, 429].includes(r.status),
    'latency is under 500ms': (r) => r.timings.duration < 500,
  });

  if (res.status === 200) {
    totpVerifySuccess.add(1);
  } else if (res.status === 429) {
    rateLimitHitRate.add(1);
  } else {
    totpVerifySuccess.add(0);
  }

  sleep(1);
}
