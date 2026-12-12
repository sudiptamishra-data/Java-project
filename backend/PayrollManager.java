
import java.util.ArrayList;

public class PayrollManager {

    private ArrayList<Employee> payrollRecords;

    public PayrollManager() {
        payrollRecords = new ArrayList<>();
    }

    // Process employee payroll
    public double processPayroll(Employee employee) {

        if (employee == null) {
            throw new IllegalArgumentException(
                "Employee cannot be null!"
            );
        }

        double netSalary = employee.calculateSalary();

        if (netSalary < 0) {
            throw new IllegalArgumentException(
                "Salary cannot be negative!"
            );
        }

        payrollRecords.add(employee);

        return netSalary;
    }

    // Calculate gross salary
    public double calculateGrossSalary(Employee employee) {

        if (employee == null) {
            throw new IllegalArgumentException(
                "Employee cannot be null!"
            );
        }

        return employee.getBasicSalary()
                + getAdditionalAmount(employee);
    }

    // Get allowance or bonus based on employee type
    private double getAdditionalAmount(Employee employee) {

        if (employee instanceof FullTimeEmployee) {
            return ((FullTimeEmployee) employee).getAllowance();
        }

        if (employee instanceof Contractor) {
            return ((Contractor) employee).getContractBonus();
        }

        return 0;
    }

    // Get total payroll records
    public int getPayrollCount() {
        return payrollRecords.size();
    }

    // View payroll records
    public ArrayList<Employee> getPayrollRecords() {
        return payrollRecords;
    }

}
