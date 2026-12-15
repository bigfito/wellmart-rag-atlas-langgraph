package cloud.bigfito.rag.service.orquestacion;

import cloud.bigfito.rag.model.copiloto.RespuestaCopiloto;
import java.util.Map;

/** Estado privado de negocio. Solo el hilo propietario usa este objeto. */
public interface OperacionesTurno extends AutoCloseable {
    /** El argumento contiene únicamente la ruta o referencia opaca, o una cadena vacía. */
    Map<String,Object> ejecutar(String op, String argumento);
    default int intentosHerramientas() { return 0; }
    RespuestaCopiloto respuesta(String outcome);
    @Override void close();
}
