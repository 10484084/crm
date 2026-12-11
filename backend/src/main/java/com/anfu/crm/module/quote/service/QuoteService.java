package com.anfu.crm.module.quote.service;

import com.anfu.crm.common.api.PageResult;
import com.anfu.crm.common.error.BizException;
import com.anfu.crm.common.error.ErrorCode;
import com.anfu.crm.common.service.BizSequenceService;
import com.anfu.crm.module.customer.entity.Customer;
import com.anfu.crm.module.customer.mapper.CustomerMapper;
import com.anfu.crm.module.product.entity.Product;
import com.anfu.crm.module.product.entity.ProductVas;
import com.anfu.crm.module.quote.dto.QuoteDtos.Amounts;
import com.anfu.crm.module.quote.dto.QuoteDtos.ChangeView;
import com.anfu.crm.module.quote.dto.QuoteDtos.ItemView;
import com.anfu.crm.module.quote.dto.QuoteDtos.QuoteView;
import com.anfu.crm.module.quote.dto.QuoteDtos.SaveQuoteRequest;
import com.anfu.crm.module.quote.dto.QuoteDtos.VasView;
import com.anfu.crm.module.quote.entity.Quote;
import com.anfu.crm.module.quote.entity.QuoteChangeLog;
import com.anfu.crm.module.quote.entity.QuoteItem;
import com.anfu.crm.module.quote.entity.QuoteItemVas;
import com.anfu.crm.module.quote.mapper.QuoteChangeLogMapper;
import com.anfu.crm.module.quote.mapper.QuoteItemMapper;
import com.anfu.crm.module.quote.mapper.QuoteItemVasMapper;
import com.anfu.crm.module.quote.mapper.QuoteMapper;
import com.anfu.crm.module.quote.service.QuoteCalculator.CalculatedItem;
import com.anfu.crm.module.quote.service.QuoteCalculator.Calculation;
import com.anfu.crm.module.user.entity.SysUser;
import com.anfu.crm.module.user.mapper.SysUserMapper;
import com.anfu.crm.security.SecurityUtils;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class QuoteService {
    private final QuoteMapper quoteMapper;
    private final QuoteItemMapper itemMapper;
    private final QuoteItemVasMapper vasMapper;
    private final QuoteChangeLogMapper changeLogMapper;
    private final CustomerMapper customerMapper;
    private final SysUserMapper userMapper;
    private final QuoteCalculator calculator;
    private final BizSequenceService sequenceService;

    public Amounts preview(SaveQuoteRequest request) {
        return calculator.calculate(request).amounts();
    }

    @Transactional
    public QuoteView create(SaveQuoteRequest request) {
        Customer customer = requireCustomer(request.customerId());
        Calculation calculation = calculator.calculate(request);
        Long userId = SecurityUtils.current().id();
        Quote quote = new Quote();
        quote.setQuoteNo(sequenceService.next("Q", 3));
        quote.setOwnerId(customer.getOwnerId());
        quote.setCustomerId(customer.getId());
        quote.setCustomerName(customer.getName());
        quote.setStatus("DRAFT");
        quote.setRemark(request.remark());
        quote.setVersion(0);
        quote.setCreatedBy(userId);
        quote.setUpdatedBy(userId);
        applyAmounts(quote, calculation.amounts());
        quoteMapper.insert(quote);
        persistItems(quote.getId(), calculation.items());
        return detail(quote.getId());
    }

    @Transactional
    public QuoteView update(Long id, SaveQuoteRequest request) {
        Quote quote = requireAccessible(id);
        Customer customer = requireCustomer(request.customerId());
        Calculation calculation = calculator.calculate(request);
        BigDecimal oldTotal = quote.getTotalAmount();
        quote.setOwnerId(customer.getOwnerId());
        quote.setCustomerId(customer.getId());
        quote.setCustomerName(customer.getName());
        quote.setStatus("SENT");
        quote.setRemark(request.remark());
        quote.setUpdatedBy(SecurityUtils.current().id());
        quote.setUpdatedAt(LocalDateTime.now());
        quote.setVersion(quote.getVersion() + 1);
        applyAmounts(quote, calculation.amounts());
        quoteMapper.updateById(quote);

        itemMapper.delete(Wrappers.<QuoteItem>lambdaQuery().eq(QuoteItem::getQuoteId, id));
        persistItems(id, calculation.items());
        QuoteChangeLog change = new QuoteChangeLog();
        change.setQuoteId(id);
        change.setOldTotal(oldTotal);
        change.setNewTotal(quote.getTotalAmount());
        change.setOperatorId(SecurityUtils.current().id());
        changeLogMapper.insert(change);
        return detail(id);
    }

    public PageResult<QuoteView> list(String keyword, Long customerId, long page, long size) {
        LambdaQueryWrapper<Quote> wrapper = Wrappers.lambdaQuery();
        if (!SecurityUtils.current().isAdmin()) {
            wrapper.eq(Quote::getOwnerId, SecurityUtils.current().id());
        }
        if (customerId != null) {
            wrapper.eq(Quote::getCustomerId, customerId);
        }
        if (StringUtils.hasText(keyword)) {
            String like = "%" + keyword.trim() + "%";
            List<Long> quoteIds = itemMapper.selectList(Wrappers.<QuoteItem>lambdaQuery()
                            .select(QuoteItem::getQuoteId).like(QuoteItem::getProductName, like))
                    .stream().map(QuoteItem::getQuoteId).distinct().toList();
            wrapper.and(w -> w.like(Quote::getQuoteNo, like)
                    .or().like(Quote::getCustomerName, like)
                    .or().in(!quoteIds.isEmpty(), Quote::getId, quoteIds));
        }
        wrapper.orderByDesc(Quote::getCreatedAt).orderByDesc(Quote::getId);
        Page<Quote> result = quoteMapper.selectPage(new Page<>(Math.max(page, 1), Math.min(Math.max(size, 1), 100)), wrapper);
        Map<Long, String> owners = ownerNames(result.getRecords().stream().map(Quote::getOwnerId).collect(Collectors.toSet()));
        List<QuoteView> views = result.getRecords().stream()
                .map(quote -> toView(quote, owners.get(quote.getOwnerId()), false, false)).toList();
        return new PageResult<>(views, result.getTotal(), page, size);
    }

    public QuoteView detail(Long id) {
        Quote quote = requireAccessible(id);
        return toView(quote, userName(quote.getOwnerId()), true, true);
    }

    public QuoteView latestByCustomer(Long customerId) {
        requireCustomer(customerId);
        Quote quote = quoteMapper.selectOne(Wrappers.<Quote>lambdaQuery()
                .eq(Quote::getCustomerId, customerId).orderByDesc(Quote::getId).last("LIMIT 1"));
        return quote == null ? null : toView(quote, userName(quote.getOwnerId()), true, false);
    }

    public QuoteView adminDetail(Long id) {
        Quote quote = quoteMapper.selectById(id);
        if (quote == null) throw new BizException(ErrorCode.NOT_FOUND, "报价单不存在");
        return toView(quote, userName(quote.getOwnerId()), true, true);
    }

    private void persistItems(Long quoteId, List<CalculatedItem> items) {
        for (CalculatedItem calculated : items) {
            Product product = calculated.product();
            QuoteItem item = new QuoteItem();
            item.setQuoteId(quoteId);
            item.setProductId(product.getId());
            item.setProductName(product.getName());
            item.setBrand(product.getBrandCn());
            item.setModel(product.getModel());
            item.setMode(product.getMode());
            item.setUnit(product.getUnit());
            item.setQty(calculated.qty());
            item.setSalePrice(calculated.salePrice());
            item.setCostPrice(product.getCost());
            item.setLineAmount(calculated.lineAmount());
            itemMapper.insert(item);
            for (ProductVas source : calculated.vas()) {
                QuoteItemVas vas = new QuoteItemVas();
                vas.setQuoteItemId(item.getId());
                vas.setName(source.getName());
                vas.setPayer(source.getPayer());
                vas.setBilling(source.getBilling());
                vas.setPrice(source.getPrice());
                vas.setQty(calculated.qty());
                vasMapper.insert(vas);
            }
        }
    }

    private QuoteView toView(Quote quote, String ownerName, boolean includeItems, boolean includeChanges) {
        List<ItemView> items = includeItems ? loadItems(quote.getId()) : List.of();
        int itemCount = includeItems ? items.size() : Math.toIntExact(itemMapper.selectCount(
                Wrappers.<QuoteItem>lambdaQuery().eq(QuoteItem::getQuoteId, quote.getId())));
        List<ChangeView> changes = List.of();
        if (includeChanges) {
            List<QuoteChangeLog> logs = changeLogMapper.selectList(Wrappers.<QuoteChangeLog>lambdaQuery()
                    .eq(QuoteChangeLog::getQuoteId, quote.getId()).orderByDesc(QuoteChangeLog::getCreatedAt));
            changes = logs.stream().map(log -> new ChangeView(log.getId(), log.getOldTotal(), log.getNewTotal(),
                    userName(log.getOperatorId()), log.getCreatedAt())).toList();
        }
        return new QuoteView(quote.getId(), quote.getQuoteNo(), quote.getOwnerId(), ownerName,
                quote.getCustomerId(), quote.getCustomerName(), quote.getStatus(), quote.getGoodsAmount(),
                quote.getVasMeAmount(), quote.getVasSelfAmount(), quote.getDiscountAmount(), quote.getTotalAmount(),
                quote.getCostAmount(), quote.getProfitAmount(), quote.getRemark(), quote.getVersion(),
                quote.getCreatedAt(), quote.getUpdatedAt(), itemCount, items, changes);
    }

    private List<ItemView> loadItems(Long quoteId) {
        return itemMapper.selectList(Wrappers.<QuoteItem>lambdaQuery()
                        .eq(QuoteItem::getQuoteId, quoteId).orderByAsc(QuoteItem::getId))
                .stream().map(item -> {
                    List<VasView> vas = vasMapper.selectList(Wrappers.<QuoteItemVas>lambdaQuery()
                                    .eq(QuoteItemVas::getQuoteItemId, item.getId()).orderByAsc(QuoteItemVas::getId))
                            .stream().map(v -> new VasView(v.getId(), null, v.getName(), v.getPayer(), v.getBilling(),
                                    v.getPrice(), v.getQty(), v.getPrice().multiply(BigDecimal.valueOf(v.getQty())))).toList();
                    return new ItemView(item.getId(), item.getProductId(), item.getProductName(), item.getBrand(),
                            item.getModel(), item.getMode(), item.getUnit(), item.getQty(), item.getSalePrice(),
                            item.getCostPrice(), item.getLineAmount(), vas);
                }).toList();
    }

    private Customer requireCustomer(Long customerId) {
        Customer customer = customerMapper.selectById(customerId);
        if (customer == null) throw new BizException(ErrorCode.NOT_FOUND, "客户不存在");
        if (!SecurityUtils.current().isAdmin() && !Objects.equals(customer.getOwnerId(), SecurityUtils.current().id())) {
            throw new BizException(ErrorCode.FORBIDDEN, "无权操作该客户");
        }
        return customer;
    }

    private Quote requireAccessible(Long id) {
        Quote quote = quoteMapper.selectById(id);
        if (quote == null) throw new BizException(ErrorCode.NOT_FOUND, "报价单不存在");
        if (!SecurityUtils.current().isAdmin() && !Objects.equals(quote.getOwnerId(), SecurityUtils.current().id())) {
            throw new BizException(ErrorCode.FORBIDDEN, "无权查看该报价单");
        }
        return quote;
    }

    private void applyAmounts(Quote quote, Amounts amounts) {
        quote.setGoodsAmount(amounts.goodsAmount());
        quote.setVasMeAmount(amounts.vasMeAmount());
        quote.setVasSelfAmount(amounts.vasSelfAmount());
        quote.setDiscountAmount(amounts.discountAmount());
        quote.setTotalAmount(amounts.totalAmount());
        quote.setCostAmount(amounts.costAmount());
        quote.setProfitAmount(amounts.profitAmount());
    }

    private String userName(Long id) {
        SysUser user = id == null ? null : userMapper.selectById(id);
        return user == null ? "未知" : user.getName();
    }

    private Map<Long, String> ownerNames(Set<Long> ids) {
        if (ids.isEmpty()) return Map.of();
        return userMapper.selectBatchIds(ids).stream().collect(Collectors.toMap(SysUser::getId, SysUser::getName));
    }
}
