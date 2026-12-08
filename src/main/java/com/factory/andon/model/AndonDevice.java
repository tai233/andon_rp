package com.factory.andon.model;

import jakarta.persistence.*;

@Entity
@Table(name = "andon_device")
public class AndonDevice {
    @Id @Column(name = "qr_name", length = 50)
    private String qrName;
    @Column(length = 200)
    private String note;
    @Column(name = "is_active", nullable = false)
    private boolean active = true;

    public String getQrName() { return qrName; }
    public void setQrName(String v) { this.qrName = v; }
    public String getNote() { return note; }
    public void setNote(String v) { this.note = v; }
    public boolean isActive() { return active; }
    public void setActive(boolean v) { this.active = v; }
}
