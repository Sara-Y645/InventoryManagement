import com.sun.net.httpserver.Headers;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpHandler;
import com.sun.net.httpserver.HttpServer;
import java.io.*;
import java.net.InetSocketAddress;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.sql.SQLException;
import java.util.*;
import java.util.concurrent.Executors;
import java.util.stream.Collectors;

public class Main {

    private static ProductDAO productDAO;

    public static void main(String[] args) throws Exception {
        // Initialize DAO and DB connection
        productDAO = new ProductDAO();

        HttpServer server = HttpServer.create(new InetSocketAddress(8085), 0);
        server.createContext("/", new StaticHandler());
        server.createContext("/api/items", new ItemsHandler());
        server.setExecutor(Executors.newFixedThreadPool(8));

        System.out.println("✅ Server started at http://localhost:8085");
        server.start();
    }

    // Serve static files (index.html, style.css)
    static class StaticHandler implements HttpHandler {
        @Override
        public void handle(HttpExchange exchange) throws IOException {
            String path = exchange.getRequestURI().getPath();
            if (path.equals("/")) path = "/index.html";

            if (path.equals("/index.html") || path.equals("/style.css")) {
                InputStream is = Main.class.getResourceAsStream(path);
                if (is == null) {
                    File f = new File("." + path);
                    if (f.exists()) is = new FileInputStream(f);
                }
                if (is == null) {
                    send404(exchange);
                    return;
                }

                byte[] bytes = is.readAllBytes();
                Headers h = exchange.getResponseHeaders();
                if (path.endsWith(".css")) h.set("Content-Type", "text/css; charset=utf-8");
                else h.set("Content-Type", "text/html; charset=utf-8");
                exchange.sendResponseHeaders(200, bytes.length);
                try (OutputStream os = exchange.getResponseBody()) {
                    os.write(bytes);
                }
                is.close();
            } else {
                send404(exchange);
            }
        }

        private void send404(HttpExchange exchange) throws IOException {
            String msg = "404 - Not Found";
            exchange.sendResponseHeaders(404, msg.length());
            try (OutputStream os = exchange.getResponseBody()) {
                os.write(msg.getBytes());
            }
        }
    }

    // API handler for /api/items
    static class ItemsHandler implements HttpHandler {
        @Override
        public void handle(HttpExchange exchange) throws IOException {
            try {
                String method = exchange.getRequestMethod();
                if (method.equalsIgnoreCase("GET")) {
                    handleList(exchange);
                } else if (method.equalsIgnoreCase("POST")) {
                    handlePost(exchange);
                } else {
                    sendJson(exchange, 405, mapToJson(Map.of("error", "Method not allowed")));
                }
            } catch (Exception e) {
                sendJson(exchange, 500, mapToJson(Map.of("error", e.getMessage())));
            }
        }

        private void handleList(HttpExchange exchange) throws IOException, SQLException {
            List<Product> products = productDAO.getAllProducts();
            String json = products.stream().map(Product::toJson).collect(Collectors.joining(",", "[", "]"));
            sendJson(exchange, 200, json);
        }

        private void handlePost(HttpExchange exchange) throws IOException, SQLException {
            String body = new BufferedReader(new InputStreamReader(exchange.getRequestBody(), StandardCharsets.UTF_8))
                    .lines().collect(Collectors.joining("\n"));
            Map<String, String> params = parseUrlEncoded(body);
            String _method = params.getOrDefault("_method", "POST").toUpperCase();

            switch (_method) {
                case "POST" -> handleCreate(exchange, params);
                case "PUT" -> handleUpdate(exchange, params);
                case "DELETE" -> handleDelete(exchange, params);
                default -> sendJson(exchange, 400, mapToJson(Map.of("error", "Unsupported _method")));
            }
        }

        private void handleCreate(HttpExchange exchange, Map<String, String> params) throws IOException, SQLException {
            String name = params.getOrDefault("name", "").trim();
            int quantity = parseInt(params.getOrDefault("quantity", "0"));
            double price = parseDouble(params.getOrDefault("price", "0"));
            if (name.isEmpty()) {
                sendJson(exchange, 400, mapToJson(Map.of("error", "Name required")));
                return;
            }
            Product p = new Product(0, name, quantity, price);
            productDAO.addProduct(p);
            sendJson(exchange, 201, p.toJson());
        }

        private void handleUpdate(HttpExchange exchange, Map<String, String> params) throws IOException, SQLException {
            int id = parseInt(params.getOrDefault("id", "0"));
            if (id == 0) {
                sendJson(exchange, 400, mapToJson(Map.of("error", "id required")));
                return;
            }

            Product existing = productDAO.getProductById(id);
            if (existing == null) {
                sendJson(exchange, 404, mapToJson(Map.of("error", "Not found")));
                return;
            }

            if (params.containsKey("name")) existing.setName(params.get("name"));
            if (params.containsKey("quantity")) existing.setQuantity(parseInt(params.get("quantity")));
            if (params.containsKey("price")) existing.setPrice(parseDouble(params.get("price")));
            productDAO.updateProduct(existing);

            sendJson(exchange, 200, existing.toJson());
        }

        private void handleDelete(HttpExchange exchange, Map<String, String> params) throws IOException, SQLException {
            int id = parseInt(params.getOrDefault("id", "0"));
            if (id == 0) {
                sendJson(exchange, 400, mapToJson(Map.of("error", "id required")));
                return;
            }

            productDAO.deleteProduct(id);
            sendJson(exchange, 200, mapToJson(Map.of("deleted", "true")));
        }

        // helpers
        private Map<String, String> parseUrlEncoded(String body) {
            Map<String, String> map = new HashMap<>();
            if (body == null || body.isEmpty()) return map;
            for (String pair : body.split("&")) {
                int idx = pair.indexOf('=');
                if (idx >= 0) {
                    String k = URLDecoder.decode(pair.substring(0, idx), StandardCharsets.UTF_8);
                    String v = URLDecoder.decode(pair.substring(idx + 1), StandardCharsets.UTF_8);
                    map.put(k, v);
                }
            }
            return map;
        }

        private int parseInt(String s) { try { return Integer.parseInt(s); } catch (Exception e) { return 0; } }
        private double parseDouble(String s) { try { return Double.parseDouble(s); } catch (Exception e) { return 0.0; } }

        private void sendJson(HttpExchange ex, int status, String json) throws IOException {
            byte[] bytes = json.getBytes(StandardCharsets.UTF_8);
            Headers h = ex.getResponseHeaders();
            h.set("Content-Type", "application/json; charset=utf-8");
            ex.sendResponseHeaders(status, bytes.length);
            try (OutputStream os = ex.getResponseBody()) { os.write(bytes); }
        }

        private String mapToJson(Map<String, String> m) {
            return m.entrySet().stream()
                    .map(e -> "\"" + e.getKey() + "\":\"" + e.getValue() + "\"")
                    .collect(Collectors.joining(",", "{", "}"));
        }
    }
}
