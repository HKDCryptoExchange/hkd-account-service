package com.hkd.exchange.account.integration;

import com.hkd.exchange.account.BaseIntegrationTest;
import com.hkd.exchange.account.api.dto.BalanceDTO;
import com.hkd.exchange.account.api.enums.TransactionType;
import com.hkd.exchange.account.dao.entity.AccountTransactionEntity;
import com.hkd.exchange.account.dao.mapper.AccountMapper;
import com.hkd.exchange.account.dao.mapper.AccountTransactionMapper;
import com.hkd.exchange.account.dao.mapper.JournalEntryMapper;
import com.hkd.exchange.account.service.AccountService;
import com.hkd.exchange.account.service.DoubleEntryService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.*;

/**
 * 账户服务集成测试
 * 测试完整的数据库交互流程
 *
 * @author HKD Exchange
 */
class AccountIntegrationTest extends BaseIntegrationTest {

    @Autowired
    private DoubleEntryService doubleEntryService;

    @Autowired
    private AccountService accountService;

    @Autowired
    private AccountMapper accountMapper;

    @Autowired
    private AccountTransactionMapper transactionMapper;

    @Autowired
    private JournalEntryMapper journalEntryMapper;

    @Test
    @Transactional
    void testDeposit_FullFlow() {
        // Given
        String businessId = "deposit_integration_test_001";
        Long userId = 10001L;
        String currency = "USDT";
        BigDecimal amount = new BigDecimal("1000.00");

        // When - 执行充值
        AccountTransactionEntity transaction = doubleEntryService.deposit(businessId, userId, currency, amount);

        // Then - 验证交易记录
        assertNotNull(transaction);
        assertNotNull(transaction.getId());
        assertEquals(businessId, transaction.getBusinessId());
        assertEquals(TransactionType.DEPOSIT, transaction.getTransactionType());
        assertEquals(amount, transaction.getAmount());

        // 验证余额
        BalanceDTO balance = accountService.getBalance(userId, currency);
        assertNotNull(balance);
        assertEquals(0, amount.compareTo(balance.getAvailableBalance()));
        assertEquals(0, BigDecimal.ZERO.compareTo(balance.getFrozenBalance()));
        assertEquals(0, amount.compareTo(balance.getTotalBalance()));

        // 验证分录
        var entries = journalEntryMapper.selectByTransactionId(transaction.getId());
        assertNotNull(entries);
        assertFalse(entries.isEmpty());

        // 验证借贷平衡
        boolean balanced = doubleEntryService.verifyTransactionBalance(transaction.getId());
        assertTrue(balanced, "交易借贷必须平衡");
    }

    @Test
    @Transactional
    void testFreeze_FullFlow() {
        // Given - 先充值
        Long userId = 10002L;
        String currency = "USDT";
        BigDecimal depositAmount = new BigDecimal("1000.00");
        BigDecimal freezeAmount = new BigDecimal("300.00");

        doubleEntryService.deposit("deposit_for_freeze_test", userId, currency, depositAmount);

        // When - 冻结资金
        String freezeBusinessId = "freeze_integration_test_001";
        AccountTransactionEntity freezeTx = doubleEntryService.freeze(freezeBusinessId, userId, currency, freezeAmount);

        // Then - 验证交易
        assertNotNull(freezeTx);
        assertEquals(TransactionType.FREEZE, freezeTx.getTransactionType());

        // 验证余额
        BalanceDTO balance = accountService.getBalance(userId, currency);
        assertEquals(0, new BigDecimal("700.00").compareTo(balance.getAvailableBalance()));
        assertEquals(0, freezeAmount.compareTo(balance.getFrozenBalance()));
        assertEquals(0, depositAmount.compareTo(balance.getTotalBalance()));

        // 验证借贷平衡
        assertTrue(doubleEntryService.verifyTransactionBalance(freezeTx.getId()));
    }

    @Test
    @Transactional
    void testUnfreeze_FullFlow() {
        // Given - 先充值并冻结
        Long userId = 10003L;
        String currency = "USDT";
        BigDecimal depositAmount = new BigDecimal("1000.00");
        BigDecimal freezeAmount = new BigDecimal("400.00");
        BigDecimal unfreezeAmount = new BigDecimal("150.00");

        doubleEntryService.deposit("deposit_for_unfreeze_test", userId, currency, depositAmount);
        doubleEntryService.freeze("freeze_for_unfreeze_test", userId, currency, freezeAmount);

        // When - 解冻资金
        String unfreezeBusinessId = "unfreeze_integration_test_001";
        AccountTransactionEntity unfreezeTx = doubleEntryService.unfreeze(unfreezeBusinessId, userId, currency, unfreezeAmount);

        // Then - 验证交易
        assertNotNull(unfreezeTx);
        assertEquals(TransactionType.UNFREEZE, unfreezeTx.getTransactionType());

        // 验证余额
        BalanceDTO balance = accountService.getBalance(userId, currency);
        assertEquals(0, new BigDecimal("750.00").compareTo(balance.getAvailableBalance())); // 600 + 150
        assertEquals(0, new BigDecimal("250.00").compareTo(balance.getFrozenBalance())); // 400 - 150
        assertEquals(0, depositAmount.compareTo(balance.getTotalBalance()));

        // 验证借贷平衡
        assertTrue(doubleEntryService.verifyTransactionBalance(unfreezeTx.getId()));
    }

    @Test
    @Transactional
    void testIdempotency() {
        // Given
        String businessId = "idempotency_test_001";
        Long userId = 10004L;
        String currency = "USDT";
        BigDecimal amount = new BigDecimal("500.00");

        // When - 第一次充值
        AccountTransactionEntity tx1 = doubleEntryService.deposit(businessId, userId, currency, amount);

        // When - 第二次使用相同businessId充值（幂等性）
        AccountTransactionEntity tx2 = doubleEntryService.deposit(businessId, userId, currency, amount);

        // Then - 应该返回相同的交易
        assertEquals(tx1.getId(), tx2.getId());

        // 余额只增加一次
        BalanceDTO balance = accountService.getBalance(userId, currency);
        assertEquals(0, amount.compareTo(balance.getAvailableBalance()));
    }

    @Test
    @Transactional
    void testInsufficientBalance() {
        // Given
        Long userId = 10005L;
        String currency = "USDT";
        BigDecimal depositAmount = new BigDecimal("100.00");
        BigDecimal freezeAmount = new BigDecimal("200.00"); // 超过可用余额

        doubleEntryService.deposit("deposit_for_insufficient_test", userId, currency, depositAmount);

        // When & Then - 余额不足应该抛出异常
        assertThrows(IllegalStateException.class, () -> {
            doubleEntryService.freeze("freeze_insufficient_test", userId, currency, freezeAmount);
        });
    }

    @Test
    @Transactional
    void testMultipleCurrencies() {
        // Given
        Long userId = 10006L;
        BigDecimal usdtAmount = new BigDecimal("1000.00");
        BigDecimal btcAmount = new BigDecimal("0.5");

        // When - 充值多种币种
        doubleEntryService.deposit("deposit_usdt_multi", userId, "USDT", usdtAmount);
        doubleEntryService.deposit("deposit_btc_multi", userId, "BTC", btcAmount);

        // Then - 验证USDT余额
        BalanceDTO usdtBalance = accountService.getBalance(userId, "USDT");
        assertEquals(0, usdtAmount.compareTo(usdtBalance.getAvailableBalance()));

        // 验证BTC余额
        BalanceDTO btcBalance = accountService.getBalance(userId, "BTC");
        assertEquals(0, btcAmount.compareTo(btcBalance.getAvailableBalance()));

        // 验证总账户数
        var allBalances = accountService.getAllBalances(userId);
        assertEquals(2, allBalances.size());
    }
}
