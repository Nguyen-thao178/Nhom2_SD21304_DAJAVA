package vn.polycafe.controllers;

import jakarta.validation.Valid;
import java.time.LocalDate;
import java.util.*;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import vn.polycafe.api.WorkflowRequests.Command;
import vn.polycafe.auth.StaffUser;
import vn.polycafe.common.PageResponse;
import vn.polycafe.services.AdminOrderService;

@RestController
@RequestMapping("/api/v1/admin/orders")
public class AdminOrderController {
    private final AdminOrderService orders;

    public AdminOrderController(AdminOrderService orders) {
        this.orders = orders;
    }

    @GetMapping
    public PageResponse<Map<String, Object>> list(
            @RequestParam(required = false) UUID branch,
            @RequestParam(defaultValue = "") String q,
            @RequestParam(defaultValue = "") String status,
            @RequestParam(required = false) LocalDate from,
            @RequestParam(required = false) LocalDate to,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size,
            @AuthenticationPrincipal StaffUser actor) {
        return orders.list(branch, q, status, from, to, page, size, actor);
    }

    @GetMapping("/{id}")
    public Map<String, Object> detail(@PathVariable UUID id, @AuthenticationPrincipal StaffUser actor) {
        return orders.detail(id, actor);
    }

    @PostMapping("/{id}/cancel")
    public Map<String, Object> cancel(@PathVariable UUID id, @Valid @RequestBody Command body,
            @AuthenticationPrincipal StaffUser actor) {
        return orders.cancel(id, body, actor);
    }
}
