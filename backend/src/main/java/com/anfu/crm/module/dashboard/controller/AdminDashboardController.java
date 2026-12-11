package com.anfu.crm.module.dashboard.controller;

import com.anfu.crm.common.api.ApiResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;

@RestController
@RequestMapping("/api/admin/dashboard")
@RequiredArgsConstructor
public class AdminDashboardController {

    private final JdbcTemplate jdbcTemplate;

    @GetMapping
    public ApiResponse<AdminDashboard> dashboard() {
        Metrics metrics = jdbcTemplate.queryForObject("""
                SELECT
                  (SELECT COALESCE(SUM(total_amount), 0) FROM contract WHERE status = 'ACTIVE') AS signed_amount,
                  (SELECT COUNT(*) FROM customer WHERE status = 'SIGNED') AS signed_customers,
                  (SELECT COUNT(*) FROM customer WHERE status = 'FOLLOWING') AS following_customers,
                  (SELECT COUNT(*) FROM quote WHERE status IN ('DRAFT', 'SENT')) AS pending_quotes,
                  (SELECT COUNT(*) FROM quote) AS total_quotes,
                  (SELECT COUNT(*) FROM contract WHERE status IN ('PENDING_CUSTOMER', 'PENDING_SALES')) AS pending_contracts
                """, (rs, rowNum) -> new Metrics(
                rs.getBigDecimal("signed_amount"), rs.getLong("signed_customers"),
                rs.getLong("following_customers"), rs.getLong("pending_quotes"),
                rs.getLong("total_quotes"), rs.getLong("pending_contracts")));

        List<SalesPerformance> performance = jdbcTemplate.query("""
                SELECT u.id, u.name, COUNT(c.id) AS contract_count, COALESCE(SUM(c.total_amount), 0) AS amount
                FROM sys_user u
                LEFT JOIN contract c ON c.owner_id = u.id AND c.status = 'ACTIVE'
                WHERE (u.role = 'SALES' AND u.status = 'ACTIVE')
                   OR EXISTS (SELECT 1 FROM contract ac WHERE ac.owner_id = u.id AND ac.status = 'ACTIVE')
                GROUP BY u.id, u.name
                ORDER BY amount DESC, u.id ASC
                """, (rs, rowNum) -> new SalesPerformance(rs.getLong("id"), rs.getString("name"),
                rs.getLong("contract_count"), rs.getBigDecimal("amount"), BigDecimal.ZERO));
        BigDecimal total = metrics.signedAmount();
        performance = performance.stream().map(item -> new SalesPerformance(item.ownerId(), item.ownerName(),
                item.contractCount(), item.amount(), total.signum() == 0 ? BigDecimal.ZERO
                : item.amount().multiply(BigDecimal.valueOf(100)).divide(total, 2, RoundingMode.HALF_UP))).toList();
        return ApiResponse.ok(new AdminDashboard(metrics, performance));
    }

    public record Metrics(BigDecimal signedAmount, long signedCustomers, long followingCustomers,
                          long pendingQuotes, long totalQuotes, long pendingContracts) {
    }

    public record SalesPerformance(Long ownerId, String ownerName, long contractCount,
                                   BigDecimal amount, BigDecimal percentage) {
    }

    public record AdminDashboard(Metrics metrics, List<SalesPerformance> performance) {
    }
}
