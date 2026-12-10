import { resolve } from "node:path";
import { pathToFileURL } from "node:url";

class ApiRequestError extends Error {
  constructor(status, message) {
    super(message);
    this.status = status;
  }
}

async function request(baseUrl, path, options = {}) {
  const headers = {};
  if (options.token) headers.Authorization = `Bearer ${options.token}`;
  if (options.idempotencyKey) headers["Idempotency-Key"] = options.idempotencyKey;
  if (options.body !== undefined) headers["Content-Type"] = "application/json";

  const response = await options.fetcher(`${baseUrl}${path}`, {
    method: options.method ?? "GET",
    headers,
    body: options.body === undefined ? undefined : JSON.stringify(options.body),
  });
  const payload = await response.json().catch(() => null);
  if (!response.ok) {
    throw new ApiRequestError(
      response.status,
      payload?.message ?? `${options.method ?? "GET"} ${path} failed (${response.status}).`,
    );
  }
  return payload;
}

export async function seedDemo({ apiBaseUrl, email, password, fetcher = fetch }) {
  if (!email?.trim() || !password) {
    throw new Error("Set DEMO_EMAIL and DEMO_PASSWORD before seeding demo data.");
  }

  const baseUrl = (apiBaseUrl || "http://localhost:8080").replace(/\/+$/, "");
  const credentials = { email: email.trim(), password };
  let auth;
  try {
    auth = await request(baseUrl, "/auth/register", {
      method: "POST",
      body: credentials,
      fetcher,
    });
  } catch (error) {
    if (!(error instanceof ApiRequestError) || error.status !== 409) throw error;
    auth = await request(baseUrl, "/auth/login", {
      method: "POST",
      body: credentials,
      fetcher,
    });
  }

  const token = auth?.token;
  if (!token || !Number.isInteger(auth.userId)) {
    throw new Error("Authentication response did not contain a user ID and token.");
  }

  const accountRequest = { token, fetcher };
  const accounts = await request(baseUrl, "/accounts", accountRequest);
  const checking = await findOrCreateAccount(baseUrl, accounts, "Demo Checking", accountRequest);
  const savings = await findOrCreateAccount(baseUrl, accounts, "Demo Savings", accountRequest);

  await request(baseUrl, "/deposits", {
    ...accountRequest,
    method: "POST",
    idempotencyKey: `demo-seed-deposit-${checking.id}`,
    body: { accountId: checking.id, amount: 5_000_000 },
  });
  await request(baseUrl, "/transfers", {
    ...accountRequest,
    method: "POST",
    idempotencyKey: `demo-seed-transfer-${checking.id}`,
    body: { fromAccountId: checking.id, toAccountId: savings.id, amount: 500_000 },
  });

  return { checkingAccountId: checking.id, savingsAccountId: savings.id };
}

async function findOrCreateAccount(baseUrl, accounts, name, options) {
  const existing = accounts.find((account) => account.name === name);
  if (existing) return existing;
  return request(baseUrl, "/accounts", {
    ...options,
    method: "POST",
    body: { name },
  });
}

async function main() {
  const result = await seedDemo({
    apiBaseUrl: process.env.API_BASE_URL,
    email: process.env.DEMO_EMAIL,
    password: process.env.DEMO_PASSWORD,
  });
  console.log(
    `Demo data is ready (checking account ${result.checkingAccountId}, savings account ${result.savingsAccountId}).`,
  );
}

const invokedPath = process.argv[1] ? pathToFileURL(resolve(process.argv[1])).href : null;
if (import.meta.url === invokedPath) {
  main().catch((error) => {
    console.error(error.message);
    process.exitCode = 1;
  });
}
