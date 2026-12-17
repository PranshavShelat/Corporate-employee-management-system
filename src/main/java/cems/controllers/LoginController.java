package cems.controllers;

import cems.security.CemsUser;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;

/** Shows the sign-in page. Spring Security handles POST /login and POST /logout. */
@Controller
public class LoginController {
    @GetMapping("/login")
    public String login(@AuthenticationPrincipal CemsUser user) {
        return user == null ? "login" : "redirect:/";
    }
}
