package com.codepure.ledger.controller;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Free-text search over transaction memos for the ops console.
 */
@RestController
@RequestMapping("/api/txn")
public class TxnSearchController {

    private final DataSource dataSource;

    public TxnSearchController(DataSource dataSource) {
        this.dataSource = dataSource;
    }

    @GetMapping("/search")
    public ResponseEntity<List<Map<String, Object>>> search(@RequestParam("memo") String memo) throws SQLException {
        String sql = "SELECT id, amount, memo FROM transactions WHERE memo LIKE ?";
        List<Map<String, Object>> out = new ArrayList<>();
        try (Connection c = dataSource.getConnection();
             PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setString(1, "%" + memo + "%");
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    Map<String, Object> row = new HashMap<>();
                    row.put("id", rs.getLong("id"));
                    row.put("amount", rs.getBigDecimal("amount"));
                    row.put("memo", rs.getString("memo"));
                    out.add(row);
                }
            }
        }
        return ResponseEntity.ok(out);
    }
}
