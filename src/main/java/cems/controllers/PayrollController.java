package cems.controllers;

import cems.dto.Views.Slip;
import cems.forms.PayrollForm;
import cems.security.CemsUser;
import cems.services.EmployeeService;
import cems.services.PayrollService;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.WebDataBinder;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.InitBinder;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.beans.PropertyEditorSupport;
import java.math.BigDecimal;

@Controller
@RequiredArgsConstructor
public class PayrollController {
    private final PayrollService payroll;
    private final EmployeeService employees;

    /** Plain amounts only, such as 2500 or 2500.50: "1e3" and the like are refused rather than read as 1000. */
    @InitBinder("form")
    void plainAmounts(WebDataBinder binder) {
        binder.registerCustomEditor(BigDecimal.class, "basicPay", new PropertyEditorSupport() {
            @Override
            public void setAsText(String text) {
                String value = text == null ? "" : text.strip();
                if (value.isEmpty()) setValue(null);
                else if (value.matches("-?\\d+(\\.\\d+)?")) setValue(new BigDecimal(value));
                else throw new IllegalArgumentException("Not a plain amount");
            }
        });
    }

    @GetMapping("/admin/payroll")
    public String payroll(@ModelAttribute("form") PayrollForm form, Model model) {
        model.addAttribute("people", employees.roster());
        model.addAttribute("slips", payroll.all());
        return "admin/payroll";
    }

    @PostMapping("/admin/payroll")
    public String generate(@Valid @ModelAttribute("form") PayrollForm form, BindingResult result, HttpServletResponse response,
                           Model model, RedirectAttributes flash) {
        if (FormErrors.failed(result, response, () -> {
            Slip slip = payroll.generate(form.getEmployeeId(), form.getBasicPay());
            flash.addFlashAttribute("notice", "Payslip issued to " + slip.employee().name() + ".");
        })) return payroll(form, model);
        return "redirect:/admin/payroll";
    }

    @GetMapping("/me/payslips")
    public String mine(@AuthenticationPrincipal CemsUser user, Model model) {
        model.addAttribute("slips", payroll.of(user.getId()));
        return "me/payslips";
    }
}
