package cems.controllers;

import cems.security.CemsUser;
import cems.services.TeamService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;

@Controller
@RequestMapping("/team")
@RequiredArgsConstructor
public class TeamController {
    private final TeamService team;

    @GetMapping
    public String list(@AuthenticationPrincipal CemsUser user, Model model) {
        model.addAttribute("department", team.department(user.getId()));
        model.addAttribute("team", team.members(user.getId()));
        return "team/list";
    }

    @GetMapping("/{id}")
    public String member(@AuthenticationPrincipal CemsUser user, @PathVariable Long id, Model model) {
        model.addAttribute("m", team.member(user.getId(), id));
        return "team/member";
    }
}
