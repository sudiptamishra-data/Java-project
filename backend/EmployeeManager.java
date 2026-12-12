
import java.util.ArrayList;

public class EmployeeManager {

    private ArrayList<Employee> employees;

    public EmployeeManager() {
        employees = new ArrayList<>();
    }

    // Add employee
    public boolean addEmployee(Employee employee) {

        if (findEmployee(employee.getEmployeeId()) != null) {
            throw new IllegalArgumentException(
                "Employee ID already exists!"
            );
        }

        employees.add(employee);
        return true;
    }

    // View all employees
    public ArrayList<Employee> getAllEmployees() {
        return employees;
    }

    // Search employee by ID
    public Employee findEmployee(String employeeId) {

        for (Employee employee : employees) {

            if (employee.getEmployeeId().equalsIgnoreCase(employeeId)) {
                return employee;
            }
        }

        return null;
    }

    // Update employee
    public boolean updateEmployee(String employeeId, Employee updatedEmployee) {

        Employee existingEmployee = findEmployee(employeeId);

        if (existingEmployee == null) {
            return false;
        }

        int index = employees.indexOf(existingEmployee);

        employees.set(index, updatedEmployee);

        return true;
    }

    // Delete employee
    public boolean deleteEmployee(String employeeId) {

        Employee employee = findEmployee(employeeId);

        if (employee != null) {
            employees.remove(employee);
            return true;
        }

        return false;
    }

    // Get total employee count
    public int getEmployeeCount() {
        return employees.size();
    }
}
