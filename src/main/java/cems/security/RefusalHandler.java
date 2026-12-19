package cems.security;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Lazy;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.access.AccessDeniedHandler;
import org.springframework.security.web.access.AccessDeniedHandlerImpl;
import org.springframework.security.web.csrf.CsrfException;
import org.springframework.security.web.util.matcher.AntPathRequestMatcher;
import org.springframework.security.web.util.matcher.RequestMatcher;
import org.springframework.stereotype.Component;
import org.springframework.util.unit.DataSize;
import org.springframework.web.servlet.HandlerMapping;
import org.springframework.web.util.ServletRequestPathUtils;

import java.io.IOException;
import java.util.List;
import java.util.stream.Stream;

/**
 * Chooses the status of a refused request. It never lets a request through; it only says more precisely why it stopped.
 * <ul>
 * <li>A form larger than the server accepts loses all its fields, the CSRF token included: 413, "too large".</li>
 * <li>A signed-in person asking for an address that no page has, outside the role areas: 404, "not found".
 *     Inside /admin, /team and /me the answer stays 403 for anyone without the role, so it doesn't tell them which
 *     addresses exist there. An address that does have a page but no access rule also stays 403.</li>
 * <li>Everything else, and everyone not signed in: 403, as before.</li>
 * </ul>
 */
@Component
public class RefusalHandler implements AccessDeniedHandler {
    private static final List<RequestMatcher> ROLE_AREAS = Stream.of(SecurityConfig.ADMIN_AREA, SecurityConfig.TEAM_AREA, SecurityConfig.OWN_AREA)
            .<RequestMatcher>map(AntPathRequestMatcher::antMatcher).toList();
    private final AccessDeniedHandler forbidden = new AccessDeniedHandlerImpl();
    private final HandlerMapping pages;
    private final long maxFormBytes;

    RefusalHandler(@Lazy @Qualifier("requestMappingHandlerMapping") HandlerMapping pages,
                   @Value("${server.tomcat.max-http-form-post-size:2MB}") DataSize maxFormSize) {
        this.pages = pages;
        this.maxFormBytes = maxFormSize.toBytes();
    }

    @Override
    public void handle(HttpServletRequest request, HttpServletResponse response, AccessDeniedException denied) throws IOException, jakarta.servlet.ServletException {
        if (denied instanceof CsrfException && maxFormBytes >= 0 && request.getContentLengthLong() > maxFormBytes) {
            response.sendError(HttpServletResponse.SC_REQUEST_ENTITY_TOO_LARGE);
        } else if (signedIn() && ROLE_AREAS.stream().noneMatch(area -> area.matches(request)) && !hasPage(request)) {
            response.sendError(HttpServletResponse.SC_NOT_FOUND);
        } else {
            forbidden.handle(request, response, denied);
        }
    }

    private static boolean signedIn() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        return auth != null && auth.isAuthenticated() && !(auth instanceof AnonymousAuthenticationToken);
    }

    /** True if a controller answers this address, including with another method; when unsure, true. */
    private boolean hasPage(HttpServletRequest request) {
        boolean parsedHere = !ServletRequestPathUtils.hasParsedRequestPath(request);
        try {
            if (parsedHere) ServletRequestPathUtils.parseAndCache(request);
            return pages.getHandler(request) != null;
        } catch (Exception e) {
            return true;
        } finally {
            if (parsedHere) ServletRequestPathUtils.clearParsedRequestPath(request);
        }
    }
}
