package vn.polycafe.controllers;

import jakarta.validation.Valid;
import java.util.UUID;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import vn.polycafe.api.WorkflowRequests.*;
import vn.polycafe.auth.StaffUser;
import vn.polycafe.common.PageResponse;
import vn.polycafe.services.StaffService;

@RestController
@RequestMapping("/api/v1/staff/users")
public class StaffController {
    public record Status(boolean locked, String reason) {
    }

    private final StaffService staff;

    public StaffController(StaffService staff) {
        this.staff = staff;
    }

    @GetMapping
    public PageResponse<?> list(
            @RequestParam(required = false) UUID branch,
            @RequestParam(defaultValue = "") String q,
            @RequestParam(defaultValue = "") String email,
            @RequestParam(defaultValue = "") String status,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size,
            @AuthenticationPrincipal StaffUser u) {
        return staff.list(branch, q, email, status, page, size, u);
    }

    @PostMapping
    public Object create(@Valid @RequestBody StaffAccount r, @AuthenticationPrincipal StaffUser u) {
        return staff.create(r, u);
    }

    @RequestMapping(value = "/{id}", method = { RequestMethod.PUT, RequestMethod.PATCH }, consumes = "application/json")
    public Object update(@PathVariable UUID id, @Valid @RequestBody StaffUpdate r,
            @AuthenticationPrincipal StaffUser u) {
        return staff.update(id, r, u);
    }

    @PostMapping("/{id}/status")
    public Object status(@PathVariable UUID id, @RequestParam UUID branch, @RequestBody Status r,
            @AuthenticationPrincipal StaffUser u) {
        return staff.status(branch, id, r.locked(), r.reason(), u);
    }

    @PostMapping("/{id}/reset-password")
    public Object resetPassword(@PathVariable UUID id, @Valid @RequestBody(required = false) ResetPassword r,
            @AuthenticationPrincipal StaffUser u) {
        return staff.resetPassword(id, r, u);
    }
}
