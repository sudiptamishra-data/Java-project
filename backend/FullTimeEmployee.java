
public class FullTimeEmployee extends Employee {

    private double allowance;
    private double deductions;

    public FullTimeEmployee(String employeeId, String name,
                            String email, String department,
                            double basicSalary,
                            double allowance, double deductions) {

        super(employeeId, name, email, department, basicSalary);

        this.allowance = allowance;
        this.deductions = deductions;
    }

    @Override
    public double calculateSalary() {
        return getBasicSalary() + allowance - deductions;
    }

    @Override
    public String getEmployeeType() {
        return "Full-Time";
    }

    public double getAllowance() {
        return allowance;
    }

    public double getDeductions() {
        return deductions;
    }
}
