package cems.controllers;

import cems.forms.LeaveForm;
import cems.models.LeaveStatus;
import cems.security.CemsUser;
import cems.services.DashboardService;
import cems.services.LeaveService;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
@RequiredArgsConstructor
public class LeaveController {
    private final LeaveService leave;
    private final DashboardService dashboards;

    @GetMapping("/admin/leave")
    public String requests(Model model) {
        model.addAttribute("pending", leave.pending());
        model.addAttribute("decided", leave.decided());
        return "admin/leave";
    }

    @PostMapping("/admin/leave/{id}/decision")
    public String decide(@PathVariable Long id, @RequestParam LeaveStatus decision, RedirectAttributes flash) {
        if (decision != LeaveStatus.APPROVED && decision != LeaveStatus.REJECTED) throw new ResponseStatusException(HttpStatus.BAD_REQUEST);
        boolean changed = leave.decide(id, decision);
        flash.addFlashAttribute("notice", !changed ? "That request had already been decided. Nothing changed."
                : decision == LeaveStatus.APPROVED ? "Leave approved." : "Leave rejected. The days went back to the balance.");
        return "redirect:/admin/leave";
    }

    @GetMapping("/me/leave")
    public String mine(@AuthenticationPrincipal CemsUser user, @ModelAttribute("form") LeaveForm form, Model model) {
        model.addAttribute("balance", dashboards.forEmployee(user.getId()).person().leaveBalance());
        model.addAttribute("requests", leave.history(user.getId()));
        return "me/leave";
    }

    @PostMapping("/me/leave/{id}/cancel")
    public String cancel(@AuthenticationPrincipal CemsUser user, @PathVariable Long id, RedirectAttributes flash) {
        flash.addFlashAttribute("notice", leave.cancel(user.getId(), id) ? "Leave cancelled. The days went back to your balance."
                : "That request had already been decided. Nothing changed.");
        return "redirect:/me/leave";
    }

    @PostMapping("/me/leave")
    public String apply(@AuthenticationPrincipal CemsUser user, @Valid @ModelAttribute("form") LeaveForm form, BindingResult result,
                        HttpServletResponse response, Model model, RedirectAttributes flash) {
        if (FormErrors.failed(result, response, () -> leave.apply(user.getId(), form.getReason(), form.getStartDate(), form.getEndDate())))
            return mine(user, form, model);
        flash.addFlashAttribute("notice", "Leave requested. It is waiting for a decision.");
        return "redirect:/me/leave";
    }
}
