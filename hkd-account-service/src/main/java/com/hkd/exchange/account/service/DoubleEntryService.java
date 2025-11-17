package com.hkd.exchange.account.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.hkd.exchange.account.api.enums.EntryType;
import com.hkd.exchange.account.api.enums.TransactionStatus;
import com.hkd.exchange.account.api.enums.TransactionType;
import com.hkd.exchange.account.dao.entity.AccountEntity;
import com.hkd.exchange.account.dao.entity.AccountTransactionEntity;
import com.hkd.exchange.account.dao.entity.JournalEntryEntity;
import com.hkd.exchange.account.dao.mapper.AccountMapper;
import com.hkd.exchange.account.dao.mapper.AccountTransactionMapper;
import com.hkd.exchange.account.dao.mapper.JournalEntryMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.redisson.api.RLock;
import org.redisson.api.RedissonClient;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.TimeUnit;

/**
 * 复式记账服务 - 核心业务逻辑
 *
 * ⚠️⚠️⚠️ 安全级别：最高 ⚠️⚠️⚠️
 *
 * 复式记账原则：
 * 1. 每笔交易至少生成2条分录（借方和贷方）
 * 2. 借方总额 = 贷方总额（必须平衡）
 * 3. 借方(DEBIT)：资产增加、负债减少
 * 4. 贷方(CREDIT)：资产减少、负债增加
 * 5. 所有操作使用分布式锁，确保并发安全
 * 6. 所有操作必须在事务中执行
 *
 * @author HKD Exchange
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class DoubleEntryService {

    private final AccountMapper accountMapper;
    private final AccountTransactionMapper transactionMapper;
    private final JournalEntryMapper journalEntryMapper;
    private final RedissonClient redissonClient;

    @Value("${hkd.account.lock-wait-time:3}")
    private long lockWaitTime;

    @Value("${hkd.account.lock-lease-time:10}")
    private long lockLeaseTime;

    @Value("${hkd.account.strict-double-entry:true}")
    private boolean strictDoubleEntry;

    /**
     * 记账分录构建器
     */
    public static class JournalEntryBuilder {
        private final List<JournalEntryEntity> entries = new ArrayList<>();
        private Long transactionId;

        public JournalEntryBuilder transactionId(Long transactionId) {
            this.transactionId = transactionId;
            return this;
        }

        public JournalEntryBuilder debit(AccountEntity account, BigDecimal amount, String remark) {
            JournalEntryEntity entry = createEntry(account, EntryType.DEBIT, amount, remark);
            entries.add(entry);
            return this;
        }

        public JournalEntryBuilder credit(AccountEntity account, BigDecimal amount, String remark) {
            JournalEntryEntity entry = createEntry(account, EntryType.CREDIT, amount, remark);
            entries.add(entry);
            return this;
        }

        private JournalEntryEntity createEntry(AccountEntity account, EntryType entryType, BigDecimal amount, String remark) {
            JournalEntryEntity entry = new JournalEntryEntity();
            entry.setTransactionId(transactionId);
            entry.setAccountId(account.getId());
            entry.setUserId(account.getUserId());
            entry.setEntryType(entryType);
            entry.setCurrency(account.getCurrency());
            entry.setAmount(amount);
            entry.setBalanceSnapshot(account.getTotalBalance());
            entry.setRemark(remark);
            return entry;
        }

        public List<JournalEntryEntity> build() {
            return entries;
        }
    }

    /**
     * 执行复式记账交易
     *
     * @param businessId 业务ID（幂等性）
     * @param transactionType 交易类型
     * @param userId 用户ID
     * @param currency 币种
     * @param amount 金额
     * @param entries 分录列表
     * @return 交易记录
     */
    @Transactional(rollbackFor = Exception.class)
    public AccountTransactionEntity executeTransaction(String businessId,
                                                        TransactionType transactionType,
                                                        Long userId,
                                                        String currency,
                                                        BigDecimal amount,
                                                        List<JournalEntryEntity> entries) {
        // 1. 幂等性检查
        AccountTransactionEntity existingTx = transactionMapper.selectByBusinessId(businessId);
        if (existingTx != null) {
            log.warn("Transaction already exists, businessId: {}", businessId);
            return existingTx;
        }

        // 2. 验证借贷平衡
        validateBalance(entries);

        // 3. 创建交易记录
        AccountTransactionEntity transaction = new AccountTransactionEntity();
        transaction.setBusinessId(businessId);
        transaction.setUserId(userId);
        transaction.setTransactionType(transactionType);
        transaction.setCurrency(currency);
        transaction.setAmount(amount);
        transaction.setFee(BigDecimal.ZERO);
        transaction.setStatus(TransactionStatus.PROCESSING);
        transactionMapper.insert(transaction);

        // 4. 更新分录的交易ID
        entries.forEach(entry -> entry.setTransactionId(transaction.getId()));

        // 5. 保存所有分录
        entries.forEach(journalEntryMapper::insert);

        // 6. 更新交易状态为成功
        transaction.setStatus(TransactionStatus.SUCCESS);
        transaction.setCompletedAt(LocalDateTime.now());
        transactionMapper.updateById(transaction);

        log.info("Transaction completed, businessId: {}, transactionId: {}, entries: {}",
                businessId, transaction.getId(), entries.size());

        return transaction;
    }

    /**
     * 验证借贷平衡
     * 借方总额 = 贷方总额
     */
    private void validateBalance(List<JournalEntryEntity> entries) {
        if (entries == null || entries.isEmpty()) {
            throw new IllegalArgumentException("Journal entries cannot be empty");
        }

        BigDecimal debitTotal = BigDecimal.ZERO;
        BigDecimal creditTotal = BigDecimal.ZERO;

        for (JournalEntryEntity entry : entries) {
            if (entry.getEntryType() == EntryType.DEBIT) {
                debitTotal = debitTotal.add(entry.getAmount());
            } else {
                creditTotal = creditTotal.add(entry.getAmount());
            }
        }

        if (debitTotal.compareTo(creditTotal) != 0) {
            String error = String.format("Journal entries not balanced! Debit: %s, Credit: %s",
                    debitTotal, creditTotal);
            log.error(error);
            if (strictDoubleEntry) {
                throw new IllegalStateException(error);
            }
        }

        log.debug("Balance validated, debit: {}, credit: {}", debitTotal, creditTotal);
    }

    /**
     * 充值交易（复式记账）
     *
     * 借：用户账户 +amount（资产增加）
     * 贷：系统账户 -amount（负债增加）
     */
    @Transactional(rollbackFor = Exception.class)
    public AccountTransactionEntity deposit(String businessId, Long userId, String currency, BigDecimal amount) {
        String lockKey = String.format("account:lock:%d:%s", userId, currency);
        RLock lock = redissonClient.getLock(lockKey);

        try {
            if (!lock.tryLock(lockWaitTime, lockLeaseTime, TimeUnit.SECONDS)) {
                throw new IllegalStateException("Failed to acquire lock for deposit");
            }

            // 查询或创建用户账户
            AccountEntity userAccount = getOrCreateAccount(userId, currency);

            // 增加余额
            BigDecimal balanceBefore = userAccount.getAvailableBalance();
            userAccount.addAvailableBalance(amount);
            accountMapper.updateById(userAccount);

            // 构建分录
            JournalEntryBuilder builder = new JournalEntryBuilder();
            List<JournalEntryEntity> entries = builder
                    .debit(userAccount, amount, "充值入账")
                    .build();

            // 执行交易
            AccountTransactionEntity transaction = executeTransaction(
                    businessId, TransactionType.DEPOSIT, userId, currency, amount, entries);

            transaction.setBalanceBefore(balanceBefore);
            transaction.setBalanceAfter(userAccount.getAvailableBalance());
            transactionMapper.updateById(transaction);

            return transaction;
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Interrupted while acquiring lock", e);
        } finally {
            if (lock.isHeldByCurrentThread()) {
                lock.unlock();
            }
        }
    }

    /**
     * 资金冻结（复式记账）
     *
     * 借：冻结账户 +amount
     * 贷：可用账户 -amount
     */
    @Transactional(rollbackFor = Exception.class)
    public AccountTransactionEntity freeze(String businessId, Long userId, String currency, BigDecimal amount) {
        String lockKey = String.format("account:lock:%d:%s", userId, currency);
        RLock lock = redissonClient.getLock(lockKey);

        try {
            if (!lock.tryLock(lockWaitTime, lockLeaseTime, TimeUnit.SECONDS)) {
                throw new IllegalStateException("Failed to acquire lock for freeze");
            }

            // 查询账户
            AccountEntity account = getOrCreateAccount(userId, currency);

            // 冻结资金
            BigDecimal balanceBefore = account.getAvailableBalance();
            account.freeze(amount);
            accountMapper.updateById(account);

            // 构建分录（内部转账，可用余额转为冻结余额）
            JournalEntryBuilder builder = new JournalEntryBuilder();
            List<JournalEntryEntity> entries = builder
                    .debit(account, amount, "资金冻结")
                    .credit(account, amount, "资金冻结")
                    .build();

            // 执行交易
            AccountTransactionEntity transaction = executeTransaction(
                    businessId, TransactionType.FREEZE, userId, currency, amount, entries);

            transaction.setBalanceBefore(balanceBefore);
            transaction.setBalanceAfter(account.getAvailableBalance());
            transactionMapper.updateById(transaction);

            return transaction;
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Interrupted while acquiring lock", e);
        } finally {
            if (lock.isHeldByCurrentThread()) {
                lock.unlock();
            }
        }
    }

    /**
     * 资金解冻（复式记账）
     */
    @Transactional(rollbackFor = Exception.class)
    public AccountTransactionEntity unfreeze(String businessId, Long userId, String currency, BigDecimal amount) {
        String lockKey = String.format("account:lock:%d:%s", userId, currency);
        RLock lock = redissonClient.getLock(lockKey);

        try {
            if (!lock.tryLock(lockWaitTime, lockLeaseTime, TimeUnit.SECONDS)) {
                throw new IllegalStateException("Failed to acquire lock for unfreeze");
            }

            // 查询账户
            AccountEntity account = getOrCreateAccount(userId, currency);

            // 解冻资金
            BigDecimal balanceBefore = account.getAvailableBalance();
            account.unfreeze(amount);
            accountMapper.updateById(account);

            // 构建分录
            JournalEntryBuilder builder = new JournalEntryBuilder();
            List<JournalEntryEntity> entries = builder
                    .debit(account, amount, "资金解冻")
                    .credit(account, amount, "资金解冻")
                    .build();

            // 执行交易
            AccountTransactionEntity transaction = executeTransaction(
                    businessId, TransactionType.UNFREEZE, userId, currency, amount, entries);

            transaction.setBalanceBefore(balanceBefore);
            transaction.setBalanceAfter(account.getAvailableBalance());
            transactionMapper.updateById(transaction);

            return transaction;
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Interrupted while acquiring lock", e);
        } finally {
            if (lock.isHeldByCurrentThread()) {
                lock.unlock();
            }
        }
    }

    /**
     * 获取或创建账户
     */
    private AccountEntity getOrCreateAccount(Long userId, String currency) {
        LambdaQueryWrapper<AccountEntity> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(AccountEntity::getUserId, userId)
                .eq(AccountEntity::getCurrency, currency)
                .eq(AccountEntity::getDeleted, false);

        AccountEntity account = accountMapper.selectOne(wrapper);

        if (account == null) {
            // 创建新账户
            account = new AccountEntity();
            account.setUserId(userId);
            account.setCurrency(currency);
            account.setAvailableBalance(BigDecimal.ZERO);
            account.setFrozenBalance(BigDecimal.ZERO);
            account.setTotalBalance(BigDecimal.ZERO);
            account.setVersion(0L);
            accountMapper.insert(account);
            log.info("Created new account for user: {}, currency: {}", userId, currency);
        }

        return account;
    }

    /**
     * 验证交易的借贷平衡
     */
    public boolean verifyTransactionBalance(Long transactionId) {
        BigDecimal balance = journalEntryMapper.validateBalance(transactionId);
        return balance.compareTo(BigDecimal.ZERO) == 0;
    }
}
