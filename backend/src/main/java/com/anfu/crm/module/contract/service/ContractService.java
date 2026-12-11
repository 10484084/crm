package com.anfu.crm.module.contract.service;

import com.anfu.crm.common.api.PageResult;
import com.anfu.crm.common.error.BizException;
import com.anfu.crm.common.error.ErrorCode;
import com.anfu.crm.common.service.BizSequenceService;
import com.anfu.crm.common.util.IdCardUtils;
import com.anfu.crm.module.contract.dto.ContractDtos.ContractView;
import com.anfu.crm.module.contract.dto.ContractDtos.CreateRequest;
import com.anfu.crm.module.contract.dto.ContractDtos.ItemView;
import com.anfu.crm.module.contract.dto.ContractDtos.PublicAmounts;
import com.anfu.crm.module.contract.dto.ContractDtos.PublicContractView;
import com.anfu.crm.module.contract.dto.ContractDtos.PublicItemView;
import com.anfu.crm.module.contract.dto.ContractDtos.SignLinkResponse;
import com.anfu.crm.module.contract.dto.ContractDtos.SignResult;
import com.anfu.crm.module.contract.dto.ContractDtos.SignatureView;
import com.anfu.crm.module.contract.dto.ContractDtos.VoidRequest;
import com.anfu.crm.module.contract.entity.Contract;
import com.anfu.crm.module.contract.entity.ContractItem;
import com.anfu.crm.module.contract.entity.ContractSignRecord;
import com.anfu.crm.module.contract.mapper.ContractItemMapper;
import com.anfu.crm.module.contract.mapper.ContractMapper;
import com.anfu.crm.module.contract.mapper.ContractSignRecordMapper;
import com.anfu.crm.module.customer.entity.Customer;
import com.anfu.crm.module.customer.entity.CustomerFollow;
import com.anfu.crm.module.customer.mapper.CustomerFollowMapper;
import com.anfu.crm.module.customer.mapper.CustomerMapper;
import com.anfu.crm.module.log.service.OperationLogService;
import com.anfu.crm.module.quote.dto.QuoteDtos.QuoteView;
import com.anfu.crm.module.quote.service.QuoteService;
import com.anfu.crm.module.settings.service.SystemSettingService;
import com.anfu.crm.module.user.entity.SysUser;
import com.anfu.crm.module.user.mapper.SysUserMapper;
import com.anfu.crm.security.AesCipher;
import com.anfu.crm.security.SecurityUtils;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.util.Base64;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class ContractService {
    public static final String PENDING_CUSTOMER = "PENDING_CUSTOMER";
    public static final String PENDING_SALES = "PENDING_SALES";
    public static final String ACTIVE = "ACTIVE";
    public static final String VOIDED = "VOIDED";

    private final ContractMapper contractMapper;
    private final ContractItemMapper itemMapper;
    private final ContractSignRecordMapper signRecordMapper;
    private final CustomerMapper customerMapper;
    private final CustomerFollowMapper followMapper;
    private final SysUserMapper userMapper;
    private final QuoteService quoteService;
    private final BizSequenceService sequenceService;
    private final AesCipher aesCipher;
    private final OperationLogService logService;
    private final SystemSettingService settingService;
    private final SecureRandom secureRandom = new SecureRandom();

    @Transactional
    public ContractView create(CreateRequest request) {
        QuoteView quote = quoteService.latestByCustomer(request.customerId());
        if (quote == null) {
            throw new BizException(ErrorCode.BAD_REQUEST, "合同必须基于报价生成，请先创建报价单");
        }
        if (!IdCardUtils.isValid(request.signerIdCard())) {
            throw new BizException(ErrorCode.BAD_REQUEST, "请输入正确的 18 位身份证号");
        }
        BigDecimal payAmount = resolvePayAmount(request, quote.totalAmount());
        Customer customer = requireCustomer(request.customerId());
        Contract contract = new Contract();
        contract.setContractNo(sequenceService.next("HT", 2));
        contract.setOwnerId(customer.getOwnerId());
        contract.setCustomerId(customer.getId());
        contract.setQuoteId(quote.id());
        contract.setCustomerName(customer.getName());
        contract.setTotalAmount(quote.totalAmount());
        contract.setStatus(PENDING_CUSTOMER);
        contract.setSignerName(request.signerName().trim());
        contract.setSignerIdCardCipher(aesCipher.encrypt(request.signerIdCard().toUpperCase()));
        contract.setSignerPhone(request.signerPhone());
        contract.setSignerAddress(request.signerAddress().trim());
        contract.setPayType("暂不约定".equals(request.payType()) ? null : request.payType());
        contract.setPayAmount(payAmount);
        contract.setVersion(0);
        contractMapper.insert(contract);
        copyItems(contract.getId(), quote);
        updateCustomer(customer, "PENDING_SIGN", "合同待客户签署");
        addFollow(customer.getId(), "生成合同 " + contract.getContractNo() + "（合同额 ¥" + contract.getTotalAmount() + "），待客户签署", SecurityUtils.current().id());
        return detail(contract.getId());
    }

    public PageResult<ContractView> list(String keyword, String status, Long customerId, long page, long size) {
        LambdaQueryWrapper<Contract> wrapper = Wrappers.lambdaQuery();
        if (!SecurityUtils.current().isAdmin()) {
            wrapper.eq(Contract::getOwnerId, SecurityUtils.current().id());
        }
        if (customerId != null) wrapper.eq(Contract::getCustomerId, customerId);
        if ("IN_PROGRESS".equals(status)) {
            wrapper.in(Contract::getStatus, PENDING_CUSTOMER, PENDING_SALES);
        } else if (StringUtils.hasText(status)) {
            wrapper.eq(Contract::getStatus, status);
        }
        if (StringUtils.hasText(keyword)) {
            String like = "%" + keyword.trim() + "%";
            wrapper.and(w -> w.like(Contract::getContractNo, like).or().like(Contract::getCustomerName, like));
        }
        wrapper.orderByDesc(Contract::getCreatedAt).orderByDesc(Contract::getId);
        Page<Contract> result = contractMapper.selectPage(new Page<>(Math.max(page, 1), Math.min(Math.max(size, 1), 100)), wrapper);
        Map<Long, String> owners = userNames(result.getRecords().stream().map(Contract::getOwnerId).collect(Collectors.toSet()));
        List<ContractView> views = result.getRecords().stream()
                .map(contract -> toView(contract, owners.get(contract.getOwnerId()), false)).toList();
        return new PageResult<>(views, result.getTotal(), page, size);
    }

    public ContractView detail(Long id) {
        return toView(requireAccessible(id), userName(requireAccessible(id).getOwnerId()), true);
    }

    public ContractView adminDetail(Long id) {
        Contract contract = requireContract(id);
        return toView(contract, userName(contract.getOwnerId()), true);
    }

    @Transactional
    public SignLinkResponse createSignLink(Long id) {
        Contract contract = requireAccessible(id);
        if (!PENDING_CUSTOMER.equals(contract.getStatus())) {
            throw new BizException(ErrorCode.CONFLICT, "仅待客户签署的合同可生成签署链接");
        }
        byte[] bytes = new byte[24];
        secureRandom.nextBytes(bytes);
        String code = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
        contract.setSignCodeHash(hash(code));
        contract.setUpdatedAt(LocalDateTime.now());
        contractMapper.updateById(contract);
        return new SignLinkResponse(contract.getContractNo(), code);
    }

    public PublicContractView publicDetail(String contractNo, String code) {
        Contract contract = verifyPublicLink(contractNo, code);
        QuoteView quote = quoteService.adminDetail(contract.getQuoteId());
        List<PublicItemView> items = itemMapper.selectList(Wrappers.<ContractItem>lambdaQuery()
                        .eq(ContractItem::getContractId, contract.getId()).orderByAsc(ContractItem::getId))
                .stream().map(item -> new PublicItemView(item.getProductName(), item.getBrand(), item.getModel(),
                        item.getMode(), item.getUnit(), item.getQty(), item.getSalePrice(), item.getLineAmount())).toList();
        PublicAmounts amounts = new PublicAmounts(quote.goodsAmount(), quote.vasMeAmount(), quote.vasSelfAmount(),
                quote.discountAmount(), quote.totalAmount());
        var company = settingService.company();
        return new PublicContractView(contract.getContractNo(), contract.getCustomerName(), contract.getStatus(),
                contract.getTotalAmount(), contract.getSignerName(),
                IdCardUtils.mask(aesCipher.decrypt(contract.getSignerIdCardCipher())),
                maskPhone(contract.getSignerPhone()), contract.getSignerAddress(), contract.getPayType(), contract.getPayAmount(),
                contract.getCreatedAt(), amounts, items, company.name(), company.phone(), company.address());
    }

    @Transactional
    public SignResult clientSign(String contractNo, String code, String signatureData, String ip, String userAgent) {
        Contract contract = verifyPublicLink(contractNo, code);
        validateSignature(signatureData);
        LocalDateTime now = LocalDateTime.now();
        int updated = contractMapper.update(null, Wrappers.<Contract>lambdaUpdate()
                .eq(Contract::getId, contract.getId()).eq(Contract::getStatus, PENDING_CUSTOMER)
                .set(Contract::getStatus, PENDING_SALES).set(Contract::getClientSignedAt, now)
                .set(Contract::getUpdatedAt, now).set(Contract::getVersion, contract.getVersion() + 1));
        if (updated == 0) throw new BizException(ErrorCode.CONFLICT, "该合同已完成签署或已失效");
        saveSignature(contract.getId(), "CUSTOMER", signatureData, ip, userAgent, now);
        addFollow(contract.getCustomerId(), "客户" + contract.getSignerName() + "已签署合同 " + contractNo + "，待我方签署，合同尚未成立", null);
        logService.record(null, contract.getSignerName(), "CUSTOMER", "CONTRACT", contractNo,
                "客户签字完成，待我方签署", ip);
        return new SignResult(contractNo, PENDING_SALES, "客户已签署，等待业务员签署（合同尚未成立）");
    }

    @Transactional
    public SignResult salesSign(Long id, String signatureData, String ip, String userAgent) {
        Contract contract = requireAccessible(id);
        if (!PENDING_SALES.equals(contract.getStatus())) {
            throw new BizException(ErrorCode.CONFLICT, "仅待业务员签署的合同可执行此操作");
        }
        validateSignature(signatureData);
        LocalDateTime now = LocalDateTime.now();
        int updated = contractMapper.update(null, Wrappers.<Contract>lambdaUpdate()
                .eq(Contract::getId, id).eq(Contract::getStatus, PENDING_SALES)
                .set(Contract::getStatus, ACTIVE).set(Contract::getSalesSignedAt, now)
                .set(Contract::getUpdatedAt, now).set(Contract::getVersion, contract.getVersion() + 1));
        if (updated == 0) throw new BizException(ErrorCode.CONFLICT, "合同状态已变化，请刷新");
        saveSignature(id, "SALES", signatureData, ip, userAgent, now);
        Customer customer = requireCustomer(contract.getCustomerId());
        updateCustomer(customer, "SIGNED", "已签合同 " + contract.getContractNo());
        addFollow(customer.getId(), "合同 " + contract.getContractNo() + " 双方签署完成，合同成立", SecurityUtils.current().id());
        return new SignResult(contract.getContractNo(), ACTIVE, "合同已成立，客户转为已签约");
    }

    @Transactional
    public void voidContract(Long id, VoidRequest request) {
        Contract contract = requireAccessible(id);
        if (VOIDED.equals(contract.getStatus())) throw new BizException(ErrorCode.CONFLICT, "该合同已作废");
        String reason = request.reason().trim() + (StringUtils.hasText(request.memo()) ? "：" + request.memo().trim() : "");
        LocalDateTime now = LocalDateTime.now();
        Long userId = SecurityUtils.current().id();
        int updated = contractMapper.update(null, Wrappers.<Contract>lambdaUpdate()
                .eq(Contract::getId, id).ne(Contract::getStatus, VOIDED)
                .set(Contract::getStatus, VOIDED).set(Contract::getVoidedAt, now)
                .set(Contract::getVoidedBy, userId).set(Contract::getVoidReason, reason)
                .set(Contract::getUpdatedAt, now).set(Contract::getVersion, contract.getVersion() + 1));
        if (updated == 0) throw new BizException(ErrorCode.CONFLICT, "该合同已作废");
        Customer customer = requireCustomer(contract.getCustomerId());
        updateCustomer(customer, "FOLLOWING", "合同已作废 · " + reason);
        addFollow(customer.getId(), "合同 " + contract.getContractNo() + " 已作废（" + reason + "）", userId);
    }

    private ContractView toView(Contract contract, String ownerName, boolean includeDetail) {
        QuoteView quote = includeDetail ? quoteService.adminDetail(contract.getQuoteId()) : null;
        List<ItemView> items = includeDetail ? itemMapper.selectList(Wrappers.<ContractItem>lambdaQuery()
                        .eq(ContractItem::getContractId, contract.getId()).orderByAsc(ContractItem::getId))
                .stream().map(item -> new ItemView(item.getId(), item.getProductName(), item.getBrand(), item.getModel(),
                        item.getMode(), item.getUnit(), item.getQty(), item.getSalePrice(), item.getCostPrice(),
                        item.getLineAmount())).toList() : List.of();
        List<SignatureView> signatures = includeDetail ? signRecordMapper.selectList(Wrappers.<ContractSignRecord>lambdaQuery()
                        .eq(ContractSignRecord::getContractId, contract.getId()).orderByAsc(ContractSignRecord::getId))
                .stream().map(sign -> new SignatureView(sign.getRole(), sign.getSignatureUrl(), sign.getIp(), sign.getSignedAt())).toList() : List.of();
        String idCard = contract.getSignerIdCardCipher() == null ? null : IdCardUtils.mask(aesCipher.decrypt(contract.getSignerIdCardCipher()));
        return new ContractView(contract.getId(), contract.getContractNo(), contract.getOwnerId(), ownerName,
                contract.getCustomerId(), contract.getQuoteId(), quote == null ? null : quote.quoteNo(), contract.getCustomerName(),
                contract.getStatus(), contract.getTotalAmount(), contract.getSignerName(), idCard, contract.getSignerPhone(),
                contract.getSignerAddress(), contract.getPayType(), contract.getPayAmount(), contract.getClientSignedAt(),
                contract.getSalesSignedAt(), contract.getVoidedAt(), contract.getVoidedBy() == null ? null : userName(contract.getVoidedBy()),
                contract.getVoidReason(), contract.getCreatedAt(), quote == null ? null : new com.anfu.crm.module.quote.dto.QuoteDtos.Amounts(
                        quote.goodsAmount(), quote.vasMeAmount(), quote.vasSelfAmount(), quote.discountAmount(), quote.totalAmount(),
                        quote.costAmount(), quote.profitAmount()), items, signatures);
    }

    private void copyItems(Long contractId, QuoteView quote) {
        quote.items().forEach(source -> {
            ContractItem item = new ContractItem();
            item.setContractId(contractId);
            item.setProductName(source.productName());
            item.setBrand(source.brand());
            item.setModel(source.model());
            item.setMode(source.mode());
            item.setUnit(source.unit());
            item.setQty(source.qty());
            item.setSalePrice(source.salePrice());
            item.setCostPrice(source.costPrice());
            item.setLineAmount(source.lineAmount());
            itemMapper.insert(item);
        });
    }

    private BigDecimal resolvePayAmount(CreateRequest request, BigDecimal total) {
        if ("暂不约定".equals(request.payType())) return null;
        if ("全款".equals(request.payType())) return total;
        BigDecimal amount = request.payAmount() == null ? BigDecimal.ZERO : request.payAmount();
        if (amount.compareTo(total) > 0) throw new BizException(ErrorCode.BAD_REQUEST, "约定收款金额不能大于合同总额");
        return amount;
    }

    private Contract verifyPublicLink(String contractNo, String code) {
        Contract contract = contractMapper.selectOne(Wrappers.<Contract>lambdaQuery().eq(Contract::getContractNo, contractNo));
        if (contract == null || !StringUtils.hasText(contract.getSignCodeHash())
                || !MessageDigest.isEqual(contract.getSignCodeHash().getBytes(), hash(code).getBytes())
                || !PENDING_CUSTOMER.equals(contract.getStatus())) {
            throw new BizException(ErrorCode.CONFLICT, "链接无效或合同状态已变更");
        }
        return contract;
    }

    private String hash(String value) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
                    .digest((value == null ? "" : value).getBytes(java.nio.charset.StandardCharsets.UTF_8)));
        } catch (Exception ex) {
            throw new IllegalStateException("签署码校验失败", ex);
        }
    }

    private String maskPhone(String phone) {
        if (phone == null || phone.length() != 11) {
            return phone;
        }
        return phone.substring(0, 3) + "****" + phone.substring(7);
    }

    private void validateSignature(String data) {
        if (!StringUtils.hasText(data) || data.length() > 2_000_000) {
            throw new BizException(ErrorCode.BAD_REQUEST, "请提供有效的手写签名图片");
        }
        boolean png = data.startsWith("data:image/png;base64,");
        boolean jpeg = data.startsWith("data:image/jpeg;base64,");
        if (!png && !jpeg) {
            throw new BizException(ErrorCode.BAD_REQUEST, "请提供有效的手写签名图片");
        }
        try {
            byte[] image = Base64.getDecoder().decode(data.substring(data.indexOf(',') + 1));
            boolean validPng = png && image.length >= 8
                    && (image[0] & 0xFF) == 0x89 && image[1] == 0x50 && image[2] == 0x4E && image[3] == 0x47;
            boolean validJpeg = jpeg && image.length >= 3
                    && (image[0] & 0xFF) == 0xFF && (image[1] & 0xFF) == 0xD8 && (image[2] & 0xFF) == 0xFF;
            if (!validPng && !validJpeg) {
                throw new BizException(ErrorCode.BAD_REQUEST, "请提供有效的手写签名图片");
            }
        } catch (IllegalArgumentException ex) {
            throw new BizException(ErrorCode.BAD_REQUEST, "请提供有效的手写签名图片");
        }
    }

    private void saveSignature(Long contractId, String role, String data, String ip, String userAgent, LocalDateTime now) {
        ContractSignRecord sign = new ContractSignRecord();
        sign.setContractId(contractId);
        sign.setRole(role);
        sign.setSignatureUrl(data);
        sign.setIp(ip);
        sign.setUserAgent(userAgent == null ? null : userAgent.substring(0, Math.min(userAgent.length(), 255)));
        sign.setSignedAt(now);
        signRecordMapper.insert(sign);
    }

    private Contract requireAccessible(Long id) {
        Contract contract = requireContract(id);
        if (!SecurityUtils.current().isAdmin() && !Objects.equals(contract.getOwnerId(), SecurityUtils.current().id())) {
            throw new BizException(ErrorCode.FORBIDDEN, "无权操作该合同");
        }
        return contract;
    }

    private Contract requireContract(Long id) {
        Contract contract = contractMapper.selectById(id);
        if (contract == null) throw new BizException(ErrorCode.NOT_FOUND, "合同不存在");
        return contract;
    }

    private Customer requireCustomer(Long id) {
        Customer customer = customerMapper.selectById(id);
        if (customer == null) throw new BizException(ErrorCode.NOT_FOUND, "客户不存在");
        if (!SecurityUtils.current().isAdmin() && !Objects.equals(customer.getOwnerId(), SecurityUtils.current().id())) {
            throw new BizException(ErrorCode.FORBIDDEN, "无权操作该客户");
        }
        return customer;
    }

    private void updateCustomer(Customer customer, String status, String summary) {
        customer.setStatus(status);
        customer.setSummary(summary);
        customer.setUpdatedAt(LocalDateTime.now());
        customerMapper.updateById(customer);
    }

    private void addFollow(Long customerId, String content, Long operatorId) {
        CustomerFollow follow = new CustomerFollow();
        follow.setCustomerId(customerId);
        follow.setContent(content);
        follow.setOperatorId(operatorId);
        followMapper.insert(follow);
    }

    private String userName(Long id) {
        SysUser user = id == null ? null : userMapper.selectById(id);
        return user == null ? "未知" : user.getName();
    }

    private Map<Long, String> userNames(Set<Long> ids) {
        if (ids.isEmpty()) return Map.of();
        return userMapper.selectBatchIds(ids).stream().collect(Collectors.toMap(SysUser::getId, SysUser::getName));
    }
}
