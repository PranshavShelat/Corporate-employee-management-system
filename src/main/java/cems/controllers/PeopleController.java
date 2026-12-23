package cems.controllers;

import cems.dto.Views.Person;
import cems.forms.AssignProjectForm;
import cems.forms.NewPersonForm;
import cems.forms.PasswordForm;
import cems.forms.PersonForm;
import cems.services.DepartmentService;
import cems.services.EmployeeService;
import cems.services.ProjectService;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
@RequestMapping("/admin/people")
@RequiredArgsConstructor
public class PeopleController {
    private final EmployeeService employees;
    private final DepartmentService departments;
    private final ProjectService projects;

    @GetMapping
    public String list(Model model) {
        model.addAttribute("people", employees.roster());
        return "admin/people";
    }

    @GetMapping("/new")
    public String newPerson(@ModelAttribute("form") NewPersonForm form, Model model) {
        model.addAttribute("departments", departments.list());
        return "admin/person-new";
    }

    @PostMapping
    public String create(@Valid @ModelAttribute("form") NewPersonForm form, BindingResult result, HttpServletResponse response,
                         Model model, RedirectAttributes flash) {
        // With the name or role wrong the service isn't asked to create anyone, so ask it what else is wrong, to show it all at once.
        if (result.hasErrors()) FormErrors.reject(result, employees.newPersonProblems(form.getUsername(), form.getPassword(), form.getRole()));
        if (FormErrors.failed(result, response, () -> employees.create(form.getName(), form.getUsername(), form.getPassword(),
                form.getRole(), form.getDepartmentId()))) return newPerson(form, model);
        flash.addFlashAttribute("notice", form.getName().trim() + " can now sign in.");
        return "redirect:/admin/people";
    }

    @GetMapping("/{id}")
    public String person(@PathVariable Long id, Model model) {
        Person person = employees.get(id);
        if (!model.containsAttribute("form")) {
            PersonForm form = new PersonForm();
            form.setName(person.name());
            form.setUsername(person.username());
            form.setDepartmentId(person.department() == null ? null : person.department().id());
            model.addAttribute("form", form);
        }
        if (!model.containsAttribute("passwordForm")) model.addAttribute("passwordForm", new PasswordForm());
        model.addAttribute("person", person);
        model.addAttribute("departments", departments.list());
        model.addAttribute("otherProjects", projects.list().stream()
                .filter(p -> person.projects().stream().noneMatch(mine -> mine.id().equals(p.id()))).toList());
        return "admin/person";
    }

    @PostMapping("/{id}")
    public String update(@PathVariable Long id, @Valid @ModelAttribute("form") PersonForm form, BindingResult result,
                         HttpServletResponse response, Model model, RedirectAttributes flash) {
        if (FormErrors.failed(result, response, () -> employees.update(id, form.getName(), form.getUsername(), form.getDepartmentId())))
            return person(id, model);
        flash.addFlashAttribute("notice", "Details saved.");
        return "redirect:/admin/people/" + id;
    }

    @PostMapping("/{id}/password")
    public String resetPassword(@PathVariable Long id, @ModelAttribute("passwordForm") PasswordForm form, BindingResult result,
                                HttpServletResponse response, Model model, RedirectAttributes flash) {
        if (FormErrors.failed(result, response, () -> employees.resetPassword(id, form.getNewPassword()))) return person(id, model);
        flash.addFlashAttribute("notice", "Password reset. Any open sessions were signed out.");
        return "redirect:/admin/people/" + id;
    }

    @PostMapping("/{id}/projects")
    public String assign(@PathVariable Long id, @Valid @ModelAttribute("assignForm") AssignProjectForm form, BindingResult result,
                         HttpServletResponse response, Model model) {
        if (FormErrors.failed(result, response, () -> employees.assignProject(id, form.getProjectId()))) {
            FieldError error = result.getFieldError("projectId");
            model.addAttribute("projectError", error == null || error.isBindingFailure() ? "Choose a project." : error.getDefaultMessage());
            return person(id, model);
        }
        return "redirect:/admin/people/" + id;
    }

    /** After a mistake the page is shown at the address the form posted to; opening that address again lands on the person. */
    @GetMapping({"/{id}/password", "/{id}/projects"})
    public String backToPerson(@PathVariable Long id) {
        return "redirect:/admin/people/" + id;
    }

    @PostMapping("/{id}/projects/{projectId}/remove")
    public String unassign(@PathVariable Long id, @PathVariable Long projectId) {
        employees.unassignProject(id, projectId);
        return "redirect:/admin/people/" + id;
    }

    @PostMapping("/{id}/delete")
    public String delete(@PathVariable Long id, RedirectAttributes flash) {
        String name = employees.get(id).name();
        employees.delete(id);
        flash.addFlashAttribute("notice", name + " was deleted.");
        return "redirect:/admin/people";
    }
}
