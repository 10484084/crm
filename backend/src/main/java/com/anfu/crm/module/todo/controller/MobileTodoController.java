package com.anfu.crm.module.todo.controller;

import com.anfu.crm.common.api.ApiResponse;
import com.anfu.crm.module.todo.dto.TodoDtos.CreateTodoRequest;
import com.anfu.crm.module.todo.dto.TodoDtos.NaturalTodoRequest;
import com.anfu.crm.module.todo.dto.TodoDtos.ToggleTodoRequest;
import com.anfu.crm.module.todo.dto.TodoDtos.TodoView;
import com.anfu.crm.module.todo.service.TodoService;
import com.anfu.crm.security.SecurityUtils;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/mobile/todos")
@RequiredArgsConstructor
public class MobileTodoController {

    private final TodoService todoService;

    @GetMapping
    public ApiResponse<List<TodoView>> list(@RequestParam(defaultValue = "ALL") String scope) {
        return ApiResponse.ok(todoService.list(SecurityUtils.current().id(), scope));
    }

    @PostMapping
    public ApiResponse<TodoView> create(@Valid @RequestBody CreateTodoRequest request) {
        return ApiResponse.ok(todoService.create(SecurityUtils.current().id(), request));
    }

    @PostMapping("/natural")
    public ApiResponse<TodoView> createNatural(@Valid @RequestBody NaturalTodoRequest request) {
        return ApiResponse.ok(todoService.createFromText(SecurityUtils.current().id(), request));
    }

    @PatchMapping("/{id}/toggle")
    public ApiResponse<TodoView> toggle(@PathVariable Long id, @RequestBody ToggleTodoRequest request) {
        return ApiResponse.ok(todoService.toggle(SecurityUtils.current().id(), id, request.done()));
    }

    @DeleteMapping("/{id}")
    public ApiResponse<Void> delete(@PathVariable Long id) {
        todoService.delete(SecurityUtils.current().id(), id);
        return ApiResponse.ok();
    }
}
