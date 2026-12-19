package cems;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Import;

import java.io.InputStream;
import java.io.OutputStream;
import java.net.Socket;
import java.nio.charset.StandardCharsets;

import static org.assertj.core.api.Assertions.assertThat;

/** Requests Tomcat refuses before the app sees them, on a real server: they get the app's error page. */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = {"cems.admin.username=", "cems.admin.password="})
@Import(TestDatabase.class)
class ServerErrorPageTest {
    @LocalServerPort int port;

    /** Sent as raw bytes, since HTTP clients refuse to send these addresses. */
    private String get(String path) throws Exception {
        try (Socket socket = new Socket("localhost", port); OutputStream out = socket.getOutputStream(); InputStream in = socket.getInputStream()) {
            out.write(("GET " + path + " HTTP/1.1\r\nHost: localhost\r\nConnection: close\r\n\r\n").getBytes(StandardCharsets.US_ASCII));
            out.flush();
            return new String(in.readAllBytes(), StandardCharsets.UTF_8);
        }
    }

    @Test
    void anAddressTomcatCannotReadGetsTheAppsErrorPage() throws Exception {
        for (String path : new String[]{"/admin/people/%00", "/a%2fb"}) {
            String response = get(path);
            assertThat(response).startsWith("HTTP/1.1 400").contains("Something went wrong", "/css/app.css").doesNotContain("Tomcat", "HTTP Status");
        }
    }
}
