
public class Contractor extends Employee {

    private double contractBonus;
    private double deductions;

    public Contractor(String employeeId, String name,
                      String email, String department,
                      double basicSalary,
                      double contractBonus, double deductions) {

        super(employeeId, name, email, department, basicSalary);

        this.contractBonus = contractBonus;
        this.deductions = deductions;
    }

    @Override
    public double calculateSalary() {
        return getBasicSalary() + contractBonus - deductions;
    }

    @Override
    public String getEmployeeType() {
        return "Contractor";
    }

    public double getContractBonus() {
        return contractBonus;
    }

    public double getDeductions() {
        return deductions;
    }
}
