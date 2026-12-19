package cems.security;

import org.apache.catalina.Pipeline;
import org.apache.catalina.valves.ErrorReportValve;
import org.springframework.boot.web.embedded.tomcat.TomcatServletWebServerFactory;
import org.springframework.boot.web.server.WebServerFactoryCustomizer;
import org.springframework.core.Ordered;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Arrays;
import java.util.List;

/**
 * Tomcat refuses some requests before the app sees them, such as an address containing %00 or an encoded slash, and
 * answers with its own plain error page. This gives those answers the app's look instead (server/error.html, a static
 * copy of error.html), keeping the status code. Tomcat reads the page from a file, so it is copied out at startup.
 * Runs after Spring Boot's own Tomcat settings, which add the error report valve without server details.
 */
@Component
public class ServerErrorPage implements WebServerFactoryCustomizer<TomcatServletWebServerFactory>, Ordered {

    @Override
    public void customize(TomcatServletWebServerFactory factory) {
        String page = copyOut().toString();
        factory.addContextCustomizers(context -> {
            Pipeline host = context.getParent().getPipeline();
            List<ErrorReportValve> valves = Arrays.stream(host.getValves()).filter(ErrorReportValve.class::isInstance).map(ErrorReportValve.class::cast).toList();
            if (valves.isEmpty()) {
                ErrorReportValve valve = new ErrorReportValve();
                valve.setShowReport(false);
                valve.setShowServerInfo(false);
                host.addValve(valve);
                valves = List.of(valve);
            }
            valves.forEach(valve -> valve.setProperty("errorCode.0", page));
        });
    }

    private static Path copyOut() {
        try (InputStream in = new ClassPathResource("server/error.html").getInputStream()) {
            Path file = Files.createTempFile("cems-error", ".html");
            file.toFile().deleteOnExit();
            Files.copy(in, file, StandardCopyOption.REPLACE_EXISTING);
            return file;
        } catch (IOException e) {
            throw new UncheckedIOException("Couldn't prepare the server error page", e);
        }
    }

    @Override
    public int getOrder() {
        return Ordered.LOWEST_PRECEDENCE;
    }
}
