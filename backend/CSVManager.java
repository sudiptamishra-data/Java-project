
import java.io.*;
import java.nio.file.*;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;

public class CSVManager {

    private static final String EMPLOYEE_FILE = "data/employees.csv";
    private static final String PAYROLL_FILE = "data/payroll.csv";
    private static final String ACTIVITY_FILE = "data/activities.csv";

    private static final DateTimeFormatter DATE_FORMAT =
            DateTimeFormatter.ofPattern("dd MMM yyyy, hh:mm a");

    // SAVE EMPLOYEE
    public static void saveEmployee(Employee employee) throws IOException {

        Path path = Paths.get(EMPLOYEE_FILE);
        Files.createDirectories(path.getParent());

        boolean header = !Files.exists(path) || Files.size(path) == 0;

        try (BufferedWriter writer = Files.newBufferedWriter(
                path, StandardOpenOption.CREATE, StandardOpenOption.APPEND)) {

            if (header) {
                writer.write("EmployeeID,Name,Email,Department,Type,BasicSalary,AdditionalAmount,Deductions");
                writer.newLine();
            }

            writer.write(employeeToCsv(employee));
            writer.newLine();
        }
    }

    // UPDATE EMPLOYEE
    public static boolean updateEmployee(
            String employeeId, Employee updatedEmployee) throws IOException {

        ArrayList<Employee> employees = loadEmployees();

        boolean found = false;

        for (int i = 0; i < employees.size(); i++) {
            if (employees.get(i).getEmployeeId().equalsIgnoreCase(employeeId)) {
                employees.set(i, updatedEmployee);
                found = true;
                break;
            }
        }

        if (found) rewriteEmployeeFile(employees);
        return found;
    }

    // DELETE EMPLOYEE
    public static boolean deleteEmployee(String employeeId) throws IOException {

        ArrayList<Employee> employees = loadEmployees();

        boolean removed = employees.removeIf(e ->
                e.getEmployeeId().equalsIgnoreCase(employeeId));

        if (removed) rewriteEmployeeFile(employees);
        return removed;
    }

    private static void rewriteEmployeeFile(ArrayList<Employee> employees)
            throws IOException {

        Path path = Paths.get(EMPLOYEE_FILE);
        Files.createDirectories(path.getParent());

        try (BufferedWriter writer = Files.newBufferedWriter(
                path, StandardOpenOption.CREATE,
                StandardOpenOption.TRUNCATE_EXISTING,
                StandardOpenOption.WRITE)) {

            writer.write("EmployeeID,Name,Email,Department,Type,BasicSalary,AdditionalAmount,Deductions");
            writer.newLine();

            for (Employee employee : employees) {
                writer.write(employeeToCsv(employee));
                writer.newLine();
            }
        }
    }

    private static String employeeToCsv(Employee employee) {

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

        return escape(employee.getEmployeeId()) + "," +
                escape(employee.getName()) + "," +
                escape(employee.getEmail()) + "," +
                escape(employee.getDepartment()) + "," +
                escape(employee.getEmployeeType()) + "," +
                employee.getBasicSalary() + "," +
                additional + "," + deductions;
    }

    // LOAD EMPLOYEES
    public static ArrayList<Employee> loadEmployees() throws IOException {

        ArrayList<Employee> employees = new ArrayList<>();
        Path path = Paths.get(EMPLOYEE_FILE);

        if (!Files.exists(path)) return employees;

        try (BufferedReader reader = Files.newBufferedReader(path)) {

            String line;
            boolean header = true;

            while ((line = reader.readLine()) != null) {

                if (header) {
                    header = false;
                    continue;
                }

                if (line.trim().isEmpty()) continue;

                try {
                    String[] data = parseCsvLine(line);
                    if (data.length < 8) continue;

                    String id = data[0];
                    String name = data[1];
                    String email = data[2];
                    String department = data[3];
                    String type = data[4];

                    double basic = Double.parseDouble(data[5]);
                    double additional = Double.parseDouble(data[6]);
                    double deductions = Double.parseDouble(data[7]);

                    Employee employee;

                    if (type.equalsIgnoreCase("Full-Time")
                            || type.equalsIgnoreCase("FullTime")) {

                        employee = new FullTimeEmployee(
                                id, name, email, department,
                                basic, additional, deductions);

                    } else if (type.equalsIgnoreCase("Contractor")) {

                        employee = new Contractor(
                                id, name, email, department,
                                basic, additional, deductions);

                    } else {
                        continue;
                    }

                    employees.add(employee);

                } catch (RuntimeException e) {
                    System.out.println("Skipping invalid employee record: " + line);
                }
            }
        }

        return employees;
    }

    // SAVE PAYROLL
    public static void savePayroll(
            Employee employee,
            double grossSalary,
            double netSalary,
            String month) throws IOException {

        Path path = Paths.get(PAYROLL_FILE);
        Files.createDirectories(path.getParent());

        boolean header = !Files.exists(path) || Files.size(path) == 0;

        try (BufferedWriter writer = Files.newBufferedWriter(
                path, StandardOpenOption.CREATE, StandardOpenOption.APPEND)) {

            if (header) {
                writer.write("EmployeeID,EmployeeName,Month,GrossSalary,NetSalary");
                writer.newLine();
            }

            writer.write(
                    escape(employee.getEmployeeId()) + "," +
                    escape(employee.getName()) + "," +
                    escape(month) + "," +
                    grossSalary + "," + netSalary);

            writer.newLine();
        }
    }

    // LOAD PAYROLL
    public static ArrayList<String[]> loadPayroll() throws IOException {

        ArrayList<String[]> records = new ArrayList<>();
        Path path = Paths.get(PAYROLL_FILE);

        if (!Files.exists(path)) return records;

        try (BufferedReader reader = Files.newBufferedReader(path)) {

            String line;
            boolean header = true;

            while ((line = reader.readLine()) != null) {

                if (header) {
                    header = false;
                    continue;
                }

                if (line.trim().isEmpty()) continue;

                try {
                    String[] data = parseCsvLine(line);
                    if (data.length >= 5) records.add(data);

                } catch (RuntimeException e) {
                    System.out.println("Skipping invalid payroll record: " + line);
                }
            }
        }

        return records;
    }

    // UPDATE PAYROLL
    public static boolean updatePayroll(
            String employeeId,
            String month,
            double grossSalary,
            double netSalary) throws IOException {

        ArrayList<String[]> records = loadPayroll();
        boolean found = false;

        for (String[] record : records) {
            if (record[0].equalsIgnoreCase(employeeId)
                    && record[2].equals(month)) {

                record[3] = String.valueOf(grossSalary);
                record[4] = String.valueOf(netSalary);
                found = true;
                break;
            }
        }

        if (found) rewritePayrollFile(records);
        return found;
    }

    // DELETE PAYROLL
    public static boolean deletePayroll(
            String employeeId, String month) throws IOException {

        ArrayList<String[]> records = loadPayroll();

        boolean removed = records.removeIf(record ->
                record[0].equalsIgnoreCase(employeeId)
                        && record[2].equals(month));

        if (removed) rewritePayrollFile(records);
        return removed;
    }

    // REWRITE PAYROLL CSV
    private static void rewritePayrollFile(ArrayList<String[]> records)
            throws IOException {

        Path path = Paths.get(PAYROLL_FILE);
        Files.createDirectories(path.getParent());

        try (BufferedWriter writer = Files.newBufferedWriter(
                path, StandardOpenOption.CREATE,
                StandardOpenOption.TRUNCATE_EXISTING,
                StandardOpenOption.WRITE)) {

            writer.write("EmployeeID,EmployeeName,Month,GrossSalary,NetSalary");
            writer.newLine();

            for (String[] record : records) {
                if (record.length < 5) continue;

                writer.write(
                        escape(record[0]) + "," +
                        escape(record[1]) + "," +
                        escape(record[2]) + "," +
                        record[3] + "," + record[4]);

                writer.newLine();
            }
        }
    }

    // SAVE ACTIVITY
    public static void saveActivity(
            String activity,
            String description,
            String category,
            String status) throws IOException {

        Path path = Paths.get(ACTIVITY_FILE);
        Files.createDirectories(path.getParent());

        boolean header = !Files.exists(path) || Files.size(path) == 0;
        String date = LocalDateTime.now().format(DATE_FORMAT);

        try (BufferedWriter writer = Files.newBufferedWriter(
                path, StandardOpenOption.CREATE, StandardOpenOption.APPEND)) {

            if (header) {
                writer.write("Activity,Description,Category,Date,Status");
                writer.newLine();
            }

            writer.write(
                    escape(activity) + "," +
                    escape(description) + "," +
                    escape(category) + "," +
                    escape(date) + "," + escape(status));

            writer.newLine();
        }
    }

    // LOAD ACTIVITIES
    public static ArrayList<String[]> loadActivities() throws IOException {

        ArrayList<String[]> activities = new ArrayList<>();
        Path path = Paths.get(ACTIVITY_FILE);

        if (!Files.exists(path)) return activities;

        try (BufferedReader reader = Files.newBufferedReader(path)) {

            String line;
            boolean header = true;

            while ((line = reader.readLine()) != null) {

                if (header) {
                    header = false;
                    continue;
                }

                if (line.trim().isEmpty()) continue;

                try {
                    String[] data = parseCsvLine(line);
                    if (data.length >= 5) activities.add(data);

                } catch (RuntimeException e) {
                    System.out.println("Skipping invalid activity record: " + line);
                }
            }
        }

        return activities;
    }

    // CSV ESCAPE
    private static String escape(String value) {
        if (value == null) return "";
        return "\"" + value.replace("\"", "\"\"") + "\"";
    }

    // CSV PARSER
    private static String[] parseCsvLine(String line) {

        ArrayList<String> values = new ArrayList<>();
        StringBuilder value = new StringBuilder();
        boolean insideQuotes = false;

        for (int i = 0; i < line.length(); i++) {

            char ch = line.charAt(i);

            if (ch == '"') {

                if (insideQuotes && i + 1 < line.length()
                        && line.charAt(i + 1) == '"') {

                    value.append('"');
                    i++;

                } else {
                    insideQuotes = !insideQuotes;
                }

            } else if (ch == ',' && !insideQuotes) {

                values.add(value.toString());
                value.setLength(0);

            } else {
                value.append(ch);
            }
        }

        values.add(value.toString());
        return values.toArray(new String[0]);
    }
}
