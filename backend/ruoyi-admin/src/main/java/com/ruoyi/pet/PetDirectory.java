package com.ruoyi.pet;

import org.springframework.stereotype.Service;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static com.ruoyi.pet.PetStore.*;

@Service
public class PetDirectory {
    private final PetStore store;

    public PetDirectory(PetStore store) {
        this.store = store;
    }

    List<Map<String, Object>> members() {
        return store.list("SELECT * FROM pet_member ORDER BY created_at DESC, id");
    }

    String saveMember(String key, Map<String, Object> data) {
        String name = required(data, "name", 60);
        String phone = required(data, "phone", 24);
        require(phone.matches("[+0-9][0-9 -]{5,22}[0-9]"), "请填写有效联系电话");
        String normalized = phone.replace(" ", "").replace("-", "");
        require(store.count("SELECT COUNT(*) FROM pet_member WHERE phone=? AND id<>?", normalized, key) == 0,
                "该联系电话已有会员档案");
        String backup = text(data, "backup_contact", 100);
        String note = text(data, "note", 500);
        if (key.isEmpty()) {
            key = id("M");
            store.update("INSERT INTO pet_member(id,name,phone,backup_contact,note) VALUES (?,?,?,?,?)",
                    key, name, normalized, backup, note);
        } else {
            require(store.update("UPDATE pet_member SET name=?,phone=?,backup_contact=?,note=? WHERE id=?",
                    name, normalized, backup, note, key) == 1, "会员不存在");
        }
        return key;
    }

    void memberStatus(String key, boolean active) {
        require(store.update("UPDATE pet_member SET active=? WHERE id=?", active, key) == 1, "会员不存在");
    }

    List<Map<String, Object>> profiles() {
        return store.list("""
            SELECT p.*, m.name member_name, m.phone, m.active member_active,
              EXISTS(SELECT 1 FROM pet_stay s WHERE s.pet_id=p.id AND s.status='CHECKED_IN') in_store
            FROM pet_profile p JOIN pet_member m ON m.id=p.member_id ORDER BY p.name,p.id
            """);
    }

    Map<String, Object> history(String key) {
        var profile = store.row("""
            SELECT p.*, m.name member_name,m.phone, m.backup_contact FROM pet_profile p
            JOIN pet_member m ON m.id=p.member_id WHERE p.id=?
            """, key);
        return Map.of("profile", profile,
            "stays", store.list("SELECT s.*,c.code FROM pet_stay s JOIN pet_cage c ON c.id=s.cage_id WHERE s.pet_id=? ORDER BY s.created_at DESC", key),
            "services", store.list("SELECT * FROM pet_service_order WHERE pet_id=? ORDER BY created_at DESC", key),
            "care", store.list("SELECT t.* FROM pet_care_task t JOIN pet_stay s ON s.id=t.stay_id WHERE s.pet_id=? ORDER BY t.due_at DESC", key),
            "incidents", store.list("SELECT i.* FROM pet_incident i JOIN pet_stay s ON s.id=i.stay_id WHERE s.pet_id=? ORDER BY i.happened_at DESC", key));
    }

    String saveProfile(String key, Map<String, Object> data) {
        String member = required(data, "member_id", 40);
        require(store.count("SELECT COUNT(*) FROM pet_member WHERE id=?", member) == 1, "请选择已有会员");
        String category = required(data, "category", 15);
        require(SPECIES.contains(category), "请选择有效的宠物分类");
        Object[] fields = {member, required(data, "name", 60), category, text(data, "breed", 60),
            text(data, "sex", 10), str(data, "birth_date").isBlank() ? null : date(data, "birth_date"),
            str(data, "weight").isBlank() ? null : amount(data, "weight"), photo(data),
            text(data, "feeding", 250), text(data, "allergies", 250), text(data, "temperament", 250),
            text(data, "instructions", 500)};
        require(fields[5] == null || !((LocalDate) fields[5]).isAfter(LocalDate.now()), "生日不能晚于今天");
        require(fields[6] == null || ((java.math.BigDecimal) fields[6]).compareTo(new java.math.BigDecimal("9999.99")) <= 0, "体重超出范围");
        Object[] parameters = java.util.Arrays.copyOf(fields, fields.length + 1);
        boolean create = key.isEmpty();
        if (create) {
            key = id("P");
        }
        parameters[fields.length] = key;
        require(store.update(create ? """
            INSERT INTO pet_profile(member_id,name,category,breed,sex,birth_date,weight,photo,feeding,allergies,temperament,instructions,id)
            VALUES (?,?,?,?,?,?,?,?,?,?,?,?,?)
            """ : """
            UPDATE pet_profile SET member_id=?,name=?,category=?,breed=?,sex=?,birth_date=?,weight=?,photo=?,
                feeding=?,allergies=?,temperament=?,instructions=? WHERE id=?
            """, parameters) == 1, "宠物不存在");
        return key;
    }

    Map<String, Object> eligible(String petId) {
        return store.row("""
            SELECT p.* FROM pet_profile p JOIN pet_member m ON m.id=p.member_id
            WHERE p.id=? AND m.active=TRUE
            """, petId);
    }

    static boolean matches(String rule, String species) {
        return "ALL".equals(rule) || rule.equals(species)
            || ("SMALL".equals(rule) && Set.of("RODENT", "RABBIT", "OTHER").contains(species));
    }

    private static String rule(Map<String, Object> data) {
        String rule = required(data, "category", 15);
        require(SPECIES.contains(rule) || Set.of("ALL", "SMALL").contains(rule), "请选择适用分类");
        return rule;
    }

    List<Map<String, Object>> cages() {
        return store.list("SELECT * FROM pet_cage ORDER BY zone,code");
    }

    String saveCage(String id, Map<String, Object> data) {
        boolean create = id.isEmpty();
        if (create) {
            id = id("C");
        }
        String code = required(data, "code", 30);
        require(store.count("SELECT COUNT(*) FROM pet_cage WHERE code=? AND id<>?", code, id) == 0, "笼位编号已存在");
        String oldState = create ? "READY" : str(store.row("SELECT state FROM pet_cage WHERE id=?", id), "state");
        String requested = str(data, "state");
        require(Set.of("", "READY", "DISABLED", "CLEANING").contains(requested), "状态无效");
        String state = requested.isEmpty() ? oldState : requested;
        if (!state.equals(oldState) && !"READY".equals(state)) {
            require(store.count("""
                SELECT COUNT(*) FROM pet_stay WHERE cage_id=? AND
                (status='CHECKED_IN' OR (status='BOOKED' AND end_date>CURRENT_DATE()))
                """, id) == 0, "请先处理该笼位的在住或预约订单");
        }
        store.update(create ? "INSERT INTO pet_cage (code,zone,category,size_label,nightly_rate,state,id) VALUES(?,?,?,?,?,?,?)"
                : "UPDATE pet_cage SET code=?,zone=?,category=?,size_label=?,nightly_rate=?,state=? WHERE id=?",
                code, required(data, "zone", 60), rule(data), text(data, "size_label", 40),
                amount(data, "nightly_rate"), state, id);
        return id;
    }

    List<Map<String, Object>> catalog() {
        return store.list("SELECT * FROM pet_catalog ORDER BY active DESC, name");
    }

    String saveCatalog(String id, Map<String, Object> data) {
        boolean create = id.isEmpty();
        if (create) {
            id = id("ITEM");
        }
        String name = required(data, "name", 60);
        require(store.count("SELECT COUNT(*) FROM pet_catalog WHERE name=? AND id<>?", name, id) == 0, "项目名称已存在");
        int minutes;
        try {
            minutes = Integer.parseInt(required(data, "minutes", 5));
        } catch (NumberFormatException e) {
            throw new com.ruoyi.common.exception.ServiceException("请填写有效服务时长");
        }
        require(minutes > 0 && minutes <= 1440, "服务时长须在 1 至 1440 分钟内");
        store.update(create ? "INSERT INTO pet_catalog (name,category,price,minutes,active,id) VALUES(?,?,?,?,?,?)"
                : "UPDATE pet_catalog SET name=?,category=?,price=?,minutes=?,active=? WHERE id=?",
                name, rule(data), amount(data, "price"), minutes, bool(data, "active"), id);
        return id;
    }
}
