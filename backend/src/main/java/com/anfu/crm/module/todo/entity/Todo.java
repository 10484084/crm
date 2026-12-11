package com.anfu.crm.module.todo.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("todo")
public class Todo {

    @TableId(type = IdType.AUTO)
    private Long id;
    private Long ownerId;
    private String title;
    private String source;
    private LocalDateTime dueAt;
    private Integer done;
    private LocalDateTime completedAt;
    private String memo;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
