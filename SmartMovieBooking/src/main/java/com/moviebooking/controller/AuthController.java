package com.moviebooking.controller;

import com.moviebooking.service.AuthService;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;

/**
 * Registration, login, change-password and shared error pages.
 */
@Controller
public class AuthController {

    private final AuthService authService;

    public AuthController(AuthService authService) {
        this.authService = authService;
    }

    // ---------------------------------------------------------------- register

    @GetMapping("/register")
    public String registerPage(Model model,
                               @RequestParam(required = false) String error,
                               @RequestParam(required = false) String registered) {
        model.addAttribute("error", error);
        model.addAttribute("registered", registered != null);
        return "auth/register";
    }

    @PostMapping("/register")
    public String register(@RequestParam String name,
                           @RequestParam String email,
                           @RequestParam String password,
                           @RequestParam("confirmPassword") String confirmPassword,
                           Model model) {
        try {
            authService.register(name, email, password, confirmPassword);
            return "redirect:/login?registered";
        } catch (Exception e) {
            model.addAttribute("error", e.getMessage());
            model.addAttribute("prefillName", name);
            model.addAttribute("prefillEmail", email);
            return "auth/register";
        }
    }

    // ---------------------------------------------------------------- login

    @GetMapping("/login")
    public String loginPage(Model model,
                            @RequestParam(required = false) String error,
                            @RequestParam(required = false) String logout,
                            @RequestParam(required = false) String registered,
                            @RequestParam(required = false) String denied) {
        model.addAttribute("error", error);
        model.addAttribute("logout", logout);
        model.addAttribute("registered", registered);
        model.addAttribute("denied", denied);
        return "auth/login";
    }

    // -------------------------------------------------------- change password

    @GetMapping("/change-password")
    public String changePasswordPage() {
        return "auth/change-password";
    }

    @PostMapping("/change-password")
    public String changePassword(Authentication authentication,
                                 @RequestParam String currentPassword,
                                 @RequestParam String newPassword,
                                 @RequestParam String confirmPassword,
                                 Model model) {
        try {
            authService.changePassword(java.util.Objects.requireNonNull(authentication.getName()),
                    currentPassword, newPassword, confirmPassword);
            model.addAttribute("success", "Password changed successfully.");
        } catch (Exception e) {
            model.addAttribute("error", e.getMessage());
        }
        return "auth/change-password";
    }

    // ---------------------------------------------------------------- error

    @GetMapping("/error")
    public String errorPage(Model model,
                            @RequestParam(required = false) String message) {
        model.addAttribute("message", message == null || message.isBlank()
                ? "Something went wrong. Please try again." : message);
        return "error";
    }
}
