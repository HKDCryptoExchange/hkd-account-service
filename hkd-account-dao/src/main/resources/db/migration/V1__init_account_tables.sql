-- HKD交易所账户服务 - 数据库初始化脚本
-- 复式记账系统表结构
-- 作者：HKD Exchange
-- 创建时间：2025-11-17

-- ============================================================
-- 1. 账户表 (accounts)
-- ============================================================
CREATE TABLE IF NOT EXISTS accounts
(
    id                BIGINT PRIMARY KEY,
    user_id           BIGINT         NOT NULL,
    account_type      VARCHAR(20)    NOT NULL DEFAULT 'SPOT',
    currency          VARCHAR(20)    NOT NULL,
    available_balance DECIMAL(36, 18) NOT NULL DEFAULT 0,
    frozen_balance    DECIMAL(36, 18) NOT NULL DEFAULT 0,
    total_balance     DECIMAL(36, 18) NOT NULL DEFAULT 0,
    version           BIGINT         NOT NULL DEFAULT 0,
    created_at        TIMESTAMP      NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at        TIMESTAMP      NOT NULL DEFAULT CURRENT_TIMESTAMP,
    deleted           BOOLEAN        NOT NULL DEFAULT FALSE
);

-- 索引
CREATE UNIQUE INDEX idx_accounts_user_currency ON accounts (user_id, currency, account_type) WHERE deleted = FALSE;
CREATE INDEX idx_accounts_user_id ON accounts (user_id);
CREATE INDEX idx_accounts_currency ON accounts (currency);
CREATE INDEX idx_accounts_created_at ON accounts (created_at);

-- 注释
COMMENT ON TABLE accounts IS '账户表 - 复式记账账户模型';
COMMENT ON COLUMN accounts.id IS '主键ID（雪花算法）';
COMMENT ON COLUMN accounts.user_id IS '用户ID（分库分表字段）';
COMMENT ON COLUMN accounts.account_type IS '账户类型（SPOT/FUTURES/SYSTEM/FEE）';
COMMENT ON COLUMN accounts.currency IS '币种代码';
COMMENT ON COLUMN accounts.available_balance IS '可用余额（DECIMAL 36,18 高精度）';
COMMENT ON COLUMN accounts.frozen_balance IS '冻结余额';
COMMENT ON COLUMN accounts.total_balance IS '总余额（available + frozen）';
COMMENT ON COLUMN accounts.version IS '乐观锁版本号';

-- ============================================================
-- 2. 账户交易表 (account_transactions)
-- ============================================================
CREATE TABLE IF NOT EXISTS account_transactions
(
    id               BIGINT PRIMARY KEY,
    business_id      VARCHAR(100) NOT NULL,
    user_id          BIGINT       NOT NULL,
    transaction_type VARCHAR(50)  NOT NULL,
    currency         VARCHAR(20)  NOT NULL,
    amount           DECIMAL(36, 18) NOT NULL,
    fee              DECIMAL(36, 18) NOT NULL DEFAULT 0,
    status           VARCHAR(20)  NOT NULL DEFAULT 'PENDING',
    balance_before   DECIMAL(36, 18),
    balance_after    DECIMAL(36, 18),
    remark           TEXT,
    related_tx_id    VARCHAR(100),
    created_at       TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at       TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    completed_at     TIMESTAMP,
    deleted          BOOLEAN      NOT NULL DEFAULT FALSE
);

-- 索引
CREATE UNIQUE INDEX idx_transactions_business_id ON account_transactions (business_id) WHERE deleted = FALSE;
CREATE INDEX idx_transactions_user_id ON account_transactions (user_id, created_at DESC);
CREATE INDEX idx_transactions_user_currency ON account_transactions (user_id, currency, created_at DESC);
CREATE INDEX idx_transactions_type ON account_transactions (transaction_type, created_at DESC);
CREATE INDEX idx_transactions_status ON account_transactions (status, created_at ASC);
CREATE INDEX idx_transactions_created_at ON account_transactions (created_at DESC);

-- 注释
COMMENT ON TABLE account_transactions IS '账户交易表 - 业务层面的交易记录';
COMMENT ON COLUMN account_transactions.business_id IS '业务ID（外部系统传入，幂等性保证）';
COMMENT ON COLUMN account_transactions.transaction_type IS '交易类型（DEPOSIT/WITHDRAW/TRADE_BUY/TRADE_SELL/FEE/FREEZE/UNFREEZE）';
COMMENT ON COLUMN account_transactions.status IS '交易状态（PENDING/PROCESSING/SUCCESS/FAILED/CANCELLED）';
COMMENT ON COLUMN account_transactions.balance_before IS '交易前可用余额（审计用）';
COMMENT ON COLUMN account_transactions.balance_after IS '交易后可用余额（审计用）';

-- ============================================================
-- 3. 分录表 (journal_entries) - 复式记账核心
-- ============================================================
CREATE TABLE IF NOT EXISTS journal_entries
(
    id               BIGINT PRIMARY KEY,
    transaction_id   BIGINT         NOT NULL,
    account_id       BIGINT         NOT NULL,
    user_id          BIGINT         NOT NULL,
    entry_type       VARCHAR(20)    NOT NULL,
    currency         VARCHAR(20)    NOT NULL,
    amount           DECIMAL(36, 18) NOT NULL,
    balance_snapshot DECIMAL(36, 18),
    remark           TEXT,
    created_at       TIMESTAMP      NOT NULL DEFAULT CURRENT_TIMESTAMP,
    deleted          BOOLEAN        NOT NULL DEFAULT FALSE
);

-- 索引
CREATE INDEX idx_journal_transaction_id ON journal_entries (transaction_id);
CREATE INDEX idx_journal_account_id ON journal_entries (account_id, created_at DESC);
CREATE INDEX idx_journal_user_id ON journal_entries (user_id, created_at DESC);
CREATE INDEX idx_journal_created_at ON journal_entries (created_at DESC);

-- 注释
COMMENT ON TABLE journal_entries IS '分录表 - 复式记账核心（借方DEBIT、贷方CREDIT）';
COMMENT ON COLUMN journal_entries.transaction_id IS '关联的交易ID';
COMMENT ON COLUMN journal_entries.entry_type IS '分录类型（DEBIT借方/CREDIT贷方）';
COMMENT ON COLUMN journal_entries.amount IS '金额（绝对值）';
COMMENT ON COLUMN journal_entries.balance_snapshot IS '余额快照（操作后的账户余额）';

-- ============================================================
-- 4. 账户快照表 (account_snapshots)
-- ============================================================
CREATE TABLE IF NOT EXISTS account_snapshots
(
    id                    BIGINT PRIMARY KEY,
    snapshot_date         DATE           NOT NULL,
    account_id            BIGINT         NOT NULL,
    user_id               BIGINT         NOT NULL,
    account_type          VARCHAR(20)    NOT NULL,
    currency              VARCHAR(20)    NOT NULL,
    available_balance     DECIMAL(36, 18) NOT NULL,
    frozen_balance        DECIMAL(36, 18) NOT NULL,
    total_balance         DECIMAL(36, 18) NOT NULL,
    daily_deposit         DECIMAL(36, 18) DEFAULT 0,
    daily_withdraw        DECIMAL(36, 18) DEFAULT 0,
    daily_trading_volume  DECIMAL(36, 18) DEFAULT 0,
    on_chain_balance      DECIMAL(36, 18),
    reconciliation_diff   DECIMAL(36, 18),
    reconciled            BOOLEAN        NOT NULL DEFAULT FALSE,
    remark                TEXT,
    created_at            TIMESTAMP      NOT NULL DEFAULT CURRENT_TIMESTAMP
);

-- 索引
CREATE INDEX idx_snapshots_date ON account_snapshots (snapshot_date DESC);
CREATE INDEX idx_snapshots_account_id ON account_snapshots (account_id, snapshot_date DESC);
CREATE INDEX idx_snapshots_user_id ON account_snapshots (user_id, snapshot_date DESC);
CREATE INDEX idx_snapshots_reconciled ON account_snapshots (reconciled, snapshot_date ASC);

-- 注释
COMMENT ON TABLE account_snapshots IS '账户快照表 - 用于对账和审计';
COMMENT ON COLUMN account_snapshots.snapshot_date IS '快照日期';
COMMENT ON COLUMN account_snapshots.on_chain_balance IS '链上余额（仅加密货币）';
COMMENT ON COLUMN account_snapshots.reconciliation_diff IS '对账差异（快照余额 - 链上余额）';
COMMENT ON COLUMN account_snapshots.reconciled IS '是否已对账';

-- ============================================================
-- 5. 触发器：自动更新updated_at
-- ============================================================
CREATE OR REPLACE FUNCTION update_updated_at_column()
RETURNS TRIGGER AS $$
BEGIN
    NEW.updated_at = CURRENT_TIMESTAMP;
    RETURN NEW;
END;
$$ LANGUAGE plpgsql;

CREATE TRIGGER update_accounts_updated_at BEFORE UPDATE ON accounts
    FOR EACH ROW EXECUTE FUNCTION update_updated_at_column();

CREATE TRIGGER update_transactions_updated_at BEFORE UPDATE ON account_transactions
    FOR EACH ROW EXECUTE FUNCTION update_updated_at_column();

-- ============================================================
-- 6. 初始数据：系统账户
-- ============================================================
-- 系统USDT账户（用于充值入账）
INSERT INTO accounts (id, user_id, account_type, currency, available_balance, frozen_balance, total_balance, version)
VALUES (1000000000000000001, 0, 'SYSTEM', 'USDT', 0, 0, 0, 0)
ON CONFLICT DO NOTHING;

-- 手续费USDT账户
INSERT INTO accounts (id, user_id, account_type, currency, available_balance, frozen_balance, total_balance, version)
VALUES (1000000000000000002, 0, 'FEE', 'USDT', 0, 0, 0, 0)
ON CONFLICT DO NOTHING;

-- 系统BTC账户
INSERT INTO accounts (id, user_id, account_type, currency, available_balance, frozen_balance, total_balance, version)
VALUES (1000000000000000003, 0, 'SYSTEM', 'BTC', 0, 0, 0, 0)
ON CONFLICT DO NOTHING;

-- 系统ETH账户
INSERT INTO accounts (id, user_id, account_type, currency, available_balance, frozen_balance, total_balance, version)
VALUES (1000000000000000004, 0, 'SYSTEM', 'ETH', 0, 0, 0, 0)
ON CONFLICT DO NOTHING;
