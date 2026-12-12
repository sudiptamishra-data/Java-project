
document.addEventListener("DOMContentLoaded", function () {

    // =====================================
    // SHARED HELPERS
    // =====================================

    const formatCurrency = amount =>
        "₹" + Number(amount || 0).toLocaleString("en-IN", {
            maximumFractionDigits: 2
        });

    const currentDate = document.getElementById("currentDate");

    if (currentDate) {
        currentDate.textContent = new Date().toLocaleDateString("en-IN", {
            day: "numeric",
            month: "long",
            year: "numeric"
        });
    }


    // =====================================
    // DASHBOARD
    // =====================================

    const dashboardEmployees = document.getElementById("totalEmployees");

    if (dashboardEmployees) {

        const departmentCount = document.getElementById("totalDepartments");
        const totalPayrollElement = document.getElementById("totalPayroll");
        const totalRecordsElement = document.getElementById("totalRecords");
        const recentEmployeesBody = document.getElementById("recentEmployees");

        async function loadDashboard() {

            if (recentEmployeesBody) {
                recentEmployeesBody.innerHTML = `
                    <tr><td colspan="4" class="empty-state">
                        Loading employee details...
                    </td></tr>`;
            }

            try {
                const [employeeResponse, payrollResponse] =
                    await Promise.all([
                        fetch("/api/employees"),
                        fetch("/api/payroll")
                    ]);

                if (!employeeResponse.ok) {
                    throw new Error("Could not load employees from the server.");
                }

                const employees = await employeeResponse.json();

                if (!Array.isArray(employees)) {
                    throw new Error("Invalid employee data received.");
                }

                dashboardEmployees.textContent = employees.length;

                const departments = new Set(
                    employees
                        .map(employee => String(employee.department || "").trim())
                        .filter(Boolean)
                );

                if (departmentCount) {
                    departmentCount.textContent = departments.size;
                }

                if (recentEmployeesBody) {

                    recentEmployeesBody.innerHTML = "";

                    if (employees.length === 0) {
                        recentEmployeesBody.innerHTML = `
                            <tr>
                                <td colspan="4" class="empty-state">
                                    No employees added yet.
                                </td>
                            </tr>`;
                    } else {

                        employees.slice().reverse().slice(0, 5).forEach(employee => {

                            const basic = Number(employee.basicSalary || 0);
                            const allowance = Number(employee.additionalAmount || 0);
                            const deductions = Number(employee.deductions || 0);
                            const salary = basic + allowance - deductions;

                            const row = document.createElement("tr");

                            const employeeCell = document.createElement("td");
                            employeeCell.textContent =
                                `${employee.name || "Unnamed"} (${employee.employeeId || ""})`;

                            const departmentCell = document.createElement("td");
                            departmentCell.textContent =
                                employee.department || "Not specified";

                            const salaryCell = document.createElement("td");
                            salaryCell.textContent = formatCurrency(salary);

                            const statusCell = document.createElement("td");
                            const status = document.createElement("span");
                            status.className = "dashboard-status";
                            status.textContent = "Active";
                            statusCell.appendChild(status);

                            row.append(
                                employeeCell,
                                departmentCell,
                                salaryCell,
                                statusCell
                            );

                            recentEmployeesBody.appendChild(row);
                        });
                    }
                }

                if (payrollResponse.ok) {

                    const payroll = await payrollResponse.json();

                    if (Array.isArray(payroll)) {

                        const totalPayroll = payroll.reduce(
                            (sum, record) =>
                                sum + Number(record.netSalary || 0),
                            0
                        );

                        if (totalPayrollElement) {
                            totalPayrollElement.textContent =
                                formatCurrency(totalPayroll);
                        }

                        if (totalRecordsElement) {
                            totalRecordsElement.textContent = payroll.length;
                        }
                    }
                } else {
                    if (totalPayrollElement) {
                        totalPayrollElement.textContent = "Unavailable";
                    }
                    if (totalRecordsElement) {
                        totalRecordsElement.textContent = "—";
                    }
                }

            } catch (error) {

                console.error("Dashboard loading error:", error);

                if (recentEmployeesBody) {
                    recentEmployeesBody.innerHTML = `
                        <tr>
                            <td colspan="4" class="empty-state">
                                Unable to load employees. Please check that the
                                Java server is running.
                            </td>
                        </tr>`;
                }

                dashboardEmployees.textContent = "—";

                if (departmentCount) departmentCount.textContent = "—";
                if (totalPayrollElement) totalPayrollElement.textContent = "—";
                if (totalRecordsElement) totalRecordsElement.textContent = "—";
            }
        }

        loadDashboard();
    }


    // =====================================
    // EMPLOYEE MANAGEMENT
    // =====================================

    const employeeForm = document.getElementById("employeeForm");

    if (employeeForm) {

        const employeeTableBody = document.getElementById("employeeTableBody");
        const searchInput = document.getElementById("searchEmployee");
        const formMessage = document.getElementById("formMessage");

        const employeeIdInput = document.getElementById("empId");
        const employeeNameInput = document.getElementById("empName");
        const employeeEmailInput = document.getElementById("empEmail");
        const employeeDepartmentInput = document.getElementById("empDepartment");
        const employeeTypeInput = document.getElementById("empType");
        const employeeSalaryInput = document.getElementById("empSalary");
        const employeeAdditionalInput = document.getElementById("empAdditional");
        const employeeDeductionsInput = document.getElementById("empDeductions");

        const formTitle = document.getElementById("employeeFormTitle");
        const formSubtitle = document.getElementById("employeeFormSubtitle");
        const submitButton = document.getElementById("employeeSubmitButton");
        const cancelEditButton = document.getElementById("cancelEditButton");

        let employees = [];
        let editingEmployeeId = null;

        function showEmployeeMessage(message, color = "#64748b") {
            if (formMessage) {
                formMessage.textContent = message;
                formMessage.style.color = color;
            }
        }

        function resetEmployeeForm() {
            employeeForm.reset();
            editingEmployeeId = null;
            employeeIdInput.readOnly = false;

            if (formTitle) formTitle.textContent = "Add New Employee";

            if (formSubtitle) {
                formSubtitle.textContent = "Enter employee details below.";
            }

            if (submitButton) submitButton.textContent = "Add Employee";

            if (cancelEditButton) {
                cancelEditButton.style.display = "none";
            }

            showEmployeeMessage("");
        }

        function updateEmployeeStats() {

            const count = document.getElementById("employeeCount");
            const fullTime = document.getElementById("fullTimeCount");
            const contractors = document.getElementById("contractorCount");

            if (count) count.textContent = employees.length;

            if (fullTime) {
                fullTime.textContent =
                    employees.filter(e => e.type === "Full-Time").length;
            }

            if (contractors) {
                contractors.textContent =
                    employees.filter(e => e.type === "Contractor").length;
            }
        }

        function renderEmployees(searchText = "") {

            if (!employeeTableBody) return;

            const filtered = employees.filter(employee => {

                const id = String(employee.id || "").toLowerCase();
                const name = String(employee.name || "").toLowerCase();
                const department =
                    String(employee.department || "").toLowerCase();

                return id.includes(searchText) ||
                    name.includes(searchText) ||
                    department.includes(searchText);
            });

            employeeTableBody.innerHTML = "";

            if (filtered.length === 0) {
                employeeTableBody.innerHTML = `
                    <tr>
                        <td colspan="6" class="empty-state">
                            No matching employees found.
                        </td>
                    </tr>`;
            }

            filtered.forEach(employee => {

                const row = document.createElement("tr");

                [
                    employee.id,
                    employee.name,
                    employee.department,
                    employee.type,
                    formatCurrency(employee.salary)
                ].forEach(value => {

                    const cell = document.createElement("td");
                    cell.textContent = value ?? "";
                    row.appendChild(cell);
                });

                const actionCell = document.createElement("td");

                const editButton = document.createElement("button");
                editButton.textContent = "Edit";
                editButton.className = "edit-btn";
                editButton.type = "button";

                editButton.addEventListener("click", () =>
                    startEditingEmployee(employee)
                );

                const deleteButton = document.createElement("button");
                deleteButton.textContent = "Delete";
                deleteButton.className = "delete-btn";
                deleteButton.type = "button";

                deleteButton.addEventListener("click", () =>
                    deleteEmployee(employee.id)
                );

                actionCell.append(editButton, deleteButton);
                row.appendChild(actionCell);
                employeeTableBody.appendChild(row);
            });

            updateEmployeeStats();
        }

        async function loadEmployees() {

            try {
                const response = await fetch("/api/employees");

                if (!response.ok) {
                    throw new Error("Unable to load employees.");
                }

                const data = await response.json();

                employees = data.map(employee => ({
                    id: employee.employeeId,
                    name: employee.name,
                    email: employee.email,
                    department: employee.department,
                    type: employee.type,
                    salary: Number(employee.basicSalary || 0),
                    additionalAmount: Number(employee.additionalAmount || 0),
                    deductions: Number(employee.deductions || 0),
                    netSalary: Number(employee.netSalary || 0)
                }));

                renderEmployees(
                    searchInput
                        ? searchInput.value.trim().toLowerCase()
                        : ""
                );

            } catch (error) {

                console.error("Employee loading error:", error);

                showEmployeeMessage(
                    "Unable to connect to the Java server.",
                    "#dc2626"
                );
            }
        }

        function startEditingEmployee(employee) {

            editingEmployeeId = employee.id;

            employeeIdInput.value = employee.id;
            employeeNameInput.value = employee.name;
            employeeEmailInput.value = employee.email;
            employeeDepartmentInput.value = employee.department;
            employeeTypeInput.value = employee.type;
            employeeSalaryInput.value = employee.salary;

            if (employeeAdditionalInput) {
                employeeAdditionalInput.value = employee.additionalAmount;
            }

            if (employeeDeductionsInput) {
                employeeDeductionsInput.value = employee.deductions;
            }

            employeeIdInput.readOnly = true;

            if (formTitle) formTitle.textContent = "Edit Employee";

            if (formSubtitle) {
                formSubtitle.textContent =
                    "Update the employee details below.";
            }

            if (submitButton) {
                submitButton.textContent = "Update Employee";
            }

            if (cancelEditButton) {
                cancelEditButton.style.display = "inline-block";
            }

            showEmployeeMessage(
                "Editing employee: " + employee.name,
                "#2563eb"
            );

            employeeForm.scrollIntoView({
                behavior: "smooth",
                block: "start"
            });
        }

        employeeForm.addEventListener("submit", async function (event) {

            event.preventDefault();

            const employee = {
                employeeId: employeeIdInput.value.trim(),
                name: employeeNameInput.value.trim(),
                email: employeeEmailInput.value.trim(),
                department: employeeDepartmentInput.value,
                type: employeeTypeInput.value,
                basicSalary: Number(employeeSalaryInput.value),
                additionalAmount: employeeAdditionalInput
                    ? Number(employeeAdditionalInput.value || 0) : 0,
                deductions: employeeDeductionsInput
                    ? Number(employeeDeductionsInput.value || 0) : 0
            };

            if (
                !employee.employeeId ||
                !employee.name ||
                !employee.email ||
                !employee.department ||
                !employee.type
            ) {
                showEmployeeMessage(
                    "Please fill in all employee details.",
                    "#dc2626"
                );
                return;
            }

            if (
                !Number.isFinite(employee.basicSalary) ||
                employee.basicSalary <= 0
            ) {
                showEmployeeMessage(
                    "Enter a valid basic salary.",
                    "#dc2626"
                );
                return;
            }

            if (
                !Number.isFinite(employee.additionalAmount) ||
                employee.additionalAmount < 0 ||
                !Number.isFinite(employee.deductions) ||
                employee.deductions < 0
            ) {
                showEmployeeMessage(
                    "Allowance and deductions must be valid amounts.",
                    "#dc2626"
                );
                return;
            }

            if (
                employee.deductions >
                employee.basicSalary + employee.additionalAmount
            ) {
                showEmployeeMessage(
                    "Deductions cannot exceed total salary.",
                    "#dc2626"
                );
                return;
            }

            const isEditing = editingEmployeeId !== null;

            const url = isEditing
                ? "/api/employees/" + encodeURIComponent(editingEmployeeId)
                : "/api/employees";

            try {

                showEmployeeMessage(
                    isEditing
                        ? "Updating employee..."
                        : "Saving employee..."
                );

                const response = await fetch(url, {
                    method: isEditing ? "PUT" : "POST",
                    headers: { "Content-Type": "application/json" },
                    body: JSON.stringify(employee)
                });

                const result = await response.json();

                if (!response.ok) {
                    throw new Error(
                        result.error || "Unable to save employee."
                    );
                }

                resetEmployeeForm();
                await loadEmployees();

                showEmployeeMessage(
                    isEditing
                        ? "Employee updated successfully!"
                        : "Employee added successfully!",
                    "#16a34a"
                );

            } catch (error) {

                showEmployeeMessage(error.message, "#dc2626");
                console.error("Employee saving error:", error);
            }
        });

        async function deleteEmployee(employeeId) {

            const employee = employees.find(e => e.id === employeeId);

            if (!employee) return;

            if (!confirm(
                "Are you sure you want to delete " +
                employee.name + " (" + employee.id + ")?"
            )) return;

            try {

                const response = await fetch(
                    "/api/employees/" + encodeURIComponent(employeeId),
                    { method: "DELETE" }
                );

                const result = await response.json();

                if (!response.ok) {
                    throw new Error(
                        result.error || "Unable to delete employee."
                    );
                }

                if (editingEmployeeId === employeeId) {
                    resetEmployeeForm();
                }

                await loadEmployees();

                showEmployeeMessage(
                    "Employee deleted successfully!",
                    "#16a34a"
                );

            } catch (error) {

                showEmployeeMessage(error.message, "#dc2626");
                console.error("Employee deletion error:", error);
            }
        }

        if (cancelEditButton) {
            cancelEditButton.addEventListener(
                "click",
                resetEmployeeForm
            );
        }

        if (searchInput) {
            searchInput.addEventListener("input", function () {
                renderEmployees(
                    searchInput.value.trim().toLowerCase()
                );
            });
        }

        loadEmployees();
    }


    // =====================================
    // PAYROLL MANAGEMENT
    // =====================================

    const payrollForm = document.getElementById("payrollForm");

    const employeeInput = document.getElementById("payEmployee");
    const monthInput = document.getElementById("payMonth");

    const basicInput = document.getElementById("basicSalary");
    const allowanceInput = document.getElementById("allowance");
    const deductionInput = document.getElementById("deduction");

    const grossOutput = document.getElementById("grossSalary");
    const netOutput = document.getElementById("netSalary");

    const calculateBtn = document.getElementById("calculateBtn");

    // Your HTML uses a CLASS, not an ID, for this button.
    const savePayrollBtn = document.querySelector(".save-payroll-btn");

    const cancelPayrollEditBtn =
        document.getElementById("cancelPayrollEditBtn");

    const payrollMessage = document.getElementById("payrollMessage");
    const payrollTableBody = document.getElementById("payrollTableBody");

    const grossSummary = document.getElementById("grossSummary");
    const netSummary = document.getElementById("netSummary");
    const payrollCount = document.getElementById("payrollCount");

    let payrollEmployees = [];
    let payrollRecords = [];
    let editingPayroll = null;


    // CURRENCY FORMATTER

    function formatPayrollCurrency(amount) {

        return "₹" + Number(amount || 0).toLocaleString("en-IN", {
            minimumFractionDigits: 2,
            maximumFractionDigits: 2
        });
    }


    // PAYROLL MESSAGE

    function showPayrollMessage(message, success = false) {

        if (!payrollMessage) return;

        payrollMessage.textContent = message;

        payrollMessage.style.color =
            success ? "#16a34a" : "#dc2626";
    }


    // LOAD EMPLOYEES FOR PAYROLL

    async function loadPayrollEmployees() {

        try {

            const response = await fetch("/api/employees");

            if (!response.ok) {
                throw new Error("Unable to load employees.");
            }

            payrollEmployees = await response.json();

            let datalist = document.getElementById(
                "payrollEmployeeSuggestions"
            );

            if (!datalist) {

                datalist = document.createElement("datalist");
                datalist.id = "payrollEmployeeSuggestions";

                document.body.appendChild(datalist);
            }

            datalist.innerHTML = "";

            payrollEmployees.forEach(employee => {

                const option = document.createElement("option");

                option.value = employee.employeeId;
                option.label = employee.name;

                datalist.appendChild(option);
            });

            if (employeeInput) {
                employeeInput.setAttribute(
                    "list",
                    "payrollEmployeeSuggestions"
                );
            }

        } catch (error) {

            console.error("Payroll employee loading error:", error);

            showPayrollMessage("Unable to load employees.");
        }
    }


    // EMPLOYEE ID AUTOFILL

    function findPayrollEmployee() {

        if (!employeeInput || editingPayroll) return;

        const employee = payrollEmployees.find(emp =>
            String(emp.employeeId).toLowerCase() ===
            employeeInput.value.trim().toLowerCase()
        );

        if (employee && basicInput) {

            basicInput.value = employee.basicSalary;

            calculateSalary();
        }
    }

    if (employeeInput) {

        employeeInput.addEventListener(
            "change",
            findPayrollEmployee
        );

        employeeInput.addEventListener(
            "blur",
            findPayrollEmployee
        );
    }


    // =====================================
    // CALCULATE SALARY
    // =====================================

    function calculateSalary() {

        const basic = Number(basicInput?.value) || 0;
        const allowance = Number(allowanceInput?.value) || 0;
        const deduction = Number(deductionInput?.value) || 0;

        const gross = basic + allowance;
        const net = gross - deduction;

        // IMPORTANT: These are H2 elements, so use textContent.
        if (grossOutput) {
            grossOutput.textContent =
                formatPayrollCurrency(gross);
        }

        if (netOutput) {
            netOutput.textContent =
                formatPayrollCurrency(net);
        }

        return {
            gross,
            deduction,
            net
        };
    }


    // CALCULATE BUTTON

    if (calculateBtn) {

        calculateBtn.addEventListener("click", function () {

            const basic = Number(basicInput?.value);
            const allowance = Number(allowanceInput?.value);
            const deduction = Number(deductionInput?.value);

            if (
                !Number.isFinite(basic) ||
                !Number.isFinite(allowance) ||
                !Number.isFinite(deduction) ||
                basic < 0 ||
                allowance < 0 ||
                deduction < 0
            ) {
                showPayrollMessage(
                    "Please enter valid salary amounts."
                );
                return;
            }

            if (deduction > basic + allowance) {

                showPayrollMessage(
                    "Deductions cannot exceed gross salary."
                );

                return;
            }

            calculateSalary();

            showPayrollMessage(
                "Salary calculated successfully!",
                true
            );
        });
    }


    // =====================================
    // RESET PAYROLL FORM
    // =====================================

    function resetPayrollForm() {

        editingPayroll = null;

        if (payrollForm) {
            payrollForm.reset();
        }

        if (employeeInput) {
            employeeInput.readOnly = false;
        }

        if (monthInput) {
            monthInput.disabled = false;
        }

        if (savePayrollBtn) {
            savePayrollBtn.textContent = "Save Payroll";
        }

        if (cancelPayrollEditBtn) {
            cancelPayrollEditBtn.style.display = "none";
        }

        if (grossOutput) {
            grossOutput.textContent = "₹0.00";
        }

        if (netOutput) {
            netOutput.textContent = "₹0.00";
        }

        showPayrollMessage("");
    }

    if (cancelPayrollEditBtn) {

        cancelPayrollEditBtn.addEventListener(
            "click",
            resetPayrollForm
        );
    }


    // =====================================
    // DISPLAY PAYROLL HISTORY
    // =====================================

    function renderPayroll() {

        if (!payrollTableBody) return;

        payrollTableBody.innerHTML = "";

        if (payrollRecords.length === 0) {

            payrollTableBody.innerHTML = `
                <tr>
                    <td colspan="6" class="empty-state">
                        No payroll records available.
                    </td>
                </tr>`;

            return;
        }

        payrollRecords.forEach(record => {

            const row = document.createElement("tr");

            [
                record.employeeId,
                record.month,
                formatPayrollCurrency(record.grossSalary),
                formatPayrollCurrency(record.deductions),
                formatPayrollCurrency(record.netSalary)
            ].forEach(value => {

                const cell = document.createElement("td");

                cell.textContent = value ?? "";

                row.appendChild(cell);
            });

            const actionCell = document.createElement("td");

            const editButton = document.createElement("button");

            editButton.type = "button";
            editButton.textContent = "Edit";
            editButton.className = "edit-btn";

            editButton.addEventListener("click", () =>
                editPayroll(record)
            );

            const deleteButton = document.createElement("button");

            deleteButton.type = "button";
            deleteButton.textContent = "Delete";
            deleteButton.className = "delete-btn";

            deleteButton.addEventListener("click", () =>
                deletePayroll(record)
            );

            actionCell.append(editButton, deleteButton);

            row.appendChild(actionCell);

            payrollTableBody.appendChild(row);
        });
    }


    // =====================================
    // UPDATE PAYROLL SUMMARY
    // =====================================

    function updatePayrollStats() {

        const totalGross = payrollRecords.reduce(
            (sum, record) =>
                sum + Number(record.grossSalary || 0),
            0
        );

        const totalNet = payrollRecords.reduce(
            (sum, record) =>
                sum + Number(record.netSalary || 0),
            0
        );

        if (grossSummary) {
            grossSummary.textContent =
                formatPayrollCurrency(totalGross);
        }

        if (netSummary) {
            netSummary.textContent =
                formatPayrollCurrency(totalNet);
        }

        if (payrollCount) {
            payrollCount.textContent = payrollRecords.length;
        }
    }


    // =====================================
    // LOAD PAYROLL HISTORY
    // =====================================

    async function loadPayroll() {

        try {

            const response = await fetch("/api/payroll");

            if (!response.ok) {
                throw new Error("Unable to load payroll records.");
            }

            const data = await response.json();

            if (!Array.isArray(data)) {
                throw new Error(
                    "Invalid payroll response from server."
                );
            }

            payrollRecords = data;

            renderPayroll();
            updatePayrollStats();

        } catch (error) {

            console.error("Payroll loading error:", error);

            showPayrollMessage(error.message);
        }
    }


    // =====================================
    // EDIT PAYROLL
    // =====================================

    function editPayroll(record) {

        editingPayroll = {
            employeeId: record.employeeId,
            month: record.month
        };

        employeeInput.value = record.employeeId;
        monthInput.value = record.month;

        basicInput.value = record.grossSalary;
        allowanceInput.value = 0;
        deductionInput.value = record.deductions;

        employeeInput.readOnly = true;
        monthInput.disabled = true;

        if (savePayrollBtn) {
            savePayrollBtn.textContent = "Update Payroll";
        }

        if (cancelPayrollEditBtn) {
            cancelPayrollEditBtn.style.display = "inline-block";
        }

        calculateSalary();

        showPayrollMessage(
            "Editing payroll for " +
            record.employeeId + " - " + record.month,
            true
        );

        payrollForm.scrollIntoView({
            behavior: "smooth",
            block: "center"
        });
    }


    // =====================================
    // DELETE PAYROLL
    // =====================================

    async function deletePayroll(record) {

        const confirmed = confirm(
            "Are you sure you want to delete payroll for " +
            record.employeeId + " - " + record.month + "?"
        );

        if (!confirmed) return;

        try {

            const url = "/api/payroll/" +
                encodeURIComponent(record.employeeId) + "/" +
                encodeURIComponent(record.month);

            const response = await fetch(url, {
                method: "DELETE"
            });

            const result = await response.json();

            if (!response.ok) {
                throw new Error(
                    result.error || "Unable to delete payroll."
                );
            }

            if (
                editingPayroll &&
                editingPayroll.employeeId === record.employeeId &&
                editingPayroll.month === record.month
            ) {
                resetPayrollForm();
            }

            await loadPayroll();

            showPayrollMessage(
                "Payroll record deleted successfully!",
                true
            );

        } catch (error) {

            console.error("Payroll delete error:", error);

            showPayrollMessage(error.message);
        }
    }


    // =====================================
    // SAVE / UPDATE PAYROLL
    // =====================================

    if (payrollForm) {

        payrollForm.addEventListener("submit", async function (event) {

            event.preventDefault();

            const employeeId = editingPayroll
                ? editingPayroll.employeeId
                : employeeInput.value.trim();

            const month = editingPayroll
                ? editingPayroll.month
                : monthInput.value;

            if (!employeeId || !month) {

                showPayrollMessage(
                    "Please enter employee ID and month."
                );

                return;
            }

            if (!/^\d{4}-\d{2}$/.test(month)) {

                showPayrollMessage(
                    "Please select a valid payroll month."
                );

                return;
            }

            if (!editingPayroll) {

                const employee = payrollEmployees.find(emp =>
                    String(emp.employeeId).toLowerCase() ===
                    employeeId.toLowerCase()
                );

                if (!employee) {

                    showPayrollMessage(
                        "Employee ID not found."
                    );

                    return;
                }
            }

            const salary = calculateSalary();

            if (
                !Number.isFinite(salary.gross) ||
                !Number.isFinite(salary.deduction) ||
                !Number.isFinite(salary.net) ||
                salary.gross < 0 ||
                salary.deduction < 0 ||
                salary.deduction > salary.gross
            ) {

                showPayrollMessage(
                    "Please enter valid salary amounts."
                );

                return;
            }

            const isEditing = Boolean(editingPayroll);

            const url = isEditing
                ? "/api/payroll/" +
                    encodeURIComponent(employeeId) + "/" +
                    encodeURIComponent(month)
                : "/api/payroll";

            const payrollData = {
                employeeId: employeeId,
                month: month,
                grossSalary: salary.gross,
                deductions: salary.deduction,
                netSalary: salary.net
            };

            try {

                if (savePayrollBtn) {
                    savePayrollBtn.disabled = true;
                }

                showPayrollMessage(
                    isEditing
                        ? "Updating payroll..."
                        : "Saving payroll...",
                    true
                );

                const response = await fetch(url, {

                    method: isEditing ? "PUT" : "POST",

                    headers: {
                        "Content-Type": "application/json"
                    },

                    body: JSON.stringify(payrollData)
                });

                const result = await response.json();

                if (!response.ok) {

                    throw new Error(
                        result.error || "Unable to save payroll."
                    );
                }

                resetPayrollForm();

                await loadPayroll();

                showPayrollMessage(
                    isEditing
                        ? "Payroll updated successfully!"
                        : "Payroll saved successfully!",
                    true
                );

            } catch (error) {

                console.error("Payroll saving error:", error);

                showPayrollMessage(error.message);

            } finally {

                if (savePayrollBtn) {
                    savePayrollBtn.disabled = false;
                }
            }
        });
    }


    // =====================================
    // INITIAL PAYROLL LOADING
    // =====================================

    loadPayrollEmployees();
    loadPayroll();

});
