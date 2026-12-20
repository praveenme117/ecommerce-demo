package com.example.demo;
import java.net.*;
import java.net.http.*;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.jdbc.core.JdbcTemplate;
import static org.junit.jupiter.api.Assertions.*;
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class AuthFlowTests {
  @LocalServerPort int port;
  @Autowired JdbcTemplate db;
  HttpClient client = HttpClient.newBuilder().cookieHandler(new CookieManager()).build();
  URI uri(String path) { return URI.create("http://localhost:" + port + path); }
  HttpResponse<String> get(String path) throws Exception { return client.send(HttpRequest.newBuilder(uri(path)).GET().build(), HttpResponse.BodyHandlers.ofString()); }
  String field(String json, String name) { return json.split("\"" + name + "\":\"")[1].split("\"")[0]; }
  HttpResponse<String> post(String path, String json, boolean withCsrf) throws Exception {
    HttpRequest.Builder request = HttpRequest.newBuilder(uri("/api/auth/" + path)).header("Content-Type", "application/json");
    if (withCsrf) { String csrf = get("/api/auth/csrf").body(); request.header(field(csrf, "headerName"), field(csrf, "token")); }
    return client.send(request.POST(HttpRequest.BodyPublishers.ofString(json)).build(), HttpResponse.BodyHandlers.ofString());
  }
  @Test void registrationLoginAndLogout() throws Exception {
    String email = UUID.randomUUID() + "@example.com";
    String body = "{\"email\":\"" + email + "\",\"password\":\"correct horse battery\"}";
    assertEquals(200, get("/api/auth/csrf").statusCode());
    assertEquals(401, get("/api/auth/me").statusCode());
    assertTrue(post("register", body, false).statusCode() >= 400);
    assertEquals(201, post("register", body, true).statusCode());
    String hash = db.queryForObject("select password_hash from accounts where email = ?", String.class, email);
    assertNotEquals("correct horse battery", hash); assertTrue(hash.startsWith("$2"));
    assertEquals(409, post("register", body, true).statusCode());
    assertEquals(401, post("login", "{\"email\":\"" + email + "\",\"password\":\"wrong\"}", true).statusCode());
    assertEquals(200, post("login", body, true).statusCode());
    assertTrue(get("/api/auth/me").body().contains(email));
    assertEquals(204, post("logout", "{}", true).statusCode());
    assertEquals(401, get("/api/auth/me").statusCode());
  }
}
