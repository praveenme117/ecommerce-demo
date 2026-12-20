package com.example.demo;
import java.net.*;
import java.net.http.*;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import static org.junit.jupiter.api.Assertions.*;
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class ShopFlowTests {
@LocalServerPort int port;
URI uri(String path) { return URI.create("http://localhost:" + port + path); }
HttpClient client() { return HttpClient.newBuilder().cookieHandler(new CookieManager()).build(); }
HttpResponse<String> get(HttpClient c, String path) throws Exception { return c.send(HttpRequest.newBuilder(uri(path)).GET().build(), HttpResponse.BodyHandlers.ofString()); }
String field(String json, String name) { return json.split("\"" + name + "\":\"")[1].split("\"")[0]; }
HttpResponse<String> post(HttpClient c, String path, String body, boolean csrf) throws Exception {
HttpRequest.Builder req = HttpRequest.newBuilder(uri(path)).header("Content-Type", "application/json");
if (csrf) { String token = get(c, "/api/auth/csrf").body(); req.header(field(token, "headerName"), field(token, "token")); }
return c.send(req.POST(HttpRequest.BodyPublishers.ofString(body)).build(), HttpResponse.BodyHandlers.ofString());
}
void signInNew(HttpClient c) throws Exception {
String body = "{\"email\":\"" + UUID.randomUUID() + "@example.com\",\"password\":\"correct horse battery\"}";
assertEquals(201, post(c, "/api/auth/register", body, true).statusCode());
assertEquals(200, post(c, "/api/auth/login", body, true).statusCode());
}
@Test void catalogueOrdersAndIsolation() throws Exception {
HttpClient a = client();
assertEquals(200, get(a, "/api/shop/products").statusCode());
assertTrue(get(a, "/api/shop/products").body().contains("Stoneware cup"));
assertEquals(401, get(a, "/api/shop/orders").statusCode());
signInNew(a);
String valid = "{\"items\":[{\"productId\":\"cup\",\"quantity\":2}]}";
assertEquals(403, post(a, "/api/shop/orders", valid, false).statusCode());
assertEquals(400, post(a, "/api/shop/orders", "{\"items\":[{\"productId\":\"unknown\",\"quantity\":1}]}", true).statusCode());
assertEquals(400, post(a, "/api/shop/orders", "{\"items\":[{\"productId\":\"cup\",\"quantity\":0}]}", true).statusCode());
assertEquals(400, post(a, "/api/shop/orders", "{\"items\":[{\"productId\":\"cup\",\"quantity\":1},{\"productId\":\"cup\",\"quantity\":1}]}", true).statusCode());
HttpResponse<String> created = post(a, "/api/shop/orders", valid, true);
assertEquals(201, created.statusCode());
assertTrue(created.body().contains("\"totalCents\":4800"));
assertTrue(get(a, "/api/shop/orders").body().contains("Stoneware cup"));
HttpClient b = client(); signInNew(b);
assertEquals("[]", get(b, "/api/shop/orders").body());
}
}
