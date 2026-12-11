package com.anfu.crm.module.customer.service;

import com.anfu.crm.common.enums.UserRole;
import com.anfu.crm.common.enums.UserStatus;
import com.anfu.crm.common.error.BizException;
import com.anfu.crm.common.error.ErrorCode;
import com.anfu.crm.module.customer.dto.CustomerDtos;
import com.anfu.crm.module.customer.dto.CustomerDtos.AbandonRequest;
import com.anfu.crm.module.customer.dto.CustomerDtos.CreateCustomerRequest;
import com.anfu.crm.module.customer.dto.CustomerDtos.CustomerCounts;
import com.anfu.crm.module.customer.dto.CustomerDtos.CustomerDetail;
import com.anfu.crm.module.customer.dto.CustomerDtos.CustomerListResult;
import com.anfu.crm.module.customer.dto.CustomerDtos.CustomerView;
import com.anfu.crm.module.customer.dto.CustomerDtos.FollowRequest;
import com.anfu.crm.module.customer.dto.CustomerDtos.FollowView;
import com.anfu.crm.module.customer.dto.CustomerDtos.RelatedTodo;
import com.anfu.crm.module.customer.entity.Customer;
import com.anfu.crm.module.customer.entity.CustomerFollow;
import com.anfu.crm.module.customer.mapper.CustomerFollowMapper;
import com.anfu.crm.module.customer.mapper.CustomerMapper;
import com.anfu.crm.module.lead.util.LeadUtils;
import com.anfu.crm.module.contract.entity.Contract;
import com.anfu.crm.module.contract.mapper.ContractMapper;
import com.anfu.crm.module.quote.entity.Quote;
import com.anfu.crm.module.quote.entity.QuoteItem;
import com.anfu.crm.module.quote.mapper.QuoteItemMapper;
import com.anfu.crm.module.quote.mapper.QuoteMapper;
import com.anfu.crm.module.user.entity.SysUser;
import com.anfu.crm.module.user.mapper.SysUserMapper;
import com.anfu.crm.security.SecurityUtils;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

@Service
@RequiredArgsConstructor
public class CustomerService {

    private final CustomerMapper customerMapper;
    private final CustomerFollowMapper followMapper;
    private final SysUserMapper userMapper;
    private final JdbcTemplate jdbcTemplate;
    private final QuoteMapper quoteMapper;
    private final QuoteItemMapper quoteItemMapper;
    private final ContractMapper contractMapper;

    public CustomerListResult list(String status, String keyword, long page, long size) {
        boolean admin = SecurityUtils.current().isAdmin();
        Long ownerId = admin ? null : SecurityUtils.current().id();
        LambdaQueryWrapper<Customer> wrapper = baseWrapper(ownerId, status, keyword);
        wrapper.orderByDesc(Customer::getUpdatedAt).orderByDesc(Customer::getId);
        Page<Customer> result = customerMapper.selectPage(
                new Page<>(Math.max(page, 1), Math.min(Math.max(size, 1), 100)), wrapper);
        Map<Long, String> names = ownerNames(result.getRecords());
        List<CustomerView> views = result.getRecords().stream()
                .map(customer -> toView(customer, names.get(customer.getOwnerId())))
                .toList();
        return new CustomerListResult(views, result.getTotal(), page, size, counts(ownerId));
    }

    public CustomerDetail detail(Long id) {
        Customer customer = requireAccessible(id);
        return buildDetail(customer);
    }

    @Transactional
    public CustomerView create(CreateCustomerRequest request) {
        Long userId = SecurityUtils.current().id();
        String name = request.name().trim();
        LambdaQueryWrapper<Customer> duplicate = Wrappers.<Customer>lambdaQuery()
                .eq(Customer::getName, name)
                .ne(Customer::getStatus, "ABANDONED");
        if (!SecurityUtils.current().isAdmin()) {
            duplicate.eq(Customer::getOwnerId, userId);
        }
        if (customerMapper.selectCount(duplicate) > 0 && !Boolean.TRUE.equals(request.confirmDuplicate())) {
            throw new BizException(ErrorCode.CONFLICT, "已存在同名客户，请确认后再次保存");
        }

        String address = trimToNull(request.address());
        String district = trimToNull(request.district());
        String province = trimToNull(request.province());
        String city = trimToNull(request.city());
        if ((district == null || province == null || city == null) && address != null) {
            LeadUtils.AddressParts parts = LeadUtils.splitAddress(address);
            province = province == null ? parts.province() : province;
            city = city == null ? parts.city() : city;
            district = district == null ? parts.district() : district;
        }

        Customer customer = new Customer();
        customer.setOwnerId(userId);
        customer.setName(name);
        customer.setContact(trimToNull(request.contact()));
        customer.setPhone(trimToNull(request.phone()));
        customer.setProvince(province == null ? "山东省" : province);
        customer.setCity(city == null ? "淄博市" : city);
        customer.setDistrict(district == null ? "其他" : district);
        customer.setAddress(address);
        customer.setLat(request.lat());
        customer.setLng(request.lng());
        customer.setSource(StringUtils.hasText(request.source()) ? request.source().trim() : "手工创建");
        customer.setStatus("FOLLOWING");
        customer.setSummary(StringUtils.hasText(request.summary())
                ? truncate(request.summary().trim(), 255) : "刚创建");
        customer.setVersion(0);
        customer.setCreatedBy(userId);
        customer.setUpdatedBy(userId);
        customerMapper.insert(customer);
        return toView(customer, SecurityUtils.current().name());
    }

    @Transactional
    public FollowView addFollow(Long id, FollowRequest request) {
        Customer customer = requireAccessible(id);
        Long userId = SecurityUtils.current().id();
        CustomerFollow follow = new CustomerFollow();
        follow.setCustomerId(id);
        follow.setContent(request.content().trim());
        follow.setOperatorId(userId);
        followMapper.insert(follow);

        customer.setSummary(truncate(request.content().trim(), 255));
        if (request.nextFollowAt() != null) {
            customer.setNextFollowAt(request.nextFollowAt());
        }
        customer.setUpdatedBy(userId);
        customer.setUpdatedAt(LocalDateTime.now());
        customerMapper.updateById(customer);
        return new FollowView(follow.getId(), follow.getContent(), userId,
                SecurityUtils.current().name(), follow.getCreatedAt());
    }

    @Transactional
    public void abandon(Long id, AbandonRequest request) {
        Customer customer = requireAccessible(id);
        if ("SIGNED".equals(customer.getStatus())) {
            throw new BizException(ErrorCode.BAD_REQUEST, "已签约客户不能放弃");
        }
        if ("ABANDONED".equals(customer.getStatus())) {
            throw new BizException(ErrorCode.BAD_REQUEST, "该客户已放弃");
        }
        customer.setStatus("ABANDONED");
        customer.setSummary(truncate(request.reason().trim(), 255));
        customer.setUpdatedBy(SecurityUtils.current().id());
        customer.setUpdatedAt(LocalDateTime.now());
        customerMapper.updateById(customer);
    }

    public CustomerListResult adminList(String status, String keyword, Long ownerId, long page, long size) {
        LambdaQueryWrapper<Customer> wrapper = baseWrapper(ownerId, status, keyword);
        wrapper.orderByDesc(Customer::getUpdatedAt).orderByDesc(Customer::getId);
        Page<Customer> result = customerMapper.selectPage(
                new Page<>(Math.max(page, 1), Math.min(Math.max(size, 1), 100)), wrapper);
        Map<Long, String> names = ownerNames(result.getRecords());
        List<CustomerView> views = result.getRecords().stream()
                .map(customer -> toView(customer, names.get(customer.getOwnerId())))
                .toList();
        return new CustomerListResult(views, result.getTotal(), page, size, counts(ownerId));
    }

    public CustomerDetail adminDetail(Long id) {
        return buildDetail(requireCustomer(id));
    }

    @Transactional
    public void reassign(Long id, Long newOwnerId) {
        Customer customer = requireCustomer(id);
        SysUser target = userMapper.selectById(newOwnerId);
        if (target == null || !com.anfu.crm.module.user.service.UserService.isEligibleSales(target)) {
            throw new BizException(ErrorCode.BAD_REQUEST, "请选择已实名的在职业务员");
        }
        if (Objects.equals(customer.getOwnerId(), newOwnerId)) {
            throw new BizException(ErrorCode.BAD_REQUEST, "未做修改");
        }
        SysUser oldOwner = userMapper.selectById(customer.getOwnerId());
        String oldName = oldOwner == null ? "未知" : oldOwner.getName();
        customer.setOwnerId(newOwnerId);
        customer.setUpdatedBy(SecurityUtils.current().id());
        customer.setUpdatedAt(LocalDateTime.now());
        customerMapper.updateById(customer);

        CustomerFollow follow = new CustomerFollow();
        follow.setCustomerId(id);
        follow.setContent("后台重新分配：" + oldName + " → " + target.getName());
        follow.setOperatorId(SecurityUtils.current().id());
        followMapper.insert(follow);
    }

    private CustomerDetail buildDetail(Customer customer) {
        List<CustomerFollow> follows = followMapper.selectList(Wrappers.<CustomerFollow>lambdaQuery()
                .eq(CustomerFollow::getCustomerId, customer.getId())
                .orderByDesc(CustomerFollow::getCreatedAt)
                .orderByDesc(CustomerFollow::getId));
        Set<Long> operatorIds = follows.stream().map(CustomerFollow::getOperatorId).filter(Objects::nonNull)
                .collect(java.util.stream.Collectors.toSet());
        Map<Long, String> names = operatorIds.isEmpty() ? Map.of() : userMapper.selectBatchIds(operatorIds).stream()
                .collect(java.util.stream.Collectors.toMap(SysUser::getId, SysUser::getName));
        List<FollowView> followViews = follows.stream()
                .map(follow -> new FollowView(follow.getId(), follow.getContent(), follow.getOperatorId(),
                        names.getOrDefault(follow.getOperatorId(), "系统"), follow.getCreatedAt()))
                .toList();
        List<RelatedTodo> todos = jdbcTemplate.query(
                "SELECT id, title, done, due_at FROM todo WHERE owner_id = ? ORDER BY due_at DESC",
                (rs, rowNum) -> new RelatedTodo(rs.getLong("id"), rs.getString("title"),
                        rs.getBoolean("done"), rs.getTimestamp("due_at").toLocalDateTime()),
                customer.getOwnerId());
        Map<Long, String> owner = Map.of(customer.getOwnerId(),
                userMapper.selectById(customer.getOwnerId()) == null ? "未知"
                        : userMapper.selectById(customer.getOwnerId()).getName());
        List<CustomerDtos.QuoteBrief> quotes = quoteMapper.selectList(Wrappers.<Quote>lambdaQuery()
                        .eq(Quote::getCustomerId, customer.getId()).orderByDesc(Quote::getId))
                .stream().map(quote -> new CustomerDtos.QuoteBrief(quote.getId(), quote.getQuoteNo(), quote.getStatus(),
                        quote.getTotalAmount(), Math.toIntExact(quoteItemMapper.selectCount(Wrappers.<QuoteItem>lambdaQuery()
                                .eq(QuoteItem::getQuoteId, quote.getId()))))).toList();
        List<CustomerDtos.ContractBrief> contracts = contractMapper.selectList(Wrappers.<Contract>lambdaQuery()
                        .eq(Contract::getCustomerId, customer.getId()).orderByDesc(Contract::getId))
                .stream().map(contract -> new CustomerDtos.ContractBrief(contract.getId(), contract.getContractNo(),
                        contract.getStatus(), contract.getTotalAmount(), contract.getCreatedAt())).toList();
        return new CustomerDetail(toView(customer, owner.get(customer.getOwnerId())), followViews,
                todos, quotes, contracts);
    }

    private LambdaQueryWrapper<Customer> baseWrapper(Long ownerId, String status, String keyword) {
        LambdaQueryWrapper<Customer> wrapper = Wrappers.lambdaQuery();
        if (ownerId != null) {
            wrapper.eq(Customer::getOwnerId, ownerId);
        }
        if (StringUtils.hasText(status) && !"ALL".equalsIgnoreCase(status)) {
            wrapper.eq(Customer::getStatus, status);
        }
        if (StringUtils.hasText(keyword)) {
            String like = "%" + keyword.trim() + "%";
            wrapper.and(w -> w.like(Customer::getName, like)
                    .or().like(Customer::getContact, like)
                    .or().like(Customer::getPhone, like)
                    .or().like(Customer::getAddress, like)
                    .or().like(Customer::getDistrict, like));
        }
        return wrapper;
    }

    private CustomerCounts counts(Long ownerId) {
        return new CustomerCounts(
                count(ownerId, null),
                count(ownerId, "FOLLOWING"),
                count(ownerId, "PENDING_SIGN"),
                count(ownerId, "SIGNED"),
                count(ownerId, "ABANDONED")
        );
    }

    private long count(Long ownerId, String status) {
        LambdaQueryWrapper<Customer> wrapper = Wrappers.lambdaQuery();
        if (ownerId != null) {
            wrapper.eq(Customer::getOwnerId, ownerId);
        }
        if (status != null) {
            wrapper.eq(Customer::getStatus, status);
        }
        return customerMapper.selectCount(wrapper);
    }

    private Map<Long, String> ownerNames(List<Customer> customers) {
        Set<Long> ids = customers.stream().map(Customer::getOwnerId).collect(java.util.stream.Collectors.toSet());
        if (ids.isEmpty()) {
            return Map.of();
        }
        Map<Long, String> names = new HashMap<>();
        userMapper.selectBatchIds(ids).forEach(user -> names.put(user.getId(), user.getName()));
        return names;
    }

    private Customer requireCustomer(Long id) {
        Customer customer = customerMapper.selectById(id);
        if (customer == null) {
            throw new BizException(ErrorCode.NOT_FOUND, "客户不存在");
        }
        return customer;
    }

    private Customer requireAccessible(Long id) {
        Customer customer = requireCustomer(id);
        if (!SecurityUtils.current().isAdmin()
                && !Objects.equals(customer.getOwnerId(), SecurityUtils.current().id())) {
            throw new BizException(ErrorCode.FORBIDDEN, "无权查看该客户");
        }
        return customer;
    }

    private CustomerView toView(Customer customer, String ownerName) {
        return new CustomerView(customer.getId(), customer.getOwnerId(), ownerName, customer.getName(),
                customer.getContact(), customer.getPhone(), customer.getProvince(), customer.getCity(),
                customer.getDistrict(), customer.getAddress(), customer.getLat(), customer.getLng(),
                customer.getSource(), customer.getStatus(), customer.getSummary(), customer.getNextFollowAt(),
                customer.getCreatedAt(), customer.getLat() != null && customer.getLng() != null);
    }

    private String trimToNull(String value) {
        return StringUtils.hasText(value) ? value.trim() : null;
    }

    private String truncate(String value, int max) {
        return value.length() <= max ? value : value.substring(0, max);
    }
}
