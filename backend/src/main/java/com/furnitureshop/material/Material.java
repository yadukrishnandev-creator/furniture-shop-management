package com.furnitureshop.material;

import com.furnitureshop.branch.Branch;
import com.furnitureshop.user.User;
import jakarta.persistence.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(name = "materials")
public class Material {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 120)
    private String name;

    @Column(nullable = false, length = 100)
    private String brand;

    @Column(nullable = false, length = 255)
    private String specification;

    @Column(nullable = false, length = 30)
    private String unit;

    @Column(nullable = false, precision = 14, scale = 2)
    private BigDecimal price;

    @Column(nullable = false, precision = 15, scale = 3)
    private BigDecimal stock;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "branch_id", nullable = false)
    private Branch branch;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "created_by", nullable = false)
    private User createdBy;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "updated_by", nullable = false)
    private User updatedBy;

    @Column(name = "created_at", insertable = false,
            updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at", insertable = false,
            updatable = false)
    private LocalDateTime updatedAt;

    @Version
    private Long version;

    protected Material() {
    }

    public Material(
            String name,
            String brand,
            String specification,
            String unit,
            BigDecimal price,
            BigDecimal stock,
            Branch branch,
            User createdBy
    ) {
        this.name = name;
        this.brand = brand;
        this.specification = specification;
        this.unit = unit;
        this.price = price;
        this.stock = stock;
        this.branch = branch;
        this.createdBy = createdBy;
        this.updatedBy = createdBy;
    }

    public void updateMaterial(
            String name,
            String brand,
            String specification,
            String unit,
            BigDecimal price,
            BigDecimal stock,
            User updatedBy
    ) {
        this.name = name;
        this.brand = brand;
        this.specification = specification;
        this.unit = unit;
        this.price = price;
        this.stock = stock;
        this.updatedBy = updatedBy;
    }

    public Long getId() {
        return id;
    }

    public String getName() {
        return name;
    }

    public String getBrand() {
        return brand;
    }

    public String getSpecification() {
        return specification;
    }

    public String getUnit() {
        return unit;
    }

    public BigDecimal getPrice() {
        return price;
    }

    public BigDecimal getStock() {
        return stock;
    }

    public Branch getBranch() {
        return branch;
    }

    public User getCreatedBy() {
        return createdBy;
    }

    public User getUpdatedBy() {
        return updatedBy;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public LocalDateTime getUpdatedAt() {
        return updatedAt;
    }

    public Long getVersion() {
        return version;
    }
}