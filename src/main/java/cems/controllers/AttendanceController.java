package cems.controllers;

import cems.forms.CloseShiftForm;
import cems.security.CemsUser;
import cems.services.AttendanceService;
import cems.services.Dates;
import cems.services.RuleViolation;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.time.LocalDate;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;

@Controller
@RequiredArgsConstructor
public class AttendanceController {
    private final AttendanceService attendance;

    @GetMapping("/admin/attendance")
    public String log(Model model) {
        model.addAttribute("records", attendance.log());
        return "admin/attendance";
    }

    @PostMapping("/admin/attendance/{id}/close")
    public String close(@PathVariable Long id, @Valid @ModelAttribute("closeForm") CloseShiftForm form, BindingResult result,
                        HttpServletResponse response, Model model, RedirectAttributes flash) {
        AtomicBoolean changed = new AtomicBoolean();
        if (FormErrors.failed(result, response, () -> changed.set(attendance.closeShift(id, form.getLeftOn(), form.getTimeOut())))) {
            FieldError dayError = result.getFieldError("leftOn"), error = result.getFieldError("timeOut");
            model.addAttribute("closing", id);
            model.addAttribute("closeField", dayError != null ? "leftOn" : "timeOut");
            model.addAttribute("closeError", dayError != null ? "Enter the day they left."
                    : error == null || error.isBindingFailure() ? "Enter the time they left, such as 17:30." : error.getDefaultMessage());
            return log(model);
        }
        flash.addFlashAttribute("notice", changed.get() ? "Shift closed." : "That shift was already closed. Nothing changed.");
        return "redirect:/admin/attendance";
    }

    /** A refresh after a mistake lands back on the list. */
    @GetMapping("/admin/attendance/{id}/close")
    public String closePage() {
        return "redirect:/admin/attendance";
    }

    @GetMapping("/me/attendance")
    public String mine(@AuthenticationPrincipal CemsUser user, Model model) {
        model.addAttribute("today", attendance.today(user.getId()));
        model.addAttribute("records", attendance.history(user.getId()));
        return "me/attendance";
    }

    @PostMapping("/me/attendance/clock-in")
    public String clockIn(@AuthenticationPrincipal CemsUser user, RedirectAttributes flash) {
        String notice;
        try {
            notice = attendance.clockIn(user.getId()) ? "Clocked in." : "You already clocked in today.";
        } catch (RuleViolation e) {
            notice = e.getMessage();
        }
        flash.addFlashAttribute("notice", notice);
        return "redirect:/";
    }

    @PostMapping("/me/attendance/clock-out")
    public String clockOut(@AuthenticationPrincipal CemsUser user, RedirectAttributes flash) {
        String notice;
        try {
            LocalDate day = attendance.clockOut(user.getId());
            notice = day == null ? "There is no open shift to clock out of."
                    : day.equals(LocalDate.now()) ? "Clocked out." : "Clocked out of your shift from " + Dates.day(day) + ". You can clock in for today now.";
        } catch (RuleViolation e) {
            notice = e.getMessage();
        }
        flash.addFlashAttribute("notice", notice);
        return "redirect:/";
    }

    /** The person says when they left a shift they forgot to clock out of on an earlier day. */
    @PostMapping("/me/attendance/close-open")
    public String closeOpen(@AuthenticationPrincipal CemsUser user, @Valid @ModelAttribute("closeForm") CloseShiftForm form, BindingResult result,
                            HttpServletResponse response, Model model, RedirectAttributes flash) {
        AtomicReference<LocalDate> day = new AtomicReference<>();
        if (FormErrors.failed(result, response, () -> day.set(attendance.closeOwnOpenShift(user.getId(), form.getLeftOn(), form.getTimeOut())))) {
            FieldError dayError = result.getFieldError("leftOn"), error = result.getFieldError("timeOut");
            model.addAttribute("shiftField", dayError != null ? "leftOn" : "timeOut");
            model.addAttribute("shiftError", dayError != null ? "Enter the day you left."
                    : error == null || error.isBindingFailure() || "NotNull".equals(error.getCode()) ? "Enter the time you left, such as 17:30." : error.getDefaultMessage());
            return mine(user, model);
        }
        flash.addFlashAttribute("notice", day.get() == null ? "There is no earlier shift left open." : "Closed your shift from " + Dates.day(day.get()) + ". You can clock in for today now.");
        return "redirect:/";
    }

    /** A refresh after a mistake lands back on the page. */
    @GetMapping("/me/attendance/close-open")
    public String closeOpenPage() {
        return "redirect:/me/attendance";
    }
}
