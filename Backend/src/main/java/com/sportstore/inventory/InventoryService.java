package com.sportstore.inventory;

import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
@Transactional(propagation = Propagation.MANDATORY)
public class InventoryService {
    private final JdbcTemplate jdbc;

    public InventoryService(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public boolean hasStockForOrder(String variantId, int quantity) {
        return jdbc.query("""
                SELECT quantity FROM inventory WHERE variant_id = ? FOR UPDATE
                """, rows -> rows.next() && rows.getInt(1) >= quantity, variantId);
    }

    public void deductForOrder(String variantId, int quantity, String productLabel) {
        int updated = jdbc.update("""
                UPDATE inventory SET quantity = quantity - ?
                WHERE variant_id = ? AND quantity >= ?
                """, quantity, variantId, quantity);
        if (updated != 1) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, productLabel + " không đủ số lượng trong kho.");
        }
    }

    public void restoreForOrder(String variantId, int quantity) {
        int updated = jdbc.update("""
                UPDATE inventory SET quantity = quantity + ?
                WHERE variant_id = ? AND quantity <= ?
                """, quantity, variantId, Integer.MAX_VALUE - quantity);
        if (updated != 1) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Không thể hoàn tồn kho cho một sản phẩm trong đơn.");
        }
    }
}
