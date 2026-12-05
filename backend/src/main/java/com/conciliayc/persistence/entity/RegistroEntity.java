package com.conciliayc.persistence.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

import java.time.LocalDate;

import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

@Entity
@Table(name = "REGISTRO")
public class RegistroEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "ID", nullable = false)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "CONCILIACION_ID", nullable = false)
    private ConciliacionEntity conciliacion;

    @JdbcTypeCode(SqlTypes.CHAR)
    @Column(name = "FUENTE", nullable = false, length = 1)
    private String fuente;

    @Column(name = "NUMERO_LINEA", nullable = false, precision = 4, scale = 0)
    private Integer numeroLinea;

    @Column(name = "TEXTO_ORIGINAL", length = 512)
    private String textoOriginal;

    @Column(name = "REFERENCIA_ENVIO", length = 12)
    private String referenciaEnvio;

    @Column(name = "FECHA_REGISTRO")
    private LocalDate fechaRegistro;

    @Column(name = "UNIDADES", precision = 3, scale = 0)
    private Integer unidades;

    @Column(name = "ESTADO", length = 12)
    private String estado;

    @JdbcTypeCode(SqlTypes.CHAR)
    @Column(name = "VALIDO", nullable = false, length = 1)
    private String valido;

    @Column(name = "ERROR_CODIGO", length = 40)
    private String errorCodigo;

    public RegistroEntity() {
        // Requerido por JPA.
    }

    public Long getId() {
        return id;
    }

    public ConciliacionEntity getConciliacion() {
        return conciliacion;
    }

    public void setConciliacion(ConciliacionEntity conciliacion) {
        this.conciliacion = conciliacion;
    }

    public String getFuente() {
        return fuente;
    }

    public void setFuente(String fuente) {
        this.fuente = fuente;
    }

    public Integer getNumeroLinea() {
        return numeroLinea;
    }

    public void setNumeroLinea(Integer numeroLinea) {
        this.numeroLinea = numeroLinea;
    }

    public String getTextoOriginal() {
        return textoOriginal;
    }

    public void setTextoOriginal(String textoOriginal) {
        this.textoOriginal = textoOriginal;
    }

    public String getReferenciaEnvio() {
        return referenciaEnvio;
    }

    public void setReferenciaEnvio(String referenciaEnvio) {
        this.referenciaEnvio = referenciaEnvio;
    }

    public LocalDate getFechaRegistro() {
        return fechaRegistro;
    }

    public void setFechaRegistro(LocalDate fechaRegistro) {
        this.fechaRegistro = fechaRegistro;
    }

    public Integer getUnidades() {
        return unidades;
    }

    public void setUnidades(Integer unidades) {
        this.unidades = unidades;
    }

    public String getEstado() {
        return estado;
    }

    public void setEstado(String estado) {
        this.estado = estado;
    }

    public String getValido() {
        return valido;
    }

    public void setValido(String valido) {
        this.valido = valido;
    }

    public String getErrorCodigo() {
        return errorCodigo;
    }

    public void setErrorCodigo(String errorCodigo) {
        this.errorCodigo = errorCodigo;
    }
}
