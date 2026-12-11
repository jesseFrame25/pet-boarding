package com.ruoyi.pet;

import com.ruoyi.common.exception.ServiceException;
import com.ruoyi.common.utils.SecurityUtils;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import javax.sql.DataSource;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeParseException;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

@Repository
public class PetStore {
    static final Set<String> SPECIES = Set.of("CAT", "DOG", "RODENT", "RABBIT", "OTHER");
    private final JdbcTemplate jdbc;

    public PetStore(DataSource dataSource) {
        jdbc = new JdbcTemplate(dataSource);
    }

    List<Map<String, Object>> list(String sql, Object... args) {
        return jdbc.queryForList(sql, args);
    }

    Map<String, Object> row(String sql, Object... args) {
        var rows = list(sql, args);
        require(!rows.isEmpty(), "记录不存在或已删除");
        return rows.get(0);
    }

    int update(String sql, Object... args) {
        return jdbc.update(sql, args);
    }

    long count(String sql, Object... args) {
        return jdbc.queryForObject(sql, Long.class, args);
    }

    BigDecimal decimal(String sql, Object... args) {
        return jdbc.queryForObject(sql, BigDecimal.class, args);
    }

    public boolean hasStaffHistory(long userId) {
        String name = jdbc.queryForObject("SELECT user_name FROM sys_user WHERE user_id=?", String.class, userId);
        return count("""
            SELECT EXISTS (SELECT 1 FROM pet_stay WHERE created_by=?)
                 + EXISTS (SELECT 1 FROM pet_service_order WHERE created_by=? OR assignee=?)
                 + EXISTS (SELECT 1 FROM pet_care_task WHERE operator=? OR assignee=?)
                 + EXISTS (SELECT 1 FROM pet_incident WHERE created_by=? OR assignee=?)
                 + EXISTS (SELECT 1 FROM pet_ledger WHERE operator=?)
                 + EXISTS (SELECT 1 FROM pet_receipt WHERE operator=?)
                 + EXISTS (SELECT 1 FROM pet_cage_move WHERE operator=?)
            """, name, name, userId, name, userId, name, userId, name, name, name) > 0;
    }

    Long assignee(Map<String, Object> input) {
        String value = text(input, "assignee", 20);
        if (value.isEmpty()) {
            return null;
        }
        long id;
        try {
            id = Long.parseLong(value);
        } catch (NumberFormatException e) {
            throw new ServiceException("请选择有效店员");
        }
        require(count("""
            SELECT COUNT(*) FROM sys_user u JOIN sys_user_role ur ON ur.user_id=u.user_id
            WHERE u.user_id=? AND u.status='0' AND u.del_flag='0' AND ur.role_id IN (1,81,82)
            """, id) > 0, "请选择有效店员");
        return id;
    }

    static boolean desk() {
        return SecurityUtils.isAdmin() || SecurityUtils.hasPermi("pet:desk");
    }

    static void workerAccess(Map<String, Object> row) {
        require(desk() || SecurityUtils.getUserId().equals(row.get("assignee")), "只能处理分派给自己的任务");
    }

    static String id(String prefix) {
        return prefix + "-" + UUID.randomUUID().toString().replace("-", "");
    }

    static String text(Map<String, Object> fields, String key, int limit) {
        String value = str(fields, key).trim();
        require(value.length() <= limit, "字段 " + key + " 过长");
        return value;
    }

    static String required(Map<String, Object> fields, String key, int limit) {
        String value = text(fields, key, limit);
        require(!value.isEmpty(), "请填写 " + key);
        return value;
    }

    static String str(Map<String, Object> fields, String key) {
        return fields.get(key) == null ? "" : String.valueOf(fields.get(key));
    }

    static String photo(Map<String, Object> fields) {
        String path = text(fields, "photo", 240);
        require(path.isEmpty() || path.matches("/profile/upload/[0-9]{4}/[0-9]{2}/[0-9]{2}/[A-Za-z0-9_\u4e00-\u9fff.-]+[.](?i:png|jpg|jpeg|gif|webp)"),
                "请选择已上传的图片");
        return path;
    }

    static LocalDate date(Map<String, Object> fields, String key) {
        try {
            return LocalDate.parse(required(fields, key, 10));
        } catch (DateTimeParseException e) {
            throw new ServiceException("请选择有效日期");
        }
    }

    static LocalDateTime dateTime(Map<String, Object> fields, String key) {
        try {
            return LocalDateTime.parse(required(fields, key, 24));
        } catch (DateTimeParseException e) {
            throw new ServiceException("请选择有效日期与时间");
        }
    }

    static BigDecimal amount(Map<String, Object> fields, String key) {
        String value = text(fields, key, 18);
        try {
            BigDecimal number = value.isEmpty() ? BigDecimal.ZERO : new BigDecimal(value);
            require(number.signum() >= 0 && number.compareTo(new BigDecimal("9999999.99")) <= 0, "金额超出范围");
            return number.setScale(2, RoundingMode.UNNECESSARY);
        } catch (IllegalArgumentException | ArithmeticException e) {
            throw new ServiceException("金额格式不正确，最多两位小数");
        }
    }

    static boolean bool(Map<String, Object> fields, String key) {
        return Boolean.TRUE.equals(fields.get(key)) || "1".equals(str(fields, key))
            || "true".equalsIgnoreCase(str(fields, key));
    }

    static BigDecimal money(Map<String, Object> row, String key) {
        return new BigDecimal(str(row, key));
    }

    static void require(boolean success, String message) {
        if (!success) {
            throw new ServiceException(message);
        }
    }
}
