package com.hkd.exchange.account.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.hkd.exchange.account.api.dto.AccountDTO;
import com.hkd.exchange.account.api.dto.BalanceDTO;
import com.hkd.exchange.account.api.dto.TransactionDTO;
import com.hkd.exchange.account.api.enums.AccountType;
import com.hkd.exchange.account.dao.entity.AccountEntity;
import com.hkd.exchange.account.dao.entity.AccountTransactionEntity;
import com.hkd.exchange.account.dao.mapper.AccountMapper;
import com.hkd.exchange.account.dao.mapper.AccountTransactionMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.util.List;
import java.util.stream.Collectors;

/**
 * 账户服务
 *
 * @author HKD Exchange
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class AccountService {

    private final AccountMapper accountMapper;
    private final AccountTransactionMapper transactionMapper;

    /**
     * 查询用户余额（带缓存）
     *
     * @param userId 用户ID
     * @param currency 币种
     * @return 余额DTO
     */
    @Cacheable(value = "balance-cache", key = "#userId + ':' + #currency")
    public BalanceDTO getBalance(Long userId, String currency) {
        LambdaQueryWrapper<AccountEntity> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(AccountEntity::getUserId, userId)
                .eq(AccountEntity::getCurrency, currency)
                .eq(AccountEntity::getAccountType, AccountType.SPOT)
                .eq(AccountEntity::getDeleted, false);

        AccountEntity account = accountMapper.selectOne(wrapper);

        if (account == null) {
            // 账户不存在，返回零余额
            return new BalanceDTO(currency, BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO);
        }

        BalanceDTO balanceDTO = new BalanceDTO();
        balanceDTO.setCurrency(currency);
        balanceDTO.setAvailableBalance(account.getAvailableBalance());
        balanceDTO.setFrozenBalance(account.getFrozenBalance());
        balanceDTO.setTotalBalance(account.getTotalBalance());

        log.debug("查询余额: userId={}, currency={}, available={}, frozen={}, total={}",
                userId, currency, account.getAvailableBalance(), account.getFrozenBalance(), account.getTotalBalance());

        return balanceDTO;
    }

    /**
     * 查询用户所有余额
     *
     * @param userId 用户ID
     * @return 余额列表
     */
    public List<BalanceDTO> getAllBalances(Long userId) {
        LambdaQueryWrapper<AccountEntity> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(AccountEntity::getUserId, userId)
                .eq(AccountEntity::getAccountType, AccountType.SPOT)
                .eq(AccountEntity::getDeleted, false)
                .orderByDesc(AccountEntity::getTotalBalance);

        List<AccountEntity> accounts = accountMapper.selectList(wrapper);

        return accounts.stream()
                .map(account -> {
                    BalanceDTO dto = new BalanceDTO();
                    dto.setCurrency(account.getCurrency());
                    dto.setAvailableBalance(account.getAvailableBalance());
                    dto.setFrozenBalance(account.getFrozenBalance());
                    dto.setTotalBalance(account.getTotalBalance());
                    return dto;
                })
                .collect(Collectors.toList());
    }

    /**
     * 查询账户详情
     *
     * @param userId 用户ID
     * @param currency 币种
     * @return 账户DTO
     */
    public AccountDTO getAccount(Long userId, String currency) {
        LambdaQueryWrapper<AccountEntity> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(AccountEntity::getUserId, userId)
                .eq(AccountEntity::getCurrency, currency)
                .eq(AccountEntity::getAccountType, AccountType.SPOT)
                .eq(AccountEntity::getDeleted, false);

        AccountEntity account = accountMapper.selectOne(wrapper);

        if (account == null) {
            return null;
        }

        return convertToDTO(account);
    }

    /**
     * 查询用户所有账户
     *
     * @param userId 用户ID
     * @return 账户列表
     */
    public List<AccountDTO> getAllAccounts(Long userId) {
        List<AccountEntity> accounts = accountMapper.selectByUserId(userId);
        return accounts.stream()
                .map(this::convertToDTO)
                .collect(Collectors.toList());
    }

    /**
     * 分页查询用户交易记录
     *
     * @param userId 用户ID
     * @param pageNum 页码
     * @param pageSize 每页数量
     * @return 交易记录分页
     */
    public IPage<TransactionDTO> getTransactions(Long userId, Integer pageNum, Integer pageSize) {
        Page<AccountTransactionEntity> page = new Page<>(pageNum, pageSize);
        IPage<AccountTransactionEntity> transactionPage = transactionMapper.selectPageByUserId(page, userId);

        return transactionPage.convert(this::convertToTransactionDTO);
    }

    /**
     * 根据币种分页查询交易记录
     *
     * @param userId 用户ID
     * @param currency 币种
     * @param pageNum 页码
     * @param pageSize 每页数量
     * @return 交易记录分页
     */
    public IPage<TransactionDTO> getTransactionsByCurrency(Long userId, String currency, Integer pageNum, Integer pageSize) {
        Page<AccountTransactionEntity> page = new Page<>(pageNum, pageSize);
        IPage<AccountTransactionEntity> transactionPage = transactionMapper.selectPageByUserIdAndCurrency(page, userId, currency);

        return transactionPage.convert(this::convertToTransactionDTO);
    }

    /**
     * 根据业务ID查询交易
     *
     * @param businessId 业务ID
     * @return 交易DTO
     */
    public TransactionDTO getTransactionByBusinessId(String businessId) {
        AccountTransactionEntity transaction = transactionMapper.selectByBusinessId(businessId);
        if (transaction == null) {
            return null;
        }
        return convertToTransactionDTO(transaction);
    }

    /**
     * 实体转DTO
     */
    private AccountDTO convertToDTO(AccountEntity entity) {
        AccountDTO dto = new AccountDTO();
        dto.setId(entity.getId());
        dto.setUserId(entity.getUserId());
        dto.setAccountType(entity.getAccountType());
        dto.setCurrency(entity.getCurrency());
        dto.setAvailableBalance(entity.getAvailableBalance());
        dto.setFrozenBalance(entity.getFrozenBalance());
        dto.setTotalBalance(entity.getTotalBalance());
        dto.setCreatedAt(entity.getCreatedAt());
        dto.setUpdatedAt(entity.getUpdatedAt());
        return dto;
    }

    /**
     * 交易实体转DTO
     */
    private TransactionDTO convertToTransactionDTO(AccountTransactionEntity entity) {
        TransactionDTO dto = new TransactionDTO();
        dto.setId(entity.getId());
        dto.setBusinessId(entity.getBusinessId());
        dto.setUserId(entity.getUserId());
        dto.setTransactionType(entity.getTransactionType());
        dto.setCurrency(entity.getCurrency());
        dto.setAmount(entity.getAmount());
        dto.setFee(entity.getFee());
        dto.setStatus(entity.getStatus());
        dto.setBalanceBefore(entity.getBalanceBefore());
        dto.setBalanceAfter(entity.getBalanceAfter());
        dto.setRemark(entity.getRemark());
        dto.setCreatedAt(entity.getCreatedAt());
        dto.setCompletedAt(entity.getCompletedAt());
        return dto;
    }
}
