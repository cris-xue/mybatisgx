---
sidebar_position: 1
---

# 逻辑删除

> @LogicDelete 注解使用指南

## 概述

逻辑删除将删除操作转换为更新操作，通过标记字段表示数据已被"删除"，而非物理删除。

## 基本用法

### 实体定义

```java
@Entity
@Table(name = "user")
public class User {

    @Id
    private Long id;

    private String name;

    // 逻辑删除字段：show 为存活值，hide 为删除值
    @LogicDelete(show = "1", hide = "0")
    private Integer status;  // 1: 正常, 0: 已删除
}
```

### 数据库结构

```sql
CREATE TABLE user (
    id BIGINT PRIMARY KEY,
    name VARCHAR(50),
    status INT DEFAULT 1  -- 1: 正常, 0: 已删除
);
```

### 使用效果

```java
// 调用删除方法
userDao.deleteById(1L);

// 实际执行的 SQL
UPDATE user SET status = '0' WHERE id = 1;

// 查询时自动过滤已删除数据
List<User> users = userDao.findList(query);
// 实际执行的 SQL
SELECT * FROM user WHERE status = '1' AND ...;
```

## @LogicDelete 属性

```java
@LogicDelete
private Integer status;
```

该注解标记字段为逻辑删除字段，删除时会将该字段设置为删除标记值。

## 存活值与删除值

`@LogicDelete` 有两个属性，默认方向注意与直觉相反：

- `show`：**存活**标记值，默认 `"1"`——插入时自动填充，查询时作为过滤条件
- `hide`：**删除**标记值，默认 `"0"`——逻辑删除时写入

```java
@LogicDelete(show = "1", hide = "0")
private Integer status;
```

### 数值类型

```java
@LogicDelete
private Integer status;  // 插入时写 show 值（默认 1），删除时写 hide 值（默认 0）
```

### 布尔类型

```java
@LogicDelete
private Boolean deleted;  // 存活为 true（show='1'），删除时置为 false（hide='0'）
```

## 可重复逻辑删除

### 问题场景

当业务允许"删除后重新新增相同数据"时，普通逻辑删除会导致唯一约束冲突：

```sql
-- 用户 A 被逻辑删除
UPDATE user SET status = '0' WHERE name = 'A';

-- 重新新增同名用户
INSERT INTO user (name, status) VALUES ('A', '1');  -- 唯一约束冲突！
```

### 解决方案

使用 `@LogicDeleteId` 配合 `@GeneratedValue` 实现：

```java
@Entity
@Table(name = "user")
public class User {

    @Id
    private Long id;

    private String name;

    @LogicDelete
    private Integer status;

    // 逻辑删除 ID
    @LogicDeleteId
    @GeneratedValue(LogicDeleteIdValueProcessor.class)
    private Long logicDeleteId;
}
```

### 工作原理

```sql
-- 表结构增加 logic_delete_id 字段
CREATE TABLE user (
    id BIGINT PRIMARY KEY,
    name VARCHAR(50),
    status INT DEFAULT 1,
    logic_delete_id BIGINT NOT NULL DEFAULT 0,  -- 逻辑删除 ID，必须 NOT NULL
    UNIQUE (name, logic_delete_id)  -- 联合唯一约束
);

-- 删除时：写入新的逻辑删除 ID（每次删除都生成新 ID）
UPDATE user SET status = '0', logic_delete_id = 123 WHERE id = 1;

-- 新增同名用户不会冲突
INSERT INTO user (name, status, logic_delete_id) VALUES ('A', '1', 0);
-- 联合唯一约束：(A, 0) ≠ (A, 123)

-- 同名数据再次被删除时，又会拿到新的 ID，依然不冲突
UPDATE user SET status = '0', logic_delete_id = 456 WHERE id = 2;
```

规则只有两条：**活数据 `logic_delete_id = 0`**（常量占坑，同名活数据最多一条），**死数据在删除时写入新 ID**（每次删除不同，永不冲突）。

## ValueProcessor 实现

### 逻辑删除 ID 生成器

```java
public class LogicDeleteIdValueProcessor implements ValueProcessor {

    private static SnowKeyGenerator snowKeyGenerator = new SnowKeyGenerator();

    @Override
    public boolean supports(FieldMeta fieldMeta) {
        return fieldMeta.hasAnnotation(LogicDeleteId.class);
    }

    @Override
    public EnumSet<MethodCommandType> commandTypes() {
        return EnumSet.of(MethodCommandType.INSERT, MethodCommandType.LOGIC_DELETE);
    }

    @Override
    public Object process(ValueProcessContext context) {
        // 插入阶段返回常量 0：新数据是"活"的，占住唯一索引的坑位
        if (context.getCommandType() == MethodCommandType.INSERT) {
            return 0;
        }
        // 删除阶段返回雪花 ID：每删一次换新 ID，保证可重复删除
        if (context.getCommandType() == MethodCommandType.LOGIC_DELETE) {
            return snowKeyGenerator.get();
        }
        throw new RuntimeException("不支持的命令类型");
    }
}
```

## 查询行为

### 自动过滤已删除数据

```java
// 所有查询自动添加 status = '1' 条件
List<User> users = userDao.findList(query);
// SELECT * FROM user WHERE status = '1' AND ...

// 主键查询也会过滤
User user = userDao.findById(1L);
// SELECT * FROM user WHERE id = 1 AND status = '1'
```

### 包含已删除数据

如需查询包含已删除的数据，需要在 mapper.xml 中自定义 SQL。

## 完整示例

```java
// 用户实体
@Entity
@Table(name = "user")
public class User {

    @Id
    private Long id;

    private String name;

    @LogicDelete
    private Integer status;

    @LogicDeleteId
    @GeneratedValue(LogicDeleteIdValueProcessor.class)
    private Long logicDeleteId;
}

// DAO 接口
@Repository
public interface UserDao extends SimpleDao<User, UserQuery, Long> {
}

// 使用
@Service
public class UserService {

    @Autowired
    private UserDao userDao;

    public void deleteUser(Long id) {
        // 逻辑删除
        userDao.deleteById(id);
    }

    public List<User> listUsers() {
        // 自动过滤已删除数据
        return userDao.findList(new UserQuery());
    }
}
```

## 注意事项

1. **每个实体只能有一个逻辑删除字段**：多个 `@LogicDelete` 注解会导致异常

2. **唯一约束需特殊处理**：如果业务要求唯一约束，需要配合 `@LogicDeleteId`

3. **`logic_delete_id` 必须为 `NOT NULL`**：MySQL 唯一索引不拦截 NULL，列允许 NULL 时联合唯一约束会失效

4. **物理删除不触发**：如果在 mapper.xml 中定义了物理删除 SQL，会执行物理删除

5. **查询自动过滤**：所有查询都会自动添加未删除条件

## 下一步

- 学习 [乐观锁](/docs/advanced/optimistic-lock)
- 了解 [字段值生成](/docs/advanced/value-generation)
