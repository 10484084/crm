package com.anfu.crm.module.log.service;

import com.anfu.crm.common.api.PageResult;
import com.anfu.crm.module.log.entity.OperationLog;
import com.anfu.crm.module.log.mapper.OperationLogMapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

@Service
@RequiredArgsConstructor
public class OperationLogService {

    private final OperationLogMapper operationLogMapper;

    public PageResult<OperationLog> page(String type, long page, long size) {
        Page<OperationLog> result = operationLogMapper.selectPage(
                new Page<>(Math.max(page, 1), Math.min(Math.max(size, 1), 100)),
                Wrappers.<OperationLog>lambdaQuery()
                        .eq(OperationLog::getArchived, false)
                        .eq(StringUtils.hasText(type), OperationLog::getType, type)
                        .orderByDesc(OperationLog::getCreatedAt));
        return new PageResult<>(result.getRecords(), result.getTotal(), page, size);
    }

    public void record(Long actorId, String actorName, String actorType, String type,
                       String target, String detail, String ip) {
        OperationLog entity = new OperationLog();
        entity.setActorId(actorId);
        entity.setActorName(actorName);
        entity.setActorType(actorType);
        entity.setType(type);
        entity.setTarget(target);
        entity.setDetail(detail);
        entity.setIp(ip);
        entity.setArchived(false);
        operationLogMapper.insert(entity);
    }

    /**
     * 后台“清空”实现为归档隐藏，不物理删除。
     */
    public void archiveAll() {
        operationLogMapper.update(null, Wrappers.<OperationLog>lambdaUpdate()
                .eq(OperationLog::getArchived, false)
                .set(OperationLog::getArchived, true));
    }
}
