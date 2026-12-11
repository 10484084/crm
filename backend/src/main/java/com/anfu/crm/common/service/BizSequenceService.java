package com.anfu.crm.common.service;

import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.List;

@Service
@RequiredArgsConstructor
public class BizSequenceService {
    private final JdbcTemplate jdbcTemplate;

    @Transactional(propagation = Propagation.REQUIRED)
    public synchronized String next(String prefix, int width) {
        String date = LocalDate.now().format(DateTimeFormatter.BASIC_ISO_DATE);
        List<Integer> values = jdbcTemplate.queryForList(
                "SELECT current_value FROM biz_sequence WHERE prefix = ? AND seq_date = ?",
                Integer.class, prefix, date);
        int next;
        if (values.isEmpty()) {
            next = 1;
            jdbcTemplate.update("INSERT INTO biz_sequence(prefix, seq_date, current_value) VALUES (?, ?, ?)",
                    prefix, date, next);
        } else {
            next = values.get(0) + 1;
            jdbcTemplate.update("UPDATE biz_sequence SET current_value = ? WHERE prefix = ? AND seq_date = ?",
                    next, prefix, date);
        }
        return prefix + date + String.format("%0" + width + "d", next);
    }
}
