package com.factory.andon.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.time.LocalDateTime;
import org.springframework.format.annotation.DateTimeFormat;

public class RepairForm {
    private String ft;
    private Long id;
    private String qrName;
    private String assetCode;
    @DateTimeFormat(pattern = "yyyy-MM-dd'T'HH:mm")
    private LocalDateTime start;

    @NotNull(message = "{valid.cause.required}")
    private Integer causeId;

    @NotBlank(message = "{valid.worker.required}")
    @Size(min = 2, max = 100, message = "{valid.worker.size}")
    private String workerName;

    @NotBlank(message = "{valid.emp.required}")
    @Pattern(regexp = "[A-Za-z0-9._-]{1,30}", message = "{valid.emp.pattern}")
    private String empCode;

    @NotNull(message = "{valid.finish.required}")
    @DateTimeFormat(pattern = "yyyy-MM-dd'T'HH:mm")
    private LocalDateTime finish;

    @Size(max = 500, message = "{valid.note.size}")
    private String note;

    public String getFt() { return ft; }
    public void setFt(String v) { this.ft = v; }
    public Long getId() { return id; }
    public void setId(Long v) { this.id = v; }
    public String getQrName() { return qrName; }
    public void setQrName(String v) { this.qrName = v; }
    public String getAssetCode() { return assetCode; }
    public void setAssetCode(String v) { this.assetCode = v; }
    public LocalDateTime getStart() { return start; }
    public void setStart(LocalDateTime v) { this.start = v; }
    public Integer getCauseId() { return causeId; }
    public void setCauseId(Integer v) { this.causeId = v; }
    public String getWorkerName() { return workerName; }
    public void setWorkerName(String v) { this.workerName = v; }
    public String getEmpCode() { return empCode; }
    public void setEmpCode(String v) { this.empCode = v; }
    public LocalDateTime getFinish() { return finish; }
    public void setFinish(LocalDateTime v) { this.finish = v; }
    public String getNote() { return note; }
    public void setNote(String v) { this.note = v; }

}
