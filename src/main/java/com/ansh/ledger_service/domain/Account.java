package com.ansh.ledger_service.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.time.Instant;

@Entity
@Table(name = "accounts")
public class Account {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@Column(nullable = false, length = 120)
	private String name;

	@Enumerated(EnumType.STRING)
	@Column(name = "account_type", nullable = false, length = 20)
	private AccountType type;

	@Column(nullable = false)
	private long balance;

	@Version
	@Column(nullable = false)
	private long version;

	@Column(name = "created_at", nullable = false)
	private Instant createdAt;

	@ManyToOne(fetch = FetchType.LAZY)
	@JoinColumn(name = "user_id")
	private AppUser owner;

	protected Account() {
	}

	public Account(String name, AccountType type, long balance, Instant createdAt) {
		this.name = name;
		this.type = type;
		this.balance = balance;
		this.createdAt = createdAt;
	}

	public Account(String name, AccountType type, long balance, Instant createdAt, AppUser owner) {
		this(name, type, balance, createdAt);
		this.owner = owner;
	}

	public Long getId() {
		return id;
	}

	public String getName() {
		return name;
	}

	public AccountType getType() {
		return type;
	}

	public long getBalance() {
		return balance;
	}

	public Instant getCreatedAt() {
		return createdAt;
	}

	public void debit(long amount) {
		this.balance = Math.subtractExact(this.balance, amount);
	}

	public void credit(long amount) {
		this.balance = Math.addExact(this.balance, amount);
	}
}
