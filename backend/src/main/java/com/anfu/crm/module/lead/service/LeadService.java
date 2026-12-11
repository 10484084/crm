package com.anfu.crm.module.lead.service;

import com.anfu.crm.common.api.PageResult;
import com.anfu.crm.common.enums.UserRole;
import com.anfu.crm.common.enums.UserStatus;
import com.anfu.crm.common.error.BizException;
import com.anfu.crm.common.error.ErrorCode;
import com.anfu.crm.module.customer.entity.Customer;
import com.anfu.crm.module.customer.entity.CustomerFollow;
import com.anfu.crm.module.customer.mapper.CustomerFollowMapper;
import com.anfu.crm.module.customer.mapper.CustomerMapper;
import com.anfu.crm.module.lead.dto.LeadDtos.LeadView;
import com.anfu.crm.module.lead.entity.Lead;
import com.anfu.crm.module.lead.mapper.LeadMapper;
import com.anfu.crm.module.user.entity.SysUser;
import com.anfu.crm.module.user.mapper.SysUserMapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.LocalDateTime;
import java.util.List;

@Service
@RequiredArgsConstructor
public class LeadService {

    private final LeadMapper leadMapper;
    private final CustomerMapper customerMapper;
    private final CustomerFollowMapper followMapper;
    private final SysUserMapper userMapper;

    public PageResult<LeadView> list(String keyword, String district, long page, long size) {
        var wrapper = Wrappers.<Lead>lambdaQuery()
                .eq(Lead::getStatus, "PENDING");
        if (StringUtils.hasText(keyword)) {
            String like = "%" + keyword.trim() + "%";
            wrapper.and(w -> w.like(Lead::getName, like)
                    .or().like(Lead::getAddress, like)
                    .or().like(Lead::getDistrict, like)
                    .or().like(Lead::getCreditCode, like));
        }
        if (StringUtils.hasText(district)) {
            wrapper.eq(Lead::getDistrict, district);
        }
        wrapper.orderByDesc(Lead::getId);
        Page<Lead> result = leadMapper.selectPage(
                new Page<>(Math.max(page, 1), Math.min(Math.max(size, 1), 200)), wrapper);
        return new PageResult<>(result.getRecords().stream().map(this::toView).toList(),
                result.getTotal(), page, size);
    }

    public List<String> districts() {
        return leadMapper.selectObjs(Wrappers.<Lead>lambdaQuery()
                        .select(Lead::getDistrict)
                        .eq(Lead::getStatus, "PENDING")
                        .groupBy(Lead::getDistrict))
                .stream().map(String::valueOf).toList();
    }

    @Transactional
    public Long claim(Long id, Long userId) {
        Lead lead = requirePendingLead(id);
        int updated = leadMapper.update(null, Wrappers.<Lead>lambdaUpdate()
                .eq(Lead::getId, id)
                .eq(Lead::getStatus, "PENDING")
                .set(Lead::getStatus, "CLAIMED")
                .set(Lead::getClaimedBy, userId)
                .set(Lead::getClaimedAt, LocalDateTime.now()));
        if (updated == 0) {
            throw new BizException(ErrorCode.CONFLICT, "该线索已被认领");
        }
        return createCustomer(lead, userId, "公海认领", "公海认领 · 刚认领", userId, null);
    }

    @Transactional
    public Long assign(Long id, Long salesId, Long operatorId) {
        SysUser sales = requireSales(salesId);
        Lead lead = requirePendingLead(id);
        assignLead(lead, sales, operatorId);
        return lead.getId();
    }

    @Transactional
    public int batchAssign(List<Long> ids, Long salesId, Long operatorId) {
        SysUser sales = requireSales(salesId);
        int count = 0;
        for (Long id : ids) {
            Lead lead = leadMapper.selectById(id);
            if (lead != null && "PENDING".equals(lead.getStatus())) {
                assignLead(lead, sales, operatorId);
                count++;
            }
        }
        return count;
    }

    private void assignLead(Lead lead, SysUser sales, Long operatorId) {
        int updated = leadMapper.update(null, Wrappers.<Lead>lambdaUpdate()
                .eq(Lead::getId, lead.getId())
                .eq(Lead::getStatus, "PENDING")
                .set(Lead::getStatus, "ASSIGNED")
                .set(Lead::getClaimedBy, sales.getId())
                .set(Lead::getClaimedAt, LocalDateTime.now()));
        if (updated == 0) {
            return;
        }
        createCustomer(lead, sales.getId(), "后台分配", "后台分配 · 刚分配", operatorId,
                "后台分配：管理员分配给" + sales.getName());
    }

    private Long createCustomer(Lead lead, Long ownerId, String source, String summary,
                                Long operatorId, String followContent) {
        Customer customer = new Customer();
        customer.setOwnerId(ownerId);
        customer.setName(lead.getName());
        customer.setContact(lead.getContact());
        customer.setPhone(lead.getPhone());
        customer.setProvince(lead.getProvince());
        customer.setCity(lead.getCity());
        customer.setDistrict(lead.getDistrict());
        customer.setAddress(lead.getAddress());
        customer.setCreditCode(lead.getCreditCode());
        customer.setSource(source);
        customer.setStatus("FOLLOWING");
        customer.setSummary(summary);
        customer.setVersion(0);
        customer.setCreatedBy(operatorId);
        customer.setUpdatedBy(operatorId);
        customerMapper.insert(customer);

        if (StringUtils.hasText(followContent)) {
            CustomerFollow follow = new CustomerFollow();
            follow.setCustomerId(customer.getId());
            follow.setContent(followContent);
            follow.setOperatorId(operatorId);
            followMapper.insert(follow);
        }
        return customer.getId();
    }

    private Lead requirePendingLead(Long id) {
        Lead lead = leadMapper.selectById(id);
        if (lead == null) {
            throw new BizException(ErrorCode.NOT_FOUND, "线索不存在");
        }
        if (!"PENDING".equals(lead.getStatus())) {
            throw new BizException(ErrorCode.CONFLICT, "该线索已被认领或分配");
        }
        return lead;
    }

    private SysUser requireSales(Long salesId) {
        SysUser user = userMapper.selectById(salesId);
        if (user == null || !com.anfu.crm.module.user.service.UserService.isEligibleSales(user)) {
            throw new BizException(ErrorCode.BAD_REQUEST, "请选择已实名的在职业务员");
        }
        return user;
    }

    private LeadView toView(Lead lead) {
        return new LeadView(lead.getId(), lead.getName(), lead.getCreditCode(), lead.getContact(),
                lead.getPhone(), lead.getProvince(), lead.getCity(), lead.getDistrict(),
                lead.getAddress(), lead.getRawAddress(), lead.getStatus(), lead.getCreatedAt());
    }
}
