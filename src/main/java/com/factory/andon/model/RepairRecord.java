package com.factory.andon.model;

import jakarta.persistence.*;
import java.time.Duration;
import java.time.LocalDateTime;

@Entity
@Table(name = "repair_record", indexes = @Index(name = "idx_rr_start", columnList = "start_time"))
public class RepairRecord {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(optional = false) @JoinColumn(name = "qr_name", nullable = false)
    private AndonDevice device;

    @ManyToOne @JoinColumn(name = "asset_code")
    private AndonAsset asset;

    @ManyToOne(optional = false) @JoinColumn(name = "cause_id", nullable = false)
    private AndonCause cause;

    @Column(name = "start_time", nullable = false)
    private LocalDateTime startTime;
    @Column(name = "finish_time", nullable = false)
    private LocalDateTime finishTime;
    @Column(name = "worker_name", nullable = false, length = 100)
    private String workerName;
    @Column(name = "emp_code", nullable = false, length = 30)
    private String empCode;
    @Column(length = 500)
    private String note;
    @Column(name = "created_at")
    private LocalDateTime createdAt;
    @Column(name = "updated_at")
    private LocalDateTime updatedAt;

    @PrePersist void onCreate() { createdAt = LocalDateTime.now(); updatedAt = createdAt; }
    @PreUpdate void onUpdate() { updatedAt = LocalDateTime.now(); }

    public long getMinutes() { return Duration.between(startTime, finishTime).toMinutes(); }

    public Long getId() { return id; }
    public AndonDevice getDevice() { return device; }
    public void setDevice(AndonDevice v) { this.device = v; }
    public AndonAsset getAsset() { return asset; }
    public void setAsset(AndonAsset v) { this.asset = v; }
    public AndonCause getCause() { return cause; }
    public void setCause(AndonCause v) { this.cause = v; }
    public LocalDateTime getStartTime() { return startTime; }
    public void setStartTime(LocalDateTime v) { this.startTime = v; }
    public LocalDateTime getFinishTime() { return finishTime; }
    public void setFinishTime(LocalDateTime v) { this.finishTime = v; }
    public String getWorkerName() { return workerName; }
    public void setWorkerName(String v) { this.workerName = v; }
    public String getEmpCode() { return empCode; }
    public void setEmpCode(String v) { this.empCode = v; }
    public String getNote() { return note; }
    public void setNote(String v) { this.note = v; }
}
