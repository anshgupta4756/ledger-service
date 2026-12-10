import assert from "node:assert/strict";
import test from "node:test";
import { seedDemo } from "./seed-demo.mjs";

function createMockApi() {
  let registered = false;
  let nextAccountId = 1;
  const accounts = [];
  const transactions = new Map();
  const calls = [];

  const fetcher = async (url, options) => {
    const path = new URL(url).pathname;
    const method = options.method ?? "GET";
    const body = options.body ? JSON.parse(options.body) : undefined;
    calls.push({ path, method });

    if (path === "/auth/register" && method === "POST") {
      if (registered) return json({ message: "Already registered." }, 409);
      registered = true;
      return json({ userId: 7, token: "test-token" }, 201);
    }
    if (path === "/auth/login" && method === "POST") {
      return json({ userId: 7, token: "test-token" });
    }
    if (path === "/accounts" && method === "GET") return json(accounts);
    if (path === "/accounts" && method === "POST") {
      const account = { id: nextAccountId++, name: body.name };
      accounts.push(account);
      return json(account, 201);
    }
    if (["/deposits", "/transfers"].includes(path) && method === "POST") {
      const key = options.headers["Idempotency-Key"];
      if (!transactions.has(key)) transactions.set(key, body);
      return json({ id: transactions.size }, 201);
    }
    return json({ message: "Not found." }, 404);
  };

  return { fetcher, accounts, transactions, calls };
}

function json(body, status = 200) {
  return new Response(JSON.stringify(body), {
    status,
    headers: { "content-type": "application/json" },
  });
}

test("seeding is repeatable and does not duplicate accounts or money movements", async () => {
  const api = createMockApi();
  const input = {
    apiBaseUrl: "https://ledger.example.test/",
    email: "demo@example.test",
    password: "test-only-password",
    fetcher: api.fetcher,
  };

  const first = await seedDemo(input);
  const second = await seedDemo(input);

  assert.deepEqual(first, second);
  assert.equal(api.accounts.length, 2);
  assert.equal(api.transactions.size, 2);
  assert.equal(api.calls.filter((call) => call.path === "/auth/login").length, 1);
});

test("seeding refuses missing credentials without making a request", async () => {
  let requested = false;
  await assert.rejects(
    seedDemo({
      apiBaseUrl: "http://localhost:8080",
      fetcher: async () => {
        requested = true;
        return json({});
      },
    }),
    /Set DEMO_EMAIL and DEMO_PASSWORD/,
  );
  assert.equal(requested, false);
});
