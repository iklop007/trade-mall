-- 微服务建库：每服务独立 schema（database-per-service），业务表由各服务启动时自建
CREATE DATABASE IF NOT EXISTS tm_user      DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci;
CREATE DATABASE IF NOT EXISTS tm_product   DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci;
CREATE DATABASE IF NOT EXISTS tm_inventory DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci;
CREATE DATABASE IF NOT EXISTS tm_cart      DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci;
CREATE DATABASE IF NOT EXISTS tm_marketing DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci;
CREATE DATABASE IF NOT EXISTS tm_trade     DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci;
CREATE DATABASE IF NOT EXISTS tm_payment   DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci;
-- Seata Server（DB 存储模式：全局/分支/锁表 + 分布式锁）
CREATE DATABASE IF NOT EXISTS seata        DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci;
