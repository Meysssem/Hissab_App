package dz.esi.hissab.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Temporal;
import jakarta.persistence.TemporalType;

import java.io.Serializable;
import java.util.Date;

/**
 * Entité JPA représentant une trace de calcul.
 * Chaque fois qu'une expression est extraite et calculée,
 * une ligne est sauvegardée dans la base de données SQLite.
 */
@Entity
@Table(name = "TRACE")
public class TraceEntity implements Serializable {

    private static final long serialVersionUID = 1L;

    /** Clé primaire auto-incrémentée */
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "ID")
    private Long id;

    /** Expression arithmétique extraite par OCR (ex : "5 + 2 * 6 - 3") */
    @Column(name = "EXPRESSION", nullable = false, length = 500)
    private String expression;

    /** Résultat numérique du calcul (ex : "29.0") */
    @Column(name = "RESULTAT", nullable = false, length = 100)
    private String resultat;

    /** Nom original du fichier uploadé */
    @Column(name = "FICHIER", length = 255)
    private String fichier;

    /** Texte brut retourné par OCR.space avant nettoyage */
    @Column(name = "TEXTE_OCR", length = 1000)
    private String texteOcr;

    /** Date et heure de l'opération */
    @Temporal(TemporalType.TIMESTAMP)
    @Column(name = "DATE_OPERATION", nullable = false)
    private Date dateOperation;

    // ─── Constructeurs ──────────────────────────────────────────────────────

    public TraceEntity() {
        this.dateOperation = new Date();
    }

    public TraceEntity(String expression, String resultat, String fichier, String texteOcr) {
        this.expression    = expression;
        this.resultat      = resultat;
        this.fichier       = fichier;
        this.texteOcr      = texteOcr;
        this.dateOperation = new Date();
    }

    // ─── Getters / Setters ───────────────────────────────────────────────────

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public String getExpression() {
        return expression;
    }

    public void setExpression(String expression) {
        this.expression = expression;
    }

    public String getResultat() {
        return resultat;
    }

    public void setResultat(String resultat) {
        this.resultat = resultat;
    }

    public String getFichier() {
        return fichier;
    }

    public void setFichier(String fichier) {
        this.fichier = fichier;
    }

    public String getTexteOcr() {
        return texteOcr;
    }

    public void setTexteOcr(String texteOcr) {
        this.texteOcr = texteOcr;
    }

    public Date getDateOperation() {
        return dateOperation;
    }

    public void setDateOperation(Date dateOperation) {
        this.dateOperation = dateOperation;
    }

    @Override
    public String toString() {
        return "TraceEntity{id=" + id
                + ", expression='" + expression + "'"
                + ", resultat='" + resultat + "'"
                + ", fichier='" + fichier + "'"
                + ", date=" + dateOperation + "}";
    }
}
