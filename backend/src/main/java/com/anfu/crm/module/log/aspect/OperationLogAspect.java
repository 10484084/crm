package com.anfu.crm.module.log.aspect;

import com.anfu.crm.module.log.annotation.OpLog;
import com.anfu.crm.module.log.entity.OperationLog;
import com.anfu.crm.module.log.mapper.OperationLogMapper;
import com.anfu.crm.security.AuthPrincipal;
import com.anfu.crm.security.SecurityUtils;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.annotation.Around;
import org.aspectj.lang.annotation.Aspect;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import java.time.LocalDateTime;

/**
 * 关键操作留痕。日志写入失败不影响业务主流程。
 */
@Slf4j
@Aspect
@Component
@RequiredArgsConstructor
public class OperationLogAspect {

    private final OperationLogMapper operationLogMapper;

    @Around("@annotation(opLog)")
    public Object around(ProceedingJoinPoint joinPoint, OpLog opLog) throws Throwable {
        Object result = joinPoint.proceed();
        try {
            OperationLog entity = new OperationLog();
            AuthPrincipal principal = SecurityUtils.current();
            entity.setActorId(principal.id());
            entity.setActorName(principal.name());
            entity.setActorType(principal.role());
            entity.setType(opLog.type());
            entity.setTarget(opLog.target());
            entity.setDetail(opLog.detail());
            entity.setIp(clientIp());
            entity.setArchived(false);
            entity.setCreatedAt(LocalDateTime.now());
            operationLogMapper.insert(entity);
        } catch (RuntimeException ex) {
            log.warn("操作日志写入失败: {}", ex.getMessage());
        }
        return result;
    }

    private String clientIp() {
        if (!(RequestContextHolder.getRequestAttributes() instanceof ServletRequestAttributes attributes)) {
            return null;
        }
        HttpServletRequest request = attributes.getRequest();
        String forwarded = request.getHeader("X-Forwarded-For");
        if (StringUtils.hasText(forwarded)) {
            return forwarded.split(",")[0].trim();
        }
        return request.getRemoteAddr();
    }
}
