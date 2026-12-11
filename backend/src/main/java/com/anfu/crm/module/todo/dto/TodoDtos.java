package com.anfu.crm.module.todo.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.time.LocalDateTime;

public final class TodoDtos {

    public record TodoView(
            Long id,
            String title,
            String source,
            LocalDateTime dueAt,
            boolean done,
            LocalDateTime completedAt,
            String memo,
            LocalDateTime createdAt
    ) {
    }

    public record CreateTodoRequest(
            @NotBlank(message = "请输入待办内容") String title,
            @NotNull(message = "请选择提醒时间") LocalDateTime dueAt,
            String memo
    ) {
    }

    public record NaturalTodoRequest(@NotBlank(message = "请输入待办内容") String text) {
    }

    public record ToggleTodoRequest(boolean done) {
    }
}
