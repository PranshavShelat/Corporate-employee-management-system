package cems.controllers;

import cems.forms.DepartmentForm;
import cems.services.DepartmentService;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
@RequestMapping("/admin/departments")
@RequiredArgsConstructor
public class DepartmentController {
    private final DepartmentService departments;

    @GetMapping
    public String list(@ModelAttribute("form") DepartmentForm form, Model model) {
        model.addAttribute("departments", departments.list());
        return "admin/departments";
    }

    @PostMapping
    public String create(@Valid @ModelAttribute("form") DepartmentForm form, BindingResult result, HttpServletResponse response,
                         Model model, RedirectAttributes flash) {
        if (FormErrors.failed(result, response, () -> departments.create(form.getName(), form.getLocation()))) return list(form, model);
        flash.addFlashAttribute("notice", form.getName().trim() + " was added.");
        return "redirect:/admin/departments";
    }

    @GetMapping("/{id}")
    public String department(@PathVariable Long id, Model model) {
        model.addAttribute("department", departments.get(id));
        return "admin/department";
    }

    @PostMapping("/{id}/delete")
    public String delete(@PathVariable Long id, RedirectAttributes flash) {
        String name = departments.get(id).name();
        departments.delete(id);
        flash.addFlashAttribute("notice", name + " was deleted.");
        return "redirect:/admin/departments";
    }
}
