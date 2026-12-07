package validacion.esquema;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/**
 * Solo para AC-0021-02. Vive fuera de com.aplicacionGym.gymapp a propósito: así el escaneo de
 * entidades de la app no la ve y solo la suma el test que la pide explícitamente.
 */
@Entity
@Table(name = "exercise")
public class EjercicioConColumnaDeMas {

    @Id
    private Long id;

    @Column(name = "columna_inexistente")
    private String columnaInexistente;
}
