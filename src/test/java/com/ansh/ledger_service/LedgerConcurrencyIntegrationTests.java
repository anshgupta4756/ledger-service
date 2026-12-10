package com.ansh.ledger_service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.ansh.ledger_service.api.dto.AccountResponse;
import com.ansh.ledger_service.api.dto.AuthRequest;
import com.ansh.ledger_service.api.dto.AuthResponse;
import com.ansh.ledger_service.api.dto.CreateAccountRequest;
import com.ansh.ledger_service.api.dto.ConcurrencyDemoRequest;
import com.ansh.ledger_service.api.dto.ConcurrencyDemoResponse;
import com.ansh.ledger_service.api.dto.DepositRequest;
import com.ansh.ledger_service.api.dto.PaymentWebhookResponse;
import com.ansh.ledger_service.api.dto.TransactionResponse;
import com.ansh.ledger_service.api.dto.TransferRequest;
import com.ansh.ledger_service.error.InsufficientFundsException;
import org.springframework.amqp.AmqpRejectAndDontRequeueException;
import com.ansh.ledger_service.messaging.LedgerEventConsumer;
import com.ansh.ledger_service.service.AccountService;
import com.ansh.ledger_service.service.AuditService;
import com.ansh.ledger_service.service.AuthService;
import com.ansh.ledger_service.service.IdempotentLedgerService;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.nio.charset.StandardCharsets;
import java.util.HexFormat;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.core.MessageProperties;
import org.awaitility.Awaitility;
import java.time.Duration;
import tools.jackson.databind.json.JsonMapper;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.containers.wait.strategy.Wait;

@Testcontainers
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_CLASS)
class LedgerConcurrencyIntegrationTests {

	@Container
	static final PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:16")
			.withDatabaseName("ledger")
			.withUsername("ledger")
			.withPassword("ledger");

	@Container
	static final GenericContainer<?> rabbit = new GenericContainer<>("rabbitmq:4-management")
			.withEnv("RABBITMQ_DEFAULT_USER", "ledger")
			.withEnv("RABBITMQ_DEFAULT_PASS", "ledger")
			.withExposedPorts(5672)
			.waitingFor(Wait.forListeningPort());

	@DynamicPropertySource
	static void configureServices(DynamicPropertyRegistry registry) {
		registry.add("spring.datasource.url", postgres::getJdbcUrl);
		registry.add("spring.datasource.username", postgres::getUsername);
		registry.add("spring.datasource.password", postgres::getPassword);
		registry.add("spring.rabbitmq.host", rabbit::getHost);
		registry.add("spring.rabbitmq.port", () -> rabbit.getMappedPort(5672));
		registry.add("spring.rabbitmq.username", () -> "ledger");
		registry.add("spring.rabbitmq.password", () -> "ledger");
		registry.add("ledger.webhook.secret", () -> "integration-webhook-secret");
		registry.add("ledger.jwt.secret",
				() -> "bGVkZ2VyLWRldmVsb3BtZW50LWtleS1mb3ItbG9jYWwtb25seS0zMi1ieXRlcyE=");
	}

	@Autowired
	private AuthService authService;

	@Autowired
	private AccountService accountService;

	@Autowired
	private IdempotentLedgerService ledgerService;

	@Autowired
	private AuditService auditService;

	@Autowired
	private JdbcTemplate jdbcTemplate;

	@Autowired
	private JsonMapper jsonMapper;

	@Autowired
	private LedgerEventConsumer eventConsumer;

	@LocalServerPort
	private int port;

	private final HttpClient httpClient = HttpClient.newHttpClient();

	@Test
	void concurrentTransfersNeverOverdrawAndKeepLedgerBalanced() throws Exception {
		long ownerId = createUser().userId();
		AccountResponse source = createAccount(ownerId, "source");
		AccountResponse destination = createAccount(ownerId, "destination");
		ledgerService.deposit(ownerId, UUID.randomUUID().toString(), new DepositRequest(source.id(), 5_000));

		int transferCount = 100;
		ExecutorService executor = Executors.newFixedThreadPool(transferCount);
		CountDownLatch ready = new CountDownLatch(transferCount);
		CountDownLatch start = new CountDownLatch(1);
		List<Future<Boolean>> transfers = new ArrayList<>(transferCount);
		try {
			for (int index = 0; index < transferCount; index++) {
				transfers.add(executor.submit(() -> {
					ready.countDown();
					start.await();
					try {
						ledgerService.transfer(ownerId, UUID.randomUUID().toString(),
								new TransferRequest(source.id(), destination.id(), 1_000));
						return true;
					} catch (InsufficientFundsException exception) {
						return false;
					}
				}));
			}
			assertTrue(ready.await(20, TimeUnit.SECONDS));
			start.countDown();
			int succeeded = 0;
			for (Future<Boolean> transfer : transfers) {
				if (transfer.get(45, TimeUnit.SECONDS)) {
					succeeded++;
				}
			}

			assertEquals(5, succeeded);
			assertEquals(0, accountService.get(source.id(), ownerId).balance());
			assertEquals(5_000, accountService.get(destination.id(), ownerId).balance());
			var audit = auditService.audit(ownerId);
			assertTrue(audit.debitsEqualCredits());
			assertEquals(audit.totalDebits(), audit.totalCredits());
			assertTrue(audit.balanceDiscrepancies().isEmpty());
		} finally {
			start.countDown();
			executor.shutdownNow();
		}
	}

	@Test
	void concurrentDuplicateIdempotencyKeyMovesMoneyOnlyOnce() throws Exception {
		long ownerId = createUser().userId();
		AccountResponse account = createAccount(ownerId, "idempotent");
		String key = "concurrent-" + UUID.randomUUID();
		DepositRequest request = new DepositRequest(account.id(), 7_500);

		int requestCount = 20;
		ExecutorService executor = Executors.newFixedThreadPool(requestCount);
		CountDownLatch ready = new CountDownLatch(requestCount);
		CountDownLatch start = new CountDownLatch(1);
		List<Future<Long>> responses = new ArrayList<>(requestCount);
		try {
			for (int index = 0; index < requestCount; index++) {
				responses.add(executor.submit(() -> {
					ready.countDown();
					start.await();
					return ledgerService.deposit(ownerId, key, request).body().id();
				}));
			}
			assertTrue(ready.await(20, TimeUnit.SECONDS));
			start.countDown();
			long transactionId = responses.getFirst().get(45, TimeUnit.SECONDS);
			for (Future<Long> response : responses) {
				assertEquals(transactionId, response.get(45, TimeUnit.SECONDS));
			}

			assertEquals(7_500, accountService.get(account.id(), ownerId).balance());
			assertEquals(1, jdbcTemplate.queryForObject(
					"SELECT COUNT(*) FROM transactions WHERE to_account_id = ?", Integer.class, account.id()));
			assertEquals(1, jdbcTemplate.queryForObject(
					"SELECT COUNT(*) FROM outbox_events WHERE aggregate_id = ?", Integer.class, transactionId));
		} finally {
			start.countDown();
			executor.shutdownNow();
		}
	}

	@Test
	void restApiAuthenticatesUsersAndHidesOtherOwnersAccounts() throws Exception {
		HttpResponse<String> anonymousAccounts = request("GET", "/accounts", null, null, Map.of());
		assertEquals(401, anonymousAccounts.statusCode());
		assertTrue(anonymousAccounts.body().contains("\"message\""));

		AuthResponse owner = registerThroughApi();
		AuthResponse other = registerThroughApi();
		AccountResponse account = createAccountThroughApi(owner, "private");

		HttpResponse<String> foreignAccount = request(
				"GET", "/accounts/" + account.id(), other.token(), null, Map.of());
		assertEquals(404, foreignAccount.statusCode());
		assertTrue(foreignAccount.body().contains("\"message\""));

		HttpResponse<String> foreignDeposit = request(
				"POST",
				"/deposits",
				other.token(),
				jsonMapper.writeValueAsString(new DepositRequest(account.id(), 100)),
				Map.of("Idempotency-Key", UUID.randomUUID().toString()));
		assertEquals(404, foreignDeposit.statusCode());

		HttpResponse<String> login = request(
				"POST",
				"/auth/login",
				null,
				jsonMapper.writeValueAsString(new AuthRequest(
						owner.email().toUpperCase(java.util.Locale.ROOT), "secure-test-password")),
				Map.of());
		assertEquals(200, login.statusCode());
		assertTrue(jsonMapper.readValue(login.body(), AuthResponse.class).token().length() > 20);

		HttpResponse<String> badLogin = request(
				"POST",
				"/auth/login",
				null,
				jsonMapper.writeValueAsString(new AuthRequest(owner.email(), "wrong-password")),
				Map.of());
		assertEquals(401, badLogin.statusCode());
	}

	@Test
	void readinessHealthIsPublicAndDoesNotExposeComponentDetails() throws Exception {
		HttpResponse<String> response = request(
				"GET", "/actuator/health/readiness", null, null, Map.of());

		assertEquals(200, response.statusCode());
		assertTrue(response.body().contains("\"status\":\"UP\""));
		assertFalse(response.body().contains("\"components\""));
	}

	@Test
	void transferEndpointRequiresIdempotencyAndReturnsConflictForChangedPayload() throws Exception {
		AuthResponse user = createUser();
		AccountResponse source = createAccount(user.userId(), "api-source");
		AccountResponse destination = createAccount(user.userId(), "api-destination");
		ledgerService.deposit(user.userId(), UUID.randomUUID().toString(), new DepositRequest(source.id(), 2_000));
		TransferRequest request = new TransferRequest(source.id(), destination.id(), 500);

		HttpResponse<String> missingKey = request(
				"POST", "/transfers", user.token(), jsonMapper.writeValueAsString(request), Map.of());
		assertEquals(400, missingKey.statusCode());
		assertTrue(missingKey.body().contains("\"message\""));

		String key = "api-" + UUID.randomUUID();
		Map<String, String> idempotencyHeader = Map.of("Idempotency-Key", key);
		HttpResponse<String> first = request(
				"POST", "/transfers", user.token(), jsonMapper.writeValueAsString(request), idempotencyHeader);
		HttpResponse<String> replay = request(
				"POST", "/transfers", user.token(), jsonMapper.writeValueAsString(request), idempotencyHeader);
		assertEquals(201, first.statusCode());
		assertEquals(
				jsonMapper.readValue(first.body(), TransactionResponse.class).id(),
				jsonMapper.readValue(replay.body(), TransactionResponse.class).id());

		HttpResponse<String> conflict = request(
				"POST",
				"/transfers",
				user.token(),
				jsonMapper.writeValueAsString(new TransferRequest(source.id(), destination.id(), 600)),
				idempotencyHeader);
		assertEquals(409, conflict.statusCode());
		assertEquals(1_500, accountService.get(source.id(), user.userId()).balance());

		HttpResponse<String> demo = request(
				"POST",
				"/demo/concurrency",
				user.token(),
				jsonMapper.writeValueAsString(
						new ConcurrencyDemoRequest(source.id(), destination.id(), 500, 4)),
				Map.of());
		ConcurrencyDemoResponse demoResponse = jsonMapper.readValue(demo.body(), ConcurrencyDemoResponse.class);
		assertEquals(200, demo.statusCode());
		assertEquals(3, demoResponse.succeeded());
		assertEquals(1, demoResponse.rejected());
		assertEquals(0, demoResponse.failed());
		assertTrue(demoResponse.audit().debitsEqualCredits());

		HttpResponse<String> insufficientFunds = request(
				"POST",
				"/transfers",
				user.token(),
				jsonMapper.writeValueAsString(new TransferRequest(source.id(), destination.id(), 1)),
				Map.of("Idempotency-Key", UUID.randomUUID().toString()));
		assertEquals(422, insufficientFunds.statusCode());
		assertTrue(insufficientFunds.body().contains("\"message\""));

		HttpResponse<String> excessiveDemoCount = request(
				"POST",
				"/demo/concurrency",
				user.token(),
				jsonMapper.writeValueAsString(
						new ConcurrencyDemoRequest(source.id(), destination.id(), 100, 501)),
				Map.of());
		assertEquals(400, excessiveDemoCount.statusCode());
	}

	@Test
	void webhookChecksSignatureAndReplaysEventsWithoutMovingMoneyTwice() throws Exception {
		AuthResponse user = createUser();
		AccountResponse account = createAccount(user.userId(), "webhook");
		String eventId = "event-" + UUID.randomUUID();
		String body = "{\"eventId\":\"" + eventId + "\",\"accountId\":" + account.id()
				+ ",\"amount\":1200,\"status\":\"SUCCEEDED\"}";

		HttpResponse<String> invalidSignature = request(
				"POST", "/webhooks/payments", null, body, Map.of("X-Signature", "invalid"));
		assertEquals(401, invalidSignature.statusCode());

		HttpResponse<String> first = request(
				"POST", "/webhooks/payments", null, body, Map.of("X-Signature", sign(body)));
		HttpResponse<String> replay = request(
				"POST", "/webhooks/payments", null, body, Map.of("X-Signature", sign(body)));
		assertEquals(200, first.statusCode());
		assertEquals(
				jsonMapper.readValue(first.body(), PaymentWebhookResponse.class).transaction().id(),
				jsonMapper.readValue(replay.body(), PaymentWebhookResponse.class).transaction().id());

		String changedBody = body.replace("\"amount\":1200", "\"amount\":1201");
		HttpResponse<String> conflict = request(
				"POST", "/webhooks/payments", null, changedBody, Map.of("X-Signature", sign(changedBody)));
		assertEquals(409, conflict.statusCode());
		assertEquals(1_200, accountService.get(account.id(), user.userId()).balance());

		String invalidBody = "{\"eventId\":\"\",\"accountId\":" + account.id()
				+ ",\"amount\":10,\"status\":\"SUCCEEDED\"}";
		HttpResponse<String> invalidPayload = request(
				"POST", "/webhooks/payments", null, invalidBody, Map.of("X-Signature", sign(invalidBody)));
		assertEquals(400, invalidPayload.statusCode());

		HttpResponse<String> nullPayload = request(
				"POST", "/webhooks/payments", null, "null", Map.of("X-Signature", sign("null")));
		assertEquals(400, nullPayload.statusCode());
	}

	@Test
	void outboxPublishesWithConfirmAndConsumerDeduplicatesRedelivery() {
		long ownerId = createUser().userId();
		AccountResponse account = createAccount(ownerId, "outbox");
		TransactionResponse transaction = ledgerService.deposit(
				ownerId, UUID.randomUUID().toString(), new DepositRequest(account.id(), 900)).body();
		Long eventId = jdbcTemplate.queryForObject(
				"SELECT id FROM outbox_events WHERE aggregate_id = ?", Long.class, transaction.id());
		assertNotNull(eventId);

		Awaitility.await().atMost(Duration.ofSeconds(15)).untilAsserted(() -> {
			Integer processed = jdbcTemplate.queryForObject(
					"SELECT COUNT(*) FROM processed_outbox_events WHERE event_id = ?",
					Integer.class,
					eventId);
			Integer published = jdbcTemplate.queryForObject(
					"SELECT COUNT(*) FROM outbox_events WHERE id = ? AND published_at IS NOT NULL",
					Integer.class,
					eventId);
			assertEquals(1, processed);
			assertEquals(1, published);
		});
		String payload = jdbcTemplate.queryForObject(
				"SELECT payload::text FROM outbox_events WHERE id = ?", String.class, eventId);
		MessageProperties properties = new MessageProperties();
		properties.setMessageId(Long.toString(eventId));
		Message redelivery = new Message(payload.getBytes(StandardCharsets.UTF_8), properties);

		eventConsumer.consume(redelivery);
		eventConsumer.consume(redelivery);
		assertEquals(1, jdbcTemplate.queryForObject(
				"SELECT COUNT(*) FROM processed_outbox_events WHERE event_id = ?",
				Integer.class,
				eventId));
	}

	@Test
	void malformedOutboxMessageIdsAreRejectedWithoutRequeue() {
		MessageProperties properties = new MessageProperties();
		properties.setMessageId("not-a-number");
		Message malformed = new Message("{}".getBytes(StandardCharsets.UTF_8), properties);

		assertThrows(AmqpRejectAndDontRequeueException.class, () -> eventConsumer.consume(malformed));
	}

	private AuthResponse createUser() {
		String email = UUID.randomUUID() + "@ledger.test";
		return authService.register(new AuthRequest(email, "secure-test-password"));
	}

	private AccountResponse createAccount(long ownerId, String name) {
		return accountService.create(new CreateAccountRequest(name + "-" + UUID.randomUUID()), ownerId);
	}

	private AuthResponse registerThroughApi() throws Exception {
		HttpResponse<String> response = request(
				"POST",
				"/auth/register",
				null,
				jsonMapper.writeValueAsString(new AuthRequest(
						UUID.randomUUID() + "@api.ledger.test", "secure-test-password")),
				Map.of());
		assertEquals(201, response.statusCode());
		return jsonMapper.readValue(response.body(), AuthResponse.class);
	}

	private AccountResponse createAccountThroughApi(AuthResponse owner, String name) throws Exception {
		HttpResponse<String> response = request(
				"POST",
				"/accounts",
				owner.token(),
				jsonMapper.writeValueAsString(new CreateAccountRequest(name)),
				Map.of());
		assertEquals(201, response.statusCode());
		return jsonMapper.readValue(response.body(), AccountResponse.class);
	}

	private HttpResponse<String> request(
			String method,
			String path,
			String token,
			String body,
			Map<String, String> headers) throws Exception {
		HttpRequest.Builder builder = HttpRequest.newBuilder(URI.create("http://localhost:" + port + path))
				.header("Accept", MediaType.APPLICATION_JSON_VALUE);
		if (token != null) {
			builder.header("Authorization", "Bearer " + token);
		}
		headers.forEach(builder::header);
		HttpRequest.BodyPublisher publisher = body == null
				? HttpRequest.BodyPublishers.noBody()
				: HttpRequest.BodyPublishers.ofString(body, StandardCharsets.UTF_8);
		if (body != null) {
			builder.header("Content-Type", MediaType.APPLICATION_JSON_VALUE);
		}
		return httpClient.send(
				builder.method(method, publisher).build(),
				HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
	}

	private String sign(String body) throws Exception {
		Mac mac = Mac.getInstance("HmacSHA256");
		mac.init(new SecretKeySpec(
				"integration-webhook-secret".getBytes(StandardCharsets.UTF_8),
				"HmacSHA256"));
		return HexFormat.of().formatHex(mac.doFinal(body.getBytes(StandardCharsets.UTF_8)));
	}
}
