package vn.polycafe.catalog;

import java.util.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.polycafe.auth.StaffUser;
import vn.polycafe.common.*;

@Service
public class ProductService {
    private final ProductRepository products;
    private final AuditService audit;

    public ProductService(ProductRepository products, AuditService audit) {
        this.products = products;
        this.audit = audit;
    }

    public void requireManager(StaffUser user) {
        if (!user.canManageProducts())
            throw new ApiException(403, "Chỉ chủ quán hoặc quản trị viên toàn hệ thống được sửa danh mục chung.");
    }

    public PageResponse<Product> list(String q, String categoryCode, String status, int page, int size) {
        String cleanCategory = categoryCode == null ? "" : categoryCode.trim();
        String cleanStatus = status == null ? "" : status.trim();
        String cleanQuery = q == null ? "" : q.trim();
        if (cleanQuery.length() > 150 || page < 0 || page > 10000 || size < 1 || size > 100
                || (!cleanCategory.isEmpty() && !cleanCategory.matches("[A-Z0-9_]{1,40}"))
                || (!cleanStatus.isEmpty() && !Set.of("active", "paused", "seasonal", "sold_out", "archived").contains(cleanStatus)))
            throw new ApiException(400, "Bộ lọc hoặc phân trang không hợp lệ.");
        long total = products.count(cleanQuery, cleanCategory, cleanStatus);
        var items = products.list(cleanQuery, cleanCategory, cleanStatus, page, size);
        return PageResponse.of(items, page, size, total);
    }

    public List<Category> listCategories(String q) {
        String cleanQuery = q == null ? "" : q.trim();
        if (cleanQuery.length() > 100)
            throw new ApiException(400, "Từ khóa tìm kiếm loại đồ uống quá dài.");
        return products.listCategories(cleanQuery);
    }

    public Category getCategory(String code) {
        if (code == null || !code.matches("[A-Z0-9_]{1,40}"))
            throw new ApiException(400, "Mã danh mục không hợp lệ.");
        return products.getCategory(code).orElseThrow(() -> new ApiException(404, "Không tìm thấy loại đồ uống."));
    }

    @Transactional
    public Category renameCategory(String code, CategoryInput input, StaffUser user) {
        requireManager(user);
        Category before = getCategory(code);
        String newName = input.categoryName().trim();
        products.renameCategory(code, newName);
        Category after = getCategory(code);
        UUID entityId = UUID.nameUUIDFromBytes(("category:" + code).getBytes(java.nio.charset.StandardCharsets.UTF_8));
        audit.record(user.id(), "category.rename", "menu_item", entityId, before, after);
        return after;
    }

    public Product get(UUID id) {
        return products.get(id, false).orElseThrow(() -> new ApiException(404, "Không tìm thấy sản phẩm."));
    }

    @Transactional
    public Product create(ProductInput input, StaffUser user) {
        requireManager(user);
        checkCategory(input, new UUID(0, 0));
        var id = products.insert(input);
        products.price(id, input.price(), products.databaseTime());
        var result = get(id);
        audit.record(user.id(), "product.create", "menu_item", id, null, result);
        return result;
    }

    @Transactional
    public Product update(UUID id, ProductInput input, StaffUser user) {
        return update(id, input, null, user);
    }

    @Transactional
    public Product update(UUID id, ProductInput input, java.time.OffsetDateTime expectedHeader, StaffUser user) {
        requireManager(user);
        var before = products.get(id, true).orElseThrow(() -> new ApiException(404, "Không tìm thấy sản phẩm."));
        var expected = expectedHeader != null ? expectedHeader : input.expectedUpdatedAt();
        if (expected == null || !expected.toInstant().equals(before.updatedAt().toInstant()))
            throw new ApiException(409, "Sản phẩm đã thay đổi. Hãy tải lại trước khi sửa.");
        checkCategory(input, id);
        products.update(id, input);
        if (before.price() == null || before.price().compareTo(input.price()) != 0)
            products.price(id, input.price(), products.databaseTime());
        var result = get(id);
        audit.record(user.id(), "product.update", "menu_item", id, before, result);
        return result;
    }

    @Transactional
    public void archive(UUID id, StaffUser user) {
        requireManager(user);
        var before = products.get(id, true).orElseThrow(() -> new ApiException(404, "Không tìm thấy sản phẩm."));
        if (before.status().equals("archived"))
            return;
        products.archive(id);
        audit.record(user.id(), "product.archive", "menu_item", id, before, get(id));
    }

    private void checkCategory(ProductInput p, UUID id) {
        if (products.categoryConflict(p.categoryCode(), p.categoryName().trim(), id))
            throw new ApiException(409, "Mã danh mục đã có tên khác. Hãy dùng đúng tên danh mục hiện tại.");
    }
}
