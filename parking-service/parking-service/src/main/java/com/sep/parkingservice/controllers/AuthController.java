package com.sep.parkingservice.controllers;

import com.sep.parkingservice.dto.requests.RegisterRequest;
import com.sep.parkingservice.services.UserService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.server.ResponseStatusException;

@Controller
@RequiredArgsConstructor
public class AuthController {

    private final UserService userService;

    @GetMapping("/login")
    public String login() {
        return "login";
    }

    @GetMapping("/register")
    public String registerForm() {
        return "register";
    }

    @PostMapping("/register")
    public String register(@Valid RegisterRequest request, BindingResult bindingResult, Model model) {
        model.addAttribute("email", request.email());
        model.addAttribute("fullName", request.fullName());
        if (bindingResult.hasErrors()) {
            model.addAttribute("error", "Please enter a valid email, your name and a password of at least 8 characters.");
            return "register";
        }
        try {
            userService.register(request);
        } catch (ResponseStatusException e) {
            model.addAttribute("error", e.getReason());
            return "register";
        }
        return "redirect:/login?registered";
    }
}