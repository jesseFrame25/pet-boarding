package com.ruoyi.pet;

import com.ruoyi.common.utils.SecurityUtils;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;

import static com.ruoyi.pet.PetStore.*;

@Service
public class BillingService {
    private final PetStore store;

    public BillingService(PetStore store) {
        this.store = store;
    }

    Map<String, Object> quote(String reference) {
        boolean boarding = reference.startsWith("STAY-");
        var order = boarding
                ? store.row("SELECT * FROM pet_stay WHERE id=?", reference)
                : store.row("SELECT * FROM pet_service_order WHERE id=? AND stay_id IS NULL", reference);
        String status = str(order, "status");
        var receipts = store.list("SELECT * FROM pet_receipt WHERE reference_id=?", reference);
        var ledger = store.list("SELECT * FROM pet_ledger WHERE reference_id=? ORDER BY created_at,id", reference);
        var services = boarding
                ? store.list("SELECT * FROM pet_service_order WHERE stay_id=? ORDER BY created_at,id", reference)
                : java.util.List.of(order);
        Map<String, Object> receipt = receipts.isEmpty() ? null : receipts.get(0);
        BigDecimal room = BigDecimal.ZERO;
        long nights = 0;
        if (boarding && !status.equals("CANCELLED")) {
            String checkIn = str(order, "checked_in_at");
            LocalDate from = LocalDate.parse(checkIn.isEmpty() ? str(order, "start_date") : checkIn.substring(0, 10));
            LocalDate until = receipt == null && status.equals("CHECKED_IN")
                    ? LocalDate.now() : LocalDate.parse(str(order, "end_date"));
            nights = Math.max(1, ChronoUnit.DAYS.between(from, until));
            room = money(order, "nightly_rate").multiply(BigDecimal.valueOf(nights));
        }
        BigDecimal service = services.stream().filter(row -> "DONE".equals(row.get("status")))
                .map(row -> money(row, "price")).reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal gross = room.add(service);
        BigDecimal deposit = sum(ledger, "DEPOSIT");
        BigDecimal payment = sum(ledger, "PAYMENT");
        BigDecimal refunded = sum(ledger, "REFUND");
        BigDecimal discount = store.decimal(
                "SELECT COALESCE(MAX(discount),0) FROM pet_billing_terms WHERE reference_id=?", reference);
        if (receipt != null) {
            room = money(receipt, "boarding_amount");
            service = money(receipt, "services_amount");
            discount = money(receipt, "discount");
            gross = money(receipt, "total").add(discount);
            if (boarding && money(order, "nightly_rate").signum() > 0) {
                nights = room.divideToIntegralValue(money(order, "nightly_rate")).longValue();
            }
        }
        boolean unfinished = services.stream().anyMatch(row -> Set.of("PENDING", "IN_PROGRESS").contains(row.get("status")));
        boolean canClose = !unfinished && (boarding ? Set.of("CHECKED_IN", "CANCELLED").contains(status)
                : Set.of("DONE", "CANCELLED").contains(status));
        var output = new LinkedHashMap<String, Object>();
        output.put("order", order);
        output.put("boarding", boarding);
        output.put("room", room);
        output.put("servicesAmount", service);
        output.put("services", services);
        output.put("nights", nights);
        output.put("gross", gross);
        output.put("deposit", deposit);
        output.put("payments", payment);
        output.put("refunds", refunded);
        output.put("netPaid", deposit.add(payment).subtract(refunded));
        output.put("discount", discount);
        output.put("ledger", ledger);
        output.put("receipt", receipt);
        output.put("canClose", canClose);
        return output;
    }

    @Transactional
    public void deposit(String reference, Map<String, Object> data) {
        var bill = quote(reference);
        require(Boolean.TRUE.equals(bill.get("boarding")), "押金仅适用于寄养单");
        @SuppressWarnings("unchecked")
        var order = (Map<String, Object>) bill.get("order");
        require(Set.of("BOOKED", "CHECKED_IN").contains(order.get("status")) && bill.get("receipt") == null,
                "当前订单无法登记押金");
        BigDecimal deposit = amount(data, "amount");
        require(deposit.signum() > 0, "押金必须大于零");
        ledger(reference, "DEPOSIT", deposit, data);
    }

    @Transactional
    public Map<String, Object> settle(String reference, Map<String, Object> data) {
        var bill = quote(reference);
        if (bill.get("receipt") != null) {
            return bill;
        }
        require(Boolean.TRUE.equals(bill.get("canClose")), "请先办理入住或完成、取消未结束的服务");
        BigDecimal gross = money(bill, "gross");
        BigDecimal discount = amount(data, "discount");
        require(discount.compareTo(gross) <= 0, "优惠不能超过账单金额");
        BigDecimal total = gross.subtract(discount);
        BigDecimal remaining = total.subtract(money(bill, "netPaid"));
        BigDecimal submitted = amount(data, "amount");
        require(submitted.compareTo(remaining.abs()) <= 0 && (remaining.signum() == 0 || submitted.signum() > 0),
                "请输入大于零且不超过本单应补或应退的实际金额");
        store.update("""
            INSERT INTO pet_billing_terms(reference_id,discount) VALUES(?,?)
            ON DUPLICATE KEY UPDATE discount=?
            """, reference, discount, discount);
        if (remaining.signum() != 0) {
            ledger(reference, remaining.signum() > 0 ? "PAYMENT" : "REFUND", submitted, data);
        }
        if (submitted.compareTo(remaining.abs()) < 0) {
            return quote(reference);
        }
        store.update("""
            INSERT INTO pet_receipt(id,reference_id,boarding_amount,services_amount,discount,total,operator)
            VALUES(?,?,?,?,?,?,?)
            """, id("BILL"), reference, bill.get("room"), bill.get("servicesAmount"), discount, total,
            SecurityUtils.getUsername());
        return quote(reference);
    }

    void correction(String reference, Map<String, Object> data) {
        var bill = quote(reference);
        require(bill.get("receipt") != null, "只有已结清账单可以登记更正");
        BigDecimal amount = amount(data, "amount");
        require(amount.signum() > 0, "更正金额必须大于零");
        String kind = required(data, "kind", 15);
        require(Set.of("ADJUST_IN", "ADJUST_OUT").contains(kind), "请选择更正方向");
        if ("ADJUST_OUT".equals(kind)) {
            require(amount.compareTo(money(bill, "netPaid")) <= 0, "实退不能超过已收金额");
        }
        required(data, "note", 250);
        ledger(reference, kind, amount, data);
    }

    private void ledger(String reference, String kind, BigDecimal value, Map<String, Object> data) {
        String method = required(data, "method", 15);
        require(Set.of("CASH", "WECHAT", "ALIPAY", "OTHER").contains(method), "请选择收退款方式");
        store.update("INSERT INTO pet_ledger(id,reference_id,kind,amount,method,note,operator) VALUES(?,?,?,?,?,?,?)",
                id("PAY"), reference, kind, value, method, text(data, "note", 250), SecurityUtils.getUsername());
    }

    private static BigDecimal sum(java.util.List<Map<String, Object>> ledger, String kind) {
        return ledger.stream().filter(row -> kind.equals(row.get("kind"))
                || ("PAYMENT".equals(kind) && "ADJUST_IN".equals(row.get("kind")))
                || ("REFUND".equals(kind) && "ADJUST_OUT".equals(row.get("kind"))))
                .map(row -> money(row, "amount")).reduce(BigDecimal.ZERO, BigDecimal::add);
    }
}
