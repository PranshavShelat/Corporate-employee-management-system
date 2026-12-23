package cems.controllers;

import cems.dto.Views.ProjectDetail;
import cems.forms.ProgressForm;
import cems.forms.ProjectForm;
import cems.security.CemsUser;
import cems.services.ProjectService;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
@RequiredArgsConstructor
public class ProjectController {
    private final ProjectService projects;

    // ---- administrator ----

    @GetMapping("/admin/projects")
    public String list(@ModelAttribute("form") ProjectForm form, Model model) {
        model.addAttribute("projects", projects.list());
        return "admin/projects";
    }

    @PostMapping("/admin/projects")
    public String create(@Valid @ModelAttribute("form") ProjectForm form, BindingResult result, HttpServletResponse response,
                         Model model, RedirectAttributes flash) {
        if (FormErrors.failed(result, response, () -> projects.create(form.getTitle()))) return list(form, model);
        flash.addFlashAttribute("notice", form.getTitle().trim() + " was added.");
        return "redirect:/admin/projects";
    }

    @GetMapping("/admin/projects/{id}")
    public String project(@PathVariable Long id, Model model) {
        ProjectDetail project = projects.get(id);
        if (!model.containsAttribute("form")) {
            ProjectForm form = new ProjectForm();
            form.setTitle(project.title());
            model.addAttribute("form", form);
        }
        model.addAttribute("project", project);
        return "admin/project";
    }

    @PostMapping("/admin/projects/{id}/rename")
    public String rename(@PathVariable Long id, @Valid @ModelAttribute("form") ProjectForm form, BindingResult result,
                         HttpServletResponse response, Model model, RedirectAttributes flash) {
        if (FormErrors.failed(result, response, () -> projects.rename(id, form.getTitle()))) return project(id, model);
        flash.addFlashAttribute("notice", "Title saved.");
        return "redirect:/admin/projects/" + id;
    }

    /** After a mistake the page is shown at the address the form posted to; opening that address again lands on the project. */
    @GetMapping("/admin/projects/{id}/rename")
    public String backToProject(@PathVariable Long id) {
        return "redirect:/admin/projects/" + id;
    }

    @PostMapping("/admin/projects/{id}/clone")
    public String copy(@PathVariable Long id, RedirectAttributes flash) {
        Long copyId = projects.copy(id);
        flash.addFlashAttribute("notice", "This is the copy. It starts at 0% with nobody assigned.");
        return "redirect:/admin/projects/" + copyId;
    }

    @PostMapping("/admin/projects/{id}/delete")
    public String delete(@PathVariable Long id, RedirectAttributes flash) {
        String title = projects.get(id).title();
        projects.delete(id);
        flash.addFlashAttribute("notice", title + " was deleted.");
        return "redirect:/admin/projects";
    }

    // ---- employee and manager: own projects only ----

    @GetMapping("/me/projects")
    public String mine(@AuthenticationPrincipal CemsUser user, Model model) {
        model.addAttribute("projects", projects.assignedTo(user.getId()));
        return "me/projects";
    }

    @PostMapping("/me/projects/{id}/progress")
    public String progress(@AuthenticationPrincipal CemsUser user, @PathVariable Long id, @Valid @ModelAttribute("form") ProgressForm form,
                           BindingResult result, HttpServletResponse response, Model model, RedirectAttributes flash) {
        if (FormErrors.failed(result, response, () -> projects.updateProgress(user.getId(), id, form.getProgress()))) {
            model.addAttribute("editing", id);
            return mine(user, model);
        }
        flash.addFlashAttribute("notice", "Progress saved.");
        return "redirect:/me/projects";
    }

    /** Opening the address a progress form posted to lands on My projects. */
    @GetMapping("/me/projects/{id}/progress")
    public String backToMine() {
        return "redirect:/me/projects";
    }
}
