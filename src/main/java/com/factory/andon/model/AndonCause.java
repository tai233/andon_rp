package com.factory.andon.model;

import jakarta.persistence.*;

@Entity
@Table(name = "andon_cause")
public class AndonCause {
    @Id @Column(name = "cause_id")
    private Integer causeId;
    @Column(name = "cause_name", nullable = false, length = 50)
    private String causeName;
    @Column(name = "sort_order", nullable = false)
    private Integer sortOrder;

    public Integer getCauseId() { return causeId; }
    public void setCauseId(Integer v) { this.causeId = v; }
    public String getCauseName() { return causeName; }
    public void setCauseName(String v) { this.causeName = v; }
    public Integer getSortOrder() { return sortOrder; }
    public void setSortOrder(Integer v) { this.sortOrder = v; }
}
