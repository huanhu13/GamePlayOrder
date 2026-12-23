# db 目录说明

本目录是数据库的可复现入口，满足"换一台机器能按脚本一键建库并跑通"的要求。

| 文件 | 作用 | 是否含数据 |
| --- | --- | --- |
| `schema.sql` | 建库、建 5 张表、唯一约束、外键、索引 | 否，只有结构 |
| `seed.sql` | 演示数据：8 个账号、7 位陪玩师、4 笔不同状态的订单、1 条评价与结算 | 是 |

## 执行顺序

```bash
mysql -uroot -p < db/schema.sql
mysql -uroot -p gameplayorder < db/seed.sql
```

两条命令都是幂等的：`schema.sql` 开头 `DROP DATABASE IF EXISTS`，`seed.sql` 每次插入固定的演示数据，
重复执行不会产生重复记录（前提是先重建库）。

## 演示账号（口令统一为 123456）

| 账号 | 昵称 | 角色 | 用途 |
| --- | --- | --- | --- |
| `admin` | 系统管理员 | 管理员 | 陪玩师审核、结算记录 |
| `zhangsan` | 张三 | 普通用户 | 下单、取消、评价 |
| `lisi` | 李四 | 陪玩师 | 接单 → 开始 → 完成 |
| `xiaolu` / `atai` / `laok` / `naitang` / `daoke` | 小鹿 / 阿泰 / 老K / 奶糖 / 刀客 | 陪玩师 | 大厅展示与筛选 |
| `zhangsan` 同时有一条待审核的陪玩师申请 | — | — | 演示管理员审核 |

## 口令存储说明

`schema.sql` 把 `user.password` 定义为 `VARCHAR(100)`，存放 PBKDF2-HMAC-SHA256 摘要串：

```
pbkdf2$120000$<Base64 盐>$<Base64 摘要>
```

早期版本存 32 位 MD5，长度 32 也能存进同一字段；`PasswordUtil.matches()` 两种格式都能校验，
历史账号首次登录成功后会自动改写为 PBKDF2，无需单独写刷库脚本。
