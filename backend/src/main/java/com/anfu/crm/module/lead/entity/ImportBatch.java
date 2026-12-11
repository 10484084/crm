package com.anfu.crm.module.lead.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("import_batch")
public class ImportBatch {

    @TableId(type = IdType.AUTO)
    private Long id;
    private String fileName;
    private Integer totalCount;
    private Integer successCount;
    private Integer duplicateCount;
    private Integer invalidCount;
    private String status;
    private String previewJson;
    private Long createdBy;
    private LocalDateTime createdAt;
}
