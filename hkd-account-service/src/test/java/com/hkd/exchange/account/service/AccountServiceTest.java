package com.hkd.exchange.account.service;

import com.hkd.exchange.account.api.dto.BalanceDTO;
import com.hkd.exchange.account.api.enums.AccountType;
import com.hkd.exchange.account.dao.entity.AccountEntity;
import com.hkd.exchange.account.dao.mapper.AccountMapper;
import com.hkd.exchange.account.dao.mapper.AccountTransactionMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.Arrays;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

/**
 * 账户服务测试
 *
 * @author HKD Exchange
 */
@ExtendWith(MockitoExtension.class)
class AccountServiceTest {

    @Mock
    private AccountMapper accountMapper;

    @Mock
    private AccountTransactionMapper transactionMapper;

    @InjectMocks
    private AccountService accountService;

    private AccountEntity testAccount;

    @BeforeEach
    void setUp() {
        testAccount = new AccountEntity();
        testAccount.setId(1L);
        testAccount.setUserId(1001L);
        testAccount.setAccountType(AccountType.SPOT);
        testAccount.setCurrency("USDT");
        testAccount.setAvailableBalance(new BigDecimal("1000.00"));
        testAccount.setFrozenBalance(new BigDecimal("200.00"));
        testAccount.setTotalBalance(new BigDecimal("1200.00"));
    }

    @Test
    void testGetBalance_AccountExists() {
        // Given
        Long userId = 1001L;
        String currency = "USDT";
        when(accountMapper.selectOne(any())).thenReturn(testAccount);

        // When
        BalanceDTO balance = accountService.getBalance(userId, currency);

        // Then
        assertNotNull(balance);
        assertEquals(currency, balance.getCurrency());
        assertEquals(0, new BigDecimal("1000.00").compareTo(balance.getAvailableBalance()));
        assertEquals(0, new BigDecimal("200.00").compareTo(balance.getFrozenBalance()));
        assertEquals(0, new BigDecimal("1200.00").compareTo(balance.getTotalBalance()));
    }

    @Test
    void testGetBalance_AccountNotExists() {
        // Given
        Long userId = 1001L;
        String currency = "BTC";
        when(accountMapper.selectOne(any())).thenReturn(null);

        // When
        BalanceDTO balance = accountService.getBalance(userId, currency);

        // Then
        assertNotNull(balance);
        assertEquals(currency, balance.getCurrency());
        assertEquals(0, BigDecimal.ZERO.compareTo(balance.getAvailableBalance()));
        assertEquals(0, BigDecimal.ZERO.compareTo(balance.getFrozenBalance()));
        assertEquals(0, BigDecimal.ZERO.compareTo(balance.getTotalBalance()));
    }

    @Test
    void testGetAllBalances() {
        // Given
        Long userId = 1001L;

        AccountEntity usdtAccount = new AccountEntity();
        usdtAccount.setCurrency("USDT");
        usdtAccount.setAvailableBalance(new BigDecimal("1000.00"));
        usdtAccount.setFrozenBalance(new BigDecimal("200.00"));
        usdtAccount.setTotalBalance(new BigDecimal("1200.00"));

        AccountEntity btcAccount = new AccountEntity();
        btcAccount.setCurrency("BTC");
        btcAccount.setAvailableBalance(new BigDecimal("0.5"));
        btcAccount.setFrozenBalance(BigDecimal.ZERO);
        btcAccount.setTotalBalance(new BigDecimal("0.5"));

        when(accountMapper.selectList(any())).thenReturn(Arrays.asList(usdtAccount, btcAccount));

        // When
        List<BalanceDTO> balances = accountService.getAllBalances(userId);

        // Then
        assertNotNull(balances);
        assertEquals(2, balances.size());

        BalanceDTO usdtBalance = balances.get(0);
        assertEquals("USDT", usdtBalance.getCurrency());
        assertEquals(0, new BigDecimal("1000.00").compareTo(usdtBalance.getAvailableBalance()));

        BalanceDTO btcBalance = balances.get(1);
        assertEquals("BTC", btcBalance.getCurrency());
        assertEquals(0, new BigDecimal("0.5").compareTo(btcBalance.getAvailableBalance()));
    }

    @Test
    void testGetAccount_Exists() {
        // Given
        Long userId = 1001L;
        String currency = "USDT";
        when(accountMapper.selectOne(any())).thenReturn(testAccount);

        // When
        var account = accountService.getAccount(userId, currency);

        // Then
        assertNotNull(account);
        assertEquals(testAccount.getId(), account.getId());
        assertEquals(testAccount.getUserId(), account.getUserId());
        assertEquals(testAccount.getCurrency(), account.getCurrency());
    }

    @Test
    void testGetAccount_NotExists() {
        // Given
        Long userId = 1001L;
        String currency = "ETH";
        when(accountMapper.selectOne(any())).thenReturn(null);

        // When
        var account = accountService.getAccount(userId, currency);

        // Then
        assertNull(account);
    }

    @Test
    void testGetAllAccounts() {
        // Given
        Long userId = 1001L;
        when(accountMapper.selectByUserId(userId)).thenReturn(Arrays.asList(testAccount));

        // When
        var accounts = accountService.getAllAccounts(userId);

        // Then
        assertNotNull(accounts);
        assertEquals(1, accounts.size());
        assertEquals(testAccount.getId(), accounts.get(0).getId());
    }
}
