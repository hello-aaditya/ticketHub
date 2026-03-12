package com.ticketbooking.controller;

import com.ticketbooking.dto.OtpVerifyDto;
import com.ticketbooking.dto.UserSignupDto;
import com.ticketbooking.entity.User;
import com.ticketbooking.exception.OtpExpiredException;
import com.ticketbooking.service.OtpService;
import com.ticketbooking.service.UserService;
import jakarta.validation.Valid;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
public class AuthController {

    private final UserService userService;
    private final OtpService otpService;

    public AuthController(UserService userService, OtpService otpService) {
        this.userService = userService;
        this.otpService = otpService;
    }

    @GetMapping("/signup")
    public String showSignupForm(Model model) {
        model.addAttribute("signupData", new UserSignupDto());
        return "signup";
    }

    @PostMapping("/signup")
    public String handleSignup(@Valid @ModelAttribute("signupData") UserSignupDto signupData,
            BindingResult errors,
            RedirectAttributes flash) {
        if (errors.hasErrors()) {
            return "signup";
        }

        try {
            userService.registerNewUser(signupData);
            flash.addFlashAttribute("successMessage", "Account created! Please log in and verify your OTP.");
            return "redirect:/login";
        } catch (IllegalArgumentException ex) {
            errors.rejectValue(null, "error", ex.getMessage());
            return "signup";
        }
    }

    @GetMapping("/login")
    public String showLoginForm() {
        return "login";
    }

    @GetMapping("/otp-verify")
    public String showOtpForm(Model model) {
        model.addAttribute("otpForm", new OtpVerifyDto());
        return "otp-verify";
    }

    @PostMapping("/otp-verify")
    public String handleOtpVerification(@Valid @ModelAttribute("otpForm") OtpVerifyDto otpForm,
            BindingResult errors,
            @AuthenticationPrincipal UserDetails principal,
            RedirectAttributes flash) {
        if (errors.hasErrors()) {
            return "otp-verify";
        }

        User currentUser = userService.findByEmail(principal.getUsername());

        try {
            otpService.verifyOtp(currentUser, otpForm.getOtpCode());
            userService.markOtpVerified(currentUser);
            flash.addFlashAttribute("successMessage", "Email verified successfully! Welcome.");
            return "redirect:/events";
        } catch (OtpExpiredException | IllegalArgumentException ex) {
            errors.rejectValue("otpCode", "error", ex.getMessage());
            return "otp-verify";
        }
    }

    @PostMapping("/resend-otp")
    public String resendOtp(@AuthenticationPrincipal UserDetails principal,
            RedirectAttributes flash) {
        User currentUser = userService.findByEmail(principal.getUsername());
        otpService.generateAndSendOtp(currentUser);
        flash.addFlashAttribute("successMessage", "A new OTP has been sent to your email.");
        return "redirect:/otp-verify";
    }

    @GetMapping("/403")
    public String accessDenied() {
        return "error/403";
    }
}
