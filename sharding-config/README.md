# HKD Account Service 分库分表配置

## 分库分表策略

根据epic.md的架构设计，采用以下分库分表策略：

### 分库策略
- **分库字段**: `user_id`
- **分库算法**: `user_id % 4`
- **数据库数量**: 4个

```
hkd_account_0 - user_id % 4 = 0
hkd_account_1 - user_id % 4 = 1
hkd_account_2 - user_id % 4 = 2
hkd_account_3 - user_id % 4 = 3
```

### 分表策略

#### 1. accounts表（账户表）
- **分库**: 按 `user_id % 4`
- **不分表**: 单库内不分表
- **原因**: 每个用户账户数量有限（币种数量）

#### 2. account_transactions表（交易表）
- **分库**: 按 `user_id % 4`
- **分表**: 按月分表 `account_transactions_YYYYMM`
- **原因**: 交易记录增长快，按月分表便于历史数据归档

#### 3. journal_entries表（分录表）
- **分库**: 按 `user_id % 4`
- **分表**: 按月分表 `journal_entries_YYYYMM`
- **原因**: 与交易表一对多关系，同步分表策略

#### 4. account_snapshots表（快照表）
- **分库**: 按 `user_id % 4`
- **分表**: 按月分表 `account_snapshots_YYYYMM`
- **原因**: 每日生成快照，按月分表便于查询

## ShardingSphere配置

### 1. 数据源配置

```yaml
spring:
  shardingsphere:
    datasource:
      names: ds0,ds1,ds2,ds3

      # 数据源0
      ds0:
        type: com.zaxxer.hikari.HikariDataSource
        driver-class-name: org.postgresql.Driver
        jdbc-url: jdbc:postgresql://localhost:5432/hkd_account_0
        username: hkd_admin
        password: hkd_dev_password_2024

      # 数据源1
      ds1:
        type: com.zaxxer.hikari.HikariDataSource
        driver-class-name: org.postgresql.Driver
        jdbc-url: jdbc:postgresql://localhost:5432/hkd_account_1
        username: hkd_admin
        password: hkd_dev_password_2024

      # 数据源2
      ds2:
        type: com.zaxxer.hikari.HikariDataSource
        driver-class-name: org.postgresql.Driver
        jdbc-url: jdbc:postgresql://localhost:5432/hkd_account_2
        username: hkd_admin
        password: hkd_dev_password_2024

      # 数据源3
      ds3:
        type: com.zaxxer.hikari.HikariDataSource
        driver-class-name: org.postgresql.Driver
        jdbc-url: jdbc:postgresql://localhost:5432/hkd_account_3
        username: hkd_admin
        password: hkd_dev_password_2024
```

### 2. 分片规则配置

```yaml
spring:
  shardingsphere:
    rules:
      sharding:
        # 默认分库策略
        default-database-strategy:
          standard:
            sharding-column: user_id
            sharding-algorithm-name: database-mod

        # 分片算法
        sharding-algorithms:
          # 分库算法：user_id % 4
          database-mod:
            type: MOD
            props:
              sharding-count: 4

          # 分表算法：按月分表
          table-month:
            type: INTERVAL
            props:
              datetime-pattern: yyyyMM
              datetime-lower: 202501
              datetime-upper: 202612
              sharding-suffix-pattern: yyyyMM
              datetime-interval-amount: 1
              datetime-interval-unit: MONTHS

        # 表分片规则
        tables:
          # accounts表配置
          accounts:
            actual-data-nodes: ds$->{0..3}.accounts
            database-strategy:
              standard:
                sharding-column: user_id
                sharding-algorithm-name: database-mod

          # account_transactions表配置（分库+分表）
          account_transactions:
            actual-data-nodes: ds$->{0..3}.account_transactions_$->{202501..202612}
            database-strategy:
              standard:
                sharding-column: user_id
                sharding-algorithm-name: database-mod
            table-strategy:
              standard:
                sharding-column: created_at
                sharding-algorithm-name: table-month
```

## 数据库初始化

### 1. 创建4个数据库

```sql
-- 创建数据库
CREATE DATABASE hkd_account_0;
CREATE DATABASE hkd_account_1;
CREATE DATABASE hkd_account_2;
CREATE DATABASE hkd_account_3;

-- 创建用户并授权
CREATE USER hkd_admin WITH PASSWORD 'hkd_dev_password_2024';
GRANT ALL PRIVILEGES ON DATABASE hkd_account_0 TO hkd_admin;
GRANT ALL PRIVILEGES ON DATABASE hkd_account_1 TO hkd_admin;
GRANT ALL PRIVILEGES ON DATABASE hkd_account_2 TO hkd_admin;
GRANT ALL PRIVILEGES ON DATABASE hkd_account_3 TO hkd_admin;
```

### 2. 执行Flyway迁移

每个数据库都需要执行相同的表结构迁移：

```bash
# 数据库0
flyway -url=jdbc:postgresql://localhost:5432/hkd_account_0 \
       -user=hkd_admin -password=hkd_dev_password_2024 migrate

# 数据库1
flyway -url=jdbc:postgresql://localhost:5432/hkd_account_1 \
       -user=hkd_admin -password=hkd_dev_password_2024 migrate

# 数据库2
flyway -url=jdbc:postgresql://localhost:5432/hkd_account_2 \
       -user=hkd_admin -password=hkd_dev_password_2024 migrate

# 数据库3
flyway -url=jdbc:postgresql://localhost:5432/hkd_account_3 \
       -user=hkd_admin -password=hkd_dev_password_2024 migrate
```

### 3. 创建分表

```sql
-- 为2025年每个月创建分表
CREATE TABLE account_transactions_202501 (LIKE account_transactions INCLUDING ALL);
CREATE TABLE account_transactions_202502 (LIKE account_transactions INCLUDING ALL);
-- ... 其他月份

CREATE TABLE journal_entries_202501 (LIKE journal_entries INCLUDING ALL);
CREATE TABLE journal_entries_202502 (LIKE journal_entries INCLUDING ALL);
-- ... 其他月份
```

## 使用示例

### 1. 查询余额（自动路由到对应分库）

```java
// user_id = 1001, 1001 % 4 = 1, 路由到 ds1.accounts
accountMapper.selectByUserId(1001L);

// user_id = 2002, 2002 % 4 = 2, 路由到 ds2.accounts
accountMapper.selectByUserId(2002L);
```

### 2. 查询交易记录（分库+分表）

```java
// user_id = 1001, 2025年1月, 路由到 ds1.account_transactions_202501
transactionMapper.selectPageByUserId(page, 1001L);
```

### 3. 跨库查询（不支持）

ShardingSphere不支持跨库join查询，需要在应用层处理：

```java
// ❌ 错误：跨库join
SELECT a.*, t.* FROM accounts a JOIN account_transactions t ON a.id = t.account_id

// ✅ 正确：分步查询
List<Account> accounts = accountMapper.selectByUserId(userId);
List<Transaction> transactions = transactionMapper.selectByUserId(userId);
```

## 性能优化

### 1. 分片键选择
- ✅ 使用 `user_id` 作为分片键（高基数，分布均匀）
- ✅ 所有查询都带上 `user_id`（避免全库扫描）

### 2. 分表策略
- ✅ 按月分表（平衡查询效率和管理复杂度）
- ✅ 历史数据归档（超过1年的数据迁移到冷存储）

### 3. 索引优化
- ✅ 每个分表都创建相同的索引
- ✅ 复合索引：(user_id, created_at)

### 4. 连接池配置
- ✅ 每个数据源独立的连接池
- ✅ 根据负载动态调整连接池大小

## 迁移计划

### 阶段1：开发环境验证（1周）
- [ ] 配置ShardingSphere
- [ ] 执行数据库迁移
- [ ] 功能测试
- [ ] 性能测试

### 阶段2：测试环境部署（1周）
- [ ] 搭建分库分表环境
- [ ] 数据迁移工具开发
- [ ] 集成测试
- [ ] 压力测试

### 阶段3：生产环境灰度（2周）
- [ ] 双写方案（新老架构并行）
- [ ] 数据对比验证
- [ ] 灰度流量切换
- [ ] 监控告警

### 阶段4：全量切换（1周）
- [ ] 全量流量切换
- [ ] 老架构下线
- [ ] 数据清理

## 注意事项

⚠️ **重要提示**:

1. **分布式事务**: ShardingSphere支持XA事务，但性能较差，建议使用Seata AT模式
2. **分页查询**: 跨分片分页需要归并排序，性能开销大，建议限制分页大小
3. **唯一ID**: 使用雪花算法生成全局唯一ID，避免分布式环境下ID冲突
4. **数据倾斜**: 定期检查各分片数据量，避免热点问题
5. **DDL操作**: 表结构变更需要在所有分片执行，建议使用自动化工具

## 监控指标

- 各分片数据量分布
- 各分片QPS分布
- 慢查询分析
- 跨分片查询比例
- 分片路由命中率
