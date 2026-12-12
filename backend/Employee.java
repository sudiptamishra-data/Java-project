
public abstract class Employee {

    private String employeeId;
    private String name;
    private String email;
    private String department;
    private double basicSalary;

    public Employee(String employeeId, String name,
                    String email, String department,
                    double basicSalary) {

        this.employeeId = employeeId;
        this.name = name;
        this.email = email;
        this.department = department;
        this.basicSalary = basicSalary;
    }

    public String getEmployeeId() {
        return employeeId;
    }

    public String getName() {
        return name;
    }

    public String getEmail() {
        return email;
    }

    public String getDepartment() {
        return department;
    }

    public double getBasicSalary() {
        return basicSalary;
    }

    public abstract double calculateSalary();

    public abstract String getEmployeeType();
}
