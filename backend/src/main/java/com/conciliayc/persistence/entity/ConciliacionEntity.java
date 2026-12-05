package com.conciliayc.persistence.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.LocalDateTime;

import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

@Entity
@Table(name = "CONCILIACION")
public class ConciliacionEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "ID", nullable = false)
    private Long id;

    @Column(name = "CREADA_EN", nullable = false)
    private LocalDateTime creadaEn;

    @Column(name = "NOMBRE_A", nullable = false, length = 128)
    private String nombreA;

    @Column(name = "NOMBRE_B", nullable = false, length = 128)
    private String nombreB;

    @JdbcTypeCode(SqlTypes.CHAR)
    @Column(name = "HASH_A", nullable = false, length = 64)
    private String hashA;

    @JdbcTypeCode(SqlTypes.CHAR)
    @Column(name = "HASH_B", nullable = false, length = 64)
    private String hashB;

    @Column(name = "FILAS_A", nullable = false, precision = 4, scale = 0)
    private Integer filasA;

    @Column(name = "FILAS_B", nullable = false, precision = 4, scale = 0)
    private Integer filasB;

    @Column(name = "VERSION_REGLAS", nullable = false, length = 20)
    private String versionReglas;

    public ConciliacionEntity() {
        // Requerido por JPA.
    }

    public Long getId() {
        return id;
    }

    public LocalDateTime getCreadaEn() {
        return creadaEn;
    }

    public void setCreadaEn(LocalDateTime creadaEn) {
        this.creadaEn = creadaEn;
    }

    public String getNombreA() {
        return nombreA;
    }

    public void setNombreA(String nombreA) {
        this.nombreA = nombreA;
    }

    public String getNombreB() {
        return nombreB;
    }

    public void setNombreB(String nombreB) {
        this.nombreB = nombreB;
    }

    public String getHashA() {
        return hashA;
    }

    public void setHashA(String hashA) {
        this.hashA = hashA;
    }

    public String getHashB() {
        return hashB;
    }

    public void setHashB(String hashB) {
        this.hashB = hashB;
    }

    public Integer getFilasA() {
        return filasA;
    }

    public void setFilasA(Integer filasA) {
        this.filasA = filasA;
    }

    public Integer getFilasB() {
        return filasB;
    }

    public void setFilasB(Integer filasB) {
        this.filasB = filasB;
    }

    public String getVersionReglas() {
        return versionReglas;
    }

    public void setVersionReglas(String versionReglas) {
        this.versionReglas = versionReglas;
    }
}
