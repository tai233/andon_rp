package com.factory.andon.model;

import jakarta.persistence.*;

@Entity
@Table(name = "technician")
public class Technician {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @Column(name = "emp_code", nullable = false, unique = true, length = 30)
    private String empCode;
    @Column(name = "full_name", nullable = false, length = 100)
    private String fullName;

    @Column(name = "department", length = 100)
    private String department;
    @Column(name = "job_title", length = 100)
    private String jobTitle;

    public Long getId() { return id; }
    public String getEmpCode() { return empCode; }
    public void setEmpCode(String v) { this.empCode = v; }
    public String getFullName() { return fullName; }
    public void setFullName(String v) { this.fullName = v; }
    public String getDepartment() { return department; }
    public void setDepartment(String v) { this.department = v; }
    public String getJobTitle() { return jobTitle; }
    public void setJobTitle(String v) { this.jobTitle = v; }
}
