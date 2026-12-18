package cems.controllers;

import cems.security.CemsUser;
import cems.security.SecurityConfig;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;

/** Shows the sign-in page. Spring Security handles POST /login and POST /logout. */
@Controller
public class LoginController {
    @GetMapping("/login")
    public String login(@AuthenticationPrincipal CemsUser user, HttpServletRequest request, Model model) {
        if (user != null) return "redirect:/";
        HttpSession session = request.getSession(false);
        if (session != null) {
            Object typed = session.getAttribute(SecurityConfig.LAST_USERNAME);
            session.removeAttribute(SecurityConfig.LAST_USERNAME);
            if (typed != null && request.getParameter("error") != null) model.addAttribute("lastUsername", typed);
        }
        return "login";
    }
}
