package com.twisty.loginsignup.controller;

import com.twisty.loginsignup.service.UserService;
import com.twisty.loginsignup.dto.SignupRequest;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
public class SignupController {

    private final UserService userService;

    public SignupController(UserService userService) {
        this.userService = userService;
    }

    @GetMapping("/signup")
    public String showSignupForm(Model model) {
        model.addAttribute("signupRequest", new SignupRequest());
        return "signup"; // templates/signup.html
    }

    @PostMapping("/signup")
    public String processSignup(@ModelAttribute("signupRequest") SignupRequest request,
                                RedirectAttributes redirectAttributes,
                                Model model) {
        try {
            userService.registerUser(request);
            redirectAttributes.addFlashAttribute("signupSuccess", "Account created. Please login.");
            return "redirect:/login";
        } catch (RuntimeException ex) {
            // show error on same page
            model.addAttribute("errorMessage", ex.getMessage());
            return "signup";
        }
    }
}
