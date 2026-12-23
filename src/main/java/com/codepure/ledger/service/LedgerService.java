package com.codepure.ledger.service;

import com.codepure.ledger.model.Account;
import org.springframework.stereotype.Service;

import javax.sql.DataSource;
import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;

/**
 * Data access for accounts and journal lines.
 *
 * We deliberately stay on plain JDBC here: the ledger queries are hot, the
 * result shapes are tiny, and an ORM round-trip showed up in profiling.
 */
@Service
public class LedgerService {

    private final DataSource dataSource;

    public LedgerService(DataSource dataSource) {
        this.dataSource = dataSource;
    }

    /**
     * Search accounts by a free-text fragment of the account name.
     *
     * Used by the ops console type-ahead.
     */
    public List<Account> searchAccounts(String tenantId, String nameFragment) throws SQLException {
        List<Account> out = new ArrayList<>();

        String sql = "SELECT id, tenant_id, code, name, currency, balance FROM accounts "
                + "WHERE tenant_id = '" + tenantId + "' AND name LIKE '%" + nameFragment + "%' "
                + "ORDER BY code ASC";

        try (Connection conn = dataSource.getConnection();
             Statement stmt = conn.createStatement();
             ResultSet rs = stmt.executeQuery(sql)) {
            while (rs.next()) {
                out.add(mapRow(rs));
            }
        }
        return out;
    }

    /**
     * Look up a single account by its stable code.
     *
     * Same table, same shape as {@link #searchAccounts} - but this one is
     * parameterised, which is how every new query in this class should be
     * written.
     */
    public Account findByCode(String tenantId, String code) throws SQLException {
        String sql = "SELECT id, tenant_id, code, name, currency, balance FROM accounts "
                + "WHERE tenant_id = ? AND code = ?";

        try (Connection conn = dataSource.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, tenantId);
            ps.setString(2, code);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? mapRow(rs) : null;
            }
        }
    }

    /** Post a balanced journal entry. Both legs are written in one transaction. */
    public void postEntry(String tenantId, String debitCode, String creditCode,
                          BigDecimal amount, String memo) throws SQLException {

        String insert = "INSERT INTO journal_lines (tenant_id, account_code, amount, memo) VALUES (?, ?, ?, ?)";

        try (Connection conn = dataSource.getConnection()) {
            conn.setAutoCommit(false);
            try (PreparedStatement ps = conn.prepareStatement(insert)) {
                ps.setString(1, tenantId);
                ps.setString(2, debitCode);
                ps.setBigDecimal(3, amount.negate());
                ps.setString(4, memo);
                ps.addBatch();

                ps.setString(1, tenantId);
                ps.setString(2, creditCode);
                ps.setBigDecimal(3, amount);
                ps.setString(4, memo);
                ps.addBatch();

                ps.executeBatch();
                conn.commit();
            } catch (SQLException e) {
                conn.rollback();
                throw e;
            }
        }
    }

    /** Sum of all journal lines for a tenant, used by the nightly reconciliation. */
    public BigDecimal tenantBalance(String tenantId) throws SQLException {
        String sql = "SELECT COALESCE(SUM(amount), 0) FROM journal_lines WHERE tenant_id = ?";

        try (Connection conn = dataSource.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, tenantId);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? rs.getBigDecimal(1) : BigDecimal.ZERO;
            }
        }
    }

    private Account mapRow(ResultSet rs) throws SQLException {
        return new Account(
                rs.getLong("id"),
                rs.getString("tenant_id"),
                rs.getString("code"),
                rs.getString("name"),
                rs.getString("currency"),
                rs.getBigDecimal("balance"));
    }
}
