package com.factory.andon.model;

import jakarta.persistence.*;

@Entity
@Table(name = "andon_asset")
public class AndonAsset {
    @Id @Column(name = "asset_code", length = 50)
    private String assetCode;

    @ManyToOne(optional = false) @JoinColumn(name = "qr_name", nullable = false)
    private AndonDevice device;

    @Column(length = 200)
    private String note;
    @Column(name = "is_active", nullable = false)
    private boolean active = true;

    public String getAssetCode() { return assetCode; }
    public void setAssetCode(String v) { this.assetCode = v; }
    public AndonDevice getDevice() { return device; }
    public void setDevice(AndonDevice v) { this.device = v; }
    public String getNote() { return note; }
    public void setNote(String v) { this.note = v; }
    public boolean isActive() { return active; }
    public void setActive(boolean v) { this.active = v; }
}
