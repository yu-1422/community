package com.comm.demo.config;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.CommandLineRunner;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Slf4j
@Component
public class DatabaseInitializer implements CommandLineRunner {

    @Autowired
    private JdbcTemplate jdbcTemplate;

    private void insertUserIfMissing(BCryptPasswordEncoder encoder,
                                     String username,
                                     String rawPassword,
                                     String nickname,
                                     String phone,
                                     String email,
                                     Integer role,
                                     BigDecimal balance,
                                     String address,
                                     String skills,
                                     String building,
                                     String unit,
                                     String houseNumber) {
        try {
            Integer count = jdbcTemplate.queryForObject("SELECT COUNT(*) FROM `user` WHERE `username` = ?", Integer.class, username);
            if (count != null && count > 0) {
                return;
            }
            String encoded = encoder.encode(rawPassword);
            jdbcTemplate.update(
                    "INSERT INTO `user` (`username`,`password`,`nickname`,`phone`,`email`,`role`,`balance`,`address`,`skills`,`building`,`unit`,`house_number`,`status`,`avatar`,`registration_image`,`deleted`) VALUES (?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,0)",
                    username, encoded, nickname, phone, email, role, balance, address, skills, building, unit, houseNumber, 1, null, null
            );
            log.info("User seed completed: {}", username);
        } catch (Exception e) {
            log.error("Failed to seed user '{}': {}", username, e.getMessage(), e);
        }
    }

    private Long getUserIdByUsername(String username) {
        try {
            return jdbcTemplate.queryForObject("SELECT `id` FROM `user` WHERE `username` = ?", Long.class, username);
        } catch (Exception e) {
            return null;
        }
    }

    private Long getServiceIdByName(String name) {
        try {
            return jdbcTemplate.queryForObject("SELECT `id` FROM `service` WHERE `name` = ?", Long.class, name);
        } catch (Exception e) {
            return null;
        }
    }

    private void ensureColumnExists(String table, String column, String alterSql) {
        try {
            jdbcTemplate.execute("SELECT `" + column + "` FROM `" + table + "` LIMIT 1");
            System.out.println("Column '" + column + "' in table '" + table + "' already exists.");
        } catch (Exception e) {
            System.out.println("Column '" + column + "' in table '" + table + "' not found, trying to add it...");
            try {
                jdbcTemplate.execute(alterSql);
                System.out.println("Column '" + column + "' in table '" + table + "' added successfully.");
            } catch (Exception ex) {
                System.err.println("Failed to add '" + column + "' column to table '" + table + "': " + ex.getMessage());
            }
        }
    }

    private void ensureColumnNotExists(String table, String column) {
        try {
            jdbcTemplate.execute("SELECT `" + column + "` FROM `" + table + "` LIMIT 1");
            try {
                jdbcTemplate.execute("ALTER TABLE `" + table + "` DROP COLUMN `" + column + "`");
                System.out.println("Column '" + column + "' in table '" + table + "' dropped successfully.");
            } catch (Exception ex) {
                System.err.println("Failed to drop '" + column + "' column from table '" + table + "': " + ex.getMessage());
            }
        } catch (Exception e) {
            System.out.println("Column '" + column + "' in table '" + table + "' not found.");
        }
    }

    private void ensureColumnNullable(String table, String column, String alterSql) {
        try {
            jdbcTemplate.execute("SELECT `" + column + "` FROM `" + table + "` LIMIT 1");
            try {
                jdbcTemplate.execute(alterSql);
                System.out.println("Column '" + column + "' in table '" + table + "' modified successfully.");
            } catch (Exception ex) {
                System.err.println("Failed to modify '" + column + "' column in table '" + table + "': " + ex.getMessage());
            }
        } catch (Exception e) {
            System.out.println("Column '" + column + "' in table '" + table + "' not found.");
        }
    }

    @Override
    public void run(String... args) throws Exception {
        log.info("Checking database tables...");
        
        // 创建操作日志表
        String logSql = "CREATE TABLE IF NOT EXISTS `operation_log` (" +
                "`id` bigint(20) NOT NULL AUTO_INCREMENT COMMENT '日志 ID'," +
                "`username` varchar(50) DEFAULT NULL COMMENT '操作人用户名'," +
                "`operation` varchar(100) DEFAULT NULL COMMENT '操作描述'," +
                "`method` varchar(200) DEFAULT NULL COMMENT '请求方法'," +
                "`params` text COMMENT '请求参数'," +
                "`time` bigint(20) DEFAULT NULL COMMENT '执行时长 (毫秒)'," +
                "`ip` varchar(50) DEFAULT NULL COMMENT 'IP 地址'," +
                "`create_time` datetime DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间'," +
                "PRIMARY KEY (`id`)" +
                ") ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='操作审计日志表';";
        
        try {
            jdbcTemplate.execute(logSql);
            log.info("Table 'operation_log' check/creation completed.");
        } catch (Exception e) {
            log.error("Failed to create table 'operation_log': {}", e.getMessage(), e);
        }

        // 创建帖子分类表
        String categorySql = "CREATE TABLE IF NOT EXISTS `post_category` (" +
                "`id` int(11) NOT NULL AUTO_INCREMENT COMMENT '分类ID'," +
                "`name` varchar(50) NOT NULL COMMENT '分类名称'," +
                "`sort_order` int(11) DEFAULT '0' COMMENT '排序'," +
                "PRIMARY KEY (`id`)" +
                ") ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='帖子分类表';";
        
        try {
            jdbcTemplate.execute(categorySql);
            System.out.println("Table 'post_category' check/creation completed.");
            
            // 检查并插入初始数据
            Integer count = jdbcTemplate.queryForObject("SELECT COUNT(*) FROM `post_category`", Integer.class);
            if (count != null && count == 0) {
                jdbcTemplate.execute("INSERT INTO `post_category` (`id`, `name`, `sort_order`) VALUES " +
                        "(1, '讨论交流', 1), " +
                        "(2, '问题求助', 2), " +
                        "(3, '活动通知', 3), " +
                        "(4, '社区公告', 4), " +
                        "(5, '其他', 5)");
                System.out.println("Initial data for 'post_category' inserted.");
            }
        } catch (Exception e) {
            System.err.println("Failed to initialize table 'post_category': " + e.getMessage());
        }

        // 创建服务分类表
        String serviceCategorySql = "CREATE TABLE IF NOT EXISTS `service_info` (" +
                "`id` int(11) NOT NULL AUTO_INCREMENT COMMENT '分类ID'," +
                "`name` varchar(50) NOT NULL COMMENT '分类名称'," +
                "`sort_order` int(11) DEFAULT '0' COMMENT '排序'," +
                "PRIMARY KEY (`id`)" +
                ") ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='服务分类表';";
        
        try {
            jdbcTemplate.execute(serviceCategorySql);
            System.out.println("Table 'service_info' check/creation completed.");
            
            // 检查并插入初始数据
            Integer count = jdbcTemplate.queryForObject("SELECT COUNT(*) FROM `service_info`", Integer.class);
            if (count != null && count == 0) {
                jdbcTemplate.execute("INSERT INTO `service_info` (`id`, `name`, `sort_order`) VALUES " +
                        "(1, '家政服务', 1), " +
                        "(2, '居民服务', 2)");
                System.out.println("Initial data for 'service_info' inserted.");
            }
            jdbcTemplate.update("UPDATE `service_info` SET `name` = '居民服务' WHERE `name` = '维修服务'");
        } catch (Exception e) {
            System.err.println("Failed to initialize table 'service_info': " + e.getMessage());
        }

        try {
            String serviceSql = "CREATE TABLE IF NOT EXISTS `service` (" +
                    "`id` bigint(20) NOT NULL AUTO_INCREMENT COMMENT '服务ID'," +
                    "`name` varchar(100) NOT NULL COMMENT '服务名称'," +
                    "`description` text COMMENT '服务描述'," +
                    "`contact_phone` varchar(20) DEFAULT NULL COMMENT '联系电话'," +
                    "`address` varchar(255) DEFAULT NULL COMMENT '地址'," +
                    "`category_id` int(11) DEFAULT NULL COMMENT '分类ID'," +
                    "`image_urls` text COMMENT '图片URL列表'," +
                    "`cost` decimal(10,2) DEFAULT '0.00' COMMENT '服务费用'," +
                    "`status` int(11) DEFAULT '1' COMMENT '状态'," +
                    "`create_time` datetime DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间'," +
                    "`update_time` datetime DEFAULT CURRENT_TIMESTAMP COMMENT '更新时间'," +
                    "PRIMARY KEY (`id`)" +
                    ") ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='便民服务表';";
            jdbcTemplate.execute(serviceSql);
            System.out.println("Table 'service' check/creation completed.");
        } catch (Exception e) {
            System.err.println("Failed to create table 'service': " + e.getMessage());
        }

        ensureColumnExists("service", "contact_phone", "ALTER TABLE `service` ADD COLUMN `contact_phone` varchar(20) DEFAULT NULL COMMENT '联系电话'");
        ensureColumnExists("service", "address", "ALTER TABLE `service` ADD COLUMN `address` varchar(255) DEFAULT NULL COMMENT '地址'");
        ensureColumnNullable("service", "address", "ALTER TABLE `service` MODIFY COLUMN `address` varchar(255) DEFAULT NULL COMMENT '地址'");
        ensureColumnExists("service", "category_id", "ALTER TABLE `service` ADD COLUMN `category_id` int(11) DEFAULT NULL COMMENT '分类ID'");
        ensureColumnNotExists("service", "service_hours");
        ensureColumnExists("service", "image_urls", "ALTER TABLE `service` ADD COLUMN `image_urls` text COMMENT '图片URL列表'");
        ensureColumnExists("service", "cost", "ALTER TABLE `service` ADD COLUMN `cost` decimal(10,2) DEFAULT '0.00' COMMENT '服务费用'");
        ensureColumnExists("service", "status", "ALTER TABLE `service` ADD COLUMN `status` int(11) DEFAULT '1' COMMENT '状态'");
        ensureColumnExists("service", "create_time", "ALTER TABLE `service` ADD COLUMN `create_time` datetime DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间'");
        ensureColumnExists("service", "update_time", "ALTER TABLE `service` ADD COLUMN `update_time` datetime DEFAULT CURRENT_TIMESTAMP COMMENT '更新时间'");
        ensureColumnNotExists("service", "sort_order");
        ensureColumnNotExists("service", "provider");
        ensureColumnNotExists("service", "is_paid");
        ensureColumnNotExists("service", "price_description");

        try {
            String complainSuggestionSql = "CREATE TABLE IF NOT EXISTS `complain_suggestion` (" +
                    "`id` bigint(20) NOT NULL AUTO_INCREMENT COMMENT '投诉建议ID'," +
                    "`user_id` bigint(20) DEFAULT NULL COMMENT '提交用户ID'," +
                    "`title` varchar(200) DEFAULT NULL COMMENT '标题'," +
                    "`content` text COMMENT '内容'," +
                    "`images` text COMMENT '图片URL列表(逗号分隔或单个URL)'," +
                    "`status` int(11) DEFAULT '0' COMMENT '状态(0待处理,1处理中,2已解决,3已驳回,4已重新提交,5已撤回)'," +
                    "`reply_content` text COMMENT '回复/处理说明'," +
                    "`reply_user_id` bigint(20) DEFAULT NULL COMMENT '处理人ID'," +
                    "`reply_time` datetime DEFAULT NULL COMMENT '处理时间'," +
                    "`contact_name` varchar(50) DEFAULT NULL COMMENT '联系人'," +
                    "`contact_phone` varchar(20) DEFAULT NULL COMMENT '联系电话'," +
                    "`create_time` datetime DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间'," +
                    "`update_time` datetime DEFAULT CURRENT_TIMESTAMP COMMENT '更新时间'," +
                    "`deleted` int(1) DEFAULT '0' COMMENT '是否删除(0否,1是)'," +
                    "PRIMARY KEY (`id`)" +
                    ") ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='投诉建议表';";
            jdbcTemplate.execute(complainSuggestionSql);
            System.out.println("Table 'complain_suggestion' check/creation completed.");
        } catch (Exception e) {
            System.err.println("Failed to create table 'complain_suggestion': " + e.getMessage());
        }

        ensureColumnExists("complain_suggestion", "user_id", "ALTER TABLE `complain_suggestion` ADD COLUMN `user_id` bigint(20) DEFAULT NULL COMMENT '提交用户ID'");
        ensureColumnExists("complain_suggestion", "title", "ALTER TABLE `complain_suggestion` ADD COLUMN `title` varchar(200) DEFAULT NULL COMMENT '标题'");
        ensureColumnExists("complain_suggestion", "content", "ALTER TABLE `complain_suggestion` ADD COLUMN `content` text COMMENT '内容'");
        ensureColumnExists("complain_suggestion", "images", "ALTER TABLE `complain_suggestion` ADD COLUMN `images` text COMMENT '图片URL列表(逗号分隔或单个URL)'");
        ensureColumnExists("complain_suggestion", "status", "ALTER TABLE `complain_suggestion` ADD COLUMN `status` int(11) DEFAULT '0' COMMENT '状态(0待处理,1处理中,2已解决,3已驳回,4已重新提交,5已撤回)'");
        ensureColumnExists("complain_suggestion", "reply_content", "ALTER TABLE `complain_suggestion` ADD COLUMN `reply_content` text COMMENT '回复/处理说明'");
        ensureColumnExists("complain_suggestion", "reply_user_id", "ALTER TABLE `complain_suggestion` ADD COLUMN `reply_user_id` bigint(20) DEFAULT NULL COMMENT '处理人ID'");
        ensureColumnExists("complain_suggestion", "reply_time", "ALTER TABLE `complain_suggestion` ADD COLUMN `reply_time` datetime DEFAULT NULL COMMENT '处理时间'");
        ensureColumnExists("complain_suggestion", "contact_name", "ALTER TABLE `complain_suggestion` ADD COLUMN `contact_name` varchar(50) DEFAULT NULL COMMENT '联系人'");
        ensureColumnExists("complain_suggestion", "contact_phone", "ALTER TABLE `complain_suggestion` ADD COLUMN `contact_phone` varchar(20) DEFAULT NULL COMMENT '联系电话'");
        ensureColumnExists("complain_suggestion", "create_time", "ALTER TABLE `complain_suggestion` ADD COLUMN `create_time` datetime DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间'");
        ensureColumnExists("complain_suggestion", "update_time", "ALTER TABLE `complain_suggestion` ADD COLUMN `update_time` datetime DEFAULT CURRENT_TIMESTAMP COMMENT '更新时间'");
        ensureColumnExists("complain_suggestion", "deleted", "ALTER TABLE `complain_suggestion` ADD COLUMN `deleted` int(1) DEFAULT '0' COMMENT '是否删除(0否,1是)'");

        ensureColumnExists("notice", "is_top", "ALTER TABLE `notice` ADD COLUMN `is_top` tinyint(1) DEFAULT '0' COMMENT '是否置顶(0否,1是)'");

        try {
            String userSql = "CREATE TABLE IF NOT EXISTS `user` (" +
                    "`id` bigint(20) NOT NULL AUTO_INCREMENT COMMENT '用户ID'," +
                    "`username` varchar(50) NOT NULL COMMENT '用户名'," +
                    "`password` varchar(255) NOT NULL COMMENT '密码'," +
                    "`nickname` varchar(50) DEFAULT NULL COMMENT '昵称'," +
                    "`phone` varchar(20) DEFAULT NULL COMMENT '电话'," +
                    "`email` varchar(100) DEFAULT NULL COMMENT '邮箱'," +
                    "`avatar` varchar(255) DEFAULT NULL COMMENT '头像'," +
                    "`registration_image` varchar(255) DEFAULT NULL COMMENT '注册审核图片'," +
                    "`role` int(11) DEFAULT '0' COMMENT '角色(0用户,1管理员,2维修)'," +
                    "`balance` decimal(10,2) DEFAULT '0.00' COMMENT '余额'," +
                    "`address` varchar(255) DEFAULT NULL COMMENT '地址'," +
                    "`skills` varchar(255) DEFAULT NULL COMMENT '技能'," +
                    "`building` varchar(50) DEFAULT NULL COMMENT '楼栋'," +
                    "`unit` varchar(50) DEFAULT NULL COMMENT '楼层'," +
                    "`house_number` varchar(50) DEFAULT NULL COMMENT '门牌号'," +
                    "`status` int(11) DEFAULT '1' COMMENT '状态'," +
                    "`create_time` datetime DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间'," +
                    "`update_time` datetime DEFAULT CURRENT_TIMESTAMP COMMENT '更新时间'," +
                    "`deleted` int(1) DEFAULT '0' COMMENT '是否删除(0否,1是)'," +
                    "PRIMARY KEY (`id`)" +
                    ") ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='用户表';";
            jdbcTemplate.execute(userSql);
            System.out.println("Table 'user' check/creation completed.");
        } catch (Exception e) {
            System.err.println("Failed to create table 'user': " + e.getMessage());
        }

        ensureColumnExists("user", "username", "ALTER TABLE `user` ADD COLUMN `username` varchar(50) NOT NULL COMMENT '用户名'");
        ensureColumnExists("user", "password", "ALTER TABLE `user` ADD COLUMN `password` varchar(255) NOT NULL COMMENT '密码'");
        ensureColumnExists("user", "nickname", "ALTER TABLE `user` ADD COLUMN `nickname` varchar(50) DEFAULT NULL COMMENT '昵称'");
        ensureColumnExists("user", "phone", "ALTER TABLE `user` ADD COLUMN `phone` varchar(20) DEFAULT NULL COMMENT '电话'");
        ensureColumnExists("user", "email", "ALTER TABLE `user` ADD COLUMN `email` varchar(100) DEFAULT NULL COMMENT '邮箱'");
        ensureColumnExists("user", "avatar", "ALTER TABLE `user` ADD COLUMN `avatar` varchar(255) DEFAULT NULL COMMENT '头像'");
        ensureColumnExists("user", "role", "ALTER TABLE `user` ADD COLUMN `role` int(11) DEFAULT '0' COMMENT '角色(0用户,1管理员,2维修)'");
        ensureColumnExists("user", "balance", "ALTER TABLE `user` ADD COLUMN `balance` decimal(10,2) DEFAULT '0.00' COMMENT '余额'");
        ensureColumnExists("user", "address", "ALTER TABLE `user` ADD COLUMN `address` varchar(255) DEFAULT NULL COMMENT '地址'");
        ensureColumnExists("user", "skills", "ALTER TABLE `user` ADD COLUMN `skills` varchar(255) DEFAULT NULL COMMENT '技能'");
        ensureColumnExists("user", "status", "ALTER TABLE `user` ADD COLUMN `status` int(11) DEFAULT '1' COMMENT '状态'");
        ensureColumnExists("user", "create_time", "ALTER TABLE `user` ADD COLUMN `create_time` datetime DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间'");
        ensureColumnExists("user", "update_time", "ALTER TABLE `user` ADD COLUMN `update_time` datetime DEFAULT CURRENT_TIMESTAMP COMMENT '更新时间'");
        ensureColumnExists("user", "building", "ALTER TABLE `user` ADD COLUMN `building` varchar(50) DEFAULT NULL COMMENT '楼栋'");
        ensureColumnExists("user", "unit", "ALTER TABLE `user` ADD COLUMN `unit` varchar(50) DEFAULT NULL COMMENT '楼层'");
        ensureColumnExists("user", "house_number", "ALTER TABLE `user` ADD COLUMN `house_number` varchar(50) DEFAULT NULL COMMENT '门牌号'");
        ensureColumnExists("user", "deleted", "ALTER TABLE `user` ADD COLUMN `deleted` int(1) DEFAULT '0' COMMENT '是否删除(0否,1是)'");
        ensureColumnNotExists("user", "createTime");
        ensureColumnNotExists("user", "updateTime");
        ensureColumnNotExists("user", "houseNumber");
        ensureColumnExists("user", "registration_image", "ALTER TABLE `user` ADD COLUMN `registration_image` varchar(255) DEFAULT NULL COMMENT '注册审核图片'");

        try {
            String houseSql = "CREATE TABLE IF NOT EXISTS `house` (" +
                    "`id` bigint(20) NOT NULL AUTO_INCREMENT COMMENT '房屋ID'," +
                    "`building` varchar(50) NOT NULL COMMENT '楼栋'," +
                    "`unit` varchar(50) NOT NULL COMMENT '楼层'," +
                    "`house_number` varchar(50) NOT NULL COMMENT '门牌号'," +
                    "`status` int(11) DEFAULT '1' COMMENT '状态'," +
                    "`create_time` datetime DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间'," +
                    "`update_time` datetime DEFAULT CURRENT_TIMESTAMP COMMENT '更新时间'," +
                    "`deleted` int(1) DEFAULT '0' COMMENT '是否删除(0否,1是)'," +
                    "PRIMARY KEY (`id`)," +
                    "UNIQUE KEY `uk_house_location` (`building`,`unit`,`house_number`)" +
                    ") ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='房屋表';";
            jdbcTemplate.execute(houseSql);
            System.out.println("Table 'house' check/creation completed.");
        } catch (Exception e) {
            System.err.println("Failed to create table 'house': " + e.getMessage());
        }

        ensureColumnExists("house", "building", "ALTER TABLE `house` ADD COLUMN `building` varchar(50) NOT NULL COMMENT '楼栋'");
        ensureColumnExists("house", "unit", "ALTER TABLE `house` ADD COLUMN `unit` varchar(50) NOT NULL COMMENT '楼层'");
        ensureColumnExists("house", "house_number", "ALTER TABLE `house` ADD COLUMN `house_number` varchar(50) NOT NULL COMMENT '门牌号'");
        ensureColumnExists("house", "status", "ALTER TABLE `house` ADD COLUMN `status` int(11) DEFAULT '1' COMMENT '状态'");
        ensureColumnExists("house", "create_time", "ALTER TABLE `house` ADD COLUMN `create_time` datetime DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间'");
        ensureColumnExists("house", "update_time", "ALTER TABLE `house` ADD COLUMN `update_time` datetime DEFAULT CURRENT_TIMESTAMP COMMENT '更新时间'");
        ensureColumnExists("house", "deleted", "ALTER TABLE `house` ADD COLUMN `deleted` int(1) DEFAULT '0' COMMENT '是否删除(0否,1是)'");

        try {
            int expectedTotal = 20 * 20 * 3;
            Integer beforeCount = jdbcTemplate.queryForObject("SELECT COUNT(*) FROM `house`", Integer.class);
            if (beforeCount == null || beforeCount != expectedTotal) {
                jdbcTemplate.execute("DELETE FROM `house`");

                List<Object[]> batchArgs = new ArrayList<>(expectedTotal);
                for (int building = 1; building <= 20; building++) {
                    String buildingStr = String.valueOf(building);
                    for (int floor = 1; floor <= 20; floor++) {
                        String floorStr = String.valueOf(floor);
                        for (int room = 1; room <= 3; room++) {
                            String houseNumber = floorStr + String.format("%02d", room);
                            batchArgs.add(new Object[]{buildingStr, floorStr, houseNumber, 1, 0});
                        }
                    }
                }

                int[] results = jdbcTemplate.batchUpdate(
                        "INSERT INTO `house` (`building`,`unit`,`house_number`,`status`,`deleted`) VALUES (?,?,?,?,?)",
                        batchArgs
                );
                int inserted = 0;
                for (int r : results) {
                    if (r > 0) {
                        inserted += r;
                    }
                }
                Integer currentCount = jdbcTemplate.queryForObject("SELECT COUNT(*) FROM `house`", Integer.class);
                System.out.println("House seed completed. before=" + beforeCount + ", inserted=" + inserted + ", total=" + currentCount);
            } else {
                System.out.println("House seed skipped. total=" + beforeCount);
            }
        } catch (Exception e) {
            System.err.println("Failed to seed table 'house': " + e.getMessage());
        }

        ensureColumnExists("repair", "deleted", "ALTER TABLE `repair` ADD COLUMN `deleted` int(1) DEFAULT '0' COMMENT '是否删除(0否,1是)'");
        ensureColumnExists("repair", "deleted_by_staff", "ALTER TABLE `repair` ADD COLUMN `deleted_by_staff` int(1) DEFAULT '0' COMMENT '是否由管理员或维修人员删除(0否,1是)'");
        try {
            jdbcTemplate.update("UPDATE `repair` SET `deleted` = 0 WHERE `deleted` IS NULL");
            jdbcTemplate.update("UPDATE `repair` SET `deleted_by_staff` = 0 WHERE `deleted_by_staff` IS NULL");
        } catch (Exception e) {
            System.err.println("Failed to align repair deleted flag: " + e.getMessage());
        }
        ensureColumnExists("repair", "notes", "ALTER TABLE `repair` ADD COLUMN `notes` text COMMENT '维修备注'");
        ensureColumnExists("repair", "cancel_reason", "ALTER TABLE `repair` ADD COLUMN `cancel_reason` varchar(500) DEFAULT NULL COMMENT '取消原因'");
        ensureColumnExists("repair", "images", "ALTER TABLE `repair` ADD COLUMN `images` text COMMENT '报修图片(逗号分隔URL)'");
        ensureColumnExists("repair", "cost", "ALTER TABLE `repair` ADD COLUMN `cost` decimal(10,2) DEFAULT NULL COMMENT '维修费用'");
        ensureColumnExists("repair", "pay_status", "ALTER TABLE `repair` ADD COLUMN `pay_status` int(11) DEFAULT '0' COMMENT '支付状态(0待支付,1已支付)'");
        ensureColumnExists("repair", "pay_time", "ALTER TABLE `repair` ADD COLUMN `pay_time` datetime DEFAULT NULL COMMENT '支付时间'");
        ensureColumnExists("repair", "complete_images", "ALTER TABLE `repair` ADD COLUMN `complete_images` text COMMENT '完工图片(逗号分隔URL)'");
        ensureColumnExists("repair", "deduct_status", "ALTER TABLE `repair` ADD COLUMN `deduct_status` int(11) DEFAULT '0' COMMENT '扣费状态(0未扣,1已扣)'");
        ensureColumnNullable("repair", "deduct_status", "ALTER TABLE `repair` MODIFY COLUMN `deduct_status` int(11) DEFAULT '0' COMMENT '扣费状态(0未扣,1已扣未结算,2已结算)'");

        try {
            int settled = jdbcTemplate.update(
                    "UPDATE `repair` r " +
                            "JOIN `user` u ON u.`id` = r.`handler_id` " +
                            "SET u.`balance` = IFNULL(u.`balance`, 0) + r.`cost`, " +
                            "    r.`deduct_status` = 2, " +
                            "    r.`update_time` = ? " +
                            "WHERE (IFNULL(r.`deleted`, 0) = 0) " +
                            "  AND (IFNULL(u.`deleted`, 0) = 0) " +
                            "  AND IFNULL(r.`pay_status`, 0) = 1 " +
                            "  AND IFNULL(r.`deduct_status`, 0) = 1 " +
                            "  AND r.`handler_id` IS NOT NULL " +
                            "  AND r.`cost` IS NOT NULL " +
                            "  AND r.`cost` > 0",
                    java.time.LocalDateTime.now()
            );
            if (settled > 0) {
                System.out.println("Repair settlement backfill completed. settled=" + settled);
            }
        } catch (Exception e) {
            System.err.println("Failed to backfill repair settlements: " + e.getMessage());
        }
        ensureColumnExists("service_apply", "cost", "ALTER TABLE `service_apply` ADD COLUMN `cost` decimal(10,2) DEFAULT NULL COMMENT '服务费用'");
        ensureColumnExists("service_apply", "deduct_status", "ALTER TABLE `service_apply` ADD COLUMN `deduct_status` int(11) DEFAULT '0' COMMENT '扣费状态(0未扣,1已扣)'");
        ensureColumnExists("service_apply", "handler_id", "ALTER TABLE `service_apply` ADD COLUMN `handler_id` bigint(20) DEFAULT NULL COMMENT '处理人ID'");
        ensureColumnExists("service_apply", "pay_status", "ALTER TABLE `service_apply` ADD COLUMN `pay_status` int(11) DEFAULT '0' COMMENT '支付状态(0未支付,1已支付)'");
        ensureColumnExists("service_apply", "pay_time", "ALTER TABLE `service_apply` ADD COLUMN `pay_time` datetime DEFAULT NULL COMMENT '支付时间'");
        ensureColumnExists("service_apply", "remark", "ALTER TABLE `service_apply` ADD COLUMN `remark` text COMMENT '处理备注'");
        ensureColumnExists("service_apply", "deleted", "ALTER TABLE `service_apply` ADD COLUMN `deleted` int(1) DEFAULT '0' COMMENT '是否删除(0否,1是)'");
        ensureColumnNullable("service_apply", "deduct_status", "ALTER TABLE `service_apply` MODIFY COLUMN `deduct_status` int(11) DEFAULT '0' COMMENT '扣费状态(0未扣,1已扣未结算,2已结算)'");

        try {
            jdbcTemplate.update("UPDATE `service_apply` SET `deleted` = 0 WHERE `deleted` IS NULL");
            jdbcTemplate.update(
                    "UPDATE `service_apply` SET `status` = 4 " +
                            "WHERE `status` = 1 AND IFNULL(`pay_status`, 0) = 0 AND IFNULL(`cost`, 0) > 0"
            );
        } catch (Exception e) {
            System.err.println("Failed to align service_apply status: " + e.getMessage());
        }

        ensureColumnExists("community_info", "type", "ALTER TABLE `community_info` ADD COLUMN `type` varchar(50) DEFAULT NULL COMMENT '信息类型'");
        ensureColumnExists("community_info", "status", "ALTER TABLE `community_info` ADD COLUMN `status` int(11) DEFAULT '1' COMMENT '状态(0禁用,1启用)'");
        ensureColumnExists("community_info", "publish_date", "ALTER TABLE `community_info` ADD COLUMN `publish_date` date DEFAULT NULL COMMENT '发布日期'");

        ensureColumnExists("post", "is_hot", "ALTER TABLE `post` ADD COLUMN `is_hot` tinyint(1) DEFAULT '0' COMMENT '是否热门(0否,1是)'");
        ensureColumnExists("post", "is_top", "ALTER TABLE `post` ADD COLUMN `is_top` tinyint(1) DEFAULT '0' COMMENT '是否置顶(0否,1是)'");
        ensureColumnExists("post", "deleted", "ALTER TABLE `post` ADD COLUMN `deleted` int(1) DEFAULT '0' COMMENT '是否删除(0否,1是)'");
        
        ensureColumnExists("notification", "target_id", "ALTER TABLE `notification` ADD COLUMN `target_id` bigint(20) DEFAULT NULL COMMENT '关联目标ID'");
        ensureColumnExists("comment", "target_user_id", "ALTER TABLE `comment` ADD COLUMN `target_user_id` bigint(20) DEFAULT NULL COMMENT '被回复用户ID'");

        try {
            BCryptPasswordEncoder encoder = new BCryptPasswordEncoder();
            insertUserIfMissing(encoder, "admin", "admin123", "系统管理员", "13800000001", "admin@community.cn", 1, new BigDecimal("500.00"), "社区服务中心", null, null, null, null);
            insertUserIfMissing(encoder, "repair01", "repair123", "维修师傅李强", "13800000002", "repair01@community.cn", 2, new BigDecimal("0.00"), "设备维修室", "水电维修,门锁,家电", null, null, null);
            insertUserIfMissing(encoder, "zhangsan", "user123", "张三", "13800000003", "zhangsan@community.cn", 0, new BigDecimal("120.00"), "1栋2层201", null, "1", "2", "201");
            insertUserIfMissing(encoder, "lisi", "user123", "李四", "13800000004", "lisi@community.cn", 0, new BigDecimal("80.00"), "2栋3层301", null, "2", "3", "301");
            insertUserIfMissing(encoder, "wangwu", "user123", "王五", "13800000005", "wangwu@community.cn", 0, new BigDecimal("200.00"), "3栋5层502", null, "3", "5", "502");
            insertUserIfMissing(encoder, "apply_test_user", "123456", "申请测试用户", "13800009999", "apply_test@community.cn", 0, new BigDecimal("1000.00"), "1栋1层101", null, "1", "1", "101");
        } catch (Exception e) {
            System.err.println("Failed to seed users: " + e.getMessage());
        }

        Long adminId = getUserIdByUsername("admin");
        Long repairId = getUserIdByUsername("repair01");
        Long zhangsanId = getUserIdByUsername("zhangsan");
        Long lisiId = getUserIdByUsername("lisi");
        Long wangwuId = getUserIdByUsername("wangwu");

        try {
            Integer count = jdbcTemplate.queryForObject("SELECT COUNT(*) FROM `community_info`", Integer.class);
            if (count != null && count == 0) {
                jdbcTemplate.update(
                        "INSERT INTO `community_info` (`name`,`address`,`description`,`cover_image`,`contact_person`,`contact_phone`,`website`,`email`,`images`,`type`,`status`,`publish_date`,`deleted`) VALUES (?,?,?,?,?,?,?,?,?,?,?,?,0)",
                        "云栖花园社区", "成都市高新区锦绣路88号", "云栖花园社区致力于打造安全、便捷、温暖的居住环境，提供多样化便民服务与丰富的社区活动。", null,
                        "王主任", "028-12345678", "https://community.example.com", "service@community.cn", null, "综合服务", 1, LocalDate.now()
                );
                System.out.println("Community info seed completed.");
            } else {
                System.out.println("Community info seed skipped. total=" + count);
            }
        } catch (Exception e) {
            System.err.println("Failed to seed table 'community_info': " + e.getMessage());
        }

        try {
            Integer count = jdbcTemplate.queryForObject("SELECT COUNT(*) FROM `service`", Integer.class);
            if (count != null && count == 0) {
                List<Object[]> batchArgs = new ArrayList<>();
                batchArgs.add(new Object[]{"家政保洁", "上门保洁、深度清洁与开荒保洁服务", "028-66668888", "社区服务中心一楼", 1, null, 1});
                batchArgs.add(new Object[]{"家电维修", "空调、冰箱、洗衣机等常用家电检修", "028-66669999", "社区维修站", 2, null, 1});
                batchArgs.add(new Object[]{"管道疏通", "厨房、卫生间管道疏通与维护", "028-66667777", "社区维修站", 2, null, 1});
                batchArgs.add(new Object[]{"电路检修", "线路排查、开关插座更换", "028-66665555", "社区维修站", 2, null, 1});
                batchArgs.add(new Object[]{"室内消杀", "公共区域与室内环境消杀服务", "028-66663333", "物业服务中心", 1, null, 1});
                batchArgs.add(new Object[]{"社区跑腿", "代买、代取、代送便民服务", "028-66662222", "社区驿站", 2, null, 1});
                jdbcTemplate.batchUpdate(
                        "INSERT INTO `service` (`name`,`description`,`contact_phone`,`address`,`category_id`,`image_urls`,`status`) VALUES (?,?,?,?,?,?,?)",
                        batchArgs
                );
                System.out.println("Service seed completed.");
            } else {
                System.out.println("Service seed skipped. total=" + count);
            }
        } catch (Exception e) {
            System.err.println("Failed to seed table 'service': " + e.getMessage());
        }

        try {
            Integer count = jdbcTemplate.queryForObject("SELECT COUNT(*) FROM `community_news`", Integer.class);
            if (count != null && count == 0) {
                LocalDateTime now = LocalDateTime.now();
                jdbcTemplate.update(
                        "INSERT INTO `community_news` (`title`,`type`,`content`,`publish_date`,`location`,`activity_time`,`participant_count`,`cover_image`,`deleted`) VALUES (?,?,?,?,?,?,?,?,0)",
                        "春日健康义诊活动报名开启", "活动", "本周六上午将在社区广场举行健康义诊活动，欢迎居民携带身份证报名参与。", now.minusDays(5), "社区广场", now.plusDays(2), 36, null
                );
                jdbcTemplate.update(
                        "INSERT INTO `community_news` (`title`,`type`,`content`,`publish_date`,`location`,`activity_time`,`participant_count`,`cover_image`,`deleted`) VALUES (?,?,?,?,?,?,?,?,0)",
                        "垃圾分类宣传周", "通知", "社区将开展垃圾分类宣传周，设置有奖问答与现场咨询，欢迎参与。", now.minusDays(10), "社区活动室", now.plusDays(1), 18, null
                );
                jdbcTemplate.update(
                        "INSERT INTO `community_news` (`title`,`type`,`content`,`publish_date`,`location`,`activity_time`,`participant_count`,`cover_image`,`deleted`) VALUES (?,?,?,?,?,?,?,?,0)",
                        "停车位管理优化公告", "公告", "自下周起将对地面停车位进行编号管理，请居民按照指引规范停车。", now.minusDays(2), "社区停车场", now.plusDays(6), 0, null
                );
                jdbcTemplate.update(
                        "INSERT INTO `community_news` (`title`,`type`,`content`,`publish_date`,`location`,`activity_time`,`participant_count`,`cover_image`,`deleted`) VALUES (?,?,?,?,?,?,?,?,0)",
                        "邻里运动会筹备通知", "活动", "社区拟于月底举办邻里运动会，现招募志愿者与比赛报名选手。", now.minusDays(1), "社区篮球场", now.plusDays(12), 12, null
                );
                System.out.println("Community news seed completed.");
            } else {
                System.out.println("Community news seed skipped. total=" + count);
            }
        } catch (Exception e) {
            System.err.println("Failed to seed table 'community_news': " + e.getMessage());
        }

        try {
            Integer count = jdbcTemplate.queryForObject("SELECT COUNT(*) FROM `notice`", Integer.class);
            if (count != null && count == 0) {
                LocalDateTime now = LocalDateTime.now();
                Long publisherId = adminId != null ? adminId : 1L;
                jdbcTemplate.update(
                        "INSERT INTO `notice` (`title`,`content`,`cover_image`,`type`,`status`,`is_top`,`publish_time`,`publisher_id`,`deleted`) VALUES (?,?,?,?,?,?,?,?,0)",
                        "社区春季环境整治安排", "本周起开展公共区域清洁与绿化修剪，请居民配合保持楼道整洁。", null, 1, 1, 1, now.minusDays(3), publisherId
                );
                jdbcTemplate.update(
                        "INSERT INTO `notice` (`title`,`content`,`cover_image`,`type`,`status`,`is_top`,`publish_time`,`publisher_id`,`deleted`) VALUES (?,?,?,?,?,?,?,?,0)",
                        "电梯维保通知", "2号楼电梯将于周三上午进行维保，期间可能短暂停运，请提前安排出行。", null, 1, 1, 0, now.minusDays(1), publisherId
                );
                jdbcTemplate.update(
                        "INSERT INTO `notice` (`title`,`content`,`cover_image`,`type`,`status`,`is_top`,`publish_time`,`publisher_id`,`deleted`) VALUES (?,?,?,?,?,?,?,?,0)",
                        "业主大会报名提醒", "本月业主大会报名通道已开启，欢迎居民通过小程序填写报名信息。", null, 1, 1, 0, now.minusDays(7), publisherId
                );
                System.out.println("Notice seed completed.");
            } else {
                System.out.println("Notice seed skipped. total=" + count);
            }
        } catch (Exception e) {
            System.err.println("Failed to seed table 'notice': " + e.getMessage());
        }

        try {
            Integer count = jdbcTemplate.queryForObject("SELECT COUNT(*) FROM `post`", Integer.class);
            if (count != null && count == 0) {
                LocalDateTime now = LocalDateTime.now();
                jdbcTemplate.update(
                        "INSERT INTO `post` (`user_id`,`title`,`content`,`images`,`view_count`,`like_count`,`comment_count`,`category_id`,`status`,`is_hot`,`is_top`,`deleted`,`create_time`,`update_time`) VALUES (?,?,?,?,?,?,?,?,?,?,?,?,?,?)",
                        zhangsanId, "社区夜跑群有一起的吗？", "想在周末组织小区夜跑活动，欢迎大家留言参与。", null, 12, 3, 1, 1, 1, 0, 0, 0, now.minusDays(2), now.minusDays(1)
                );
                jdbcTemplate.update(
                        "INSERT INTO `post` (`user_id`,`title`,`content`,`images`,`view_count`,`like_count`,`comment_count`,`category_id`,`status`,`is_hot`,`is_top`,`deleted`,`create_time`,`update_time`) VALUES (?,?,?,?,?,?,?,?,?,?,?,?,?,?)",
                        lisiId, "求推荐靠谱的空调清洗服务", "家里空调味道有点重，大家有推荐的服务吗？", null, 27, 6, 2, 2, 1, 1, 0, 0, now.minusDays(3), now.minusDays(2)
                );
                jdbcTemplate.update(
                        "INSERT INTO `post` (`user_id`,`title`,`content`,`images`,`view_count`,`like_count`,`comment_count`,`category_id`,`status`,`is_hot`,`is_top`,`deleted`,`create_time`,`update_time`) VALUES (?,?,?,?,?,?,?,?,?,?,?,?,?,?)",
                        wangwuId, "社区篮球场晚上灯光太暗", "建议增加照明或延长开放时间，方便居民晚间活动。", null, 19, 2, 0, 4, 1, 0, 0, 0, now.minusDays(1), now.minusDays(1)
                );
                jdbcTemplate.update(
                        "INSERT INTO `post` (`user_id`,`title`,`content`,`images`,`view_count`,`like_count`,`comment_count`,`category_id`,`status`,`is_hot`,`is_top`,`deleted`,`create_time`,`update_time`) VALUES (?,?,?,?,?,?,?,?,?,?,?,?,?,?)",
                        zhangsanId, "周末公益活动招募志愿者", "本周六将组织社区志愿活动，需要10名志愿者协助，请留言。", null, 8, 1, 0, 3, 1, 0, 1, 0, now.minusDays(4), now.minusDays(3)
                );
                System.out.println("Post seed completed.");
            } else {
                System.out.println("Post seed skipped. total=" + count);
            }
        } catch (Exception e) {
            System.err.println("Failed to seed table 'post': " + e.getMessage());
        }

        try {
            Integer count = jdbcTemplate.queryForObject("SELECT COUNT(*) FROM `repair`", Integer.class);
            if (count != null && count == 0) {
                LocalDateTime now = LocalDateTime.now();
                jdbcTemplate.update(
                        "INSERT INTO `repair` (`user_id`,`title`,`content`,`type`,`status`,`repair_time`,`handler_id`,`notes`,`cost`,`complete_images`,`pay_status`,`pay_time`,`deduct_status`,`deleted`,`create_time`,`update_time`) VALUES (?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?)",
                        zhangsanId, "卫生间水龙头漏水", "水龙头持续滴水，影响用水，请安排维修。", 1, 1, null, repairId, "已联系住户", null, null, 0, null, 0, 0, now.minusDays(2), now.minusDays(1)
                );
                jdbcTemplate.update(
                        "INSERT INTO `repair` (`user_id`,`title`,`content`,`type`,`status`,`repair_time`,`handler_id`,`notes`,`cost`,`complete_images`,`pay_status`,`pay_time`,`deduct_status`,`deleted`,`create_time`,`update_time`) VALUES (?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?)",
                        lisiId, "厨房插座松动", "插座晃动严重，有安全隐患。", 3, 2, now.minusDays(1), repairId, "已更换插座", new BigDecimal("80.00"), null, 0, null, 0, 0, now.minusDays(3), now.minusDays(1)
                );
                jdbcTemplate.update(
                        "INSERT INTO `repair` (`user_id`,`title`,`content`,`type`,`status`,`repair_time`,`handler_id`,`notes`,`cost`,`complete_images`,`pay_status`,`pay_time`,`deduct_status`,`deleted`,`create_time`,`update_time`) VALUES (?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?)",
                        wangwuId, "客厅灯具不亮", "灯具突然不亮，可能是线路问题。", 1, 0, null, null, null, null, null, 0, null, 0, 0, now.minusDays(1), now.minusDays(1)
                );
                System.out.println("Repair seed completed.");
            } else {
                System.out.println("Repair seed skipped. total=" + count);
            }
        } catch (Exception e) {
            System.err.println("Failed to seed table 'repair': " + e.getMessage());
        }

        try {
            Integer count = jdbcTemplate.queryForObject("SELECT COUNT(*) FROM `service_apply`", Integer.class);
            if (count != null && count == 0) {
                Long cleanServiceId = getServiceIdByName("家政保洁");
                Long fixServiceId = getServiceIdByName("家电维修");
                LocalDateTime now = LocalDateTime.now();
                if (cleanServiceId != null) {
                    jdbcTemplate.update(
                            "INSERT INTO `service_apply` (`service_id`,`service_name`,`category_id`,`category_name`,`user_id`,`apply_user_name`,`contact_name`,`contact_phone`,`contact_address`,`apply_content`,`cost`,`status`,`create_time`,`update_time`) VALUES (?,?,?,?,?,?,?,?,?,?,?,?,?,?)",
                            cleanServiceId, "家政保洁", 1, "家政服务", zhangsanId, "张三", "张三", "13800000003", "1栋2层201", "周末需要上门深度保洁", new BigDecimal("120.00"), 0, now.minusDays(1), now.minusDays(1)
                    );
                }
                if (fixServiceId != null) {
                    jdbcTemplate.update(
                            "INSERT INTO `service_apply` (`service_id`,`service_name`,`category_id`,`category_name`,`user_id`,`apply_user_name`,`contact_name`,`contact_phone`,`contact_address`,`apply_content`,`cost`,`status`,`create_time`,`update_time`) VALUES (?,?,?,?,?,?,?,?,?,?,?,?,?,?)",
                            fixServiceId, "家电维修", 2, "居民服务", lisiId, "李四", "李四", "13800000004", "2栋3层301", "洗衣机不能甩干，请安排上门检查。", new BigDecimal("60.00"), 1, now.minusDays(3), now.minusDays(2)
                    );
                }
                System.out.println("Service apply seed completed.");
            } else {
                System.out.println("Service apply seed skipped. total=" + count);
            }
        } catch (Exception e) {
            System.err.println("Failed to seed table 'service_apply': " + e.getMessage());
        }

        try {
            Integer count = jdbcTemplate.queryForObject("SELECT COUNT(*) FROM `complain_suggestion`", Integer.class);
            if (count != null && count == 0) {
                LocalDateTime now = LocalDateTime.now();
                jdbcTemplate.update(
                        "INSERT INTO `complain_suggestion` (`user_id`,`title`,`content`,`images`,`status`,`reply_content`,`reply_user_id`,`reply_time`,`contact_name`,`contact_phone`,`deleted`,`create_time`,`update_time`) VALUES (?,?,?,?,?,?,?,?,?,?,?,?,?)",
                        zhangsanId, "楼道照明不足", "2号楼电梯口灯光较暗，晚间出行不便。", null, 0, null, null, null, "张三", "13800000003", 0, now.minusDays(2), now.minusDays(2)
                );
                jdbcTemplate.update(
                        "INSERT INTO `complain_suggestion` (`user_id`,`title`,`content`,`images`,`status`,`reply_content`,`reply_user_id`,`reply_time`,`contact_name`,`contact_phone`,`deleted`,`create_time`,`update_time`) VALUES (?,?,?,?,?,?,?,?,?,?,?,?,?)",
                        lisiId, "垃圾投放点需要清理", "垃圾投放点异味较大，建议增加清洁频次。", null, 1, "已安排保洁团队加强清理。", adminId, now.minusDays(1), "李四", "13800000004", 0, now.minusDays(3), now.minusDays(1)
                );
                jdbcTemplate.update(
                        "INSERT INTO `complain_suggestion` (`user_id`,`title`,`content`,`images`,`status`,`reply_content`,`reply_user_id`,`reply_time`,`contact_name`,`contact_phone`,`deleted`,`create_time`,`update_time`) VALUES (?,?,?,?,?,?,?,?,?,?,?,?,?)",
                        wangwuId, "门禁刷卡不灵敏", "3号楼门禁刷卡反应慢，建议检修。", null, 0, null, null, null, "王五", "13800000005", 0, now.minusDays(1), now.minusDays(1)
                );
                System.out.println("Complain suggestion seed completed.");
            } else {
                System.out.println("Complain suggestion seed skipped. total=" + count);
            }
        } catch (Exception e) {
            System.err.println("Failed to seed table 'complain_suggestion': " + e.getMessage());
        }
    }
}
