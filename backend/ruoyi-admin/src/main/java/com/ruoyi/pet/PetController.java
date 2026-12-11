package com.ruoyi.pet;

import com.ruoyi.common.config.RuoYiConfig;
import com.ruoyi.common.core.domain.AjaxResult;
import com.ruoyi.common.exception.ServiceException;
import com.ruoyi.common.exception.file.InvalidExtensionException;
import com.ruoyi.common.utils.file.FileUploadUtils;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.Map;

import static com.ruoyi.pet.PetStore.*;

@RestController
@RequestMapping("/pet")
public class PetController {
    private final PetStore store;
    private final PetDirectory directory;
    private final BoardingService boarding;
    private final GroomingService grooming;
    private final CareService care;
    private final BillingService billing;

    public PetController(PetStore store, PetDirectory directory, BoardingService boarding,
                         GroomingService grooming, CareService care, BillingService billing) {
        this.store = store;
        this.directory = directory;
        this.boarding = boarding;
        this.grooming = grooming;
        this.care = care;
        this.billing = billing;
    }

    @PostMapping("/image")
    @PreAuthorize("@ss.hasAnyPermi('pet:desk,pet:work')")
    public AjaxResult image(@RequestParam("file") MultipartFile file) {
        require(!file.isEmpty() && file.getSize() <= 10L * 1024 * 1024, "请选择 10 MB 以内的图片");
        try {
            String path = FileUploadUtils.upload(RuoYiConfig.getUploadPath(), file,
                    new String[] {"png", "jpg", "jpeg", "gif", "webp"}, true);
            return AjaxResult.success(Map.of("path", path));
        } catch (InvalidExtensionException e) {
            throw new ServiceException("图片格式不支持");
        } catch (java.io.IOException e) {
            throw new ServiceException("保存图片失败，请检查本地存储");
        }
    }

    @GetMapping("/dashboard")
    @PreAuthorize("@ss.hasPermi('pet:desk')")
    public AjaxResult dashboard() {
        var day = LocalDate.now();
        var cages = boarding.board(day);
        var today = new LinkedHashMap<String, Object>();
        today.put("arrivals", store.list("""
            SELECT s.id,s.start_date,p.name pet_name,c.code cage_code FROM pet_stay s
            JOIN pet_profile p ON p.id=s.pet_id JOIN pet_cage c ON c.id=s.cage_id
            WHERE s.status='BOOKED' AND s.start_date<=CURRENT_DATE()
            """));
        today.put("departures", store.list("""
            SELECT s.id,s.end_date,p.name pet_name,c.code cage_code FROM pet_stay s
            JOIN pet_profile p ON p.id=s.pet_id JOIN pet_cage c ON c.id=s.cage_id
            WHERE s.status='CHECKED_IN' AND s.end_date<=CURRENT_DATE()
            """));
        today.put("cages", cages);
        today.put("inStore", store.count("SELECT COUNT(*) FROM pet_stay WHERE status='CHECKED_IN'"));
        today.put("pendingServices", store.count("SELECT COUNT(*) FROM pet_service_order WHERE status IN ('PENDING','IN_PROGRESS')"));
        today.put("pendingCare", store.count("SELECT COUNT(*) FROM pet_care_task WHERE status='PENDING' AND DATE(due_at)<=CURRENT_DATE()"));
        today.put("openIncidents", store.count("SELECT COUNT(*) FROM pet_incident WHERE status<>'RESOLVED'"));
        today.put("received", store.decimal("SELECT COALESCE(SUM(amount),0) FROM pet_ledger WHERE kind IN ('DEPOSIT','PAYMENT','ADJUST_IN') AND DATE(created_at)=CURRENT_DATE()"));
        today.put("refunded", store.decimal("SELECT COALESCE(SUM(amount),0) FROM pet_ledger WHERE kind IN ('REFUND','ADJUST_OUT') AND DATE(created_at)=CURRENT_DATE()"));
        return AjaxResult.success(today);
    }

    @GetMapping("/members")
    @PreAuthorize("@ss.hasPermi('pet:desk')")
    public AjaxResult members() { return AjaxResult.success(directory.members()); }

    @PostMapping("/members")
    @PreAuthorize("@ss.hasPermi('pet:desk')")
    public AjaxResult member(@RequestBody Map<String, Object> fields) {
        return created(directory.saveMember("", fields));
    }

    @PutMapping("/members/{id}")
    @PreAuthorize("@ss.hasPermi('pet:desk')")
    public AjaxResult updateMember(@PathVariable String id, @RequestBody Map<String, Object> fields) {
        directory.saveMember(id, fields);
        return AjaxResult.success();
    }

    @PutMapping("/members/{id}/status")
    @PreAuthorize("@ss.hasPermi('pet:manage')")
    public AjaxResult memberStatus(@PathVariable String id, @RequestBody Map<String, Object> fields) {
        directory.memberStatus(id, bool(fields, "active"));
        return AjaxResult.success();
    }

    @GetMapping("/profiles")
    @PreAuthorize("@ss.hasPermi('pet:desk')")
    public AjaxResult profiles() { return AjaxResult.success(directory.profiles()); }

    @GetMapping("/profiles/{id}/history")
    @PreAuthorize("@ss.hasPermi('pet:desk')")
    public AjaxResult history(@PathVariable String id) { return AjaxResult.success(directory.history(id)); }

    @PostMapping("/profiles")
    @PreAuthorize("@ss.hasPermi('pet:desk')")
    public AjaxResult profile(@RequestBody Map<String, Object> fields) {
        return created(directory.saveProfile("", fields));
    }

    @PutMapping("/profiles/{id}")
    @PreAuthorize("@ss.hasPermi('pet:desk')")
    public AjaxResult updateProfile(@PathVariable String id, @RequestBody Map<String, Object> fields) {
        directory.saveProfile(id, fields);
        return AjaxResult.success();
    }

    @GetMapping("/cages")
    @PreAuthorize("@ss.hasPermi('pet:desk')")
    public AjaxResult cages() { return AjaxResult.success(directory.cages()); }

    @GetMapping("/cages/board")
    @PreAuthorize("@ss.hasPermi('pet:desk')")
    public AjaxResult board(@RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date) {
        return AjaxResult.success(boarding.board(date));
    }

    @PostMapping("/cages")
    @PreAuthorize("@ss.hasPermi('pet:manage')")
    public AjaxResult cage(@RequestBody Map<String, Object> fields) { return created(directory.saveCage("", fields)); }

    @PutMapping("/cages/{id}")
    @PreAuthorize("@ss.hasPermi('pet:manage')")
    public AjaxResult cage(@PathVariable String id, @RequestBody Map<String, Object> fields) {
        directory.saveCage(id, fields);
        return AjaxResult.success();
    }

    @PostMapping("/cages/{id}/clean")
    @PreAuthorize("@ss.hasPermi('pet:desk')")
    public AjaxResult clean(@PathVariable String id) {
        boarding.clean(id);
        return AjaxResult.success();
    }

    @GetMapping("/stays")
    @PreAuthorize("@ss.hasPermi('pet:desk')")
    public AjaxResult stays() { return AjaxResult.success(boarding.stays()); }

    @PostMapping("/stays")
    @PreAuthorize("@ss.hasPermi('pet:desk')")
    public AjaxResult book(@RequestBody Map<String, Object> fields) { return created(boarding.book(fields)); }

    @PostMapping("/stays/{id}/{action}")
    @PreAuthorize("@ss.hasPermi('pet:desk')")
    public AjaxResult stayAction(@PathVariable String id, @PathVariable String action, @RequestBody Map<String, Object> fields) {
        switch (action) {
            case "check-in" -> boarding.checkIn(id, fields);
            case "cancel" -> boarding.cancel(id);
            case "extend" -> boarding.extend(id, fields);
            case "move" -> boarding.move(id, fields);
            case "check-out" -> boarding.checkOut(id, fields);
            default -> require(false, "操作无效");
        }
        return AjaxResult.success();
    }

    @GetMapping("/catalog")
    @PreAuthorize("@ss.hasPermi('pet:desk')")
    public AjaxResult catalog() { return AjaxResult.success(directory.catalog()); }

    @PostMapping("/catalog")
    @PreAuthorize("@ss.hasPermi('pet:manage')")
    public AjaxResult serviceItem(@RequestBody Map<String, Object> fields) { return created(directory.saveCatalog("", fields)); }

    @PutMapping("/catalog/{id}")
    @PreAuthorize("@ss.hasPermi('pet:manage')")
    public AjaxResult serviceItem(@PathVariable String id, @RequestBody Map<String, Object> fields) {
        directory.saveCatalog(id, fields);
        return AjaxResult.success();
    }

    @GetMapping("/workers")
    @PreAuthorize("@ss.hasPermi('pet:desk')")
    public AjaxResult workers() {
        return AjaxResult.success(store.list("""
            SELECT DISTINCT u.user_id,u.nick_name FROM sys_user u JOIN sys_user_role r ON r.user_id=u.user_id
            WHERE u.status='0' AND u.del_flag='0' AND r.role_id IN (1,81,82) ORDER BY u.nick_name
            """));
    }

    @GetMapping("/services")
    @PreAuthorize("@ss.hasAnyPermi('pet:desk,pet:work')")
    public AjaxResult services() { return AjaxResult.success(grooming.orders()); }

    @PostMapping("/services")
    @PreAuthorize("@ss.hasPermi('pet:desk')")
    public AjaxResult service(@RequestBody Map<String, Object> fields) { return created(grooming.create(fields)); }

    @PostMapping("/services/{id}/{action}")
    @PreAuthorize("@ss.hasAnyPermi('pet:desk,pet:work')")
    public AjaxResult serviceAction(@PathVariable String id, @PathVariable String action, @RequestBody Map<String, Object> fields) {
        grooming.action(id, action, fields);
        return AjaxResult.success();
    }

    @GetMapping("/tasks")
    @PreAuthorize("@ss.hasAnyPermi('pet:desk,pet:work')")
    public AjaxResult tasks() { return AjaxResult.success(care.tasks()); }

    @PostMapping("/tasks")
    @PreAuthorize("@ss.hasPermi('pet:desk')")
    public AjaxResult task(@RequestBody Map<String, Object> fields) { return created(care.addTask(fields)); }

    @PutMapping("/tasks/{id}/assign")
    @PreAuthorize("@ss.hasPermi('pet:desk')")
    public AjaxResult assign(@PathVariable String id, @RequestBody Map<String, Object> fields) {
        care.assign(id, fields);
        return AjaxResult.success();
    }

    @PostMapping("/tasks/{id}/complete")
    @PreAuthorize("@ss.hasAnyPermi('pet:desk,pet:work')")
    public AjaxResult completeTask(@PathVariable String id, @RequestBody Map<String, Object> fields) {
        care.complete(id, fields);
        return AjaxResult.success();
    }

    @GetMapping("/incidents")
    @PreAuthorize("@ss.hasAnyPermi('pet:desk,pet:work')")
    public AjaxResult incidents() { return AjaxResult.success(care.incidents()); }

    @PostMapping("/incidents")
    @PreAuthorize("@ss.hasAnyPermi('pet:desk,pet:work')")
    public AjaxResult incident(@RequestBody Map<String, Object> fields) { return created(care.incident(fields)); }

    @PutMapping("/incidents/{id}")
    @PreAuthorize("@ss.hasAnyPermi('pet:desk,pet:work')")
    public AjaxResult updateIncident(@PathVariable String id, @RequestBody Map<String, Object> fields) {
        care.updateIncident(id, fields);
        return AjaxResult.success();
    }

    @GetMapping("/billing/{id}")
    @PreAuthorize("@ss.hasPermi('pet:desk')")
    public AjaxResult quote(@PathVariable String id) { return AjaxResult.success(billing.quote(id)); }

    @PostMapping("/billing/{id}/deposit")
    @PreAuthorize("@ss.hasPermi('pet:desk')")
    public AjaxResult deposit(@PathVariable String id, @RequestBody Map<String, Object> fields) {
        billing.deposit(id, fields);
        return AjaxResult.success();
    }

    @PostMapping("/billing/{id}/settle")
    @PreAuthorize("@ss.hasPermi('pet:desk')")
    public AjaxResult settle(@PathVariable String id, @RequestBody Map<String, Object> fields) {
        return AjaxResult.success(billing.settle(id, fields));
    }

    @PostMapping("/billing/{id}/correction")
    @PreAuthorize("@ss.hasPermi('pet:manage')")
    public AjaxResult correction(@PathVariable String id, @RequestBody Map<String, Object> fields) {
        billing.correction(id, fields);
        return AjaxResult.success();
    }

    @GetMapping("/ledger")
    @PreAuthorize("@ss.hasPermi('pet:desk')")
    public AjaxResult ledger(@RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date) {
        return AjaxResult.success(store.list("""
            SELECT * FROM pet_ledger WHERE created_at>=? AND created_at<? ORDER BY created_at DESC,id
            """, date.atStartOfDay(), date.plusDays(1).atStartOfDay()));
    }

    private static AjaxResult created(String id) { return AjaxResult.success(Map.of("id", id)); }
}
