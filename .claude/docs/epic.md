---
name: asset-domain
status: backlog
created: 2025-11-17T01:03:31Z
progress: 0%
prd: .claude/prds/asset-domain.md
github: https://github.com/HKDCryptoExchange/hkd-project-management/blob/main/.claude/epics/asset-domain/epic.md
---

# Epic: 资产域开发 (Asset Domain)

## Overview

实现HKD交易所的资产管理系统,包括5个微服务:account-service(账户管理)、wallet-service(钱包服务)、deposit-service(充值)、withdraw-service(提现)、asset-service(资产配置)。采用Java 21 + Web3j + AWS CloudHSM技术栈,支持多币种账户管理、HD钱包、冷热钱包分离、区块链充值提现,实现复式记账和完整审计追踪。

## Architecture Decisions

### 1. 微服务拆分策略
- **account-service(8002)**: 多币种账户 + 资金冻结/解冻 + 复式记账 ⚠️⚠️⚠️
- **wallet-service(8008)**: HD钱包 + CloudHSM密钥管理 + 冷热钱包 ⚠️⚠️⚠️
- **deposit-service(8005)**: 区块链监听 + 充值确认 + 自动到账
- **withdraw-service(8006)**: 提现审核 + 风控检查 + 链上转账 ⚠️⚠️⚠️
- **asset-service(8004)**: 币种配置 + 交易对管理 + 手续费配置

**理由**: 按资金流转环节拆分,钱包服务独立确保密钥安全,充提分离便于扩展

### 2. 资金安全设计
- **冷热钱包分离**: 95%冷钱包 + 5%热钱包,阈值自动归集
- **HSM密钥管理**: AWS CloudHSM存储私钥,永不导出
- **多签钱包**: 冷钱包使用3/5多重签名
- **复式记账**: 每笔交易借贷必须平衡,防止资金错误

**理由**: 多层安全防护保障用户资产,HSM硬件级密钥保护,复式记账确保账目准确

### 3. 区块链集成方案
- Web3j集成(Ethereum/BSC/Polygon/Arbitrum/Optimism)
- Bitcoin Core RPC集成
- TRON SDK集成
- 支持ERC20/BEP20/TRC20代币

**理由**: 覆盖主流公链,Web3j成熟稳定,RPC直接对接节点

### 4. 数据存储策略
- PostgreSQL分库分表(user_id % 4)
- account_transactions按月分表
- TimescaleDB存储充值提现记录(时序数据)
- Redis缓存(余额热数据,TTL 10秒)

**理由**: 分库分表应对大规模用户,按月分表管理历史流水,TimescaleDB优化时序查询

## Technical Approach

### Backend Services

**account-service** (Java 21 + Spring Boot 3.2):
- 多币种账户: 动态添加币种,账户初始化
- 余额查询: 可用余额 + 冻结余额 + 总资产(Caffeine本地缓存 + Redis二级缓存)
- 资金冻结: Redisson分布式锁 + 余额扣减 + 冻结记录
- 资金解冻: 解冻余额 + 更新可用余额
- 复式记账: 每笔交易生成借贷分录,借贷必须平衡
- 账户快照: 定时任务(每日凌晨2点)生成快照,用于对账

**wallet-service** (Java 21 + Spring Boot 3.2 + Web3j):
- HD钱包: BIP44标准(m/44'/60'/0'/0/index)生成地址
- 地址池: 预生成1000个地址,用完自动补充
- 冷热钱包: 95%资产冷钱包,5%热钱包,阈值自动归集
- AWS CloudHSM: 私钥存储,签名接口
- 多签钱包: 3/5多重签名,冷钱包转账需3个签名
- Gas优化: EIP-1559动态Gas Price

**deposit-service** (Java 21 + Spring Boot 3.2 + WebFlux):
- 地址分配: 从地址池分配充值地址
- 区块链监听: WebSocket订阅链上事件(10+公链并行)
- 充值确认: 确认数追踪(ETH 12确认, BTC 3确认, USDT 12确认)
- 自动到账: 确认数达到 → 调用account-service入账 → Kafka通知
- 幂等性: txHash去重,防止重复入账
- 超时监控: 充值超过30分钟未到账预警

**withdraw-service** (Java 21 + Spring Boot 3.2 + Seata):
- 提现申请: 多重验证(邮箱+短信+TOTP+资金密码)
- 风控检查: 调用risk-service(黑名单/AML/异常检测)
- Seata分布式事务: 资金扣减 + 提现记录 + 钱包转账(AT模式)
- Activiti审核: 大额提现(>10万USDT)人工审核
- 链上转账: 调用wallet-service签名 → 广播交易
- 状态追踪: 监听交易确认 → 更新status

**asset-service** (Java 21 + Spring Boot 3.2):
- 币种配置: CRUD(上线/下线/暂停充提)
- 交易对管理: 配置交易对
- 手续费配置: Maker/Taker费率
- 限额配置: 充值提现日/月限额(基于KYC等级)
- Spring Cache: 币种配置缓存

### Infrastructure

**数据库**:
- PostgreSQL 16主从集群(1主2从)
- 分库分表: accounts表按user_id % 4分4个库
- 分表: account_transactions按月分表
- 索引: user_id+currency(UNIQUE), user_id, tx_id(UNIQUE)

**区块链节点**:
- Ethereum节点(主+备)
- BSC节点
- Bitcoin节点
- TRON节点
- WebSocket订阅 + RPC调用

**AWS CloudHSM**:
- 密钥生成与存储
- 交易签名
- 备份与恢复

**消息队列**:
- Kafka: deposit.confirmed, withdraw.approved, account.balance.changed

## Implementation Strategy

**Phase 1 (3周)**: account-service + wallet-service核心功能
- 账户管理 + 资金冻结/解冻 + 复式记账
- HD钱包 + 地址池管理
- 数据库Schema + Flyway迁移
- 单元测试

**Phase 2 (2周)**: deposit-service充值服务
- 区块链监听(Ethereum/BSC/Bitcoin)
- 充值确认 + 自动到账
- 幂等性保证
- 单元测试

**Phase 3 (3周)**: withdraw-service提现服务
- 提现申请 + 风控检查
- Seata分布式事务
- Activiti审核工作流
- 链上转账
- 单元测试

**Phase 4 (2周)**: AWS CloudHSM集成 + 冷热钱包
- CloudHSM集成
- 多签钱包实现
- 冷热钱包归集
- 单元测试

**Phase 5 (2周)**: 集成测试 + 性能优化
- 充值流程测试(Goerli testnet)
- 提现流程测试
- Seata分布式事务测试
- 性能压测

**风险缓解**:
- 区块链节点不可用 → 主备节点自动切换
- CloudHSM访问失败 → 告警+人工介入
- Seata分布式事务异常 → 回滚+告警

## Task Breakdown Preview

1. **account-service账户管理** (48h) - 多币种账户/资金冻结/解冻/复式记账/账户快照
2. **wallet-service钱包服务** (56h) - HD钱包/地址池/冷热钱包/CloudHSM/多签/Gas优化
3. **deposit-service充值服务** (40h) - 地址分配/区块链监听/充值确认/自动到账/幂等性
4. **withdraw-service提现服务** (48h) - 提现申请/风控检查/Seata事务/Activiti审核/链上转账
5. **asset-service资产配置** (24h) - 币种配置/交易对管理/手续费配置/限额配置
6. **数据库Schema设计** (16h) - accounts/transactions/deposit/withdraw/wallet表 + 分库分表 + Flyway
7. **区块链集成** (40h) - Web3j/Bitcoin RPC/TRON SDK/ERC20代币/Gas优化
8. **集成测试** (24h) - 充值流程/提现流程/资金冻结解冻/Seata事务
9. **性能压测与优化** (20h) - 余额查询压测/Redis缓存优化/慢查询优化
10. **安全加固** (16h) - CloudHSM集成/多签钱包/复式记账验证/审计日志

**总估算**: 332小时 ≈ 10-12周 (按3人并行开发)

## Dependencies

**外部服务依赖**:
- user-service: 查询用户KYC等级,验证提现限额
- risk-service: 提现前风控检查
- notify-service: 充值/提现通知
- market-service: 实时汇率查询(资产估值)

**第三方服务**:
- AWS CloudHSM: 密钥管理
- Ethereum/BSC/Bitcoin节点: 区块链交互
- Chainalysis/TRM Labs: 地址风险评估(可选)

**基础设施**:
- PostgreSQL 16
- Redis 7.2
- Kafka 3.6
- Seata 2.0

## Success Criteria (Technical)

**功能**:
- ✅ 充值到账成功率 > 99.9%
- ✅ 提现成功率 > 99.5%
- ✅ 链上资产对账差异 < 0.01%
- ✅ 复式记账借贷100%平衡

**性能**:
- ✅ 余额查询TPS > 10000, P99 < 50ms
- ✅ 资金冻结/解冻P99 < 100ms
- ✅ 充值到账时间 < 5分钟(12确认)
- ✅ 提现处理时间 < 10分钟(自动审核)

**安全**:
- ✅ 私钥存储CloudHSM,永不导出
- ✅ 冷钱包95%资产,热钱包5%资产
- ✅ 大额提现(>10万USDT)人工审核
- ✅ Seata分布式事务0资金丢失

**可用性**:
- ✅ 服务可用性99.95%
- ✅ 数据零丢失(主从复制+定时备份)
- ✅ 故障恢复< 5分钟

## Estimated Effort

**总工时**: 332小时

**时间线** (按3人并行开发):
- Week 1-3: account-service + wallet-service核心 + 数据库Schema
- Week 4-5: deposit-service充值服务
- Week 6-8: withdraw-service提现服务
- Week 9-10: CloudHSM集成 + 冷热钱包
- Week 11-12: 集成测试 + 性能优化 + 安全加固

**资源需求**:
- Java开发工程师 × 3
- 区块链工程师 × 1
- QA测试工程师 × 1
- DevOps工程师 × 1

**关键路径**:
1. 数据库Schema设计 (阻塞所有开发)
2. account-service账户管理 (阻塞充提服务)
3. wallet-service HD钱包 (阻塞充提地址生成)
4. CloudHSM集成 (阻塞生产环境部署)
