package com.sportstore.cart;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

import com.fasterxml.jackson.databind.JsonNode;
import com.sportstore.catalog.ProductVariant;
import com.sportstore.catalog.ProductVariantRepository;
import com.sportstore.catalog.SportProduct;
import com.sportstore.catalog.SportProductRepository;
import com.sportstore.inventory.InventoryService;
import com.sportstore.user.UserManagementService;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class CartService {
    private static final int MAX_LINES = 100;

    private final CartRepository carts;
    private final ProductVariantRepository variants;
    private final UserManagementService users;
    private final InventoryService inventory;
    private final SportProductRepository products;

    public CartService(CartRepository carts, ProductVariantRepository variants, UserManagementService users,
                       InventoryService inventory, SportProductRepository products) {
        this.carts = carts;
        this.variants = variants;
        this.users = users;
        this.inventory = inventory;
        this.products = products;
    }

    @Transactional(readOnly = true)
    public CartResponse get(Long accountId) {
        Long userId = users.requireBuyer(accountId).getId();
        return carts.findByUserId(userId).map(this::response)
                .orElseGet(() -> new CartResponse(null, List.of(), BigDecimal.ZERO));
    }

    @Transactional
    public CartResponse add(Long accountId, Long variantId, JsonNode quantityNode) {
        int quantity = positiveQuantity(quantityNode);
        if (variantId == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Thiếu mã biến thể.");
        }
        Long userId = users.lockBuyer(accountId).getId();
        ProductVariant variant = variants.findById(variantId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Không tìm thấy biến thể."));
        Cart cart = carts.findByUserId(userId).orElseGet(() -> new Cart(userId));
        CartItem item = cart.getItems().stream()
                .filter(line -> variant.getId().equals(line.getVariant().getId()))
                .findFirst().orElse(null);
        long totalQuantity = (long) quantity + (item == null ? 0 : item.getQuantity());
        checkAvailability(variant, totalQuantity);
        if (item == null) {
            if (cart.getItems().size() >= MAX_LINES) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Giỏ hàng tối đa 100 dòng sản phẩm.");
            }
            cart.add(variant, quantity);
        } else {
            item.setQuantity((int) totalQuantity);
        }
        cart.touch();
        return response(carts.saveAndFlush(cart));
    }

    @Transactional
    public CartResponse update(Long accountId, long itemId, JsonNode quantityNode, Long variantId, Boolean selected) {
        int changes = (quantityNode == null ? 0 : 1) + (variantId == null ? 0 : 1) + (selected == null ? 0 : 1);
        if (changes != 1) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Chỉ gửi một trong các trường số lượng, biến thể hoặc trạng thái chọn.");
        }
        Cart cart = lockOwnedCart(accountId);
        CartItem item = ownedItem(cart, itemId);
        if (quantityNode != null) {
            int quantity = positiveQuantity(quantityNode);
            checkAvailability(item.getVariant(), quantity);
            item.setQuantity(quantity);
        } else if (variantId != null) {
            changeVariant(cart, item, variantId);
        } else {
            item.setSelected(selected);
        }
        cart.touch();
        return response(cart);
    }

    private void changeVariant(Cart cart, CartItem item, Long variantId) {
        if (variantId.equals(item.getVariant().getId())) return;
        ProductVariant replacement = variants.findById(variantId).orElseThrow(() ->
                new ResponseStatusException(HttpStatus.NOT_FOUND, "Không tìm thấy biến thể."));
        if (!item.getVariant().getProduct().getId().equals(replacement.getProduct().getId())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Kích cỡ phải thuộc cùng sản phẩm.");
        }

        CartItem existing = cart.getItems().stream()
                .filter(line -> variantId.equals(line.getVariant().getId()))
                .findFirst().orElse(null);
        long quantity = (long) item.getQuantity() + (existing == null ? 0 : existing.getQuantity());
        checkAvailability(replacement, quantity);
        if (existing == null) {
            item.setVariant(replacement);
        } else {
            existing.setQuantity((int) quantity);
            existing.setSelected(existing.isSelected() || item.isSelected());
            cart.getItems().remove(item);
        }
    }

    @Transactional
    public CartResponse remove(Long accountId, long itemId) {
        Cart cart = lockOwnedCart(accountId);
        cart.getItems().remove(ownedItem(cart, itemId));
        cart.touch();
        return response(cart);
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public void removePurchased(Long userId, Map<Long, Integer> quantities) {
        // OrderService holds the buyer's account lock for the checkout transaction.
        carts.findByUserId(userId).ifPresent(cart -> {
            var items = cart.getItems().iterator();
            while (items.hasNext()) {
                CartItem item = items.next();
                int purchased = quantities.getOrDefault(item.getVariant().getId(), 0);
                if (purchased == 0) continue;
                if (purchased >= item.getQuantity()) {
                    items.remove();
                } else {
                    item.setQuantity(item.getQuantity() - purchased);
                }
                cart.touch();
            }
        });
    }

    private Cart lockOwnedCart(Long accountId) {
        Long userId = users.lockBuyer(accountId).getId();
        return carts.findByUserId(userId).orElseThrow(CartService::missingItem);
    }

    private static CartItem ownedItem(Cart cart, long itemId) {
        return cart.getItems().stream().filter(item -> item.getId() == itemId)
                .findFirst().orElseThrow(CartService::missingItem);
    }

    private static ResponseStatusException missingItem() {
        return new ResponseStatusException(HttpStatus.NOT_FOUND, "Không tìm thấy dòng trong giỏ hàng.");
    }

    private static int positiveQuantity(JsonNode value) {
        if (value == null || !value.isIntegralNumber() || !value.canConvertToInt() || value.intValue() <= 0) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Số lượng phải là số nguyên dương.");
        }
        return value.intValue();
    }

    private void checkAvailability(ProductVariant variant, long quantity) {
        BigDecimal price = variant.onlinePrice();
        if (!variant.getProduct().isActive() || !products.hasOwner(variant.getProduct().getId())
                || !availableOnline(variant.getProduct()) || price == null || price.signum() < 0) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Biến thể hiện không thể đặt hàng.");
        }
        if (quantity > inventory.getStock(variant.getId())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Số lượng vượt tồn kho.");
        }
    }

    private CartResponse response(Cart cart) {
        List<CartLine> lines = cart.getItems().stream()
                .filter(item -> products.hasOwner(item.getVariant().getProduct().getId()))
                .map(item -> {
            ProductVariant variant = item.getVariant();
            SportProduct product = variant.getProduct();
            BigDecimal price = variant.onlinePrice();
            int stock = product.isActive() && availableOnline(product) && price != null && price.signum() >= 0
                    ? inventory.getStock(variant.getId()) : 0;
            BigDecimal lineTotal = price == null || price.signum() < 0
                    ? BigDecimal.ZERO : price.multiply(BigDecimal.valueOf(item.getQuantity()));
            return new CartLine(item.getId(), product.getId(), variant.getId(), product.getName(),
                    variant.getSizeLabel(), item.getQuantity(), price, stock, lineTotal,
                    product.getImageUrl(), item.isSelected());
        }).toList();
        BigDecimal total = lines.stream().map(CartLine::lineTotal).reduce(BigDecimal.ZERO, BigDecimal::add);
        return new CartResponse(cart.getId(), lines, total);
    }

    private static boolean availableOnline(SportProduct product) {
        String channel = product.getSalesChannel();
        return channel == null || "ONLINE".equals(channel) || "BOTH".equals(channel);
    }

    public record CartResponse(Long id, List<CartLine> items, BigDecimal totalAmount) {}
    public record CartLine(Long id, Long productId, Long variantId, String productName, String sizeLabel,
                           int quantity, BigDecimal unitPrice, int stock, BigDecimal lineTotal,
                           String imageUrl, boolean selected) {}
}
