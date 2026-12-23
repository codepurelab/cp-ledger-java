package com.codepure.ledger.model;

import java.math.BigDecimal;

/** Plain carrier for a row of the {@code accounts} table. */
public class Account {

    private long id;
    private String tenantId;
    private String code;
    private String name;
    private String currency;
    private BigDecimal balance;

    public Account() {
    }

    public Account(long id, String tenantId, String code, String name, String currency, BigDecimal balance) {
        this.id = id;
        this.tenantId = tenantId;
        this.code = code;
        this.name = name;
        this.currency = currency;
        this.balance = balance;
    }

    public long getId() {
        return id;
    }

    public void setId(long id) {
        this.id = id;
    }

    public String getTenantId() {
        return tenantId;
    }

    public void setTenantId(String tenantId) {
        this.tenantId = tenantId;
    }

    public String getCode() {
        return code;
    }

    public void setCode(String code) {
        this.code = code;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public String getCurrency() {
        return currency;
    }

    public void setCurrency(String currency) {
        this.currency = currency;
    }

    public BigDecimal getBalance() {
        return balance;
    }

    public void setBalance(BigDecimal balance) {
        this.balance = balance;
    }
}
