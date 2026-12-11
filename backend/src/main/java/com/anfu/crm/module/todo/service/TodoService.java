package com.anfu.crm.module.todo.service;

import com.anfu.crm.common.error.BizException;
import com.anfu.crm.common.error.ErrorCode;
import com.anfu.crm.module.todo.dto.TodoDtos.CreateTodoRequest;
import com.anfu.crm.module.todo.dto.TodoDtos.NaturalTodoRequest;
import com.anfu.crm.module.todo.dto.TodoDtos.TodoView;
import com.anfu.crm.module.todo.entity.Todo;
import com.anfu.crm.module.todo.mapper.TodoMapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Service
@RequiredArgsConstructor
public class TodoService {

    private static final Pattern NUMBER_TIME = Pattern.compile(
            "(?<period>凌晨|早上|上午|中午|下午|晚上|夜里)?\\s*(?<hour>\\d{1,2})(?:[:：](?<minute>\\d{1,2})|点(?<half>半|三十|30)?分?)?");
    private static final Pattern CHINESE_TIME = Pattern.compile(
            "(?<period>凌晨|早上|上午|中午|下午|晚上|夜里)\\s*(?<hour>[一二三四五六七八九十]{1,3})点(?<half>半|三十|30)?");
    private static final Pattern MD_DATE = Pattern.compile("(?<month>\\d{1,2})[月/\\-](?<day>\\d{1,2})日?");
    private static final Pattern FULL_DATE = Pattern.compile("(?<year>\\d{4})[-/年](?<month>\\d{1,2})[-/月](?<day>\\d{1,2})日?");

    private final TodoMapper todoMapper;

    @Transactional
    public TodoView create(Long ownerId, CreateTodoRequest request) {
        Todo todo = new Todo();
        todo.setOwnerId(ownerId);
        todo.setTitle(truncate(request.title().trim(), 200));
        todo.setSource("MANUAL");
        todo.setDueAt(request.dueAt());
        todo.setDone(0);
        todo.setMemo(StringUtils.hasText(request.memo()) ? truncate(request.memo().trim(), 500) : null);
        todoMapper.insert(todo);
        return toView(todo);
    }

    @Transactional
    public TodoView createFromText(Long ownerId, NaturalTodoRequest request) {
        Parsed parsed = parseText(request.text().trim());
        Todo todo = new Todo();
        todo.setOwnerId(ownerId);
        todo.setTitle(parsed.title());
        todo.setSource("NATURAL");
        todo.setDueAt(parsed.dueAt());
        todo.setDone(0);
        todo.setMemo(request.text().trim());
        todoMapper.insert(todo);
        return toView(todo);
    }

    public List<TodoView> list(Long ownerId, String scope) {
        LocalDateTime now = LocalDateTime.now();
        LocalDateTime start = startOfDay(now);
        LocalDateTime end = start.plusDays(1);
        var query = Wrappers.<Todo>lambdaQuery().eq(Todo::getOwnerId, ownerId);
        if ("TODAY".equalsIgnoreCase(scope)) {
            query.between(Todo::getDueAt, start, end.minusNanos(1));
        } else if ("TOMORROW".equalsIgnoreCase(scope)) {
            query.between(Todo::getDueAt, end, end.plusDays(1).minusNanos(1));
        } else if ("UPCOMING".equalsIgnoreCase(scope)) {
            query.ge(Todo::getDueAt, start).eq(Todo::getDone, 0);
        } else if ("OVERDUE".equalsIgnoreCase(scope)) {
            query.lt(Todo::getDueAt, now).eq(Todo::getDone, 0);
        }
        query.orderByAsc(Todo::getDueAt).orderByDesc(Todo::getId);
        return todoMapper.selectList(query).stream().map(this::toView).toList();
    }

    @Transactional
    public TodoView toggle(Long ownerId, Long id, boolean done) {
        Todo todo = requireOwner(ownerId, id);
        todo.setDone(done ? 1 : 0);
        todo.setCompletedAt(done ? LocalDateTime.now() : null);
        todo.setUpdatedAt(LocalDateTime.now());
        todoMapper.updateById(todo);
        return toView(todo);
    }

    @Transactional
    public void delete(Long ownerId, Long id) {
        requireOwner(ownerId, id);
        todoMapper.deleteById(id);
    }

    @EventListener(ApplicationReadyEvent.class)
    @Scheduled(cron = "0 5 0 * * *")
    @Transactional
    public void cleanupExpired() {
        todoMapper.delete(Wrappers.<Todo>lambdaQuery()
                .eq(Todo::getDone, 1)
                .lt(Todo::getCompletedAt, startOfDay(LocalDateTime.now())));
    }

    private Todo requireOwner(Long ownerId, Long id) {
        Todo todo = todoMapper.selectById(id);
        if (todo == null || !todo.getOwnerId().equals(ownerId)) {
            throw new BizException(ErrorCode.NOT_FOUND, "待办不存在");
        }
        return todo;
    }

    private Parsed parseText(String text) {
        LocalDate date = LocalDate.now();
        LocalTime time = LocalTime.of(9, 0);
        List<String> removed = new ArrayList<>();

        Matcher fullDate = FULL_DATE.matcher(text);
        if (fullDate.find()) {
            date = LocalDate.of(Integer.parseInt(fullDate.group("year")),
                    Integer.parseInt(fullDate.group("month")), Integer.parseInt(fullDate.group("day")));
            removed.add(fullDate.group());
        } else {
            Matcher mdDate = MD_DATE.matcher(text);
            if (mdDate.find()) {
                int month = Integer.parseInt(mdDate.group("month"));
                int day = Integer.parseInt(mdDate.group("day"));
                LocalDate candidate = LocalDate.of(LocalDate.now().getYear(), month, day);
                date = candidate.isBefore(LocalDate.now()) ? candidate.plusYears(1) : candidate;
                removed.add(mdDate.group());
            } else if (text.contains("明天")) {
                date = LocalDate.now().plusDays(1);
                removed.add("明天");
            } else if (text.contains("后天")) {
                date = LocalDate.now().plusDays(text.contains("大后天") ? 3 : 2);
                removed.add(text.contains("大后天") ? "大后天" : "后天");
            } else if (text.contains("今天") || text.contains("今日")) {
                date = LocalDate.now();
                removed.add(text.contains("今天") ? "今天" : "今日");
            } else {
                Matcher week = Pattern.compile("(下周|本周|这周|这周)?周([一二三四五六日天])").matcher(text);
                if (week.find()) {
                    date = nextWeekday(week.group(1) != null && week.group(1).startsWith("下"),
                            toDayOfWeek(week.group(2)));
                    removed.add(week.group());
                }
            }
        }

        Matcher chineseTime = CHINESE_TIME.matcher(text);
        if (chineseTime.find()) {
            time = toLocalTime(chineseTime.group("period"), chineseNumber(chineseTime.group("hour")),
                    chineseTime.group("half") != null);
            removed.add(chineseTime.group());
        } else {
            Matcher numberTime = NUMBER_TIME.matcher(text);
            if (numberTime.find()) {
                int minute = numberTime.group("minute") != null ? Integer.parseInt(numberTime.group("minute"))
                        : (numberTime.group("half") != null ? 30 : 0);
                time = toLocalTime(numberTime.group("period"), Integer.parseInt(numberTime.group("hour")), minute);
                removed.add(numberTime.group());
            }
        }

        String title = text;
        for (String token : removed) {
            title = title.replace(token, " ");
        }
        title = title.replaceAll("[，,。.!！?？、\\s]+", " ").trim();
        if (!StringUtils.hasText(title)) {
            title = "待办提醒";
        }
        return new Parsed(truncate(title, 200), LocalDateTime.of(date, time));
    }

    private LocalTime toLocalTime(String period, int hour, boolean half) {
        return toLocalTime(period, hour, half ? 30 : 0);
    }

    private LocalTime toLocalTime(String period, int hour, int minute) {
        int normalized = hour;
        if ("下午".equals(period) || "晚上".equals(period) || "夜里".equals(period)) {
            normalized = hour < 12 ? hour + 12 : hour;
        } else if ("中午".equals(period)) {
            normalized = hour < 12 ? hour + 12 : hour;
        }
        if (normalized < 0 || normalized > 23 || minute < 0 || minute > 59) {
            return LocalTime.of(9, 0);
        }
        return LocalTime.of(normalized, minute);
    }

    private int chineseNumber(String value) {
        return switch (value) {
            case "一" -> 1;
            case "二", "两" -> 2;
            case "三" -> 3;
            case "四" -> 4;
            case "五" -> 5;
            case "六" -> 6;
            case "七" -> 7;
            case "八" -> 8;
            case "九" -> 9;
            case "十" -> 10;
            case "十一" -> 11;
            case "十二" -> 12;
            default -> 9;
        };
    }

    private DayOfWeek toDayOfWeek(String value) {
        return switch (value) {
            case "一" -> DayOfWeek.MONDAY;
            case "二" -> DayOfWeek.TUESDAY;
            case "三" -> DayOfWeek.WEDNESDAY;
            case "四" -> DayOfWeek.THURSDAY;
            case "五" -> DayOfWeek.FRIDAY;
            case "六" -> DayOfWeek.SATURDAY;
            default -> DayOfWeek.SUNDAY;
        };
    }

    private LocalDate nextWeekday(boolean nextWeek, DayOfWeek target) {
        LocalDate today = LocalDate.now();
        int delta = target.getValue() - today.getDayOfWeek().getValue();
        LocalDate candidate = today.plusDays(delta);
        if (nextWeek || !candidate.isAfter(today)) {
            candidate = candidate.plusWeeks(1);
        }
        return candidate;
    }

    private LocalDateTime startOfDay(LocalDateTime value) {
        return value.toLocalDate().atStartOfDay();
    }

    private String truncate(String value, int max) {
        return value.length() <= max ? value : value.substring(0, max);
    }

    private TodoView toView(Todo todo) {
        return new TodoView(todo.getId(), todo.getTitle(), todo.getSource(), todo.getDueAt(),
                todo.getDone() != null && todo.getDone() == 1, todo.getCompletedAt(), todo.getMemo(), todo.getCreatedAt());
    }

    private record Parsed(String title, LocalDateTime dueAt) {
    }
}
