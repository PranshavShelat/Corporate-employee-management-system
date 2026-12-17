package cems.controllers;

import cems.security.CemsUser;
import cems.services.AttendanceService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
@RequiredArgsConstructor
public class AttendanceController {
    private final AttendanceService attendance;

    @GetMapping("/admin/attendance")
    public String log(Model model) {
        model.addAttribute("records", attendance.log());
        return "admin/attendance";
    }

    @GetMapping("/me/attendance")
    public String mine(@AuthenticationPrincipal CemsUser user, Model model) {
        model.addAttribute("today", attendance.today(user.getId()));
        model.addAttribute("records", attendance.history(user.getId()));
        return "me/attendance";
    }

    @PostMapping("/me/attendance/clock-in")
    public String clockIn(@AuthenticationPrincipal CemsUser user, RedirectAttributes flash) {
        flash.addFlashAttribute("notice", attendance.clockIn(user.getId()) ? "Clocked in." : "You already clocked in today.");
        return "redirect:/";
    }

    @PostMapping("/me/attendance/clock-out")
    public String clockOut(@AuthenticationPrincipal CemsUser user, RedirectAttributes flash) {
        flash.addFlashAttribute("notice", attendance.clockOut(user.getId()) ? "Clocked out." : "There is no open shift to clock out of.");
        return "redirect:/";
    }
}
