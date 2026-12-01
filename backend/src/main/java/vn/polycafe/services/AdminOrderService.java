package vn.polycafe.services;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.*;
import org.springframework.stereotype.Service;
import vn.polycafe.api.WorkflowRequests.Command;
import vn.polycafe.auth.StaffUser;
import vn.polycafe.common.*;
import vn.polycafe.dao.OperationRepository;
import static vn.polycafe.dao.OperationRepository.*;

@Service
public class AdminOrderService {
    private static final Set<String> VALID_STATUSES = Set.of(
            "draft", "confirmed", "partially_paid", "paid", "merged", "cancelled", "refunded");

    private final OperationRepository db;
    private final AccessService access;
    private final CommandService commands;
    private final InventoryService inventory;
    private final OrderService orders;
    private final AuditService audit;

    public AdminOrderService(OperationRepository db, AccessService access, CommandService commands,
            InventoryService inventory, OrderService orders, AuditService audit) {
        this.db = db;
        this.access = access;
        this.commands = commands;
        this.inventory = inventory;
        this.orders = orders;
        this.audit = audit;
    }

    private static String likePattern(String value) {
        return "%" + value.toLowerCase(Locale.ROOT).replace("!", "!!").replace("%", "!%").replace("_", "!_") + "%";
    }

    private List<UUID> permittedBranches(UUID branch, StaffUser actor) {
        if (branch != null) {
            access.require(actor, branch, "order.read");
            return List.of(branch);
        }
        access.requireStaff(actor);
        var branches = new ArrayList<UUID>();
        for (var b : access.branches(actor)) {
            UUID id = id(b, "id");
            try {
                access.require(actor, id, "order.read");
                branches.add(id);
            } catch (ApiException denied) {
                if (denied.status != 403)
                    throw denied;
            }
        }
        if (branches.isEmpty())
            throw new ApiException(403, "Bạn chưa có quyền xem hóa đơn ở chi nhánh nào.");
        return branches;
    }

    public PageResponse<Map<String, Object>> list(UUID branch, String q, String status, LocalDate from, LocalDate to,
            int page, int size, StaffUser actor) {
        String cleanQ = q == null ? "" : q.trim();
        String cleanStatus = status == null ? "" : status.trim();
        if (cleanQ.length() > 150 || page < 0 || page > 10000 || size < 1 || size > 100
                || (!cleanStatus.isEmpty() && !VALID_STATUSES.contains(cleanStatus))
                || (from != null && to != null && to.isBefore(from)))
            throw new ApiException(400, "Bộ lọc hoặc phân trang hóa đơn không hợp lệ.");

        List<UUID> branches = permittedBranches(branch, actor);
        String placeholders = String.join(",", Collections.nCopies(branches.size(), "?"));
        var args = new ArrayList<Object>(branches);
        StringBuilder where = new StringBuilder(" WHERE i.branch_id IN (" + placeholders + ")");

        if (!cleanStatus.isEmpty()) {
            where.append(" AND i.status=?");
            args.add(cleanStatus);
        }
        if (from != null) {
            where.append(" AND i.business_date>=?");
            args.add(from);
        }
        if (to != null) {
            where.append(" AND i.business_date<=?");
            args.add(to);
        }
        if (!cleanQ.isEmpty()) {
            String pattern = likePattern(cleanQ);
            where.append("""
                     AND (LOWER(i.invoice_no) LIKE ? ESCAPE '!'
                      OR LOWER(COALESCE(c.full_name,'')) LIKE ? ESCAPE '!'
                      OR LOWER(COALESCE(s.full_name,'')) LIKE ? ESCAPE '!'
                      OR LOWER(COALESCE(s.username,'')) LIKE ? ESCAPE '!')""");
            args.add(pattern);
            args.add(pattern);
            args.add(pattern);
            args.add(pattern);
        }

        String joins = """
                FROM invoice i
                JOIN branch b ON b.id=i.branch_id
                LEFT JOIN dining_table t ON t.id=i.table_id
                LEFT JOIN customer c ON c.id=i.customer_id
                LEFT JOIN app_user s ON s.id=i.staff_id""";

        long total = ((Number) db.one("SELECT count(*) total " + joins + where, args.toArray()).get("total"))
                .longValue();
        var pageArgs = new ArrayList<Object>(args);
        pageArgs.add(size);
        pageArgs.add(page * size);
        var items = db.rows("""
                SELECT i.id,i.invoice_no,i.branch_id,b.name AS branch_name,i.channel,i.source,i.status,
                       i.subtotal,i.discount_total,i.total,i.paid_total,i.business_date,i.created_at,
                       t.code AS table_code,c.full_name AS customer_name,i.staff_id,
                       s.full_name AS staff_name,s.username AS staff_username
                """ + joins + where + " ORDER BY i.created_at DESC,i.id LIMIT ? OFFSET ?", pageArgs.toArray());
        return PageResponse.of(items, page, size, total);
    }

    public Map<String, Object> detail(UUID invoiceId, StaffUser actor) {
        var order = db.one("""
                SELECT i.*,b.name AS branch_name,t.code AS table_code,
                       c.full_name AS customer_name,c.member_code AS customer_member_code,
                       s.full_name AS staff_name,s.username AS staff_username
                FROM invoice i
                JOIN branch b ON b.id=i.branch_id
                LEFT JOIN dining_table t ON t.id=i.table_id
                LEFT JOIN customer c ON c.id=i.customer_id
                LEFT JOIN app_user s ON s.id=i.staff_id
                WHERE i.id=?""", invoiceId);
        UUID branch = id(order, "branch_id");
        access.require(actor, branch, "order.read");

        var lines = db.rows("""
                SELECT l.*,m.name AS item_name,m.category_name,st.name AS station_name,
                       (l.quantity * l.unit_price) AS line_total
                FROM invoice_line l
                LEFT JOIN menu_item m ON m.id=l.item_id
                LEFT JOIN station st ON st.id=l.station_id
                WHERE l.invoice_id=?
                ORDER BY l.created_at,l.id""", invoiceId);
        var payments = db.rows(
                "SELECT id,kind,method,amount,status,tx_ref,paid_at,parent_payment_id,approval_id,confirm_note FROM payment WHERE invoice_id=? ORDER BY created_at,id",
                invoiceId);
        var tickets = db.rows(
                "SELECT t.*,p.code AS pager_code FROM ticket t LEFT JOIN pager_device p ON p.id=t.pager_id WHERE t.invoice_id=? ORDER BY t.issued_at,t.id",
                invoiceId);

        return Map.of("invoice", order, "lines", lines, "payments", payments, "tickets", tickets);
    }

    public Map<String, Object> cancel(UUID invoiceId, Command request, StaffUser actor) {
        if (request.reason() == null || request.reason().isBlank())
            throw new ApiException(400, "Cần ghi lý do hủy đơn hàng.");
        UUID branch = id(db.one("SELECT branch_id FROM invoice WHERE id=?", invoiceId), "branch_id");
        access.require(actor, branch, "staff.manage");

        return commands.execute(actor, branch, "admin.order.cancel:" + invoiceId, request.requestId(), request, () -> {
            var before = db.lock("invoice", invoiceId);
            String status = before.get("status").toString();
            if (Set.of("cancelled", "merged", "paid", "refunded").contains(status)
                    || money(before.get("paid_total")).signum() > 0)
                throw new ApiException(409,
                        "Không thể hủy đơn đã thanh toán, đã ghép hoặc đã hủy. Đơn đã thu tiền cần quy trình hoàn tiền.");

            var lines = db.rows("SELECT * FROM invoice_line WHERE invoice_id=? ORDER BY id FOR UPDATE", invoiceId);
            for (var line : lines) {
                String lineStatus = line.get("status").toString();
                if (Set.of("in_progress", "ready", "handed_over").contains(lineStatus))
                    throw new ApiException(409,
                            "Đơn có món đang chế biến hoặc đã giao; không thể hủy trực tiếp.");
            }
            for (var line : lines) {
                if ("waiting".equals(line.get("status")))
                    inventory.release(before, line, actor.id());
            }
            db.write("UPDATE invoice_line SET status='canceled',updated_at=CURRENT_TIMESTAMP WHERE invoice_id=? AND status<>'canceled'",
                    invoiceId);
            db.write("UPDATE ticket SET status='closed',closed_at=CURRENT_TIMESTAMP,updated_at=CURRENT_TIMESTAMP WHERE invoice_id=? AND status IN ('open','ready')",
                    invoiceId);
            db.write("UPDATE invoice SET status='cancelled',updated_at=CURRENT_TIMESTAMP WHERE id=?", invoiceId);
            orders.releaseTable(invoiceId);
            var after = db.lock("invoice", invoiceId);
            audit.detail(actor.id(), branch, "admin.order.cancel", "invoice", invoiceId, before, after,
                    request.reason().trim());
            return after;
        });
    }
}
