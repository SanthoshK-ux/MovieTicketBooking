package com.moviebooking.service;

import com.moviebooking.model.FoodItem;
import com.moviebooking.model.FoodOrder;
import com.moviebooking.model.FoodOrderItem;
import com.moviebooking.model.FoodOrderStatus;
import com.moviebooking.repository.FoodOrderRepository;
import com.moviebooking.repository.FoodRepository;
import org.springframework.lang.NonNull;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.math.BigDecimal;
import java.util.*;

@Service
public class FoodService {

    public static final String DEFAULT_IMAGE = "/images/food/default.svg";

    private final FoodRepository foodRepository;
    private final FoodOrderRepository foodOrderRepository;
    private final FileStorageService fileStorage;

    public FoodService(FoodRepository foodRepository,
                       FoodOrderRepository foodOrderRepository,
                       FileStorageService fileStorage) {
        this.foodRepository = foodRepository;
        this.foodOrderRepository = foodOrderRepository;
        this.fileStorage = fileStorage;
    }

    public List<FoodItem> menu() {
        return foodRepository.findAllByOrderByNameAsc();
    }

    public List<String> categories() {
        List<String> categories = new ArrayList<>();
        menu().forEach(i -> {
            if (i.getCategory() != null && !categories.contains(i.getCategory())) {
                categories.add(i.getCategory());
            }
        });
        return categories;
    }

    public String imageOf(FoodItem item) {
        return item.getImageUrl() == null || item.getImageUrl().isBlank()
                ? DEFAULT_IMAGE : item.getImageUrl();
    }

    @Transactional
    public FoodItem save(Long id, String name, String description, String category,
                         BigDecimal price, MultipartFile imageFile) {
        if (name == null || name.isBlank()) {
            throw new IllegalArgumentException("Food item name is required.");
        }
        if (price == null || price.signum() <= 0) {
            throw new IllegalArgumentException("Price must be greater than zero.");
        }
        FoodItem item = id == null ? new FoodItem() : foodRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Food item not found."));
        item.setName(name.trim());
        item.setDescription(description);
        item.setCategory(category == null || category.isBlank() ? "Snacks" : category);
        item.setPrice(price);
        item.setImageUrl(fileStorage.storeImage(imageFile, "food", item.getImageUrl()));
        return foodRepository.save(item);
    }

    @Transactional
    public void delete(@NonNull Long id) {
        if (foodOrderRepository.existsOrderItemForFood(id)) {
            throw new IllegalStateException("Cannot delete this food item because it is part of existing food orders.");
        }
        foodRepository.deleteById(id);
    }

    /** Parses an order spec like "3:2;5:1" (foodItemId:quantity) into a map. */
    public Map<Long, Integer> parseOrderSpec(String orderSpec) {
        Map<Long, Integer> quantities = new LinkedHashMap<>();
        if (orderSpec == null || orderSpec.isBlank()) {
            return quantities;
        }
        for (String part : orderSpec.split(";")) {
            String[] kv = part.split(":");
            if (kv.length == 2) {
                try {
                    long foodItemId = Long.parseLong(kv[0].trim());
                    int qty = Integer.parseInt(kv[1].trim());
                    if (qty > 0) {
                        quantities.merge(foodItemId, qty, (current, increment) -> current + increment);
                    }
                } catch (NumberFormatException ignored) {
                    // skip malformed fragments
                }
            }
        }
        return quantities;
    }

    @Transactional
    public FoodOrder placeOrder(com.moviebooking.model.User user, Map<Long, Integer> quantities) {
        if (quantities == null || quantities.isEmpty()) {
            throw new IllegalArgumentException("Your cart is empty.");
        }
        FoodOrder order = new FoodOrder(user);
        BigDecimal total = BigDecimal.ZERO;
        for (Map.Entry<Long, Integer> entry : quantities.entrySet()) {
            Long foodItemId = Objects.requireNonNull(entry.getKey(), "Food item ID is required.");
            FoodItem item = foodRepository.findById(foodItemId)
                    .orElseThrow(() -> new IllegalArgumentException("Food item not found."));
            int qty = entry.getValue();
            order.addItem(new FoodOrderItem(item, qty, item.getPrice()));
            total = total.add(item.getPrice().multiply(BigDecimal.valueOf(qty)));
        }
        order.setTotalAmount(total);
        return foodOrderRepository.save(order);
    }

    public List<FoodOrder> myOrders(Long userId) {
        return foodOrderRepository.findByUserIdOrderByOrderTimeDesc(userId);
    }

    public List<FoodOrder> recentOrders() {
        return foodOrderRepository.findTop6ByOrderByOrderTimeDesc();
    }

    public List<FoodOrder> allOrders() {
        return foodOrderRepository.findAllByOrderByOrderTimeDesc();
    }

    public long totalOrders() {
        return foodOrderRepository.count();
    }

    @Transactional
    public void updateStatus(@NonNull Long orderId, FoodOrderStatus status) {
        FoodOrder order = foodOrderRepository.findById(orderId)
                .orElseThrow(() -> new IllegalArgumentException("Food order not found."));
        order.setStatus(status == null ? FoodOrderStatus.PLACED : status);
        foodOrderRepository.save(order);
    }
}
