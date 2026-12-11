package com.ruoyi.pet;

import com.ruoyi.common.utils.SecurityUtils;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static com.ruoyi.pet.PetStore.*;

@Service
public class CareService {
    private final PetStore store;

    public CareService(PetStore store) {
        this.store = store;
    }

    @Scheduled(initialDelay = 20000, fixedDelay = 60000)
    public void generateDaily() {
        for (var stay : store.list("SELECT id FROM pet_stay WHERE status='CHECKED_IN'")) {
            generate(str(stay, "id"));
        }
    }

    void generate(String stayId) {
        var stay = store.row("""
            SELECT s.status,s.checked_in_at,p.category FROM pet_stay s JOIN pet_profile p ON p.id=s.pet_id WHERE s.id=?
            """, stayId);
        if (!"CHECKED_IN".equals(stay.get("status"))) {
            return;
        }
        LocalDate today = LocalDate.now();
        LocalDateTime arrival = LocalDateTime.parse(str(stay, "checked_in_at").replace(' ', 'T'))
                .truncatedTo(ChronoUnit.MINUTES);
        seed(stayId, "喂食", due(today.atTime(9, 0), arrival, 15));
        seed(stayId, "检查饮水", due(today.atTime(11, 0), arrival, 10));
        seed(stayId, "笼位清洁", due(today.atTime(16, 0), arrival, 25));
        if ("DOG".equals(stay.get("category"))) {
            seed(stayId, "遛狗", due(today.atTime(17, 0), arrival, 35));
        }
    }

    private static LocalDateTime due(LocalDateTime planned, LocalDateTime arrival, int delay) {
        if (!planned.isBefore(arrival)) {
            return planned;
        }
        LocalDateTime afterArrival = arrival.plusMinutes(delay);
        return afterArrival.toLocalDate().equals(arrival.toLocalDate())
                ? afterArrival : arrival.toLocalDate().atTime(23, 59);
    }

    private void seed(String stay, String name, LocalDateTime at) {
        store.update("""
            INSERT IGNORE INTO pet_care_task (id,stay_id,name,due_at)
            SELECT ?,?,?,? FROM DUAL WHERE NOT EXISTS (
                SELECT 1 FROM pet_care_task WHERE stay_id=? AND name=? AND DATE(due_at)=?
            )
            """, id("CARE"), stay, name, at, stay, name, at.toLocalDate());
    }

    List<Map<String, Object>> tasks() {
        return store.list("""
            SELECT t.*,p.name pet_name,p.feeding,p.allergies,p.instructions,s.status stay_status,
                t.status='PENDING' AND t.due_at<NOW() overdue,u.nick_name assignee_name
            FROM pet_care_task t JOIN pet_stay s ON s.id=t.stay_id JOIN pet_profile p ON p.id=s.pet_id
            LEFT JOIN sys_user u ON u.user_id=t.assignee
            WHERE (? OR t.assignee=?) ORDER BY (t.status='PENDING') DESC,t.due_at DESC
            """, desk(), SecurityUtils.getUserId());
    }

    String addTask(Map<String, Object> data) {
        String stay = required(data, "stay_id", 40);
        activeStay(stay);
        String name = required(data, "name", 60);
        LocalDateTime due = dateTime(data, "due_at");
        require(store.count("SELECT COUNT(*) FROM pet_care_task WHERE stay_id=? AND name=? AND due_at=?",
            stay, name, due) == 0, "该时段已有同名任务");
        String id = id("CARE");
        store.update("INSERT INTO pet_care_task (id,stay_id,name,due_at,assignee,note) VALUES(?,?,?,?,?,?)",
                id, stay, name, due, store.assignee(data), text(data, "note", 500));
        return id;
    }

    void assign(String id, Map<String, Object> data) {
        var task = store.row("SELECT * FROM pet_care_task WHERE id=?", id);
        require("PENDING".equals(task.get("status")), "只能调整待办任务");
        activeStay(str(task, "stay_id"));
        LocalDateTime due = str(data, "due_at").isBlank() ? null : dateTime(data, "due_at");
        if (due != null) {
            require(store.count("SELECT COUNT(*) FROM pet_care_task WHERE stay_id=? AND name=? AND due_at=? AND id<>?",
                    task.get("stay_id"), task.get("name"), due, id) == 0, "该时段已有同名任务");
        }
        store.update("UPDATE pet_care_task SET assignee=?,due_at=COALESCE(?,due_at) WHERE id=?", store.assignee(data), due, id);
    }

    void complete(String id, Map<String, Object> data) {
        var task = store.row("SELECT * FROM pet_care_task WHERE id=?", id);
        workerAccess(task);
        require("PENDING".equals(task.get("status")), "只能完成待办任务");
        activeStay(str(task, "stay_id"));
        LocalDateTime time = str(data, "completed_at").isEmpty() ? LocalDateTime.now() : dateTime(data, "completed_at");
        require(!time.isAfter(LocalDateTime.now().plusMinutes(1)), "完成时间不能晚于当前时间");
        String note = text(data, "note", 500);
        if (!str(data, "completed_at").isEmpty()) {
            require(!note.isBlank(), "请填写补录原因");
        }
        store.update("""
            UPDATE pet_care_task SET status='DONE',completed_at=?,operator=?,note=?,photo=? WHERE id=?
            """, time, SecurityUtils.getUsername(), note, photo(data), id);
    }

    List<Map<String, Object>> incidents() {
        return store.list("""
            SELECT i.*,p.name pet_name,u.nick_name assignee_name
            FROM pet_incident i JOIN pet_stay s ON s.id=i.stay_id JOIN pet_profile p ON p.id=s.pet_id
            LEFT JOIN sys_user u ON u.user_id=i.assignee WHERE (? OR i.assignee=? OR i.created_by=?)
            ORDER BY (i.status<>'RESOLVED') DESC,i.happened_at DESC
            """, desk(), SecurityUtils.getUserId(), SecurityUtils.getUsername());
    }

    String incident(Map<String, Object> data) {
        String stay = required(data, "stay_id", 40);
        activeStay(stay);
        String taskId = text(data, "task_id", 40);
        if (!taskId.isBlank()) {
            workerAccess(store.row("SELECT assignee FROM pet_care_task WHERE id=? AND stay_id=?", taskId, stay));
        } else {
            require(desk(), "请从分派给自己的照护任务上报");
        }
        LocalDateTime happened = str(data, "happened_at").isEmpty() ? LocalDateTime.now() : dateTime(data, "happened_at");
        require(!happened.isAfter(LocalDateTime.now().plusMinutes(1)), "发生时间不能晚于当前时间");
        String id = id("INC");
        Long assignee = desk() ? store.assignee(data) : SecurityUtils.getUserId();
        store.update("""
            INSERT INTO pet_incident (id,stay_id,task_id,description,happened_at,status,owner_contact,handling,photo,assignee,created_by)
            VALUES (?,?,?,?,?,'OPEN',?,?,?,?,?)
            """, id, stay, taskId.isBlank() ? null : taskId, required(data, "description", 500), happened,
                text(data, "owner_contact", 250), text(data, "handling", 500), photo(data), assignee, SecurityUtils.getUsername());
        return id;
    }

    void updateIncident(String id, Map<String, Object> data) {
        var incident = store.row("SELECT * FROM pet_incident WHERE id=?", id);
        workerAccess(incident);
        require(!"RESOLVED".equals(incident.get("status")), "该异常已处理");
        String status = required(data, "status", 15);
        require(Set.of("OPEN", "IN_PROGRESS", "RESOLVED").contains(status), "异常状态无效");
        String handling = text(data, "handling", 500);
        require(!"RESOLVED".equals(status) || !handling.isBlank(), "请填写处理结果");
        Long assignee = desk() && data.containsKey("assignee") ? store.assignee(data)
                : (Long) incident.get("assignee");
        store.update("UPDATE pet_incident SET status=?,handling=?,owner_contact=?,assignee=? WHERE id=?",
                status, handling, text(data, "owner_contact", 250), assignee, id);
    }

    private void activeStay(String stay) {
        var row = store.row("SELECT status FROM pet_stay WHERE id=?", stay);
        require("CHECKED_IN".equals(row.get("status")), "请先办理入住");
    }
}
