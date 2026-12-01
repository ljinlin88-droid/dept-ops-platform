package com.aidept.ops.entity;

import com.aidept.ops.common.PromoVideoType;
import com.aidept.ops.common.SystemStatus;
import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(
        name = "managed_system",
        indexes = {
                @Index(name = "idx_managed_system_category", columnList = "category_id"),
                @Index(name = "idx_managed_system_status", columnList = "status"),
                @Index(name = "idx_managed_system_name", columnList = "name")
        }
)
public class ManagedSystem {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "category_id", nullable = false)
    private SystemCategory category;

    @Column(name = "system_code", nullable = false, unique = true, length = 64)
    private String systemCode;

    @Column(name = "name", nullable = false, length = 128)
    private String name;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 32)
    private SystemStatus status = SystemStatus.RUNNING;

    @Column(name = "summary", length = 300)
    private String summary;

    @Column(name = "description", nullable = false, columnDefinition = "TEXT")
    private String description;

    @Enumerated(EnumType.STRING)
    @Column(name = "promo_video_type", nullable = false, length = 16)
    private PromoVideoType promoVideoType = PromoVideoType.NONE;

    @Column(name = "promo_video_url", length = 512)
    private String promoVideoUrl;

    @Column(name = "dev_owner", nullable = false, length = 64)
    private String devOwner;

    @Column(name = "dev_owner_contact", length = 128)
    private String devOwnerContact;

    @Column(name = "ops_owner", nullable = false, length = 64)
    private String opsOwner;

    @Column(name = "ops_owner_contact", length = 128)
    private String opsOwnerContact;

    @Column(name = "access_url", length = 512)
    private String accessUrl;

    @Column(name = "repo_url", length = 512)
    private String repoUrl;

    @OneToMany(mappedBy = "system", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("sortOrder ASC, id ASC")
    private List<ServerDeployment> deployments = new ArrayList<>();

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    @Version
    @Column(name = "version", nullable = false)
    private Long version = 0L;

    @PrePersist
    protected void onCreate() {
        LocalDateTime now = LocalDateTime.now();
        this.createdAt = now;
        this.updatedAt = now;
        if (this.status == null) {
            this.status = SystemStatus.RUNNING;
        }
        if (this.promoVideoType == null) {
            this.promoVideoType = PromoVideoType.NONE;
        }
        if (this.version == null) {
            this.version = 0L;
        }
    }

    @PreUpdate
    protected void onUpdate() {
        this.updatedAt = LocalDateTime.now();
    }

    public void addDeployment(ServerDeployment deployment) {
        deployment.setSystem(this);
        this.deployments.add(deployment);
    }

    public void clearDeployments() {
        for (ServerDeployment deployment : this.deployments) {
            deployment.setSystem(null);
        }
        this.deployments.clear();
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public SystemCategory getCategory() {
        return category;
    }

    public void setCategory(SystemCategory category) {
        this.category = category;
    }

    public String getSystemCode() {
        return systemCode;
    }

    public void setSystemCode(String systemCode) {
        this.systemCode = systemCode;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public SystemStatus getStatus() {
        return status;
    }

    public void setStatus(SystemStatus status) {
        this.status = status;
    }

    public String getSummary() {
        return summary;
    }

    public void setSummary(String summary) {
        this.summary = summary;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    public PromoVideoType getPromoVideoType() {
        return promoVideoType;
    }

    public void setPromoVideoType(PromoVideoType promoVideoType) {
        this.promoVideoType = promoVideoType;
    }

    public String getPromoVideoUrl() {
        return promoVideoUrl;
    }

    public void setPromoVideoUrl(String promoVideoUrl) {
        this.promoVideoUrl = promoVideoUrl;
    }

    public String getDevOwner() {
        return devOwner;
    }

    public void setDevOwner(String devOwner) {
        this.devOwner = devOwner;
    }

    public String getDevOwnerContact() {
        return devOwnerContact;
    }

    public void setDevOwnerContact(String devOwnerContact) {
        this.devOwnerContact = devOwnerContact;
    }

    public String getOpsOwner() {
        return opsOwner;
    }

    public void setOpsOwner(String opsOwner) {
        this.opsOwner = opsOwner;
    }

    public String getOpsOwnerContact() {
        return opsOwnerContact;
    }

    public void setOpsOwnerContact(String opsOwnerContact) {
        this.opsOwnerContact = opsOwnerContact;
    }

    public String getAccessUrl() {
        return accessUrl;
    }

    public void setAccessUrl(String accessUrl) {
        this.accessUrl = accessUrl;
    }

    public String getRepoUrl() {
        return repoUrl;
    }

    public void setRepoUrl(String repoUrl) {
        this.repoUrl = repoUrl;
    }

    public List<ServerDeployment> getDeployments() {
        return deployments;
    }

    public void setDeployments(List<ServerDeployment> deployments) {
        this.deployments = deployments;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(LocalDateTime createdAt) {
        this.createdAt = createdAt;
    }

    public LocalDateTime getUpdatedAt() {
        return updatedAt;
    }

    public void setUpdatedAt(LocalDateTime updatedAt) {
        this.updatedAt = updatedAt;
    }

    public Long getVersion() {
        return version == null ? 0L : version;
    }

    public void setVersion(Long version) {
        this.version = version == null ? 0L : version;
    }
}
