package com.ruoyi.pet;

import com.ruoyi.common.utils.SecurityUtils;
import org.springframework.stereotype.Service;
import java.util.List;
import java.util.Map;

import static com.ruoyi.pet.PetStore.*;

@Service
public class GroomingService {
    private final PetStore store;
    private final PetDirectory directory;

    public GroomingService(PetStore store, PetDirectory directory) {
        this.store = store;
        this.directory = directory;
    }

    List<Map<String, Object>> orders() {
        return store.list("""
            SELECT o.*,p.name pet_name,p.category,p.allergies,p.temperament,p.instructions,u.nick_name assignee_name,
              EXISTS(SELECT 1 FROM pet_receipt WHERE reference_id=o.id) settled
            FROM pet_service_order o JOIN pet_profile p ON p.id=o.pet_id
            LEFT JOIN sys_user u ON u.user_id=o.assignee WHERE (? OR o.assignee=?)
            ORDER BY o.created_at DESC,o.id
            """, desk(), SecurityUtils.getUserId());
    }

    String create(Map<String, Object> data) {
        String pet = required(data, "pet_id", 40);
        var profile = directory.eligible(pet);
        String catalog = required(data, "catalog_id", 40);
        var item = store.row("SELECT * FROM pet_catalog WHERE id=? AND active=TRUE", catalog);
        require(PetDirectory.matches(str(item, "category"), str(profile, "category")), "此项目不适用于所选宠物");
        String stay = text(data, "stay_id", 40);
        if (!stay.isEmpty()) {
            require(store.count("""
                SELECT COUNT(*) FROM pet_stay s WHERE s.id=? AND s.pet_id=? AND s.status='CHECKED_IN'
                    AND NOT EXISTS (SELECT 1 FROM pet_receipt r WHERE r.reference_id=s.id)
                """, stay, pet) == 1, "请选同一宠物尚未结清的在店订单");
        }
        String id = id("SPA");
        store.update("""
            INSERT INTO pet_service_order(id,pet_id,stay_id,catalog_id,name,price,status,assignee,note,created_by)
            VALUES(?,?,?,?,?,?,'PENDING',?,?,?)
            """, id, pet, stay.isEmpty() ? null : stay, catalog, item.get("name"), item.get("price"),
                store.assignee(data), text(data, "note", 500), SecurityUtils.getUsername());
        return id;
    }

    void action(String id, String action, Map<String, Object> data) {
        var row = store.row("SELECT * FROM pet_service_order WHERE id=?", id);
        workerAccess(row);
        String status = str(row, "status");
        switch (action) {
            case "assign" -> {
                require(desk() && status.equals("PENDING"), "只能分派待服务订单");
                store.update("UPDATE pet_service_order SET assignee=? WHERE id=?", store.assignee(data), id);
            }
            case "start" -> {
                require(status.equals("PENDING") && row.get("assignee") != null, "请先完成分派");
                store.update("UPDATE pet_service_order SET status='IN_PROGRESS' WHERE id=?", id);
            }
            case "complete" -> {
                require(status.equals("IN_PROGRESS"), "请先开始服务");
                store.update("UPDATE pet_service_order SET status='DONE',completed_at=NOW(),note=?,photo=? WHERE id=?",
                        text(data, "note", 500), photo(data), id);
            }
            case "cancel" -> {
                require(desk() && (status.equals("PENDING") || status.equals("IN_PROGRESS")), "当前订单无法取消");
                String note = status.equals("IN_PROGRESS") ? required(data, "note", 500) : text(data, "note", 500);
                store.update("UPDATE pet_service_order SET status='CANCELLED',note=? WHERE id=?", note, id);
            }
            default -> require(false, "操作无效");
        }
    }
}
