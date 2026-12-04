-- 本地开发数据库初始化
-- 仅创建库与字符集；业务表结构在任务 T11 中补充。
-- 注意：如果修改 .env 中的 MYSQL_DATABASE，请同步修改下面的库名。

CREATE DATABASE IF NOT EXISTS `smartquote`
  DEFAULT CHARACTER SET utf8mb4
  COLLATE utf8mb4_0900_ai_ci;
