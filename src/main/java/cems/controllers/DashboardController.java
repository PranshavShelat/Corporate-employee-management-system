package cems.controllers;

import cems.models.Role;
import cems.security.CemsUser;
import cems.services.DashboardService;
import cems.services.TeamService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;

@Controller
@RequiredArgsConstructor
public class DashboardController {
    private final DashboardService dashboards;
    private final TeamService team;

    @GetMapping("/")
    public String dashboard(@AuthenticationPrincipal CemsUser user, Model model) {
        if (user.getRole() == Role.ADMIN) {
            model.addAttribute("d", dashboards.forAdmin());
            return "admin/dashboard";
        }
        model.addAttribute("d", dashboards.forEmployee(user.getId()));
        if (user.getRole() == Role.MANAGER) {
            model.addAttribute("department", team.department(user.getId()));
            model.addAttribute("team", team.members(user.getId()));
            return "team/dashboard";
        }
        return "me/dashboard";
    }
}
