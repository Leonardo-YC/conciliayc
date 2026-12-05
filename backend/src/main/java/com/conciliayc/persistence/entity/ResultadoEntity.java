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

@Entity
@Table(name = "RESULTADO")
public class ResultadoEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "ID", nullable = false)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "CONCILIACION_ID", nullable = false)
    private ConciliacionEntity conciliacion;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "REGISTRO_A_ID")
    private RegistroEntity registroA;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "REGISTRO_B_ID")
    private RegistroEntity registroB;

    @Column(name = "TIPO", nullable = false, length = 20)
    private String tipo;

    @Column(name = "CAMPOS_DIF", length = 100)
    private String camposDiferentes;

    @Column(name = "MOTIVO", length = 200)
    private String motivo;

    public ResultadoEntity() {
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

    public RegistroEntity getRegistroA() {
        return registroA;
    }

    public void setRegistroA(RegistroEntity registroA) {
        this.registroA = registroA;
    }

    public RegistroEntity getRegistroB() {
        return registroB;
    }

    public void setRegistroB(RegistroEntity registroB) {
        this.registroB = registroB;
    }

    public String getTipo() {
        return tipo;
    }

    public void setTipo(String tipo) {
        this.tipo = tipo;
    }

    public String getCamposDiferentes() {
        return camposDiferentes;
    }

    public void setCamposDiferentes(String camposDiferentes) {
        this.camposDiferentes = camposDiferentes;
    }

    public String getMotivo() {
        return motivo;
    }

    public void setMotivo(String motivo) {
        this.motivo = motivo;
    }
}
