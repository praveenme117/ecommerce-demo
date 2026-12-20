package com.example.demo;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.*;
import org.springframework.http.*;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.core.Authentication;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
@RestController
@RequestMapping("/api/shop")
class ShopController {
  private final JdbcTemplate db;
  ShopController(JdbcTemplate db) { this.db = db; }
  record Product(String id, String name, String category, String description, int priceCents, String artwork) {}
  record RequestedItem(String productId, Integer quantity) {}
  record OrderRequest(List<RequestedItem> items) {}
  record OrderItem(String productId, String productName, int priceCents, int quantity) {}
  record Order(UUID id, LocalDateTime createdAt, int totalCents, List<OrderItem> items) {}
  record Header(UUID id, LocalDateTime createdAt, int totalCents) {}
  private Product product(java.sql.ResultSet rs) throws java.sql.SQLException {
    return new Product(rs.getString("id"), rs.getString("name"), rs.getString("category"), rs.getString("description"), rs.getInt("price_cents"), rs.getString("artwork"));
  }
  @GetMapping("/products")
  List<Product> products() {
    return db.query("select * from shop_products order by name", (rs, row) -> product(rs));
  }
  private UUID accountId(Authentication auth) {
    return db.queryForObject("select id from accounts where email = ?", UUID.class, auth.getName());
  }
  @GetMapping("/orders")
  List<Order> orders(Authentication auth) {
    List<Header> headers = db.query("select id, created_at, total_cents from shop_orders where account_id = ? order by created_at desc, id desc", (rs, row) -> new Header(rs.getObject("id", UUID.class), rs.getTimestamp("created_at").toLocalDateTime(), rs.getInt("total_cents")), accountId(auth));
    return headers.stream().map(header -> new Order(header.id(), header.createdAt(), header.totalCents(), db.query("select product_id, product_name, price_cents, quantity from shop_order_items where order_id = ? order by product_name", (rs, row) -> new OrderItem(rs.getString(1), rs.getString(2), rs.getInt(3), rs.getInt(4)), header.id()))).toList();
  }
  @PostMapping("/orders")
  @Transactional
  ResponseEntity<Order> createOrder(Authentication auth, @RequestBody OrderRequest request) {
    if (request == null || request.items() == null || request.items().isEmpty() || request.items().size() > 20) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Choose 1 to 20 items");
    Set<String> ids = new HashSet<>();
    List<OrderItem> items = new ArrayList<>();
    int total = 0;
    for (RequestedItem item : request.items()) {
      if (item == null || item.productId() == null || item.quantity() == null || item.quantity() < 1 || item.quantity() > 20 || !ids.add(item.productId())) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid cart");
      List<Product> found = db.query("select * from shop_products where id = ?", (rs, row) -> product(rs), item.productId());
      if (found.isEmpty()) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Unknown product");
      Product p = found.get(0);
      total = Math.addExact(total, Math.multiplyExact(p.priceCents(), item.quantity()));
      items.add(new OrderItem(p.id(), p.name(), p.priceCents(), item.quantity()));
    }
    UUID id = UUID.randomUUID();
    LocalDateTime now = LocalDateTime.now(ZoneOffset.UTC);
    db.update("insert into shop_orders (id, account_id, created_at, total_cents) values (?, ?, ?, ?)", id, accountId(auth), java.sql.Timestamp.valueOf(now), total);
    for (OrderItem item : items) db.update("insert into shop_order_items (order_id, product_id, product_name, price_cents, quantity) values (?, ?, ?, ?, ?)", id, item.productId(), item.productName(), item.priceCents(), item.quantity());
    return ResponseEntity.status(HttpStatus.CREATED).body(new Order(id, now, total, items));
  }
}
