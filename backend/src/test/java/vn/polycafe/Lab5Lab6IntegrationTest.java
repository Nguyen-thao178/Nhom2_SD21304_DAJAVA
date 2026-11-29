package vn.polycafe;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.*;
import org.junit.jupiter.api.*;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mail.MailSendException;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import vn.polycafe.auth.StaffUser;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:lab56;MODE=PostgreSQL;DB_CLOSE_DELAY=-1",
        "spring.datasource.username=sa",
        "spring.datasource.password=",
        "spring.datasource.driver-class-name=org.h2.Driver",
        "spring.datasource.hikari.connection-init-sql=",
        "app.bootstrap.username=",
        "app.bootstrap.password=",
        "spring.mail.host=smtp.polycafe.test"
})
@AutoConfigureMockMvc
public class Lab5Lab6IntegrationTest {
    @Autowired MockMvc http;
    @Autowired JdbcTemplate db;
    @Autowired ObjectMapper json;
    @Autowired PasswordEncoder passwords;
    @MockitoBean JavaMailSender mailSender;

    MockHttpSession ownerSession;
    MockHttpSession staffSession;
    MockHttpSession customerSession;
    UUID branchId, ownerId, staffId, memberCustomerId, guestCustomerId;

    public static void lock(long value) {}
    public static long hashtext(String text, long seed) { return text == null ? 0L : text.hashCode(); }

    @BeforeEach
    void setup() {
        db.execute("CREATE ALIAS IF NOT EXISTS pg_advisory_xact_lock FOR 'vn.polycafe.Lab5Lab6IntegrationTest.lock'");
        db.execute("CREATE ALIAS IF NOT EXISTS hashtextextended FOR 'vn.polycafe.Lab5Lab6IntegrationTest.hashtext'");
        db.execute("CREATE TABLE IF NOT EXISTS branch(id uuid primary key,code varchar(20),name varchar(200),address varchar(300),multi_station boolean default false,timezone varchar(60),status varchar(20),brand_name varchar(200),business_day_cutoff time,layout_config jsonb,created_at timestamp with time zone default now(),updated_at timestamp with time zone default now())");
        db.execute("CREATE TABLE IF NOT EXISTS dining_table(id uuid primary key,branch_id uuid,code varchar(20),seats int,qr_token varchar(64),status varchar(20),zone_code varchar(40),created_at timestamp with time zone default now(),updated_at timestamp with time zone default now())");
        db.execute("CREATE TABLE IF NOT EXISTS dining_session(id uuid primary key,branch_id uuid,table_id uuid,status varchar(10),opened_by uuid,opened_at timestamp with time zone default now(),closed_at timestamp with time zone)");
        db.execute("CREATE TABLE IF NOT EXISTS station(id uuid primary key,branch_id uuid,name varchar(80),kind varchar(20),status varchar(20))");
        db.execute("CREATE TABLE IF NOT EXISTS pager_device(id uuid primary key,branch_id uuid,code varchar(20),status varchar(20))");
        db.execute("CREATE TABLE IF NOT EXISTS app_user(id uuid primary key,username varchar(60),full_name varchar(150),email varchar(254),password_hash varchar(255),status varchar(20),account_kind varchar(20),failed_count int default 0,refresh_version int default 0,locked_until timestamp with time zone,created_at timestamp with time zone default now(),updated_at timestamp with time zone default now())");
        db.execute("CREATE TABLE IF NOT EXISTS user_access(id uuid default random_uuid() primary key,user_id uuid,branch_id uuid,role varchar(20),discount_limit_pct numeric,refund_limit numeric,permissions jsonb default '{}',status varchar(20))");
        db.execute("CREATE TABLE IF NOT EXISTS customer(id uuid primary key,member_code varchar(20),kind varchar(10),full_name varchar(150),phone varchar(20),email varchar(254),tier varchar(20),points_balance int default 0,status varchar(20),user_id uuid)");
        db.execute("CREATE TABLE IF NOT EXISTS menu_item(id uuid primary key,name varchar(150),description varchar(500),station_kind varchar(20),allergen_note varchar(200),status varchar(20),category_code varchar(40),category_name varchar(100),kind varchar(10),valid_from timestamp with time zone,valid_to timestamp with time zone,branch_overrides jsonb default '{}',created_at timestamp with time zone default now(),updated_at timestamp with time zone default now())");
        db.execute("CREATE TABLE IF NOT EXISTS price_rule(id uuid default random_uuid() primary key,branch_id uuid,channel varchar(20),price numeric(14,0),valid_from timestamp with time zone,valid_to timestamp with time zone,item_id uuid,variant_id uuid,created_at timestamp with time zone default now(),updated_at timestamp with time zone default now())");
        db.execute("CREATE TABLE IF NOT EXISTS ingredient(id uuid primary key,name varchar(150),base_unit varchar(20),status varchar(20))");
        db.execute("CREATE TABLE IF NOT EXISTS stock_lot(id uuid primary key,branch_id uuid,ingredient_id uuid,lot_code varchar(40),expiry_date date,qty_remaining numeric(14,4),unit_cost numeric(14,2),reserved_qty numeric(14,4) default 0)");
        db.execute("CREATE TABLE IF NOT EXISTS stock_movement(id uuid default random_uuid() primary key,branch_id uuid,ingredient_id uuid,lot_id uuid,kind varchar(20),qty_base numeric(14,4),ref_type varchar(30),ref_id uuid,created_by uuid,operation_key varchar(80),seq_no int,created_at timestamp with time zone default now())");
        db.execute("CREATE TABLE IF NOT EXISTS invoice(id uuid primary key,branch_id uuid,invoice_no varchar(20),table_id uuid,source varchar(10),staff_id uuid,customer_id uuid,channel varchar(20),status varchar(20),subtotal numeric(14,0),discount_total numeric(14,0),total numeric(14,0),paid_total numeric(14,0),is_compensation boolean default false,idempotency_key varchar(64),business_date date,session_id uuid,discount_snapshot jsonb default '{}',created_at timestamp with time zone default now(),updated_at timestamp with time zone default now())");
        db.execute("CREATE TABLE IF NOT EXISTS invoice_line(id uuid primary key,invoice_id uuid,item_id uuid,size_id uuid,quantity int,unit_price numeric(14,0),options_snapshot jsonb default '{}',note varchar(300),status varchar(20),station_id uuid,line_kind varchar(20) default 'sale',created_at timestamp with time zone default now(),updated_at timestamp with time zone default now())");
        db.execute("CREATE TABLE IF NOT EXISTS ticket(id uuid primary key,branch_id uuid,invoice_id uuid,ticket_no varchar(20),pager_id uuid,status varchar(20),issued_by uuid,closed_at timestamp with time zone,business_date date,issued_at timestamp with time zone default now(),updated_at timestamp with time zone default now())");
        db.execute("CREATE TABLE IF NOT EXISTS payment(id uuid primary key,invoice_id uuid,shift_id uuid,method varchar(20),amount numeric(14,0),status varchar(20),tx_ref varchar(80),paid_at timestamp with time zone,kind varchar(20),parent_payment_id uuid,approval_id uuid,confirm_note varchar(200),created_at timestamp with time zone default now())");
        db.execute("CREATE TABLE IF NOT EXISTS async_operation(id uuid primary key,kind varchar(20),branch_id uuid,actor_id uuid,dedupe_key varchar(120),payload_hash varchar(64),payload jsonb,status varchar(20),result jsonb)");
        db.execute("CREATE TABLE IF NOT EXISTS audit_log(id uuid default random_uuid() primary key,branch_id uuid,actor_id uuid,device_id varchar(80),action varchar(50),entity_type varchar(40),entity_id uuid,before_data jsonb,after_data jsonb,reason varchar(300),request_id varchar(64),created_at timestamp with time zone default now())");

        for (String t : List.of("audit_log", "async_operation", "payment", "ticket", "invoice_line", "invoice",
                "stock_movement", "stock_lot", "ingredient", "price_rule", "menu_item", "dining_session",
                "dining_table", "customer", "user_access", "app_user", "branch")) {
            db.update("DELETE FROM " + t);
        }

        branchId = UUID.randomUUID();
        db.update("INSERT INTO branch(id,code,name,address,multi_station,timezone,status,brand_name,business_day_cutoff,layout_config) VALUES(?,'CN1','Chi nhánh Trung tâm','123 Lê Lợi',false,'Asia/Ho_Chi_Minh','active','PolyCafe','04:00:00','{}')", branchId);

        ownerId = UUID.randomUUID();
        staffId = UUID.randomUUID();
        UUID customerUserId = UUID.randomUUID();
        memberCustomerId = UUID.randomUUID();
        guestCustomerId = UUID.randomUUID();

        db.update("INSERT INTO app_user(id,username,full_name,email,password_hash,status,account_kind) VALUES(?,?,?,?,?,'active','staff')",
                ownerId, "owner01", "Nguyễn Văn Chủ", "owner@polycafe.vn", passwords.encode("OwnerPass123!"));
        db.update("INSERT INTO app_user(id,username,full_name,email,password_hash,status,account_kind) VALUES(?,?,?,?,?,'active','staff')",
                staffId, "staff01", "Trần Thị Lan", "lan.tran@polycafe.vn", passwords.encode("StaffPass123!"));
        db.update("INSERT INTO app_user(id,username,full_name,email,password_hash,status,account_kind) VALUES(?,?,?,?,?,'active','customer')",
                customerUserId, "khach01", "Lê Khách Hàng", "khach@polycafe.vn", passwords.encode("CustomerPass123!"));

        db.update("INSERT INTO user_access(user_id,branch_id,role,permissions,status) VALUES(?,NULL,'owner','{}','active')", ownerId);
        db.update("INSERT INTO user_access(user_id,branch_id,role,permissions,status) VALUES(?,?,'staff','{}','active')", staffId, branchId);

        db.update("INSERT INTO customer(id,member_code,kind,full_name,status,user_id) VALUES(?,'A001','member','Lê Khách Hàng','active',?)", memberCustomerId, customerUserId);
        db.update("INSERT INTO customer(id,member_code,kind,full_name,status,user_id) VALUES(?,'G001','guest','Khách vãng lai','active',NULL)", guestCustomerId);

        ownerSession = new MockHttpSession();
        ownerSession.setAttribute("staff", new StaffUser(ownerId, "owner01", "Nguyễn Văn Chủ", 0, Set.of("owner"), true));
        staffSession = new MockHttpSession();
        staffSession.setAttribute("staff", new StaffUser(staffId, "staff01", "Trần Thị Lan", 0, Set.of("staff"), false));
        customerSession = new MockHttpSession();
        customerSession.setAttribute("staff", new StaffUser(customerUserId, "khach01", "Lê Khách Hàng", 0, Set.of("customer"), false));
    }

    @Test
    void lab5CatalogSearchFilterPaginationAndCategories() throws Exception {
        for (int i = 1; i <= 12; i++) {
            UUID id = UUID.randomUUID();
            String catCode = i <= 7 ? "COFFEE" : "TEA";
            String catName = i <= 7 ? "Cà phê" : "Trà trái cây";
            String status = i == 12 ? "paused" : "active";
            db.update("INSERT INTO menu_item(id,name,description,station_kind,status,category_code,category_name,kind) VALUES(?,?,'Mô tả','bar',?,?,?,'drink')",
                    id, "Đồ uống " + String.format("%02d", i), status, catCode, catName);
            db.update("INSERT INTO price_rule(item_id,price,valid_from) VALUES(?,?,?)", id, 30000 + i * 1000, OffsetDateTime.now().minusDays(1));
        }

        // Default page size 10, total 12 -> 2 pages
        http.perform(get("/api/v1/products").session(ownerSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items.length()").value(10))
                .andExpect(jsonPath("$.size").value(10))
                .andExpect(jsonPath("$.totalElements").value(12))
                .andExpect(jsonPath("$.totalPages").value(2));

        // Filter by categoryCode=TEA & status=active -> 4 items (item 8..11)
        http.perform(get("/api/v1/products?categoryCode=TEA&status=active").session(ownerSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(4))
                .andExpect(jsonPath("$.items[0].categoryCode").value("TEA"));

        // Search by name + category list + rename category
        http.perform(get("/api/v1/products?q=Đồ uống 12").session(ownerSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.items[0].status").value("paused"));

        http.perform(get("/api/v1/categories").session(ownerSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2));

        http.perform(put("/api/v1/categories/TEA").session(ownerSession).with(csrf())
                .contentType("application/json").content("{\"categoryName\":\"Trà đặc biệt\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.categoryName").value("Trà đặc biệt"))
                .andExpect(jsonPath("$.itemCount").value(5));

        // Regular staff cannot rename category
        http.perform(put("/api/v1/categories/TEA").session(staffSession).with(csrf())
                .contentType("application/json").content("{\"categoryName\":\"Không hợp lệ\"}"))
                .andExpect(status().isForbidden());
    }

    @Test
    void lab5StaffSearchPaginationAndEmailPasswordReset() throws Exception {
        for (int i = 1; i <= 11; i++) {
            UUID u = UUID.randomUUID();
            String st = i == 11 ? "locked" : "active";
            db.update("INSERT INTO app_user(id,username,full_name,email,password_hash,status,account_kind) VALUES(?,?,?,?,?,?,'staff')",
                    u, "nv" + i, "Nhân viên " + String.format("%02d", i), "nv" + i + "@polycafe.vn",
                    passwords.encode("Password123456!"), st);
            db.update("INSERT INTO user_access(user_id,branch_id,role,permissions,status) VALUES(?,?,'staff','{}','active')", u, branchId);
        }

        // Paginate 10/page across staff accounts
        http.perform(get("/api/v1/staff/users?branch=" + branchId + "&page=0&size=10").session(ownerSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items.length()").value(10))
                .andExpect(jsonPath("$.totalElements").value(12))
                .andExpect(jsonPath("$.totalPages").value(2));

        // Filter by name, email, status
        http.perform(get("/api/v1/staff/users?q=Trần Thị Lan&email=lan.tran&status=active").session(ownerSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.items[0].username").value("staff01"));

        http.perform(get("/api/v1/staff/users?status=locked").session(ownerSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.items[0].username").value("nv11"));

        // Reset password: random password saved (hashed) in DB + sent via JavaMailSender
        String oldHash = db.queryForObject("SELECT password_hash FROM app_user WHERE id=?", String.class, staffId);
        http.perform(post("/api/v1/staff/users/" + staffId + "/reset-password").session(ownerSession).with(csrf())
                .contentType("application/json").content("{\"reason\":\"Quên mật khẩu\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value("lan.tran@polycafe.vn"))
                .andExpect(jsonPath("$.password").doesNotExist());

        ArgumentCaptor<SimpleMailMessage> mailCaptor = ArgumentCaptor.forClass(SimpleMailMessage.class);
        verify(mailSender, times(1)).send(mailCaptor.capture());
        SimpleMailMessage sent = mailCaptor.getValue();
        assertEquals("lan.tran@polycafe.vn", sent.getTo()[0]);
        String body = sent.getText();
        assertNotNull(body);
        String newHash = db.queryForObject("SELECT password_hash FROM app_user WHERE id=?", String.class, staffId);
        Integer version = db.queryForObject("SELECT refresh_version FROM app_user WHERE id=?", Integer.class, staffId);
        assertNotEquals(oldHash, newHash);
        assertEquals(1, version);
        // Extract generated password line from mail body and verify it matches the BCrypt hash in DB
        String generatedLine = Arrays.stream(body.split("\n"))
                .map(String::trim)
                .filter(line -> line.length() == 14 && !line.contains(" "))
                .findFirst().orElseThrow();
        assertTrue(passwords.matches(generatedLine, newHash));

        // If email delivery fails, DB transaction rolls back
        reset(mailSender);
        doThrow(new MailSendException("SMTP down")).when(mailSender).send(any(SimpleMailMessage.class));
        http.perform(post("/api/v1/staff/users/" + staffId + "/reset-password").session(ownerSession).with(csrf())
                .contentType("application/json").content("{\"reason\":\"Thử lỗi SMTP\"}"))
                .andExpect(status().isBadGateway());
        assertEquals(newHash, db.queryForObject("SELECT password_hash FROM app_user WHERE id=?", String.class, staffId));
    }

    @Test
    void lab6AdminOrdersPaginationDetailCancelAndTop5Drinks() throws Exception {
        // Seed 6 drinks and 1 ingredient lot
        List<UUID> drinkIds = new ArrayList<>();
        for (int i = 1; i <= 6; i++) {
            UUID d = UUID.randomUUID();
            drinkIds.add(d);
            db.update("INSERT INTO menu_item(id,name,station_kind,status,category_code,category_name,kind) VALUES(?,?,'bar','active','DRINK','Thức uống','drink')",
                    d, "Món bán chạy " + i);
        }
        UUID ingId = UUID.randomUUID();
        UUID lotId = UUID.randomUUID();
        db.update("INSERT INTO ingredient(id,name,base_unit,status) VALUES(?,'Cà phê hạt','g','active')", ingId);
        db.update("INSERT INTO stock_lot(id,branch_id,ingredient_id,lot_code,qty_remaining,unit_cost,reserved_qty) VALUES(?,?,?,'LOT-1',1000,200,50)",
                lotId, branchId, ingId);

        LocalDate today = LocalDate.now();
        // Paid order 1: sells drinks 1..6 with distinct quantities so top 5 are drinks 1..5
        UUID paidOrder = UUID.randomUUID();
        db.update("INSERT INTO invoice(id,branch_id,invoice_no,source,staff_id,customer_id,channel,status,subtotal,discount_total,total,paid_total,idempotency_key,business_date) VALUES(?,?,'HD-PAID-1','staff',?,?,'counter','paid',500000,0,500000,500000,'k-paid-1',?)",
                paidOrder, branchId, staffId, memberCustomerId, today);
        int[] qtys = { 30, 25, 20, 15, 10, 3 };
        for (int i = 0; i < 6; i++) {
            db.update("INSERT INTO invoice_line(id,invoice_id,item_id,quantity,unit_price,status,line_kind) VALUES(?,?,?,?,?,'handed_over','sale')",
                    UUID.randomUUID(), paidOrder, drinkIds.get(i), qtys[i], 30000);
        }
        // Canceled line & cancelled invoice should NOT count toward top drinks
        db.update("INSERT INTO invoice_line(id,invoice_id,item_id,quantity,unit_price,status,line_kind) VALUES(?,?,?,?,?,'canceled','sale')",
                UUID.randomUUID(), paidOrder, drinkIds.get(5), 100, 30000);

        // Confirmed unpaid order with reserved stock (to test admin cancel releasing stock)
        UUID confirmedOrder = UUID.randomUUID();
        UUID confirmedLine = UUID.randomUUID();
        UUID ticketId = UUID.randomUUID();
        db.update("INSERT INTO invoice(id,branch_id,invoice_no,source,staff_id,customer_id,channel,status,subtotal,discount_total,total,paid_total,idempotency_key,business_date) VALUES(?,?,'HD-CONF-1','staff',?,?,'counter','confirmed',60000,0,60000,0,'k-conf-1',?)",
                confirmedOrder, branchId, staffId, guestCustomerId, today);
        String snapshot = json.writeValueAsString(Map.of(
                "schema_version", 1,
                "inventory_allocations", List.of(Map.of("lot_id", lotId.toString(), "ingredient_id", ingId.toString(), "qty", "50"))));
        db.update("INSERT INTO invoice_line(id,invoice_id,item_id,quantity,unit_price,options_snapshot,status,line_kind) VALUES(?,?,?,?,?,CAST(? AS jsonb),'waiting','sale')",
                confirmedLine, confirmedOrder, drinkIds.get(0), 2, 30000, snapshot);
        db.update("INSERT INTO ticket(id,branch_id,invoice_id,ticket_no,status,issued_by,business_date) VALUES(?,?,?,'T-CONF','open',?,?)",
                ticketId, branchId, confirmedOrder, staffId, today);

        // Add 10 extra draft orders to test pagination 10/page (total 12 orders)
        for (int i = 1; i <= 10; i++) {
            db.update("INSERT INTO invoice(id,branch_id,invoice_no,source,staff_id,customer_id,channel,status,subtotal,discount_total,total,paid_total,idempotency_key,business_date) VALUES(?,?,'HD-D-'||?,'staff',?,?,'counter','draft',25000,0,25000,0,'k-d-'||?,?)",
                    UUID.randomUUID(), branchId, i, staffId, guestCustomerId, i, today);
        }

        // Lab 6 Bài 1: list all orders paginated 10/page
        http.perform(get("/api/v1/admin/orders?page=0&size=10").session(ownerSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items.length()").value(10))
                .andExpect(jsonPath("$.totalElements").value(12))
                .andExpect(jsonPath("$.totalPages").value(2));

        // Lab 6 Bài 1: order detail includes lines, qty, unit_price, total, status, staff_name, created_at
        http.perform(get("/api/v1/admin/orders/" + paidOrder).session(ownerSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.invoice.staff_name").value("Trần Thị Lan"))
                .andExpect(jsonPath("$.invoice.status").value("paid"))
                .andExpect(jsonPath("$.invoice.total").value(500000))
                .andExpect(jsonPath("$.invoice.created_at").exists())
                .andExpect(jsonPath("$.lines.length()").value(7))
                .andExpect(jsonPath("$.lines[0].item_name").exists())
                .andExpect(jsonPath("$.lines[0].unit_price").value(30000));

        // Lab 6 Bài 1: cancel unpaid confirmed order releases reserved stock & closes ticket
        http.perform(post("/api/v1/admin/orders/" + confirmedOrder + "/cancel").session(ownerSession).with(csrf())
                .contentType("application/json")
                .content(json.writeValueAsString(Map.of("requestId", UUID.randomUUID(), "reason", "Khách đổi ý trước khi pha"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("cancelled"));

        assertEquals(0, db.queryForObject("SELECT reserved_qty FROM stock_lot WHERE id=?", BigDecimal.class, lotId).compareTo(BigDecimal.ZERO));
        assertEquals("closed", db.queryForObject("SELECT status FROM ticket WHERE id=?", String.class, ticketId));

        // Cannot cancel already paid order
        http.perform(post("/api/v1/admin/orders/" + paidOrder + "/cancel").session(ownerSession).with(csrf())
                .contentType("application/json")
                .content(json.writeValueAsString(Map.of("requestId", UUID.randomUUID(), "reason", "Thử hủy đơn đã thu"))))
                .andExpect(status().isConflict());

        // Lab 6 Bài 2: Top 5 best-selling drinks in date range
        LocalDate tomorrow = today.plusDays(1);
        http.perform(get("/api/v1/reports/top-drinks?from=" + today + "&to=" + tomorrow + "&limit=5").session(ownerSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items.length()").value(5))
                .andExpect(jsonPath("$.items[0].item_name").value("Món bán chạy 1"))
                .andExpect(jsonPath("$.items[0].total_quantity").value(30))
                .andExpect(jsonPath("$.items[4].item_name").value("Món bán chạy 5"))
                .andExpect(jsonPath("$.items[4].total_quantity").value(10));

        // Customer role cannot access admin/staff/report endpoints
        for (String path : List.of("/api/v1/categories", "/api/v1/staff/users", "/api/v1/admin/orders",
                "/api/v1/reports/top-drinks?from=" + today + "&to=" + tomorrow)) {
            http.perform(get(path).session(customerSession)).andExpect(status().isForbidden());
        }
    }
}
