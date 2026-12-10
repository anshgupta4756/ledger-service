import http from "k6/http";
import { check } from "k6";

const apiBaseUrl = (__ENV.API_BASE_URL || "http://localhost:8080").replace(/\/+$/, "");
const demoEmail = __ENV.DEMO_EMAIL;
const demoPassword = __ENV.DEMO_PASSWORD;

export const options = {
  vus: Number(__ENV.VUS || 5),
  duration: __ENV.DURATION || "30s",
};

export function setup() {
  if (!demoEmail || !demoPassword) {
    throw new Error("Set DEMO_EMAIL and DEMO_PASSWORD to use the read-only load test.");
  }

  const login = http.post(
    `${apiBaseUrl}/auth/login`,
    JSON.stringify({ email: demoEmail, password: demoPassword }),
    { headers: { "Content-Type": "application/json" } },
  );
  if (!check(login, { "login succeeds": (response) => response.status === 200 })) {
    throw new Error(`Demo login failed with HTTP ${login.status}.`);
  }

  const token = login.json("token");
  const headers = { Authorization: `Bearer ${token}` };
  const accountsResponse = http.get(`${apiBaseUrl}/accounts`, { headers });
  if (!check(accountsResponse, { "account list succeeds": (response) => response.status === 200 })) {
    throw new Error(`Loading demo accounts failed with HTTP ${accountsResponse.status}.`);
  }

  const accounts = accountsResponse.json();
  if (!Array.isArray(accounts) || accounts.length === 0) {
    throw new Error("The demo user has no accounts. Run scripts/seed-demo.mjs first.");
  }
  return { token, accountId: accounts[0].id };
}

export default function ({ token, accountId }) {
  const headers = { Authorization: `Bearer ${token}` };
  const accounts = http.get(`${apiBaseUrl}/accounts`, { headers });
  check(accounts, { "GET /accounts returns 200": (response) => response.status === 200 });

  const ledger = http.get(
    `${apiBaseUrl}/accounts/${accountId}/ledger?page=0&size=20`,
    { headers },
  );
  check(ledger, { "GET account ledger returns 200": (response) => response.status === 200 });
}
