package com.moviebooking.controller;

import com.moviebooking.model.User;
import com.moviebooking.service.AuthService;
import com.moviebooking.service.FoodService;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

/**
 * Customer food menu browsing, cart checkout and order status.
 */
@Controller
public class FoodController {

    private final FoodService foodService;
    private final AuthService authService;

    public FoodController(FoodService foodService, AuthService authService) {
        this.foodService = foodService;
        this.authService = authService;
    }

    @GetMapping("/food/menu")
    public String menu(Authentication authentication, Model model,
                       @RequestParam(required = false) String category,
                       @RequestParam(required = false, name = "ordered") String ordered) {
        populateMenuModel(authentication, model, category, ordered);
        return "customer/food-menu";
    }

    @PostMapping("/food/order")
    public String placeOrder(Authentication authentication,
                            @RequestParam String orderSpec,
                            RedirectAttributes redirect) {
        User user = authService.findByEmail(java.util.Objects.requireNonNull(authentication.getName()));
        foodService.placeOrder(user, foodService.parseOrderSpec(orderSpec));
        redirect.addFlashAttribute("message", "Food order placed successfully.");
        return "redirect:/food/orders?ordered";
    }

    @GetMapping("/food/orders")
    public String myOrders(Authentication authentication, Model model,
                           @RequestParam(required = false) String category,
                           @RequestParam(required = false, name = "ordered") String ordered) {
        populateMenuModel(authentication, model, category, ordered);
        return "customer/food-menu";
    }

    private void populateMenuModel(Authentication authentication, Model model, String category, String ordered) {
        model.addAttribute("items", category == null || category.isBlank()
                ? foodService.menu()
                : foodService.menu().stream()
                        .filter(i -> category.equalsIgnoreCase(i.getCategory())).toList());
        model.addAttribute("categories", foodService.categories());
        model.addAttribute("imageOf", foodService);
        model.addAttribute("selectedCategory", category == null ? "" : category);
        model.addAttribute("ordered", ordered != null);
        if (authentication != null && !(authentication instanceof AnonymousAuthenticationToken)) {
            User user = authService.findByEmail(java.util.Objects.requireNonNull(authentication.getName()));
            model.addAttribute("orders", foodService.myOrders(user.getId()));
        }
    }
}
