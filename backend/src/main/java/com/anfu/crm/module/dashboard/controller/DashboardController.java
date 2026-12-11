package com.anfu.crm.module.dashboard.controller;

import com.anfu.crm.common.api.ApiResponse;
import com.anfu.crm.security.AuthPrincipal;
import com.anfu.crm.security.SecurityUtils;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

@RestController
@RequestMapping("/api/mobile/dashboard")
@RequiredArgsConstructor
public class DashboardController {

    private final JdbcTemplate jdbcTemplate;

    @GetMapping("/summary")
    public ApiResponse<DashboardSummary> summary() {
        AuthPrincipal principal = SecurityUtils.current();
        boolean admin = principal.isAdmin();
        String ownerTodo = admin ? "" : " AND owner_id = ?";
        String ownerCustomer = admin ? "" : " AND owner_id = ?";

        String sql = """
                SELECT
                  (SELECT COUNT(*) FROM todo WHERE done = 0 AND CAST(due_at AS DATE) = ?%s) AS today_todo,
                  (SELECT COUNT(*) FROM todo WHERE done = 0 AND CAST(due_at AS DATE) = ?%s) AS tomorrow_todo,
                  (SELECT COUNT(*) FROM customer WHERE status = 'SIGNED'%s) AS signed_customers
                """.formatted(ownerTodo, ownerTodo, ownerCustomer);

        List<Object> args = new ArrayList<>();
        args.add(LocalDate.now());
        if (!admin) {
            args.add(principal.id());
        }
        args.add(LocalDate.now().plusDays(1));
        if (!admin) {
            args.add(principal.id());
        }
        if (!admin) {
            args.add(principal.id());
        }

        DashboardSummary summary = jdbcTemplate.queryForObject(sql, (rs, rowNum) -> new DashboardSummary(
                rs.getLong("today_todo"),
                rs.getLong("tomorrow_todo"),
                rs.getLong("signed_customers")
        ), args.toArray());
        return ApiResponse.ok(summary);
    }

    public record DashboardSummary(long todayTodo, long tomorrowTodo, long signedCustomers) {
    }
}
