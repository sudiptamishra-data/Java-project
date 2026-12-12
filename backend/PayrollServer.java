
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import java.io.*;
import java.net.InetSocketAddress;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
import java.util.regex.*;

public class PayrollServer {

    private static final EmployeeManager employeeManager =
            new EmployeeManager();

    // MAIN SERVER
    public static void main(String[] args) throws IOException {

        ArrayList<Employee> savedEmployees = CSVManager.loadEmployees();

        for (Employee employee : savedEmployees) {
            employeeManager.addEmployee(employee);
        }

        System.out.println("Loaded employees: " +
                employeeManager.getEmployeeCount());

        
int port = Integer.parseInt(
        System.getenv().getOrDefault("PORT", "8080")
);

HttpServer server = HttpServer.create(
        new InetSocketAddress("0.0.0.0", port), 0);


        server.createContext("/api/employees",
                PayrollServer::handleEmployees);

        server.createContext("/api/payroll",
                PayrollServer::handlePayroll);

        server.createContext("/api/activities",
                PayrollServer::handleActivities);

        server.createContext("/", PayrollServer::serveFrontend);

        server.setExecutor(null);
        server.start();

        System.out.println("================================");
        System.out.println("CORPORATE PAYROLL SYSTEM STARTED");
        System.out.println("Server running on port " + port);
        System.out.println("================================");
    }

    // EMPLOYEE API
    private static void handleEmployees(HttpExchange exchange)
            throws IOException {

        String method = exchange.getRequestMethod();
        String path = exchange.getRequestURI().getPath();

        try {

            if (method.equals("GET") && path.equals("/api/employees")) {

                ArrayList<Employee> employees =
                        employeeManager.getAllEmployees();

                StringBuilder json = new StringBuilder("[");

                for (int i = 0; i < employees.size(); i++) {

                    Employee employee = employees.get(i);

                    if (i > 0) json.append(",");

                    double additional = 0;
                    double deductions = 0;

                    if (employee instanceof FullTimeEmployee) {
                        FullTimeEmployee e = (FullTimeEmployee) employee;
                        additional = e.getAllowance();
                        deductions = e.getDeductions();

                    } else if (employee instanceof Contractor) {
                        Contractor e = (Contractor) employee;
                        additional = e.getContractBonus();
                        deductions = e.getDeductions();
                    }

                    json.append("{")
                            .append("\"employeeId\":\"")
                            .append(jsonEscape(employee.getEmployeeId())).append("\",")
                            .append("\"name\":\"")
                            .append(jsonEscape(employee.getName())).append("\",")
                            .append("\"email\":\"")
                            .append(jsonEscape(employee.getEmail())).append("\",")
                            .append("\"department\":\"")
                            .append(jsonEscape(employee.getDepartment())).append("\",")
                            .append("\"type\":\"")
                            .append(jsonEscape(employee.getEmployeeType())).append("\",")
                            .append("\"basicSalary\":")
                            .append(employee.getBasicSalary()).append(",")
                            .append("\"additionalAmount\":")
                            .append(additional).append(",")
                            .append("\"deductions\":")
                            .append(deductions).append(",")
                            .append("\"netSalary\":")
                            .append(employee.calculateSalary())
                            .append("}");
                }

                json.append("]");
                sendResponse(exchange, 200, json.toString());
                return;
            }

            if (method.equals("POST") && path.equals("/api/employees")) {

                Employee employee = createEmployeeFromRequest(exchange);
                if (employee == null) return;

                if (employeeManager.findEmployee(
                        employee.getEmployeeId()) != null) {

                    sendResponse(exchange, 409,
                            "{\"error\":\"Employee ID already exists.\"}");
                    return;
                }

                CSVManager.saveEmployee(employee);
                employeeManager.addEmployee(employee);

                recordActivity("Employee Added",
                        "Employee " + employee.getEmployeeId() +
                                " (" + employee.getName() +
                                ") was registered.", "employee");

                sendResponse(exchange, 201,
                        "{\"message\":\"Employee added successfully.\"}");
                return;
            }

            if (!path.startsWith("/api/employees/")) {
                sendResponse(exchange, 404,
                        "{\"error\":\"Employee endpoint not found.\"}");
                return;
            }

            String encodedId = path.substring(
                    "/api/employees/".length());

            if (encodedId.isEmpty() || encodedId.contains("/")) {
                sendResponse(exchange, 400,
                        "{\"error\":\"Invalid employee ID in URL.\"}");
                return;
            }

            String employeeId = URLDecoder.decode(
                    encodedId.replace("+", "%2B"),
                    StandardCharsets.UTF_8);

            if (method.equals("PUT")) {

                Employee existing =
                        employeeManager.findEmployee(employeeId);

                if (existing == null) {
                    sendResponse(exchange, 404,
                            "{\"error\":\"Employee not found.\"}");
                    return;
                }

                Employee updated = createEmployeeFromRequest(exchange);
                if (updated == null) return;

                if (!updated.getEmployeeId().equalsIgnoreCase(employeeId)) {
                    sendResponse(exchange, 400,
                            "{\"error\":\"Employee ID cannot be changed.\"}");
                    return;
                }

                boolean saved = CSVManager.updateEmployee(
                        employeeId, updated);

                if (!saved) {
                    sendResponse(exchange, 404,
                            "{\"error\":\"Employee record not found in CSV.\"}");
                    return;
                }

                employeeManager.deleteEmployee(employeeId);
                employeeManager.addEmployee(updated);

                recordActivity("Employee Updated",
                        "Employee " + employeeId + " (" +
                                updated.getName() + ") was updated.",
                        "employee");

                sendResponse(exchange, 200,
                        "{\"message\":\"Employee updated successfully.\"}");
                return;
            }

            if (method.equals("DELETE")) {

                Employee existing =
                        employeeManager.findEmployee(employeeId);

                if (existing == null) {
                    sendResponse(exchange, 404,
                            "{\"error\":\"Employee not found.\"}");
                    return;
                }

                boolean deleted = CSVManager.deleteEmployee(employeeId);

                if (!deleted) {
                    sendResponse(exchange, 404,
                            "{\"error\":\"Employee record not found in CSV.\"}");
                    return;
                }

                employeeManager.deleteEmployee(employeeId);

                recordActivity("Employee Deleted",
                        "Employee " + employeeId + " (" +
                                existing.getName() + ") was deleted.",
                        "employee");

                sendResponse(exchange, 200,
                        "{\"message\":\"Employee deleted successfully.\"}");
                return;
            }

            sendResponse(exchange, 405,
                    "{\"error\":\"Method not supported.\"}");

        } catch (IllegalArgumentException e) {

            sendResponse(exchange, 400,
                    "{\"error\":\"" + jsonEscape(e.getMessage()) + "\"}");

        } catch (Exception e) {

            e.printStackTrace();
            sendResponse(exchange, 500,
                    "{\"error\":\"Employee operation failed. Check the Java terminal.\"}");
        }
    }

    // CREATE EMPLOYEE FROM REQUEST
    private static Employee createEmployeeFromRequest(
            HttpExchange exchange) throws IOException {

        String body = new String(
                exchange.getRequestBody().readAllBytes(),
                StandardCharsets.UTF_8);

        String id = getJsonString(body, "employeeId");
        String name = getJsonString(body, "name");
        String email = getJsonString(body, "email");
        String department = getJsonString(body, "department");
        String type = getJsonString(body, "type");

        double basic = getJsonNumber(body, "basicSalary");
        double additional = getJsonNumber(body, "additionalAmount");
        double deductions = getJsonNumber(body, "deductions");

        if (!Double.isFinite(additional)) additional = 0;
        if (!Double.isFinite(deductions)) deductions = 0;

        if (id == null || id.isBlank()
                || name == null || name.isBlank()
                || email == null || email.isBlank()
                || department == null || department.isBlank()
                || type == null || type.isBlank()) {

            throw new IllegalArgumentException(
                    "Please provide all required employee details.");
        }

        if (!Double.isFinite(basic)
                || !Double.isFinite(additional)
                || !Double.isFinite(deductions)
                || basic <= 0 || additional < 0 || deductions < 0) {

            throw new IllegalArgumentException(
                    "Please enter valid salary amounts.");
        }

        double gross = basic + additional;

        if (!Double.isFinite(gross) || deductions > gross) {
            throw new IllegalArgumentException(
                    "Deductions cannot exceed the total salary.");
        }

        if (type.equalsIgnoreCase("Full-Time")
                || type.equalsIgnoreCase("FullTime")) {

            return new FullTimeEmployee(
                    id, name, email, department,
                    basic, additional, deductions);

        } else if (type.equalsIgnoreCase("Contractor")) {

            return new Contractor(
                    id, name, email, department,
                    basic, additional, deductions);
        }

        throw new IllegalArgumentException("Invalid employee type.");
    }

    // PAYROLL API
    private static void handlePayroll(HttpExchange exchange)
            throws IOException {

        String method = exchange.getRequestMethod();
        String path = exchange.getRequestURI().getRawPath();

        try {

            // GET PAYROLL
            if (method.equals("GET") && path.equals("/api/payroll")) {

                ArrayList<String[]> records = CSVManager.loadPayroll();
                StringBuilder json = new StringBuilder("[");

                for (int i = 0; i < records.size(); i++) {

                    String[] record = records.get(i);
                    if (i > 0) json.append(",");

                    double gross = Double.parseDouble(record[3]);
                    double net = Double.parseDouble(record[4]);

                    json.append("{")
                            .append("\"employeeId\":\"")
                            .append(jsonEscape(record[0])).append("\",")
                            .append("\"employeeName\":\"")
                            .append(jsonEscape(record[1])).append("\",")
                            .append("\"month\":\"")
                            .append(jsonEscape(record[2])).append("\",")
                            .append("\"grossSalary\":")
                            .append(gross).append(",")
                            .append("\"deductions\":")
                            .append(gross - net).append(",")
                            .append("\"netSalary\":")
                            .append(net)
                            .append("}");
                }

                json.append("]");
                sendResponse(exchange, 200, json.toString());
                return;
            }

            // ADD PAYROLL
            if (method.equals("POST") && path.equals("/api/payroll")) {

                String body = new String(
                        exchange.getRequestBody().readAllBytes(),
                        StandardCharsets.UTF_8);

                String employeeId = getJsonString(body, "employeeId");
                String month = getJsonString(body, "month");

                double gross = getJsonNumber(body, "grossSalary");
                double deductions = getJsonNumber(body, "deductions");

                if (!Double.isFinite(deductions)) {
                    deductions = getJsonNumber(body, "deduction");
                }

                double net = getJsonNumber(body, "netSalary");

                if (!isValidPayroll(employeeId, month,
                        gross, deductions, net)) {

                    sendResponse(exchange, 400,
                            "{\"error\":\"Invalid payroll details or salary amounts.\"}");
                    return;
                }

                Employee employee =
                        employeeManager.findEmployee(employeeId);

                if (employee == null) {
                    sendResponse(exchange, 404,
                            "{\"error\":\"Employee not found.\"}");
                    return;
                }

                ArrayList<String[]> records = CSVManager.loadPayroll();

                for (String[] record : records) {
                    if (record[0].equalsIgnoreCase(employeeId)
                            && record[2].equals(month)) {

                        sendResponse(exchange, 409,
                                "{\"error\":\"Payroll for this employee and month already exists.\"}");
                        return;
                    }
                }

                CSVManager.savePayroll(employee, gross, net, month);

                recordActivity("Payroll Processed",
                        "Payroll for " + employee.getName() +
                                " (" + employeeId +
                                ") was processed for " + month + ".",
                        "payroll");

                sendResponse(exchange, 201,
                        "{\"message\":\"Payroll saved successfully.\"}");
                return;
            }

            // EDIT OR DELETE URL
            if (method.equals("PUT") || method.equals("DELETE")) {

                String prefix = "/api/payroll/";

                if (!path.startsWith(prefix)) {
                    sendResponse(exchange, 400,
                            "{\"error\":\"Invalid payroll URL.\"}");
                    return;
                }

                String remaining = path.substring(prefix.length());
                String[] parts = remaining.split("/", -1);

                if (parts.length != 2
                        || parts[0].isEmpty()
                        || parts[1].isEmpty()) {

                    sendResponse(exchange, 400,
                            "{\"error\":\"Employee ID and month are required.\"}");
                    return;
                }

                String employeeId = URLDecoder.decode(
                        parts[0].replace("+", "%2B"),
                        StandardCharsets.UTF_8);

                String month = URLDecoder.decode(
                        parts[1],
                        StandardCharsets.UTF_8);

                if (!month.matches("\\d{4}-\\d{2}")
                        || Integer.parseInt(month.substring(5)) < 1
                        || Integer.parseInt(month.substring(5)) > 12) {

                    sendResponse(exchange, 400,
                            "{\"error\":\"Invalid payroll month.\"}");
                    return;
                }

                Employee employee =
                        employeeManager.findEmployee(employeeId);

                if (employee == null) {
                    sendResponse(exchange, 404,
                            "{\"error\":\"Employee not found.\"}");
                    return;
                }

                // UPDATE PAYROLL
                if (method.equals("PUT")) {

                    String body = new String(
                            exchange.getRequestBody().readAllBytes(),
                            StandardCharsets.UTF_8);

                    double gross = getJsonNumber(body, "grossSalary");
                    double deductions = getJsonNumber(body, "deductions");

                    if (!Double.isFinite(deductions)) {
                        deductions = getJsonNumber(body, "deduction");
                    }

                    double net = getJsonNumber(body, "netSalary");

                    if (!isValidPayroll(employeeId, month,
                            gross, deductions, net)) {

                        sendResponse(exchange, 400,
                                "{\"error\":\"Invalid payroll amounts.\"}");
                        return;
                    }

                    boolean updated = CSVManager.updatePayroll(
                            employeeId, month, gross, net);

                    if (!updated) {
                        sendResponse(exchange, 404,
                                "{\"error\":\"Payroll record not found.\"}");
                        return;
                    }

                    recordActivity("Payroll Updated",
                            "Payroll for " + employee.getName() +
                                    " (" + employeeId +
                                    ") was updated for " + month + ".",
                            "payroll");

                    sendResponse(exchange, 200,
                            "{\"message\":\"Payroll updated successfully.\"}");
                    return;
                }

                // DELETE PAYROLL
                if (method.equals("DELETE")) {

                    boolean deleted = CSVManager.deletePayroll(
                            employeeId, month);

                    if (!deleted) {
                        sendResponse(exchange, 404,
                                "{\"error\":\"Payroll record not found.\"}");
                        return;
                    }

                    recordActivity("Payroll Deleted",
                            "Payroll for " + employee.getName() +
                                    " (" + employeeId +
                                    ") was deleted for " + month + ".",
                            "payroll");

                    sendResponse(exchange, 200,
                            "{\"message\":\"Payroll deleted successfully.\"}");
                    return;
                }
            }

            sendResponse(exchange, 405,
                    "{\"error\":\"Method not supported.\"}");

        } catch (Exception e) {

            e.printStackTrace();
            sendResponse(exchange, 500,
                    "{\"error\":\"Payroll operation failed. Check the Java terminal.\"}");
        }
    }

    // VALIDATE PAYROLL
    private static boolean isValidPayroll(
            String employeeId,
            String month,
            double gross,
            double deductions,
            double net) {

        if (employeeId == null || employeeId.isBlank()
                || month == null
                || !month.matches("\\d{4}-\\d{2}")) {
            return false;
        }

        int monthNumber = Integer.parseInt(month.substring(5));

        return monthNumber >= 1 && monthNumber <= 12
                && Double.isFinite(gross)
                && Double.isFinite(deductions)
                && Double.isFinite(net)
                && gross >= 0
                && deductions >= 0
                && deductions <= gross
                && net >= 0
                && Math.abs((gross - deductions) - net) <= 0.01;
    }

    // ACTIVITY API
    private static void handleActivities(HttpExchange exchange)
            throws IOException {

        String method = exchange.getRequestMethod();
        String path = exchange.getRequestURI().getPath();

        if (path.equals("/api/activities/access")) {

            if (!method.equals("GET")) {
                sendResponse(exchange, 405,
                        "{\"error\":\"Method not supported.\"}");
                return;
            }

            recordActivity("System Access",
                    "Activity Log page was opened.", "system");

            sendResponse(exchange, 200,
                    "{\"message\":\"System access recorded.\"}");
            return;
        }

        if (path.equals("/api/activities") && method.equals("GET")) {

            try {
                ArrayList<String[]> activities =
                        CSVManager.loadActivities();

                Collections.reverse(activities);
                StringBuilder json = new StringBuilder("[");

                for (int i = 0; i < activities.size(); i++) {

                    String[] activity = activities.get(i);
                    if (i > 0) json.append(",");

                    json.append("{")
                            .append("\"activity\":\"")
                            .append(jsonEscape(activity[0])).append("\",")
                            .append("\"description\":\"")
                            .append(jsonEscape(activity[1])).append("\",")
                            .append("\"category\":\"")
                            .append(jsonEscape(activity[2])).append("\",")
                            .append("\"date\":\"")
                            .append(jsonEscape(activity[3])).append("\",")
                            .append("\"status\":\"")
                            .append(jsonEscape(activity[4]))
                            .append("\"}");
                }

                json.append("]");
                sendResponse(exchange, 200, json.toString());

            } catch (Exception e) {
                e.printStackTrace();
                sendResponse(exchange, 500,
                        "{\"error\":\"Unable to load activities.\"}");
            }

            return;
        }

        sendResponse(exchange, 405,
                "{\"error\":\"Method not supported.\"}");
    }

    // RECORD ACTIVITY
    private static void recordActivity(
            String activity, String description, String category) {

        try {
            CSVManager.saveActivity(
                    activity, description, category, "Completed");

        } catch (IOException e) {
            System.out.println("Unable to save activity: " + e.getMessage());
        }
    }

    // GET JSON STRING
    private static String getJsonString(String json, String key) {

        String pattern = "\"" + Pattern.quote(key)
                + "\"\\s*:\\s*\"((?:\\\\.|[^\"\\\\])*)\"";

        Matcher matcher = Pattern.compile(pattern).matcher(json);

        if (!matcher.find()) return null;

        return jsonUnescape(matcher.group(1));
    }

    // JSON UNESCAPE
    private static String jsonUnescape(String value) {

        StringBuilder result = new StringBuilder();

        for (int i = 0; i < value.length(); i++) {

            char ch = value.charAt(i);

            if (ch != '\\') {
                result.append(ch);
                continue;
            }

            if (i + 1 >= value.length()) break;

            char next = value.charAt(++i);

            switch (next) {
                case '"': result.append('"'); break;
                case '\\': result.append('\\'); break;
                case '/': result.append('/'); break;
                case 'b': result.append('\b'); break;
                case 'f': result.append('\f'); break;
                case 'n': result.append('\n'); break;
                case 'r': result.append('\r'); break;
                case 't': result.append('\t'); break;

                case 'u':
                    if (i + 4 < value.length()) {
                        String hex = value.substring(i + 1, i + 5);
                        try {
                            result.append((char) Integer.parseInt(hex, 16));
                            i += 4;
                        } catch (NumberFormatException e) {
                            result.append("\\u").append(hex);
                            i += 4;
                        }
                    }
                    break;

                default:
                    result.append(next);
            }
        }

        return result.toString();
    }

    // GET JSON NUMBER
    private static double getJsonNumber(String json, String key) {

        String pattern = "\"" + Pattern.quote(key)
                + "\"\\s*:\\s*(-?(?:\\d+\\.?\\d*|\\.\\d+)(?:[eE][+-]?\\d+)?)";

        Matcher matcher = Pattern.compile(pattern).matcher(json);

        if (!matcher.find()) return Double.NaN;

        try {
            return Double.parseDouble(matcher.group(1));
        } catch (NumberFormatException e) {
            return Double.NaN;
        }
    }

    // JSON ESCAPE
    private static String jsonEscape(String value) {

        if (value == null) return "";

        return value.replace("\\", "\\\\")
                .replace("\"", "\\\"")
                .replace("\n", "\\n")
                .replace("\r", "\\r")
                .replace("\t", "\\t");
    }

    // SERVE FRONTEND
    private static void serveFrontend(HttpExchange exchange)
            throws IOException {

        String requestedPath = exchange.getRequestURI().getPath();

        if (requestedPath.equals("/")) {
            requestedPath = "/index.html";
        }

        Path frontendRoot = Paths.get("frontend")
                .toAbsolutePath().normalize();

        Path filePath = frontendRoot.resolve(
                requestedPath.substring(1)).normalize();

        if (!filePath.startsWith(frontendRoot)
                || !Files.exists(filePath)
                || Files.isDirectory(filePath)) {

            sendResponse(exchange, 404,
                    "{\"error\":\"File not found.\"}");
            return;
        }

        String fileName = filePath.toString();
        String contentType = "text/plain";

        if (fileName.endsWith(".html")) {
            contentType = "text/html";
        } else if (fileName.endsWith(".css")) {
            contentType = "text/css";
        } else if (fileName.endsWith(".js")) {
            contentType = "application/javascript";
        }

        exchange.getResponseHeaders().set(
                "Content-Type", contentType + "; charset=UTF-8");

        byte[] content = Files.readAllBytes(filePath);
        exchange.sendResponseHeaders(200, content.length);

        try (OutputStream output = exchange.getResponseBody()) {
            output.write(content);
        }
    }

    // SEND RESPONSE
    private static void sendResponse(
            HttpExchange exchange,
            int statusCode,
            String response) throws IOException {

        byte[] bytes = response.getBytes(StandardCharsets.UTF_8);

        exchange.getResponseHeaders().set(
                "Content-Type", "application/json; charset=UTF-8");

        exchange.sendResponseHeaders(statusCode, bytes.length);

        try (OutputStream output = exchange.getResponseBody()) {
            output.write(bytes);
        }
    }
}
