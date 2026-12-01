package vn.polycafe.services;

import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.util.*;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.MailException;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.polycafe.api.WorkflowRequests.*;
import vn.polycafe.auth.StaffUser;
import vn.polycafe.common.*;
import vn.polycafe.dao.OperationRepository;

@Service
public class StaffService {
    private static final String PASSWORD_CHARS = "ABCDEFGHJKLMNPQRSTUVWXYZabcdefghijkmnopqrstuvwxyz23456789!@#$%";
    private final SecureRandom random = new SecureRandom();
    private final OperationRepository db;
    private final AccessService access;
    private final PasswordEncoder passwords;
    private final AuditService audit;
    private final ObjectProvider<JavaMailSender> mailSender;
    private final String mailHost;
    private final String mailFrom;

    public StaffService(OperationRepository db, AccessService access, PasswordEncoder passwords, AuditService audit,
            ObjectProvider<JavaMailSender> mailSender,
            @Value("${spring.mail.host:}") String mailHost,
            @Value("${app.mail.from:no-reply@polycafe.local}") String mailFrom) {
        this.db = db;
        this.access = access;
        this.passwords = passwords;
        this.audit = audit;
        this.mailSender = mailSender;
        this.mailHost = mailHost == null ? "" : mailHost.trim();
        this.mailFrom = mailFrom;
    }

    private boolean hasEmailColumn() {
        return !db.rows(
                "SELECT 1 FROM information_schema.columns WHERE LOWER(table_name)='app_user' AND LOWER(column_name)='email'")
                .isEmpty();
    }

    private static String likePattern(String value) {
        return "%" + value.toLowerCase(Locale.ROOT).replace("!", "!!").replace("%", "!%").replace("_", "!_") + "%";
    }

    private List<UUID> allowedBranches(UUID branch, StaffUser actor) {
        if (branch != null) {
            access.require(actor, branch, "staff.manage");
            return List.of(branch);
        }
        access.requireStaff(actor);
        var branches = new ArrayList<UUID>();
        for (var b : access.branches(actor)) {
            UUID id = OperationRepository.id(b, "id");
            try {
                access.require(actor, id, "staff.manage");
                branches.add(id);
            } catch (ApiException denied) {
                if (denied.status != 403)
                    throw denied;
            }
        }
        if (branches.isEmpty() && !actor.canManageProducts())
            throw new ApiException(403, "Bạn chưa được cấp quyền quản lý nhân viên.");
        return branches;
    }

    public PageResponse<Map<String, Object>> list(UUID branch, String q, String email, String status, int page,
            int size, StaffUser actor) {
        String cleanQ = q == null ? "" : q.trim();
        String cleanEmail = email == null ? "" : email.trim();
        String cleanStatus = status == null ? "" : status.trim();
        if (cleanQ.length() > 150 || cleanEmail.length() > 254 || page < 0 || page > 10000 || size < 1 || size > 100
                || (!cleanStatus.isEmpty() && !Set.of("active", "locked").contains(cleanStatus)))
            throw new ApiException(400, "Bộ lọc hoặc phân trang nhân viên không hợp lệ.");

        boolean emailSupported = hasEmailColumn();
        if (!cleanEmail.isEmpty() && !emailSupported)
            throw new ApiException(400, "Bảng app_user chưa có cột email. Hãy chạy migration add_app_user_email.sql.");

        List<UUID> branches = allowedBranches(branch, actor);
        var args = new ArrayList<Object>();
        StringBuilder where = new StringBuilder(" WHERE u.account_kind='staff'");
        if (branch != null || !actor.canManageProducts()) {
            String placeholders = String.join(",", Collections.nCopies(branches.size(), "?"));
            where.append(" AND EXISTS (SELECT 1 FROM user_access a WHERE a.user_id=u.id AND a.status='active' AND a.branch_id IN (")
                    .append(placeholders).append("))");
            args.addAll(branches);
        }
        if (!cleanQ.isEmpty()) {
            String pattern = likePattern(cleanQ);
            where.append(" AND (LOWER(u.full_name) LIKE ? ESCAPE '!' OR LOWER(u.username) LIKE ? ESCAPE '!')");
            args.add(pattern);
            args.add(pattern);
        }
        if (!cleanEmail.isEmpty() && emailSupported) {
            where.append(" AND LOWER(COALESCE(u.email,'')) LIKE ? ESCAPE '!'");
            args.add(likePattern(cleanEmail));
        }
        if (!cleanStatus.isEmpty()) {
            where.append(" AND u.status=?");
            args.add(cleanStatus);
        }

        long total = ((Number) db.one("SELECT count(*) total FROM app_user u" + where, args.toArray()).get("total"))
                .longValue();
        String selectEmail = emailSupported ? "u.email" : "CAST(NULL AS varchar(254)) AS email";
        var pageArgs = new ArrayList<Object>(args);
        pageArgs.add(size);
        pageArgs.add(page * size);
        var items = db.rows("SELECT u.id,u.username,u.full_name," + selectEmail
                + ",u.status,u.created_at,u.updated_at FROM app_user u" + where
                + " ORDER BY u.full_name,u.id LIMIT ? OFFSET ?", pageArgs.toArray());
        for (var row : items) {
            var roles = db.rows(
                    "SELECT role,branch_id FROM user_access WHERE user_id=? AND status='active' ORDER BY role",
                    row.get("id"));
            row.put("accesses", roles);
        }
        return PageResponse.of(items, page, size, total);
    }

    @Transactional
    public Object create(StaffAccount request, StaffUser actor) {
        access.require(actor, request.branchId(), "staff.manage");
        if (request.password().getBytes(StandardCharsets.UTF_8).length > 72)
            throw new ApiException(400, "Mật khẩu tối đa 72 byte UTF-8.");
        String cleanEmail = request.email() == null || request.email().isBlank() ? null : request.email().trim();
        boolean emailSupported = hasEmailColumn();
        if (cleanEmail != null && !emailSupported)
            throw new ApiException(400, "Bảng app_user chưa có cột email. Hãy chạy migration add_app_user_email.sql.");
        if (cleanEmail != null && !db.rows("SELECT id FROM app_user WHERE LOWER(email)=LOWER(?)", cleanEmail).isEmpty())
            throw new ApiException(409, "Email đã được sử dụng bởi tài khoản khác.");

        UUID id = UUID.randomUUID();
        if (emailSupported) {
            db.write(
                    "INSERT INTO app_user(id,username,full_name,email,password_hash,status,account_kind) VALUES(?,?,?,?,?,'active','staff')",
                    id, request.username(), request.fullName().trim(), cleanEmail,
                    passwords.encode(request.password()));
        } else {
            db.write(
                    "INSERT INTO app_user(id,username,full_name,password_hash,status,account_kind) VALUES(?,?,?,?,'active','staff')",
                    id, request.username(), request.fullName().trim(), passwords.encode(request.password()));
        }
        db.write(
                "INSERT INTO user_access(user_id,branch_id,role,permissions,status) VALUES(?,?,'staff',CAST(? AS jsonb),'active')",
                id, request.branchId(), "{\"schema_version\":1}");
        var result = new LinkedHashMap<String, Object>();
        result.put("id", id);
        result.put("username", request.username());
        result.put("full_name", request.fullName().trim());
        result.put("email", cleanEmail);
        result.put("status", "active");
        audit.detail(actor.id(), request.branchId(), "staff.create", "app_user", id, null, result,
                "Cấp quyền nhân viên chi nhánh");
        return result;
    }

    @Transactional
    public Map<String, Object> update(UUID userId, StaffUpdate request, StaffUser actor) {
        UUID scopeBranch = verifyManageScope(request.branchId(), userId, actor);
        db.advisory("identity-administration");
        var before = db.lock("app_user", userId);
        if (!"staff".equals(before.get("account_kind")))
            throw new ApiException(409, "Chỉ chỉnh sửa tài khoản nhân viên.");
        String cleanEmail = request.email() == null || request.email().isBlank() ? null : request.email().trim();
        boolean emailSupported = hasEmailColumn();
        if (cleanEmail != null && !emailSupported)
            throw new ApiException(400, "Bảng app_user chưa có cột email. Hãy chạy migration add_app_user_email.sql.");
        if (cleanEmail != null && !db.rows("SELECT id FROM app_user WHERE LOWER(email)=LOWER(?) AND id<>?",
                cleanEmail, userId).isEmpty())
            throw new ApiException(409, "Email đã được sử dụng bởi tài khoản khác.");
        if (emailSupported) {
            db.write("UPDATE app_user SET full_name=?,email=?,updated_at=CURRENT_TIMESTAMP WHERE id=?",
                    request.fullName().trim(), cleanEmail, userId);
        } else {
            db.write("UPDATE app_user SET full_name=?,updated_at=CURRENT_TIMESTAMP WHERE id=?",
                    request.fullName().trim(), userId);
        }
        var result = new LinkedHashMap<String, Object>();
        result.put("id", userId);
        result.put("username", before.get("username"));
        result.put("full_name", request.fullName().trim());
        result.put("email", cleanEmail);
        result.put("status", before.get("status"));
        audit.detail(actor.id(), scopeBranch, "staff.update", "app_user", userId,
                Map.of("full_name", before.get("full_name")), result, "Cập nhật thông tin nhân viên");
        return result;
    }

    @Transactional
    public Object status(UUID branch, UUID user, boolean locked, String reason, StaffUser actor) {
        if (actor.id().equals(user) || reason == null || reason.isBlank())
            throw new ApiException(403, "Không đổi trạng thái chính mình và phải ghi lý do.");
        verifyManageScope(branch, user, actor);
        db.advisory("identity-administration");
        var before = db.lock("app_user", user);
        if (locked && !db.rows(
                "SELECT id FROM user_access WHERE user_id=? AND branch_id IS NULL AND role IN ('owner','sysadmin') AND status='active'",
                user).isEmpty()) {
            var admins = db.rows(
                    "SELECT DISTINCT u.id FROM app_user u JOIN user_access a ON a.user_id=u.id WHERE u.status='active' AND a.status='active' AND a.branch_id IS NULL AND a.role IN ('owner','sysadmin')");
            if (admins.size() <= 1)
                throw new ApiException(409, "Không được khóa quản trị viên cuối cùng.");
        }
        db.write(
                "UPDATE app_user SET status=?,failed_count=0,locked_until=NULL,refresh_version=refresh_version+1,updated_at=CURRENT_TIMESTAMP WHERE id=?",
                locked ? "locked" : "active", user);
        var result = Map.of("id", user, "status", locked ? "locked" : "active");
        audit.detail(actor.id(), branch, "staff.status", "app_user", user, Map.of("status", before.get("status")),
                result, reason);
        return result;
    }

    @Transactional
    public Map<String, Object> resetPassword(UUID userId, ResetPassword request, StaffUser actor) {
        if (actor.id().equals(userId))
            throw new ApiException(403, "Dùng tài khoản quản trị khác để cấp lại mật khẩu cho chính mình.");
        UUID branch = request == null ? null : request.branchId();
        UUID scopeBranch = verifyManageScope(branch, userId, actor);
        db.advisory("identity-administration");
        var before = db.lock("app_user", userId);
        if (!"staff".equals(before.get("account_kind")))
            throw new ApiException(409, "Chỉ cấp lại mật khẩu cho tài khoản nhân viên.");

        boolean emailSupported = hasEmailColumn();
        String dbEmail = emailSupported && before.get("email") != null ? before.get("email").toString().trim() : "";
        String reqEmail = request != null && request.email() != null ? request.email().trim() : "";
        String targetEmail = !dbEmail.isEmpty() ? dbEmail : reqEmail;
        if (targetEmail.isEmpty())
            throw new ApiException(400, "Nhân viên chưa có email trong hệ thống để gửi mật khẩu mới.");

        JavaMailSender sender = mailSender.getIfAvailable();
        if (sender == null || mailHost.isEmpty())
            throw new ApiException(503,
                    "Chưa cấu hình máy chủ SMTP (MAIL_HOST, MAIL_USERNAME, MAIL_PASSWORD) để gửi email mật khẩu.");

        String rawPassword = generatePassword(14);
        String hashed = passwords.encode(rawPassword);
        if (emailSupported && dbEmail.isEmpty() && !reqEmail.isEmpty()) {
            if (!db.rows("SELECT id FROM app_user WHERE LOWER(email)=LOWER(?) AND id<>?", reqEmail, userId).isEmpty())
                throw new ApiException(409, "Email đã được sử dụng bởi tài khoản khác.");
            db.write(
                    "UPDATE app_user SET password_hash=?,email=?,failed_count=0,locked_until=NULL,refresh_version=refresh_version+1,updated_at=CURRENT_TIMESTAMP WHERE id=?",
                    hashed, reqEmail, userId);
        } else {
            db.write(
                    "UPDATE app_user SET password_hash=?,failed_count=0,locked_until=NULL,refresh_version=refresh_version+1,updated_at=CURRENT_TIMESTAMP WHERE id=?",
                    hashed, userId);
        }

        String reason = request != null && request.reason() != null && !request.reason().isBlank()
                ? request.reason().trim()
                : "Cấp lại mật khẩu nhân viên qua email";
        audit.detail(actor.id(), scopeBranch, "staff.reset_password", "app_user", userId,
                Map.of("refresh_version", before.get("refresh_version")),
                Map.of("email", targetEmail, "reset", true), reason);

        try {
            SimpleMailMessage message = new SimpleMailMessage();
            message.setFrom(mailFrom);
            message.setTo(targetEmail);
            message.setSubject("[PolyCafe] Cấp lại mật khẩu đăng nhập");
            message.setText("Xin chào " + before.get("full_name") + ",\n\n"
                    + "Mật khẩu đăng nhập mới cho tài khoản \"" + before.get("username") + "\" là:\n"
                    + rawPassword + "\n\n"
                    + "Vui lòng đăng nhập và bảo mật mật khẩu này.\n"
                    + "Trân trọng,\nPolyCafe");
            sender.send(message);
        } catch (MailException ex) {
            throw new ApiException(502, "Gửi email thất bại, mật khẩu chưa bị thay đổi: " + ex.getMessage());
        }

        return Map.of("id", userId, "username", before.get("username"), "email", targetEmail,
                "message", "Đã cấp lại mật khẩu mới và gửi qua email nhân viên.");
    }

    private UUID verifyManageScope(UUID branch, UUID targetUserId, StaffUser actor) {
        if (branch != null) {
            access.require(actor, branch, "staff.manage");
        } else {
            if (!actor.canManageProducts())
                throw new ApiException(403, "Cần chọn chi nhánh hoặc quyền quản trị toàn hệ thống.");
        }
        if (!actor.canManageProducts()) {
            if (db.rows(
                    "SELECT id FROM user_access WHERE user_id=? AND branch_id=? AND role='staff' AND status='active'",
                    targetUserId, branch).isEmpty())
                throw new ApiException(403, "Chỉ quản lý nhân viên thường trong chi nhánh mình.");
            if (!db.rows(
                    "SELECT id FROM user_access WHERE user_id=? AND status='active' AND (branch_id IS DISTINCT FROM CAST(? AS uuid) OR role<>'staff')",
                    targetUserId, branch).isEmpty())
                throw new ApiException(403, "Tài khoản có phạm vi khác; cần quản trị toàn hệ thống.");
        }
        if (branch != null)
            return branch;
        var rows = db.rows("SELECT branch_id FROM user_access WHERE user_id=? AND status='active' AND branch_id IS NOT NULL LIMIT 1",
                targetUserId);
        return rows.isEmpty() ? null : OperationRepository.id(rows.get(0), "branch_id");
    }

    private String generatePassword(int length) {
        var sb = new StringBuilder(length);
        for (int i = 0; i < length; i++) {
            sb.append(PASSWORD_CHARS.charAt(random.nextInt(PASSWORD_CHARS.length())));
        }
        return sb.toString();
    }
}
