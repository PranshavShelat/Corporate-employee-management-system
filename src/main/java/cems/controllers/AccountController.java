package cems.controllers;

import cems.forms.PasswordForm;
import cems.security.CemsUser;
import cems.services.AccountService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
@RequestMapping("/account/password")
@RequiredArgsConstructor
public class AccountController {
    private final AccountService accounts;

    @GetMapping
    public String form(@ModelAttribute("form") PasswordForm form) {
        return "account/password";
    }

    @PostMapping
    public String change(@AuthenticationPrincipal CemsUser user, @ModelAttribute("form") PasswordForm form, BindingResult result,
                         HttpServletRequest request, HttpServletResponse response, RedirectAttributes flash) {
        if (FormErrors.failed(result, response, () -> accounts.changePassword(user.getId(), form.getCurrentPassword(),
                form.getNewPassword(), form.getConfirmPassword(), request.getSession().getId()))) return "account/password";
        flash.addFlashAttribute("notice", "Password changed. Other devices were signed out.");
        return "redirect:/account/password";
    }
}
