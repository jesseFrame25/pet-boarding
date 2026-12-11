package com.ruoyi.pet;

import com.ruoyi.common.utils.SecurityUtils;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static com.ruoyi.pet.PetStore.*;

@Service
public class BoardingService {
    private final PetStore store;
    private final CareService care;

    public BoardingService(PetStore store, CareService care) {
        this.store = store;
        this.care = care;
    }

    List<Map<String, Object>> stays() {
        return store.list("""
            SELECT s.*,p.name pet_name,p.category,m.name member_name,c.code cage_code,
              EXISTS(SELECT 1 FROM pet_receipt r WHERE r.reference_id=s.id) settled
            FROM pet_stay s JOIN pet_profile p ON p.id=s.pet_id JOIN pet_member m ON m.id=p.member_id
            JOIN pet_cage c ON c.id=s.cage_id ORDER BY s.created_at DESC,s.id
            """);
    }

    List<Map<String, Object>> board(LocalDate day) {
        return store.list("""
            SELECT c.*,s.id booked_id,s.start_date,s.end_date,s.status stay_status,p.name pet_name,
             CASE WHEN c.state<>'READY' THEN c.state
                  WHEN s.status='CHECKED_IN' THEN 'OCCUPIED'
                  WHEN s.status='BOOKED' THEN 'RESERVED' ELSE 'AVAILABLE' END display_state
            FROM pet_cage c
            LEFT JOIN pet_stay s ON s.id=(
                SELECT x.id FROM pet_stay x WHERE x.cage_id=c.id AND
                    ((x.status='CHECKED_IN' AND ?=CURRENT_DATE()) OR
                    (x.status IN ('BOOKED','CHECKED_IN') AND x.start_date<=? AND x.end_date>?))
                ORDER BY (x.status='CHECKED_IN') DESC,x.start_date LIMIT 1
            )
            LEFT JOIN pet_profile p ON p.id=s.pet_id ORDER BY c.zone,c.code
            """, day, day, day);
    }

    @Transactional
    public String book(Map<String, Object> data) {
        LocalDate from = date(data, "start_date");
        LocalDate until = date(data, "end_date");
        dates(from, until);
        require(!from.isBefore(LocalDate.now()), "入住日期不能早于今天");
        String cageId = required(data, "cage_id", 40);
        String petId = required(data, "pet_id", 40);
        var pet = store.row("""
            SELECT p.category FROM pet_profile p JOIN pet_member m ON m.id=p.member_id
            WHERE p.id=? AND m.active=TRUE
            """, petId);
        var cage = cageFor(cageId, str(pet, "category"));
        availability(cageId, from, until, "");
        availablePet(petId, from, until, "");
        String id = id("STAY");
        store.update("""
            INSERT INTO pet_stay(id,pet_id,cage_id,start_date,end_date,nightly_rate,status,belongings,instructions,created_by)
            VALUES (?,?,?,?,?,?,'BOOKED',?,?,?)
            """, id, petId, cageId, from, until, money(cage, "nightly_rate"),
            text(data, "belongings", 250), text(data, "instructions", 500), SecurityUtils.getUsername());
        return id;
    }

    @Transactional
    public void checkIn(String id, Map<String, Object> data) {
        var stay = get(id);
        status(stay, "BOOKED");
        LocalDate today = LocalDate.now();
        LocalDate bookedStart = LocalDate.parse(str(stay, "start_date"));
        LocalDate bookedEnd = LocalDate.parse(str(stay, "end_date"));
        require(!today.isBefore(bookedStart) && today.isBefore(bookedEnd), "请在预约期限内办理入住");
        cageReady(str(stay, "cage_id"), id);
        require(store.count("SELECT COUNT(*) FROM pet_stay WHERE pet_id=? AND status='CHECKED_IN'", stay.get("pet_id")) == 0,
                "该宠物已有在店订单");
        store.update("""
            UPDATE pet_stay SET status='CHECKED_IN',checked_in_at=NOW(),belongings=?,instructions=? WHERE id=?
            """, text(data, "belongings", 250), text(data, "instructions", 500), id);
        care.generate(id);
    }

    void cancel(String id) {
        status(get(id), "BOOKED");
        store.update("UPDATE pet_stay SET status='CANCELLED' WHERE id=?", id);
    }

    @Transactional
    public void extend(String id, Map<String, Object> data) {
        var stay = get(id);
        status(stay, "CHECKED_IN");
        unsettled(id);
        LocalDate until = date(data, "end_date");
        LocalDate current = LocalDate.parse(str(stay, "end_date"));
        require(until.isAfter(current) && until.isAfter(LocalDate.now()), "续住日期须晚于当前离店日及今天");
        LocalDate from = LocalDate.parse(str(stay, "start_date"));
        dates(from, until);
        availability(str(stay, "cage_id"), current, until, id);
        availablePet(str(stay, "pet_id"), current, until, id);
        store.update("UPDATE pet_stay SET end_date=? WHERE id=?", until, id);
    }

    @Transactional
    public void move(String id, Map<String, Object> data) {
        var stay = get(id);
        status(stay, "CHECKED_IN");
        unsettled(id);
        String oldCage = str(stay, "cage_id");
        String cage = required(data, "cage_id", 40);
        require(!oldCage.equals(cage), "请选择不同笼位");
        String end = str(stay, "end_date");
        LocalDate today = LocalDate.now();
        LocalDate until = LocalDate.parse(end);
        require(until.isAfter(today), "请先更新预计离店日再换笼");
        cageFor(cage, str(stay, "category"));
        cageReady(cage, id);
        availability(cage, today, until, id);
        store.update("UPDATE pet_stay SET cage_id=? WHERE id=?", cage, id);
        store.update("UPDATE pet_cage SET state='CLEANING' WHERE id=?", oldCage);
        store.update("INSERT INTO pet_cage_move(stay_id,old_cage,new_cage,operator) VALUES(?,?,?,?)",
                id, oldCage, cage, SecurityUtils.getUsername());
    }

    @Transactional
    public void checkOut(String id, Map<String, Object> data) {
        var stay = get(id);
        status(stay, "CHECKED_IN");
        require(store.count("SELECT COUNT(*) FROM pet_receipt WHERE reference_id=?", id) == 1, "请先结清账单");
        String pickup = required(data, "pickup_contact", 100);
        String note = text(data, "handoff", 500);
        if (store.count("SELECT COUNT(*) FROM pet_incident WHERE stay_id=? AND status<>'RESOLVED'", id) > 0
                || store.count("SELECT COUNT(*) FROM pet_care_task WHERE stay_id=? AND status='PENDING' AND due_at<=NOW()", id) > 0) {
            require(!note.isBlank(), "请记录待跟进异常或未完成照护的交接情况");
        }
        store.update("""
            UPDATE pet_stay SET status='CHECKED_OUT',checked_out_at=NOW(),pickup_contact=?,handoff=? WHERE id=?
            """, pickup, note, id);
        store.update("UPDATE pet_care_task SET status='SKIPPED' WHERE stay_id=? AND status='PENDING'", id);
        store.update("UPDATE pet_cage SET state='CLEANING' WHERE id=?", stay.get("cage_id"));
    }

    void clean(String cage) {
        require(store.update("UPDATE pet_cage SET state='READY' WHERE id=? AND state='CLEANING'", cage) == 1,
                "该笼位不在待清洁状态");
    }

    private Map<String, Object> get(String id) {
        return store.row("SELECT s.*,p.category FROM pet_stay s JOIN pet_profile p ON p.id=s.pet_id WHERE s.id=?", id);
    }

    private Map<String, Object> cageFor(String id, String species) {
        var cage = store.row("SELECT * FROM pet_cage WHERE id=?", id);
        require(!"DISABLED".equals(cage.get("state")), "笼位已停用");
        require(PetDirectory.matches(str(cage, "category"), species), "笼位不适用于此宠物");
        return cage;
    }

    private void cageReady(String cage, String exclude) {
        var row = store.row("SELECT state FROM pet_cage WHERE id=?", cage);
        require("READY".equals(row.get("state")), "请先确认笼位已清洁且可用");
        require(store.count("SELECT COUNT(*) FROM pet_stay WHERE status='CHECKED_IN' AND cage_id=? AND id<>?",
                cage, exclude) == 0, "该笼位仍有宠物在住");
        availability(cage, LocalDate.now(), LocalDate.now().plusDays(1), exclude);
    }

    private void availability(String cage, LocalDate from, LocalDate until, String exclude) {
        require(store.count("""
            SELECT COUNT(*) FROM pet_stay WHERE cage_id=? AND id<>? AND status IN ('BOOKED','CHECKED_IN')
              AND start_date<? AND end_date>?
            """, cage, exclude, until, from) == 0, "该时段已有预约，请改选笼位或日期");
    }

    private void availablePet(String pet, LocalDate from, LocalDate until, String exclude) {
        require(store.count("""
            SELECT COUNT(*) FROM pet_stay WHERE pet_id=? AND id<>? AND status IN ('BOOKED','CHECKED_IN')
              AND start_date<? AND end_date>?
            """, pet, exclude, until, from) == 0, "该宠物在所选时段已预约");
    }

    private void unsettled(String id) {
        require(store.count("SELECT COUNT(*) FROM pet_receipt WHERE reference_id=?", id) == 0, "订单已结清，请直接办理离店");
    }

    private static void dates(LocalDate from, LocalDate until) {
        require(until.isAfter(from) && !until.isAfter(from.plusYears(1)), "请选择有效的寄养日期范围");
    }

    private static void status(Map<String, Object> row, String expected) {
        require(Set.of(expected).contains(str(row, "status")), "当前订单状态不允许此操作");
    }
}
